package co.edu.icesi.ami.distributed.realtime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.distributed.common.EstadoTransformador;
import co.edu.icesi.ami.distributed.common.NetworkStateStore;
import co.edu.icesi.ami.distributed.common.TopologyService;
import co.edu.icesi.ami.distributed.config.AmqpConfig;
import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/**
 * Interfaces de consulta del Nodo 4: estadísticas para el experimento, ICatalogoEventos (DRV9),
 * topología (C4) y restablecimiento del servicio desde la terminal de campo.
 */
@RestController
@RequestMapping("/api")
@Profile("realtime")
public class RealtimeQueryController {

    private final JdbcTemplate jdbc;
    private final RabbitAdmin admin;
    private final TopologyService topology;
    private final NetworkStateStore stateStore;
    private final RabbitTemplate rabbit;

    public RealtimeQueryController(JdbcTemplate jdbc, RabbitTemplate rabbit, TopologyService topology,
            NetworkStateStore stateStore) {
        this.jdbc = jdbc;
        this.rabbit = rabbit;
        this.admin = new RabbitAdmin(rabbit);
        this.topology = topology;
        this.stateStore = stateStore;
    }

    /** Contadores para el Missing rate del simulador y para verificar la DLQ. */
    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("lecturas", jdbc.queryForObject("SELECT count(*) FROM lecturas", Long.class));
        m.put("alertas", jdbc.queryForObject("SELECT count(*) FROM alertas", Long.class));
        m.put("enColaTelemetria", messages(AmqpConfig.Q_TELEMETRIA));
        m.put("enColaEventos", messages(AmqpConfig.Q_EVENTOS));
        m.put("dlq", messages(AmqpConfig.Q_EVENTOS_DLQ));
        return m;
    }

    private long messages(String queue) {
        var info = admin.getQueueInfo(queue);
        return info == null ? -1 : info.getMessageCount();
    }

    @GetMapping("/catalogo/eventos")
    public List<Map<String, Object>> catalogo() {
        return jdbc.queryForList("SELECT code, numero, descripcion, prioridad, critico, activo FROM catalogo_eventos ORDER BY numero");
    }

    /** Agrega o modifica un tipo de evento sin recompilar ni redesplegar (Open/Closed). */
    @PutMapping("/catalogo/eventos/{code}")
    public ResponseEntity<String> upsertEvento(@PathVariable("code") String code, @RequestBody Map<String, Object> body) {
        jdbc.update("INSERT INTO catalogo_eventos (code, numero, descripcion, prioridad, critico, activo) VALUES (?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (code) DO UPDATE SET numero = EXCLUDED.numero, descripcion = EXCLUDED.descripcion, "
                + "prioridad = EXCLUDED.prioridad, critico = EXCLUDED.critico, activo = EXCLUDED.activo",
                code.toUpperCase(), body.getOrDefault("numero", null), body.getOrDefault("descripcion", code),
                ((Number) body.getOrDefault("prioridad", 5)).intValue(), body.getOrDefault("critico", true),
                body.getOrDefault("activo", true));
        return ResponseEntity.ok("Evento " + code.toUpperCase() + " guardado");
    }

    @GetMapping("/topologia/transformadores")
    public List<TopologyCatalog.Transformer> transformadores() {
        return List.copyOf(topology.transformers());
    }

    /** La cuadrilla restableció el servicio: el transformador vuelve a NORMAL y se notifica al COD. */
    @PostMapping("/estado/{transformerId}/normal")
    public ResponseEntity<EstadoTransformador> restablecer(@PathVariable("transformerId") String transformerId) {
        TopologyCatalog.Transformer t = topology.transformer(transformerId);
        if (t == null) {
            return ResponseEntity.notFound().build();
        }
        EstadoTransformador e = new EstadoTransformador(transformerId, t.circuitId(), t.lat(), t.lon(), "NORMAL",
                "NORMAL", null, null, System.currentTimeMillis());
        stateStore.put(e);
        rabbit.convertAndSend(AmqpConfig.EX_ESTADO, "estado." + t.circuitId() + "." + transformerId, e);
        return ResponseEntity.ok(e);
    }
}
