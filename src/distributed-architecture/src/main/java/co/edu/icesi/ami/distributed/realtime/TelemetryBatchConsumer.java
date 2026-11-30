package co.edu.icesi.ami.distributed.realtime;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.common.Timestamps;
import co.edu.icesi.ami.distributed.common.TopologyService;
import co.edu.icesi.ami.distributed.config.AmqpConfig;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * C1 Gestión de Telemetría, lado consumidor (Asynchronous Queuing + Competing Consumers).
 * Cada consumidor recibe lotes de hasta ami.batch-size lecturas y las inserta con un solo
 * batch INSERT. ON CONFLICT DO NOTHING hace la inserción idempotente (reintentos sin duplicados).
 * El ack se envía cuando el método retorna, es decir, después del commit.
 */
@Component
@Profile("realtime")
public class TelemetryBatchConsumer {

    private static final String SQL = "INSERT INTO lecturas (meter_id, transformer_id, ts, voltage_rms, active_power, "
            + "cumulative_kwh, event_code) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING";

    private final JdbcTemplate jdbc;
    private final TopologyService topology;
    private final Map<String, LongAdder> readingsByCircuit = new ConcurrentHashMap<>();
    private final Map<String, DoubleAdder> powerByCircuit = new ConcurrentHashMap<>();

    public TelemetryBatchConsumer(JdbcTemplate jdbc, TopologyService topology) {
        this.jdbc = jdbc;
        this.topology = topology;
    }

    @RabbitListener(queues = AmqpConfig.Q_TELEMETRIA, containerFactory = "batchFactory")
    public void onBatch(List<DatagramAMI> batch) {
        jdbc.batchUpdate(SQL, batch, batch.size(), (ps, d) -> {
            ps.setString(1, d.getMeterId());
            ps.setString(2, d.getTransformerId());
            ps.setTimestamp(3, Timestamps.sql(d.getTimestamp()));
            ps.setDouble(4, d.getVoltageRms());
            ps.setDouble(5, d.getActivePower());
            ps.setDouble(6, d.getCumulativeKwh());
            ps.setString(7, d.getEventCode());
        });
        for (DatagramAMI d : batch) {
            String circuit = topology.circuitOf(d.getTransformerId());
            readingsByCircuit.computeIfAbsent(circuit, k -> new LongAdder()).increment();
            if (!d.isMacrometer()) {
                powerByCircuit.computeIfAbsent(circuit, k -> new DoubleAdder()).add(d.getActivePower());
            }
        }
    }

    /** Lecturas y potencia por circuito desde la última llamada (y reinicia los contadores). */
    Map<String, double[]> drainWindow() {
        Map<String, double[]> out = new ConcurrentHashMap<>();
        readingsByCircuit.forEach((c, n) -> out.put(c, new double[] { n.sumThenReset(), 0 }));
        powerByCircuit.forEach((c, p) -> out.computeIfAbsent(c, k -> new double[2])[1] = p.sumThenReset());
        return out;
    }
}
