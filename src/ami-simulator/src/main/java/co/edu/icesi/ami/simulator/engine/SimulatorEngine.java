package co.edu.icesi.ami.simulator.engine;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.config.SimulationConfig;
import co.edu.icesi.ami.simulator.device.FieldTerminalDevice;
import co.edu.icesi.ami.simulator.metrics.MetricsCollector;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

/**
 * Motor del simulador con el esquema Producer-Consumer:
 * <ul>
 * <li>Productores: las terminales de campo, programadas con un {@link ScheduledExecutorService}
 * (pocos hilos, no uno por medidor) para lograr la tasa objetivo.</li>
 * <li>Buffer: una cola acotada ({@link BlockingQueue}); si se llena, la lectura se cuenta como
 * descartada (el cliente no da abasto, no el servidor).</li>
 * <li>Consumidores: un pool fijo de hilos que envían por HTTP y miden la latencia.</li>
 * </ul>
 */
public class SimulatorEngine {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final int QUEUE_CAPACITY = 200_000;

    private record Envelope(DatagramAMI datagram, long enqueuedNanos) {
    }

    private static final Envelope POISON = new Envelope(null, 0);

    private final SimulationConfig config;
    private final List<FieldTerminalDevice> terminals;
    private final IDatagramTransmitter transmitter;
    private final MetricsCollector metrics;
    private final BlockingQueue<Envelope> queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
    private final List<Thread> senders = new ArrayList<>();

    public SimulatorEngine(SimulationConfig config, List<FieldTerminalDevice> terminals,
            IDatagramTransmitter transmitter, MetricsCollector metrics) {
        this.config = config;
        this.terminals = terminals;
        this.transmitter = transmitter;
        this.metrics = metrics;
    }

    public int deviceCount() {
        return terminals.stream().mapToInt(FieldTerminalDevice::deviceCount).sum();
    }

    /** Ejecuta la corrida completa según el modo y bloquea hasta que se vacía la cola. */
    public void run() throws InterruptedException {
        startSenders();
        metrics.start();
        ScheduledExecutorService progress = Executors.newSingleThreadScheduledExecutor(daemon("progreso"));
        progress.scheduleAtFixedRate(this::printProgress, 5, 5, TimeUnit.SECONDS);
        try {
            switch (config.getMode()) {
                case CONTINUOUS -> runContinuous();
                case BURST -> runBurst(config.getBurstEvent());
                case LASTGASP -> runBurst(EventCode.LAST_GASP);
            }
        } finally {
            stopSenders();
            metrics.stop();
            progress.shutdownNow();
        }
    }

    // ---------------- productores ----------------

    private void runContinuous() throws InterruptedException {
        int devices = deviceCount();
        // cada terminal entrega deviceCount() lecturas por ciclo; con este periodo se logra la tasa total
        long periodNanos = (long) (devices / config.getRate() * 1e9);
        int producerThreads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors() / 2));
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(producerThreads, daemon("terminal"));
        System.out.printf(Locale.US, "Modo continuo: %d dispositivos en %d terminales, %.0f dg/s, ciclo de %.1f ms%n",
                devices, terminals.size(), config.getRate(), periodNanos / 1e6);
        for (int i = 0; i < terminals.size(); i++) {
            FieldTerminalDevice t = terminals.get(i);
            long initialDelay = periodNanos * i / terminals.size(); // escalonado para no generar picos
            scheduler.scheduleAtFixedRate(() -> enqueueAll(t.poll(now(), config.getEventRate())),
                    initialDelay, periodNanos, TimeUnit.NANOSECONDS);
        }
        if (config.getDurationSeconds() > 0) {
            Thread.sleep(config.getDurationSeconds() * 1000L);
        } else {
            System.out.println("Simulación en curso. Presione Enter para detener...");
            try {
                new BufferedReader(new InputStreamReader(System.in)).readLine();
            } catch (Exception ignored) {
                // sin consola: se detiene al terminar el proceso
            }
        }
        scheduler.shutdownNow();
        scheduler.awaitTermination(5, TimeUnit.SECONDS);
    }

    /**
     * Ráfaga: {@code count} datagramas del evento indicado repartidos en {@code window} segundos.
     * Por defecto 6.700 Last Gasp en 10 s (escenario QAW-3). Cada terminal reporta el corte de todos
     * sus dispositivos a la vez, como ocurre cuando cae un circuito.
     */
    private void runBurst(EventCode event) {
        int count = config.getBurstCount();
        double window = Math.max(0.001, config.getBurstWindowSeconds());
        long nanosPerDatagram = (long) (window * 1e9 / count);
        System.out.printf(Locale.US, "Ráfaga: %d datagramas %s en %.0f s (%.0f dg/s) desde %d terminales%n", count,
                event, window, count / window, terminals.size());
        long start = System.nanoTime();
        int produced = 0;
        int ti = 0;
        while (produced < count) {
            FieldTerminalDevice t = terminals.get(ti++ % terminals.size());
            List<DatagramAMI> batch = t.outage(now(), event);
            for (DatagramAMI d : batch) {
                if (produced >= count) {
                    break;
                }
                enqueue(d);
                produced++;
            }
            long target = start + produced * nanosPerDatagram;
            long wait = target - System.nanoTime();
            if (wait > 0) {
                LockSupport.parkNanos(wait);
            }
        }
    }

    private void enqueueAll(List<DatagramAMI> batch) {
        for (DatagramAMI d : batch) {
            enqueue(d);
        }
    }

    private void enqueue(DatagramAMI d) {
        if (queue.offer(new Envelope(d, System.nanoTime()))) {
            metrics.enqueued(d.getEvent().isCritical());
        } else {
            metrics.markDropped();
        }
    }

    // ---------------- consumidores ----------------

    private void startSenders() {
        for (int i = 0; i < config.getSenders(); i++) {
            Thread t = new Thread(this::senderLoop, "sender-" + i);
            t.setDaemon(true);
            t.start();
            senders.add(t);
        }
    }

    private void senderLoop() {
        while (true) {
            Envelope e;
            try {
                e = queue.take();
            } catch (InterruptedException ex) {
                return;
            }
            if (e == POISON) {
                return;
            }
            try {
                transmitter.sendDatagram(e.datagram());
                metrics.success(System.nanoTime() - e.enqueuedNanos());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                metrics.failure();
            }
        }
    }

    /** Espera a que se envíe lo que quedó en la cola y detiene los consumidores. */
    private void stopSenders() throws InterruptedException {
        for (int i = 0; i < senders.size(); i++) {
            queue.put(POISON);
        }
        for (Thread t : senders) {
            t.join(120_000);
        }
    }

    private void printProgress() {
        System.out.printf(Locale.US, "[%5.0fs] encolados=%d ok=%d fallidos=%d descartados=%d en cola=%d (%.0f dg/s)%n",
                metrics.elapsedSeconds(), metrics.enqueued(), metrics.ok(), metrics.failed(), metrics.dropped(),
                queue.size(), metrics.ok() / Math.max(0.001, metrics.elapsedSeconds()));
    }

    private static String now() {
        return LocalDateTime.now().format(TS);
    }

    private static java.util.concurrent.ThreadFactory daemon(String name) {
        return r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        };
    }
}
