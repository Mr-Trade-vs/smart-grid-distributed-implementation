package co.edu.icesi.ami.distributed.cod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.common.EstadoTransformador;
import co.edu.icesi.ami.distributed.common.FlujoCircuito;
import co.edu.icesi.ami.distributed.config.AmqpConfig;

/**
 * Observer (lado observador) en el COD. Cada instancia crea su propia cola anónima enlazada al topic
 * ami.estado, así todas las instancias reciben todos los cambios. Los cambios se agrupan durante 1 s
 * (coalescing: si un transformador cambia 50 veces, se envía el último estado) y se reenvían por
 * WebSocket solo a los operadores cuyo ámbito incluye ese circuito (/user/queue/mapa).
 */
@Component
@Profile("cod")
@RabbitListener(containerFactory = "observerFactory", bindings = @QueueBinding(
        value = @Queue(exclusive = "true", autoDelete = "true"),
        exchange = @Exchange(value = AmqpConfig.EX_ESTADO, type = "topic"),
        key = { "estado.#", "flujo.#" }))
public class MapaNotifier {

    private final SimpMessagingTemplate ws;
    private final ScopeService scopes;
    private final Map<String, EstadoTransformador> pendientes = new ConcurrentHashMap<>();
    private final Map<String, FlujoCircuito> flujo = new ConcurrentHashMap<>();

    public MapaNotifier(SimpMessagingTemplate ws, ScopeService scopes) {
        this.ws = ws;
        this.scopes = scopes;
    }

    @RabbitHandler
    public void onEstado(EstadoTransformador e) {
        pendientes.put(e.transformerId(), e);
    }

    @RabbitHandler
    public void onFlujo(FlujoCircuito f) {
        flujo.merge(f.circuitId(), f, (a, b) -> new FlujoCircuito(a.circuitId(), a.lecturas() + b.lecturas(),
                a.lecturasPorSegundo() + b.lecturasPorSegundo(), b.potenciaKw(), b.emitidoEnMs()));
    }

    @Scheduled(fixedRate = 1000)
    public void flush() {
        if (pendientes.isEmpty() && flujo.isEmpty()) {
            return;
        }
        List<EstadoTransformador> cambios = new ArrayList<>(pendientes.values());
        cambios.forEach(c -> pendientes.remove(c.transformerId(), c));
        List<FlujoCircuito> flujos = new ArrayList<>(flujo.values());
        flujos.forEach(f -> flujo.remove(f.circuitId(), f));

        for (Map.Entry<String, Set<String>> op : scopes.connectedScopes().entrySet()) {
            List<EstadoTransformador> suyos = cambios.stream()
                    .filter(c -> ScopeService.allowed(op.getValue(), c.circuitId())).toList();
            if (!suyos.isEmpty()) {
                ws.convertAndSendToUser(op.getKey(), "/queue/mapa", suyos);
            }
            List<FlujoCircuito> susFlujos = flujos.stream()
                    .filter(f -> ScopeService.allowed(op.getValue(), f.circuitId())).toList();
            if (!susFlujos.isEmpty()) {
                ws.convertAndSendToUser(op.getKey(), "/queue/flujo", susFlujos);
            }
        }
    }
}
