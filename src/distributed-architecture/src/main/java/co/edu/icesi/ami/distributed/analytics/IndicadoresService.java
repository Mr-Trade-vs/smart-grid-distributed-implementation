package co.edu.icesi.ami.distributed.analytics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import co.edu.icesi.ami.distributed.common.TopologyService;
import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/**
 * C8 Indicadores de calidad del servicio por circuito: conteo de alertas por tipo y una
 * aproximación del SAIFI (usuarios con interrupción Last Gasp / usuarios del circuito).
 */
@Service
@Profile("analytics")
public class IndicadoresService {

    private final JdbcTemplate jdbc;
    private final TopologyService topology;

    public IndicadoresService(JdbcTemplate jdbc, TopologyService topology) {
        this.jdbc = jdbc;
        this.topology = topology;
    }

    public List<Map<String, Object>> porCircuito() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (TopologyCatalog.Circuit c : topology.circuits()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("circuito", c.id());
            int usuarios = topology.metersOfCircuit(c.id());
            m.put("usuarios", usuarios);
            Map<String, Object> porTipo = new LinkedHashMap<>();
            jdbc.query("SELECT event_code, count(*) n FROM alertas WHERE circuit_id = ? GROUP BY event_code",
                    (RowCallbackHandler) rs -> porTipo.put(rs.getString(1), rs.getLong(2)), c.id());
            m.put("alertasPorTipo", porTipo);
            Long interrumpidos = jdbc.queryForObject(
                    "SELECT count(DISTINCT meter_id) FROM alertas WHERE circuit_id = ? AND event_code = 'LAST_GASP' "
                            + "AND meter_id NOT LIKE 'MACRO-%'", Long.class, c.id());
            m.put("usuariosInterrumpidos", interrumpidos);
            m.put("saifiAprox", usuarios == 0 ? 0 : Math.round(1000.0 * interrumpidos / usuarios) / 1000.0);
            out.add(m);
        }
        return out;
    }
}
