package co.edu.icesi.ami.distributed.analytics;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

/**
 * C3 Análisis de Balance Energético (Cold Path) — patrón Fork/Join.
 *
 * Lee telemetria_ami_piloto.csv UNA sola vez, partido en segmentos alineados a fin de línea.
 * Cada segmento se procesa en paralelo (RecursiveTask sobre un ForkJoinPool, SPMD) y calcula,
 * para cada dispositivo y cada mes, la primera y la última lectura de energía acumulada.
 * Los resultados parciales se combinan (join) y con ellos se calcula, por transformador y mes:
 *
 *   Pérdida = E_Macro - Σ E_SmartMeter        %Pérdidas = Pérdida / E_Macro × 100
 *
 * Si encuentra balance_mensual_referencia.csv en el mismo directorio, valida el resultado.
 *
 * Uso:
 *   java -Xmx6g -cp distributed-architecture.jar co.edu.icesi.ami.distributed.analytics.ForkJoinBalanceAnalyzer \
 *        --dir=~/ingesoft_iv_proyecto_final_datos/dataset_anual_completo --threads=8 --out=balance_forkjoin.csv
 *
 * Opciones: --threads=N (1 = secuencial), --chunkMB=256, --rule=A|B, --threshold=10
 *   rule A: energía del mes = última - primera lectura del mes
 *   rule B: energía del mes = última del mes - última del mes anterior (enero: última - primera)
 */
public final class ForkJoinBalanceAnalyzer {

    static final int MONTHS = 12;

    /** Primera y última lectura por mes de un dispositivo (índice 0..11 = enero..diciembre). */
    static final class MeterAcc {
        final String transformerId;
        final long[] firstTs = new long[MONTHS];
        final long[] lastTs = new long[MONTHS];
        final double[] firstKwh = new double[MONTHS];
        final double[] lastKwh = new double[MONTHS];

        MeterAcc(String transformerId) {
            this.transformerId = transformerId;
            java.util.Arrays.fill(firstTs, Long.MAX_VALUE);
            java.util.Arrays.fill(lastTs, Long.MIN_VALUE);
        }

        void add(int m, long ts, double kwh) {
            if (ts < firstTs[m]) { firstTs[m] = ts; firstKwh[m] = kwh; }
            if (ts > lastTs[m]) { lastTs[m] = ts; lastKwh[m] = kwh; }
        }

        void merge(MeterAcc o) {
            for (int m = 0; m < MONTHS; m++) {
                if (o.firstTs[m] < firstTs[m]) { firstTs[m] = o.firstTs[m]; firstKwh[m] = o.firstKwh[m]; }
                if (o.lastTs[m] > lastTs[m]) { lastTs[m] = o.lastTs[m]; lastKwh[m] = o.lastKwh[m]; }
            }
        }

        boolean has(int m) { return firstTs[m] != Long.MAX_VALUE; }
    }

    /** Resultado parcial de un segmento: acumuladores por dispositivo y líneas leídas. */
    static final class Partial {
        final Map<String, MeterAcc> meters = new HashMap<>();
        long lines;

        Partial merge(Partial o) {
            lines += o.lines;
            for (Map.Entry<String, MeterAcc> e : o.meters.entrySet()) {
                MeterAcc mine = meters.get(e.getKey());
                if (mine == null) meters.put(e.getKey(), e.getValue());
                else mine.merge(e.getValue());
            }
            return this;
        }
    }

    /** Tarea Fork/Join: divide la lista de segmentos hasta llegar a uno y lo procesa. */
    static final class SegmentTask extends RecursiveTask<Partial> {
        private final FileChannel channel;
        private final long[] bounds; // bounds[i]..bounds[i+1] = segmento i
        private final int lo, hi;

        SegmentTask(FileChannel channel, long[] bounds, int lo, int hi) {
            this.channel = channel; this.bounds = bounds; this.lo = lo; this.hi = hi;
        }

        @Override
        protected Partial compute() {
            if (hi - lo == 1) return processSegment(bounds[lo], bounds[lo + 1]);
            int mid = (lo + hi) >>> 1;
            SegmentTask left = new SegmentTask(channel, bounds, lo, mid);
            SegmentTask right = new SegmentTask(channel, bounds, mid, hi);
            left.fork();                       // fork
            Partial r = right.compute();
            return left.join().merge(r);       // join
        }

