package co.edu.icesi.ami.distributed.realtime;

import java.util.Map;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.common.FlujoCircuito;
import co.edu.icesi.ami.distributed.config.AmqpConfig;

/** Cada 2 s publica el flujo de lecturas por circuito (Observer: el mapa muestra la carga en vivo). */
@Component
@Profile("realtime")
public class LiveFlowPublisher {

    private static final long WINDOW_MS = 2000;

    private final TelemetryBatchConsumer consumer;
    private final RabbitTemplate rabbit;

    public LiveFlowPublisher(TelemetryBatchConsumer consumer, RabbitTemplate rabbit) {
        this.consumer = consumer;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedRate = WINDOW_MS)
    public void publish() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, double[]> e : consumer.drainWindow().entrySet()) {
            long n = (long) e.getValue()[0];
            if (n == 0) {
                continue;
            }
            FlujoCircuito f = new FlujoCircuito(e.getKey(), n, n * 1000.0 / WINDOW_MS, e.getValue()[1] / n, now);
            rabbit.convertAndSend(AmqpConfig.EX_ESTADO, "flujo." + e.getKey(), f);
        }
    }
}
