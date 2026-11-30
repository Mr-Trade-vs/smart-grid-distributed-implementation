package co.edu.icesi.ami.distributed.analytics;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * C3 Análisis de Balance Energético (Cold Path). Usa {@link ForkJoinBalanceAnalyzer} (patrón Fork/Join)
 * para leer el histórico anual una sola vez con N hilos y guarda las 960 filas en balance_mensual.
 * Corre en el Clúster Analítico, aislado de la ingesta (DRV5).
 */
@Service
@Profile("analytics")
public class BalanceService {

    private static final String UPSERT = "INSERT INTO balance_mensual (mes, circuit_id, transformer_id, inyectada_kwh, "
            + "registrada_kwh, perdidas_kwh, porcentaje, clasificacion, calculado_en) VALUES (?, ?, ?, ?, ?, ?, ?, ?, now()) "
            + "ON CONFLICT (mes, transformer_id) DO UPDATE SET circuit_id = EXCLUDED.circuit_id, "
            + "inyectada_kwh = EXCLUDED.inyectada_kwh, registrada_kwh = EXCLUDED.registrada_kwh, "
            + "perdidas_kwh = EXCLUDED.perdidas_kwh, porcentaje = EXCLUDED.porcentaje, "
            + "clasificacion = EXCLUDED.clasificacion, calculado_en = now()";

    private final JdbcTemplate jdbc;
    private final String defaultDir;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile Map<String, Object> lastRun = Map.of("estado", "sin ejecutar");

    public BalanceService(JdbcTemplate jdbc, @Value("${ami.dataset-dir:.}") String defaultDir) {
        this.jdbc = jdbc;
        this.defaultDir = defaultDir;
    }

    public Map<String, Object> run(String dir, int threads, char rule, double threshold) throws IOException {
        if (!running.compareAndSet(false, true)) {
            return Map.of("estado", "ya hay un análisis en curso");
        }
        try {
            Path path = Path.of(expand(dir == null || dir.isBlank() ? defaultDir : dir));
            ForkJoinBalanceAnalyzer.Result r = ForkJoinBalanceAnalyzer.analyze(path, threads, 256, rule, threshold);
            List<ForkJoinBalanceAnalyzer.Row> rows = r.rows();
            jdbc.batchUpdate(UPSERT, rows, 500, (ps, row) -> {
                ps.setInt(1, row.month());
                ps.setString(2, row.circuit());
                ps.setString(3, row.trafo());
                ps.setDouble(4, row.injected());
                ps.setDouble(5, row.consumed());
                ps.setDouble(6, row.loss());
                ps.setDouble(7, row.pct());
                ps.setString(8, row.cls());
            });
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("estado", "terminado");
            m.put("hilos", r.threads());
            m.put("segundos", Math.round(r.seconds() * 10) / 10.0);
            m.put("lineas", r.lines());
            m.put("dispositivos", r.devices());
            m.put("filas", rows.size());
            m.put("altoRiesgo", rows.stream().filter(x -> x.cls().startsWith("ALTO")).count());
            m.put("regla", String.valueOf(r.rule()));
            m.put("validacion", r.validation());
            lastRun = m;
            return m;
        } finally {
            running.set(false);
        }
    }

    public Map<String, Object> lastRun() {
        return lastRun;
    }

    public List<Map<String, Object>> query(Integer mes, String circuito) {
        StringBuilder sql = new StringBuilder("SELECT mes, circuit_id, transformer_id, inyectada_kwh, registrada_kwh, "
                + "perdidas_kwh, porcentaje, clasificacion FROM balance_mensual WHERE 1=1");
        List<Object> args = new java.util.ArrayList<>();
        if (mes != null) {
            sql.append(" AND mes = ?");
            args.add(mes);
        }
        if (circuito != null && !circuito.isBlank()) {
            sql.append(" AND circuit_id = ?");
            args.add(circuito);
        }
        sql.append(" ORDER BY mes, porcentaje DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    private static String expand(String dir) {
        return dir.startsWith("~") ? System.getProperty("user.home") + dir.substring(1) : dir;
    }
}