        private Partial processSegment(long start, long end) {
            Partial p = new Partial();
            try {
                MappedByteBuffer buf = channel.map(FileChannel.MapMode.READ_ONLY, start, end - start);
                parse(buf, (int) (end - start), p);
            } catch (IOException e) {
                throw new RuntimeException("Error leyendo segmento " + start + "-" + end, e);
            }
            return p;
        }
    }

    /** Parser de bytes sin crear Strings por línea (solo cuando cambia el dispositivo). */
    static void parse(MappedByteBuffer buf, int len, Partial p) {
        byte[] lastMeter = new byte[64];
        int lastMeterLen = -1;
        MeterAcc acc = null;
        int pos = 0;
        while (pos < len) {
            int lineStart = pos;
            int eol = pos;
            while (eol < len && buf.get(eol) != '\n') eol++;
            int lineEnd = eol;
            if (lineEnd > lineStart && buf.get(lineEnd - 1) == '\r') lineEnd--;
            pos = eol + 1;
            if (lineEnd <= lineStart) continue;
            if (buf.get(lineStart) == 'm') continue; // encabezado "meter_id,..."

            // localizar comas
            int c0 = indexOf(buf, lineStart, lineEnd, ',');
            int c1 = indexOf(buf, c0 + 1, lineEnd, ',');
            int c2 = indexOf(buf, c1 + 1, lineEnd, ',');
            int c3 = indexOf(buf, c2 + 1, lineEnd, ',');
            int c4 = indexOf(buf, c3 + 1, lineEnd, ',');
            int c5 = indexOf(buf, c4 + 1, lineEnd, ',');
            if (c5 < 0) continue;

            int mLen = c0 - lineStart;
            if (mLen != lastMeterLen || !same(buf, lineStart, lastMeter, mLen)) {
                for (int i = 0; i < mLen; i++) lastMeter[i] = buf.get(lineStart + i);
                lastMeterLen = mLen;
                String meterId = new String(lastMeter, 0, mLen, StandardCharsets.US_ASCII);
                acc = p.meters.get(meterId);
                if (acc == null) {
                    String trafo = str(buf, c0 + 1, c1);
                    acc = new MeterAcc(trafo);
                    p.meters.put(meterId, acc);
                }
            }
            // timestamp "yyyy-MM-dd HH:mm:ss" en [c1+1, c2)
            int t = c1 + 1;
            int month = d(buf, t + 5) * 10 + d(buf, t + 6) - 1;
            long ts = 0;
            for (int i = t; i < c2; i++) {
                byte b = buf.get(i);
                if (b >= '0' && b <= '9') ts = ts * 10 + (b - '0');
            }
            double kwh = parseDouble(buf, c4 + 1, c5);
            if (month >= 0 && month < MONTHS) acc.add(month, ts, kwh);
            p.lines++;
        }
    }

    static int indexOf(MappedByteBuffer b, int from, int to, char ch) {
        if (from < 0) return -1;
        for (int i = from; i < to; i++) if (b.get(i) == ch) return i;
        return -1;
    }

    static boolean same(MappedByteBuffer b, int off, byte[] a, int n) {
        for (int i = 0; i < n; i++) if (b.get(off + i) != a[i]) return false;
        return true;
    }

    static String str(MappedByteBuffer b, int from, int to) {
        byte[] x = new byte[to - from];
        for (int i = 0; i < x.length; i++) x[i] = b.get(from + i);
        return new String(x, StandardCharsets.US_ASCII);
    }

    static int d(MappedByteBuffer b, int i) { return b.get(i) - '0'; }

    static double parseDouble(MappedByteBuffer b, int from, int to) {
        boolean neg = false;
        long intPart = 0, frac = 0, div = 1;
        boolean dot = false;
        for (int i = from; i < to; i++) {
            byte c = b.get(i);
            if (c == '-') neg = true;
            else if (c == '.') dot = true;
            else if (c >= '0' && c <= '9') {
                if (dot) { frac = frac * 10 + (c - '0'); div *= 10; }
                else intPart = intPart * 10 + (c - '0');
            }
        }
        double v = intPart + (double) frac / div;
        return neg ? -v : v;
    }

    /** Divide el archivo en segmentos de ~chunk bytes alineados al inicio de una línea. */
    static long[] segmentBounds(FileChannel ch, long size, long chunk) throws IOException {
        List<Long> b = new ArrayList<>();
        b.add(0L);
        long pos = chunk;
        java.nio.ByteBuffer one = java.nio.ByteBuffer.allocate(1);
        while (pos < size) {
            long p = pos;
            while (p < size) {
                one.clear();
                ch.read(one, p);
                if (one.get(0) == '\n') { p++; break; }
                p++;
            }
            if (p >= size) break;
            b.add(p);
            pos = p + chunk;
        }
        b.add(size);
        long[] r = new long[b.size()];
        for (int i = 0; i < r.length; i++) r[i] = b.get(i);
        return r;
    }

