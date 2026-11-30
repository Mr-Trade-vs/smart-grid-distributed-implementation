package co.edu.icesi.ami.distributed.config;

import java.util.Map;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topología del Broker (RabbitMQ). Patrones:
 * <ul>
 * <li>Broker: los productores solo conocen exchanges, no a los consumidores.</li>
 * <li>Asynchronous Queuing: telemetria.q con Competing Consumers que insertan por lotes.</li>
 * <li>Reliable Messaging: eventos.q durable, con prioridad y DLQ (eventos.dlq).</li>
 * <li>Observer: exchange topic ami.estado, cada instancia del COD se suscribe con su propia cola.</li>
 * </ul>
 */
@Configuration
public class AmqpConfig {

    public static final String EX_TELEMETRIA = "ami.telemetria";
    public static final String Q_TELEMETRIA = "telemetria.q";
    public static final String RK_LECTURA = "lectura";

    public static final String EX_EVENTOS = "ami.eventos";
    public static final String Q_EVENTOS = "eventos.q";
    public static final String RK_CRITICO = "critico";
    public static final String EX_EVENTOS_DLX = "ami.eventos.dlx";
    public static final String Q_EVENTOS_DLQ = "eventos.dlq";

    /** Exchange del Observer: routing keys estado.&lt;circuito&gt;.&lt;trafo&gt; y flujo.&lt;circuito&gt; */
    public static final String EX_ESTADO = "ami.estado";

    @Bean
    DirectExchange telemetriaExchange() {
        return new DirectExchange(EX_TELEMETRIA, true, false);
    }

    @Bean
    Queue telemetriaQueue() {
        return QueueBuilder.durable(Q_TELEMETRIA).build();
    }

    @Bean
    Binding telemetriaBinding() {
        return BindingBuilder.bind(telemetriaQueue()).to(telemetriaExchange()).with(RK_LECTURA);
    }

    @Bean
    DirectExchange eventosExchange() {
        return new DirectExchange(EX_EVENTOS, true, false);
    }

    @Bean
    DirectExchange eventosDlx() {
        return new DirectExchange(EX_EVENTOS_DLX, true, false);
    }

    @Bean
    Queue eventosQueue() {
        return QueueBuilder.durable(Q_EVENTOS)
                .withArguments(Map.of("x-max-priority", 10, "x-dead-letter-exchange", EX_EVENTOS_DLX,
                        "x-dead-letter-routing-key", RK_CRITICO))
                .build();
    }

    @Bean
    Queue eventosDlq() {
        return QueueBuilder.durable(Q_EVENTOS_DLQ).build();
    }

    @Bean
    Binding eventosBinding() {
        return BindingBuilder.bind(eventosQueue()).to(eventosExchange()).with(RK_CRITICO);
    }

    @Bean
    Binding eventosDlqBinding() {
        return BindingBuilder.bind(eventosDlq()).to(eventosDlx()).with(RK_CRITICO);
    }

    @Bean
    TopicExchange estadoExchange() {
        return new TopicExchange(EX_ESTADO, true, false);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("*"); // broker interno: solo publican nuestros nodos
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        template.setMandatory(true); // si no hay cola enlazada, el broker devuelve el mensaje
        return template;
    }

    /**
     * Competing Consumers por lotes para la telemetría: hasta ami.batch-size mensajes por lote,
     * ack automático cuando el listener termina (después del INSERT).
     */
    @Bean
    SimpleRabbitListenerContainerFactory batchFactory(ConnectionFactory cf, MessageConverter converter,
            @Value("${ami.consumers:4}") int consumers, @Value("${ami.batch-size:500}") int batchSize) {
        SimpleRabbitListenerContainerFactory f = new SimpleRabbitListenerContainerFactory();
        f.setConnectionFactory(cf);
        f.setMessageConverter(converter);
        f.setConcurrentConsumers(consumers);
        f.setMaxConcurrentConsumers(consumers);
        f.setPrefetchCount(batchSize * 2);
        f.setBatchListener(true);
        f.setConsumerBatchEnabled(true);
        f.setBatchSize(batchSize);
        f.setReceiveTimeout(200L); // si no se llena el lote en 200 ms, se procesa lo que haya
        f.setAcknowledgeMode(AcknowledgeMode.AUTO);
        return f;
    }

    /** Eventos críticos: ack manual solo después del commit en la base de datos. */
    @Bean
    SimpleRabbitListenerContainerFactory criticalFactory(ConnectionFactory cf) {
        SimpleRabbitListenerContainerFactory f = new SimpleRabbitListenerContainerFactory();
        f.setConnectionFactory(cf);
        f.setConcurrentConsumers(2);
        f.setMaxConcurrentConsumers(4);
        f.setPrefetchCount(50);
        f.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        f.setDefaultRequeueRejected(false);
        return f;
    }

    /** Observer en el COD: cada mensaje del topic se convierte a objeto. */
    @Bean
    SimpleRabbitListenerContainerFactory observerFactory(ConnectionFactory cf, MessageConverter converter) {
        SimpleRabbitListenerContainerFactory f = new SimpleRabbitListenerContainerFactory();
        f.setConnectionFactory(cf);
        f.setMessageConverter(converter);
        f.setConcurrentConsumers(1);
        f.setPrefetchCount(200);
        return f;
    }
}
