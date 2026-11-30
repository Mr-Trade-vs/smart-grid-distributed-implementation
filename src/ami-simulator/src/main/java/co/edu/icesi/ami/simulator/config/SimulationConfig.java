package co.edu.icesi.ami.simulator.config;

import java.nio.file.Path;
import java.util.Locale;

import co.edu.icesi.ami.shared.enums.EventCode;

/**
 * Parámetros de una corrida del simulador. Se leen de la línea de comandos (--clave=valor).
 *
 * <pre>
 *  --target=http://localhost:8080/api/ingestion   endpoint de ingesta (monolito 8080, distribuida 8081)
 *  --mode=continuous|burst|lastgasp                tipo de prueba
 *  --rate=1500                                     datagramas por segundo objetivo (modo continuous)
 *  --duration=60                                   segundos (0 = hasta presionar Enter)
 *  --senders=64                                    hilos consumidores que envían (Thread Pool)
 *  --meters=640                                    medidores a simular (máx. los de la topología)
 *  --event-rate=0.02                               probabilidad de evento crítico por lectura
 *  --count=6700  --window=10                       ráfaga: cuántos datagramas y en cuántos segundos
 *  --event=LAST_GASP                               evento de la ráfaga (modo burst)
 *  --retries=3                                     reintentos con backoff exponencial
 *  --stats-url=http://localhost:8080/api/stats     para calcular Missing rate (opcional)
 *  --settle=5                                      segundos de espera antes de leer stats al final
 *  --label=mono-500                                etiqueta de la corrida en el CSV
 *  --out=resultados_experimentos.csv               archivo donde se agrega la fila de resultados
 *  --topology-dir=/ruta                            CSV de topología externos (por defecto, los del classpath)
 * </pre>
 */
public class SimulationConfig {

    public enum Mode {
        CONTINUOUS, BURST, LASTGASP
    }

    private String target = "http://localhost:8080/api/ingestion";
    private Mode mode = Mode.CONTINUOUS;
    private double rate = 100;
    private int durationSeconds = 60;
    private int senders = 64;
    private int meters = 640;
    private double eventRate = 0.02;
    private int burstCount = 6700;
    private int burstWindowSeconds = 10;
    private EventCode burstEvent = EventCode.LAST_GASP;
    private int retries = 3;
    private String statsUrl;
    private int settleSeconds = 5;
    private String label = "corrida";
    private Path out = Path.of("resultados_experimentos.csv");
    private Path topologyDir;
    private long seed = 42;

    public static SimulationConfig fromArgs(String... args) {
        SimulationConfig c = new SimulationConfig();
        for (String arg : args) {
            if (!arg.startsWith("--") || !arg.contains("=")) {
                continue;
            }
            String key = arg.substring(2, arg.indexOf('='));
            String value = arg.substring(arg.indexOf('=') + 1).trim();
            switch (key) {
                case "target" -> c.target = value;
                case "mode" -> c.mode = Mode.valueOf(value.toUpperCase(Locale.ROOT));
                case "rate" -> c.rate = Double.parseDouble(value);
                case "duration" -> c.durationSeconds = Integer.parseInt(value);
                case "senders" -> c.senders = Integer.parseInt(value);
                case "meters" -> c.meters = Integer.parseInt(value);
                case "event-rate" -> c.eventRate = Double.parseDouble(value);
                case "count", "datagrams" -> c.burstCount = Integer.parseInt(value);
                case "window" -> c.burstWindowSeconds = Integer.parseInt(value);
                case "event" -> c.burstEvent = EventCode.parse(value);
                case "retries" -> c.retries = Integer.parseInt(value);
                case "stats-url" -> c.statsUrl = value;
                case "settle" -> c.settleSeconds = Integer.parseInt(value);
                case "label" -> c.label = value;
                case "out" -> c.out = Path.of(value);
                case "topology-dir" -> c.topologyDir = Path.of(value.replaceFirst("^~", System.getProperty("user.home")));
                case "seed" -> c.seed = Long.parseLong(value);
                default -> {
                    // argumentos de Spring u otros: se ignoran
                }
            }
        }
        if (c.senders < 1) {
            c.senders = 1;
        }
        if (c.rate <= 0) {
            c.rate = 1;
        }
        return c;
    }

    public String getTarget() {
        return target;
    }

    public Mode getMode() {
        return mode;
    }

    public double getRate() {
        return rate;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public int getSenders() {
        return senders;
    }

    public int getMeters() {
        return meters;
    }

    public double getEventRate() {
        return eventRate;
    }

    public int getBurstCount() {
        return burstCount;
    }

    public int getBurstWindowSeconds() {
        return burstWindowSeconds;
    }

    public EventCode getBurstEvent() {
        return burstEvent;
    }

    public int getRetries() {
        return retries;
    }

    public String getStatsUrl() {
        return statsUrl;
    }

    public int getSettleSeconds() {
        return settleSeconds;
    }

    public String getLabel() {
        return label;
    }

    public Path getOut() {
        return out;
    }

    public Path getTopologyDir() {
        return topologyDir;
    }

    public long getSeed() {
        return seed;
    }

    @Override
    public String toString() {
        return String.format(Locale.US,
                "target=%s mode=%s rate=%.0f dg/s duration=%ds senders=%d meters=%d eventRate=%.3f count=%d window=%ds event=%s retries=%d label=%s",
                target, mode, rate, durationSeconds, senders, meters, eventRate, burstCount, burstWindowSeconds,
                burstEvent, retries, label);
    }
}
