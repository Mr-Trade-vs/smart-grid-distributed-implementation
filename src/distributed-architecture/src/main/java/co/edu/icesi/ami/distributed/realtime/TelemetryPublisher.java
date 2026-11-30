package co.edu.icesi.ami.distributed.realtime;

import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.config.AmqpConfig;
import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * C1 Gestión de Telemetría, lado productor (patrón Broker). La ingesta solo publica y responde;
 * no espera a la base de datos (Asynchronous Queuing).
 */
@Component
@Profile("realtime")
public class TelemetryPublisher {

    private final RabbitTemplate rabbit;

    public TelemetryPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    /** Lectura normal: fire-and-forget hacia telemetria.q. */
    public void publishReading(DatagramAMI d) {
        rabbit.convertAndSend(AmqpConfig.EX_TELEMETRIA, AmqpConfig.RK_LECTURA, d);
    }

    /**
     * Evento crítico (Reliable Messaging): mensaje persistente, con prioridad, y el método no
     * retorna hasta que el broker confirma (publisher confirm). Si no confirma en 5 s lanza
     * excepción, la ingesta responde 503 y el Gateway reintenta.
     */
    public void publishCriticalConfirmed(DatagramAMI d) {
        EventCode event = d.getEvent();
        rabbit.invoke(ops -> {
            ops.convertAndSend(AmqpConfig.EX_EVENTOS, AmqpConfig.RK_CRITICO, d, m -> {
                m.getMessageProperties().setPriority(event.getPriority());
                m.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                return m;
            });
            ops.waitForConfirmsOrDie(5_000);
            return null;
        });
    }
}
