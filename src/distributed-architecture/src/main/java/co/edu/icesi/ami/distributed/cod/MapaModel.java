package co.edu.icesi.ami.distributed.cod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.common.EstadoTransformador;
import co.edu.icesi.ami.distributed.common.NetworkStateStore;
import co.edu.icesi.ami.distributed.common.TopologyService;
import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/**
 * MVC – Model del mapa operativo (C5): topología + estado actual de Redis, filtrado por ámbito.
 * La View es la SPA de la Estación del Operador (index.html + mapa.js) y el Controller es MapaController
 * (carga inicial) junto con MapaNotifier (actualizaciones por WebSocket).
 */
@Component
@Profile("cod")
public class MapaModel {

    private final TopologyService topology;
    private final NetworkStateStore stateStore;

    public MapaModel(TopologyService topology, NetworkStateStore stateStore) {
        this.topology = topology;
        this.stateStore = stateStore;
    }

    public List<EstadoTransformador> estado(Set<String> circuitos) {
        Map<String, EstadoTransformador> actual = stateStore.all();
        List<EstadoTransformador> out = new ArrayList<>();
        for (TopologyCatalog.Transformer t : topology.transformers()) {
            if (!ScopeService.allowed(circuitos, t.circuitId())) {
                continue;
            }
            EstadoTransformador e = actual.get(t.id());
            out.add(e != null ? e
                    : new EstadoTransformador(t.id(), t.circuitId(), t.lat(), t.lon(), "NORMAL", "NORMAL", null, null, 0));
        }
        return out;
    }
}
