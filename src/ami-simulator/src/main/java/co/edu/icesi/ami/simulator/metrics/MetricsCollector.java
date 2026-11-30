package co.edu.icesi.ami.simulator.metrics;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * Métricas de una corrida: latencia de cada envío (desde que el datagrama entra a la cola hasta
 * que llega la respuesta 2xx), contadores y throughput. Al final calcula p50/p95/p99 y agrega
 * una fila a resultados_experimentos.csv.
 */
public class MetricsCollector {

    private static final int MAX_SAMPLES = 20_000_000;

    private final long[] latenciesMicros;
    private final AtomicInteger samples = new AtomicInteger();
    private final LongAdder enqueued = new LongAdder();
    private final LongAdder ok = new LongAdder();
    private final LongAdder failed = new LongAdder();
    private final LongAdder dropped = new LongAdder();
    private final LongAdder critical = new LongAdder();
    private volatile long startNanos;
    private volatile long endNanos;

    public MetricsCollector(int expectedSamples) {
        this.latenciesMicros = new long[Math.min(MAX_SAMPLES, Math.max(1024, expectedSamples))];
    }

    public void start() {
        startNanos = System.nanoTime();
    }

    public void stop() {
        endNanos = System.nanoTime();
    }

    public void enqueued(boolean isCritical) {
        enqueued.increment();
        if (isCritical) {
            critical.increment();
        }
    }

    public void markDropped() {
        dropped.increment();
    }

    public void success(long latencyNanos) {
        ok.increment();
        int i = samples.getAndIncrement();
        if (i < latenciesMicros.length) {
            latenciesMicros[i] = latencyNanos / 1000;
        }
    }

    public void failure() {
        failed.increment();
    }

    public long ok() {
        return ok.sum();
    }

    public long failed() {
        return failed.sum();
    }

    public long enqueued() {
        return enqueued.sum();
    }

    public long dropped() {
        return dropped.sum();
    }

    public double elapsedSeconds() {
        long end = endNanos == 0 ? System.nanoTime() : endNanos;
        return (end - startNanos) / 1e9;
    }

    public Summary summary() {
        int n = Math.min(samples.get(), latenciesMicros.length);
        long[] copy = Arrays.copyOf(latenciesMicros, n);
        Arrays.sort(copy);
        double secs = elapsedSeconds();
        return new Summary(enqueued.sum(), ok.sum(), failed.sum(), dropped.sum(), critical.sum(), secs,
                secs > 0 ? ok.sum() / secs : 0, pct(copy, 50), pct(copy, 95), pct(copy, 99),
                n == 0 ? 0 : copy[n - 1] / 1000.0, n == 0 ? 0 : Arrays.stream(copy).average().orElse(0) / 1000.0);
    }

    /** Percentil por el método nearest-rank, en milisegundos. */
    static double pct(long[] sorted, double p) {
        if (sorted.length == 0) {
            return 0;
        }
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, rank - 1))] / 1000.0;
    }

    public record Summary(long enqueued, long ok, long failed, long dropped, long critical, double seconds,
            double throughput, double p50, double p95, double p99, double max, double avg) {

        public double successRate() {
            long total = ok + failed + dropped;
            return total == 0 ? 0 : 100.0 * ok / total;
        }

        @Override
        public String toString() {
            return String.format(Locale.US,
                    "encolados=%d ok=%d fallidos=%d descartados=%d criticos=%d tiempo=%.2fs throughput=%.1f dg/s "
                            + "latencia ms: p50=%.2f p95=%.2f p99=%.2f max=%.2f prom=%.2f success=%.3f%%",
                    enqueued, ok, failed, dropped, critical, seconds, throughput, p50, p95, p99, max, avg,
                    successRate());
        }
    }

    private static final String HEADER = "fecha,etiqueta,destino,modo,tasa_objetivo,duracion_s,encolados,ok,fallidos,"
            + "descartados,reintentos,criticos,throughput_dg_s,p50_ms,p95_ms,p99_ms,max_ms,prom_ms,success_rate_pct,"
            + "servidor_recibidos,missing_rate_pct";

    /**
     * Agrega una fila al CSV de resultados (crea el encabezado si el archivo no existe).
     * @param serverReceived lecturas que el servidor registró durante la corrida (-1 si no se midió)
     */
    public static void appendCsv(Path out, String label, String target, String mode, double rate, Summary s,
            long retries, long serverReceived) {
        String missing = "";
        if (serverReceived >= 0 && s.ok() > 0) {
            missing = String.format(Locale.US, "%.4f", Math.max(0, 100.0 * (s.ok() - serverReceived) / s.ok()));
        }
        String row = String.join(",",
                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), label, target, mode,
                String.format(Locale.US, "%.0f", rate), String.format(Locale.US, "%.2f", s.seconds()),
                Long.toString(s.enqueued()), Long.toString(s.ok()), Long.toString(s.failed()),
                Long.toString(s.dropped()), Long.toString(retries), Long.toString(s.critical()),
                String.format(Locale.US, "%.1f", s.throughput()), String.format(Locale.US, "%.2f", s.p50()),
                String.format(Locale.US, "%.2f", s.p95()), String.format(Locale.US, "%.2f", s.p99()),
                String.format(Locale.US, "%.2f", s.max()), String.format(Locale.US, "%.2f", s.avg()),
                String.format(Locale.US, "%.3f", s.successRate()),
                serverReceived >= 0 ? Long.toString(serverReceived) : "", missing);
        try {
            boolean exists = Files.exists(out);
            if (out.toAbsolutePath().getParent() != null) {
                Files.createDirectories(out.toAbsolutePath().getParent());
            }
            Files.writeString(out, (exists ? "" : HEADER + System.lineSeparator()) + row + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
