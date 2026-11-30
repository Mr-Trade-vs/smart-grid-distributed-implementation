package co.edu.icesi.ami.distributed.realtime;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;

import co.edu.icesi.ami.distributed.common.EstadoTransformador;
import co.edu.icesi.ami.distributed.common.NetworkStateStore;
import co.edu.icesi.ami.distributed.common.Timestamps;
import co.edu.icesi.ami.distributed.common.TopologyService;
import co.edu.icesi.ami.distributed.config.AmqpConfig;
import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/**
 * C2 Gestión de Eventos Operativos (Reliable Messaging + Observer, lado sujeto).
 * <ol>
 * <li>Guarda la alerta (idempotente por meter_id, ts, event_code).</li>
 * <li>Actualiza el estado del transformador en Redis.</li>
 * <li>Notifica el cambio en el exchange topic ami.estado (los COD suscritos lo reciben).</li>
 * <li>Solo entonces envía el ack manual. Si algo falla, reintenta hasta ami.critical.max-retries
 * y después lo manda a eventos.dlq (no se pierde: queda para revisión).</li>
 * </ol>
 */
@Component
@Profile("realtime")
public class CriticalEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(CriticalEventConsumer.class);
    static final String RETRY_HEADER = "x-ami-reintentos";
    private static final String SQL = "INSERT INTO alertas (meter_id, transformer_id, circuit_id, ts, event_code, prioridad) "
            + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING";

    private final JdbcTemplate jdbc;
    private final NetworkStateStore stateStore;
    private final TopologyService topology;
    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper = new ObjectMapper();
    private final int maxRetries;

    public CriticalEventConsumer(JdbcTemplate jdbc, NetworkStateStore stateStore, TopologyService topology,
            RabbitTemplate rabbit, @Value("${ami.critical.max-retries:3}") int maxRetries) {
        this.jdbc = jdbc;
        this.stateStore = stateStore;
        this.topology = topology;
        this.rabbit = rabbit;
        this.maxRetries = maxRetries;
    }

    @RabbitListener(queues = AmqpConfig.Q_EVENTOS, containerFactory = "criticalFactory")
    public void onCritical(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            DatagramAMI d = mapper.readValue(message.getBody(), DatagramAMI.class);
            process(d);
            channel.basicAck(tag, false);
        } catch (Exception e) {
            int retries = retries(message.getMessageProperties());
            if (retries < maxRetries) {
                log.warn("Fallo procesando evento crítico (intento {}): {}", retries + 1, e.getMessage());
                MessageProperties props = message.getMessageProperties();
                props.setHeader(RETRY_HEADER, retries + 1);
                rabbit.send(AmqpConfig.EX_EVENTOS, AmqpConfig.RK_CRITICO, new Message(message.getBody(), props));
                channel.basicAck(tag, false);
            } else {
                log.error("Evento crítico a la DLQ tras {} reintentos: {}", retries, e.getMessage());
                channel.basicNack(tag, false, false); // → ami.eventos.dlx → eventos.dlq
            }
        }
    }

    void process(DatagramAMI d) {
        String circuit = topology.circuitOf(d.getTransformerId());
        jdbc.update(SQL, d.getMeterId(), d.getTransformerId(), circuit, Timestamps.sql(d.getTimestamp()),
                d.getEventCode(), d.getEvent().getPriority());

        TopologyCatalog.Transformer t = topology.transformer(d.getTransformerId());
        EstadoTransformador estado = new EstadoTransformador(d.getTransformerId(), circuit,
                t != null ? t.lat() : 0, t != null ? t.lon() : 0, EstadoTransformador.estadoDe(d.getEventCode()),
                d.getEventCode(), d.getMeterId(), d.getTimestamp(), System.currentTimeMillis());
        stateStore.put(estado);
        rabbit.convertAndSend(AmqpConfig.EX_ESTADO, "estado." + circuit + "." + d.getTransformerId(), estado);
    }

    private static int retries(MessageProperties props) {
        Object v = props.getHeaders().get(RETRY_HEADER);
        return v instanceof Number n ? n.intValue() : 0;
    }
}