    record Trafo(String id, String circuit, String macro) {}

    static Map<String, Trafo> loadTransformers(Path file) throws IOException {
        Map<String, Trafo> map = new TreeMap<>();
        try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = br.readLine(); // encabezado
            while ((line = br.readLine()) != null) {
                String[] f = line.split(",");
                if (f.length >= 3) map.put(f[0].trim(), new Trafo(f[0].trim(), f[1].trim(), f[2].trim()));
            }
        }
        return map;
    }

    static double energy(MeterAcc a, int m, char rule) {
        if (a == null || !a.has(m)) return 0;
        if (rule == 'B' && m > 0 && a.has(m - 1)) return Math.max(0, a.lastKwh[m] - a.lastKwh[m - 1]);
        return Math.max(0, a.lastKwh[m] - a.firstKwh[m]);
    }

    public record Row(int month, String circuit, String trafo, double injected, double consumed, double loss, double pct, String cls) {}

    static List<Row> balance(Map<String, Trafo> trafos, Map<String, MeterAcc> meters, char rule, double threshold) {
        Map<String, double[]> consumed = new HashMap<>();
        for (Map.Entry<String, MeterAcc> e : meters.entrySet()) {
            if (e.getKey().startsWith("MACRO-")) continue;
            double[] c = consumed.computeIfAbsent(e.getValue().transformerId, k -> new double[MONTHS]);
            for (int m = 0; m < MONTHS; m++) c[m] += energy(e.getValue(), m, rule);
        }
        List<Row> rows = new ArrayList<>();
        for (int m = 0; m < MONTHS; m++) {
            for (Trafo t : trafos.values()) {
                double inj = energy(meters.get(t.macro()), m, rule);
                double con = consumed.getOrDefault(t.id(), new double[MONTHS])[m];
                double loss = inj - con;
                double pct = inj > 0 ? loss / inj * 100.0 : 0;
                String cls = pct > threshold ? "ALTO RIESGO (Pérdidas no técnicas / Fraude severo)"
                                             : "NORMAL (Pérdidas técnicas operativas)";
                rows.add(new Row(m + 1, t.circuit(), t.id(), inj, con, loss, pct, cls));
            }
        }
        return rows;
    }

    /** Compara contra balance_mensual_referencia.csv y devuelve un resumen. */
    static String validate(List<Row> rows, Path ref) throws IOException {
        if (!Files.exists(ref)) return "Sin archivo de referencia; no se valida.";
        Map<String, String[]> refMap = new HashMap<>();
        try (BufferedReader br = Files.newBufferedReader(ref, StandardCharsets.UTF_8)) {
            String line = br.readLine();
            while ((line = br.readLine()) != null) {
                String[] f = line.split(",");
                refMap.put(f[0].trim() + "|" + f[3].trim(), f);
            }
        }
        int n = 0, clsOk = 0, within1 = 0;
        double maxInj = 0, maxCon = 0, maxPct = 0;
        for (Row r : rows) {
            String[] f = refMap.get(r.month() + "|" + r.trafo());
            if (f == null) continue;
            n++;
            double di = Math.abs(r.injected() - Double.parseDouble(f[4]));
            double dc = Math.abs(r.consumed() - Double.parseDouble(f[5]));
            double dp = Math.abs(r.pct() - Double.parseDouble(f[7]));
            maxInj = Math.max(maxInj, di); maxCon = Math.max(maxCon, dc); maxPct = Math.max(maxPct, dp);
            if (di <= 1.0 && dc <= 1.0) within1++;
            if (f[8].trim().startsWith(r.cls().substring(0, 5))) clsOk++;
        }
        return String.format(Locale.US,
            "Validación contra referencia: %d filas comparadas | clasificación igual: %d/%d | " +
            "energías con error <= 1 kWh: %d/%d | error máx inyectada=%.2f kWh, registrada=%.2f kWh, %%pérdidas=%.3f",
            n, clsOk, n, within1, n, maxInj, maxCon, maxPct);
    }

    /** Resultado de una corrida completa. */
    public record Result(List<Row> rows, long lines, int devices, int segments, int threads, double fileGb,
                         double seconds, char rule, String validation,
                         Map<String, MeterAcc> meters, Map<String, Trafo> trafos) {

        /** Recalcula el balance con otra regla sin volver a leer el archivo. */
        public List<Row> withRule(char otherRule, double threshold) {
            return balance(trafos, meters, otherRule, threshold);
        }
    }

    /**
     * API para el servicio C3: lee el archivo una vez con {@code threads} hilos y calcula el balance
     * de los 12 meses. Si existe balance_mensual_referencia.csv en {@code dir}, lo valida.
     */
    public static Result analyze(Path dir, int threads, long chunkMB, char rule, double threshold) throws IOException {
        Path telemetry = dir.resolve("telemetria_ami_piloto.csv");
        long t0 = System.nanoTime();
        Map<String, Trafo> trafos = loadTransformers(dir.resolve("transformadores.csv"));
        Partial total;
        long size;
        int segments;
        try (FileChannel ch = FileChannel.open(telemetry, StandardOpenOption.READ)) {
            size = ch.size();
            long[] bounds = segmentBounds(ch, size, chunkMB * 1024 * 1024);
            segments = bounds.length - 1;
            ForkJoinPool pool = new ForkJoinPool(threads);
            try {
                total = pool.invoke(new SegmentTask(ch, bounds, 0, segments));
            } finally {
                pool.shutdown();
            }
        }
        List<Row> rows = balance(trafos, total.meters, rule, threshold);
        double secs = (System.nanoTime() - t0) / 1e9;
        String validation = validate(rows, dir.resolve("balance_mensual_referencia.csv"));
        return new Result(rows, total.lines, total.meters.size(), segments, threads, size / 1e9, secs, rule, validation,
                total.meters, trafos);
    }

    public static void writeCsv(List<Row> rows, Path out) throws IOException {
        try (PrintWriter pw = new PrintWriter(Files.newBufferedWriter(out, StandardCharsets.UTF_8))) {
            pw.println("mes,circuit_id,transformer_id,energia_inyectada_kwh,energia_registrada_medidores_kwh,perdidas_totales_kwh,porcentaje_perdidas,clasificacion_analitica");
            for (Row r : rows)
                pw.printf(Locale.US, "%d,%s,%s,%.2f,%.2f,%.2f,%.2f,%s%n", r.month(), r.circuit(), r.trafo(),
                        r.injected(), r.consumed(), r.loss(), r.pct(), r.cls());
        }
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, StandardCharsets.UTF_8));
        String dir = ".";
        int threads = Runtime.getRuntime().availableProcessors();
        long chunkMB = 256;
        String out = "balance_forkjoin.csv";
        char rule = 'A';
        double threshold = 10.0;
        for (String a : args) {
            if (a.startsWith("--dir=")) dir = a.substring(6).replaceFirst("^~", System.getProperty("user.home"));
            else if (a.startsWith("--threads=")) threads = Integer.parseInt(a.substring(10));
            else if (a.startsWith("--chunkMB=")) chunkMB = Long.parseLong(a.substring(10));
            else if (a.startsWith("--out=")) out = a.substring(6);
            else if (a.startsWith("--rule=")) rule = Character.toUpperCase(a.charAt(7));
            else if (a.startsWith("--threshold=")) threshold = Double.parseDouble(a.substring(12));
        }
        Path base = Path.of(dir);
        Result r = analyze(base, threads, chunkMB, rule, threshold);
        writeCsv(r.rows(), Path.of(out));

        System.out.printf(Locale.US, "Fork/Join balance anual | hilos=%d | segmentos=%d | archivo=%.2f GB%n",
                r.threads(), r.segments(), r.fileGb());
        System.out.printf(Locale.US, "Líneas procesadas: %,d | dispositivos: %d%n", r.lines(), r.devices());
        System.out.printf(Locale.US, "Tiempo total: %.1f s | throughput: %,.0f líneas/s | regla=%c%n",
                r.seconds(), r.lines() / r.seconds(), r.rule());
        System.out.println("Resultado: " + out + " (" + r.rows().size() + " filas)");
        System.out.println(r.validation());
        Path ref = base.resolve("balance_mensual_referencia.csv");
        if (Files.exists(ref)) {
            // con la otra regla, para saber cuál usa la referencia (no vuelve a leer el archivo)
            char other = rule == 'A' ? 'B' : 'A';
            System.out.println("Con regla " + other + ": " + validate(r.withRule(other, threshold), ref));
        }
    }
}
