package co.edu.icesi.ami.shared.topology;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Topología de la red: circuitos → transformadores (con su macromedidor) → medidores.
 * Por defecto se carga del classpath (topologia/*.csv). Esa topología es sintética pero tiene la
 * misma estructura del dataset anual: 4 circuitos, 80 transformadores, 640 medidores.
 * Si se pasa un directorio con los CSV reales, se cargan esos.
 */
public final class TopologyCatalog {

    public record Circuit(String id, String name, String zone) {}

    public record Transformer(String id, String circuitId, String macrometerId, double kva,
                              double lat, double lon, String sector) {}

    public record Meter(String id, String transformerId, String userType, double lat, double lon, int stratum) {}

    private final Map<String, Circuit> circuits = new LinkedHashMap<>();
    private final Map<String, Transformer> transformers = new LinkedHashMap<>();
    private final Map<String, Meter> meters = new LinkedHashMap<>();

    private TopologyCatalog() {
    }

    /** Carga la topología empaquetada en el classpath. */
    public static TopologyCatalog fromClasspath() {
        TopologyCatalog c = new TopologyCatalog();
        c.load(readClasspath("topologia/circuitos.csv"), readClasspath("topologia/transformadores.csv"),
                readClasspath("topologia/medidores.csv"));
        return c;
    }

    /** Carga los CSV de un directorio (por ejemplo, el del dataset real). */
    public static TopologyCatalog fromDirectory(Path dir) {
        TopologyCatalog c = new TopologyCatalog();
        try {
            c.load(Files.readAllLines(dir.resolve("circuitos.csv"), StandardCharsets.UTF_8),
                    Files.readAllLines(dir.resolve("transformadores.csv"), StandardCharsets.UTF_8),
                    Files.readAllLines(dir.resolve("medidores.csv"), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return c;
    }

    private static List<String> readClasspath(String resource) {
        InputStream in = TopologyCatalog.class.getClassLoader().getResourceAsStream(resource);
        if (in == null) {
            throw new IllegalStateException("No se encontró el recurso " + resource);
        }
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return lines;
    }

    private void load(List<String> circuitLines, List<String> transformerLines, List<String> meterLines) {
        for (String[] f : rows(circuitLines)) {
            circuits.put(f[0], new Circuit(f[0], f[1], f.length > 3 ? f[3] : ""));
        }
        for (String[] f : rows(transformerLines)) {
            transformers.put(f[0], new Transformer(f[0], f[1], f[2], d(f, 3), d(f, 4), d(f, 5), f.length > 6 ? f[6] : ""));
        }
        for (String[] f : rows(meterLines)) {
            meters.put(f[0], new Meter(f[0], f[1], f.length > 2 ? f[2] : "", d(f, 3), d(f, 4),
                    f.length > 5 ? Integer.parseInt(f[5].trim()) : 0));
        }
    }

    private static List<String[]> rows(List<String> lines) {
        List<String[]> out = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) { // la línea 0 es el encabezado
            String l = lines.get(i).trim();
            if (l.isEmpty()) {
                continue;
            }
            String[] f = l.split(",");
            for (int j = 0; j < f.length; j++) {
                f[j] = f[j].trim();
            }
            out.add(f);
        }
        return out;
    }

    private static double d(String[] f, int i) {
        return f.length > i && !f[i].isEmpty() ? Double.parseDouble(f[i]) : 0;
    }

    public Map<String, Circuit> circuits() {
        return Collections.unmodifiableMap(circuits);
    }

    public Map<String, Transformer> transformers() {
        return Collections.unmodifiableMap(transformers);
    }

    public Map<String, Meter> meters() {
        return Collections.unmodifiableMap(meters);
    }

    public List<Meter> metersOf(String transformerId) {
        List<Meter> list = new ArrayList<>();
        for (Meter m : meters.values()) {
            if (m.transformerId().equals(transformerId)) {
                list.add(m);
            }
        }
        return list;
    }

    /** Circuito al que pertenece un transformador (null si no existe). */
    public String circuitOf(String transformerId) {
        Transformer t = transformers.get(transformerId);
        return t == null ? null : t.circuitId();
    }
}
