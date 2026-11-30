package co.edu.icesi.ami.distributed.common;

import java.nio.file.Path;
import java.util.Collection;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/** C4 Gestión de Topología: circuito → transformador → medidores (lectura, en memoria). */
@Service
public class TopologyService {

    private final TopologyCatalog catalog;

    public TopologyService(@Value("${ami.topology-dir:}") String dir) {
        this.catalog = dir == null || dir.isBlank() ? TopologyCatalog.fromClasspath()
                : TopologyCatalog.fromDirectory(Path.of(dir.replaceFirst("^~", System.getProperty("user.home"))));
    }

    public TopologyCatalog.Transformer transformer(String id) {
        return catalog.transformers().get(id);
    }

    public String circuitOf(String transformerId) {
        String c = catalog.circuitOf(transformerId);
        return c == null ? "DESCONOCIDO" : c;
    }

    public Collection<TopologyCatalog.Transformer> transformers() {
        return catalog.transformers().values();
    }

    public Collection<TopologyCatalog.Circuit> circuits() {
        return catalog.circuits().values();
    }

    public int metersOfCircuit(String circuitId) {
        return (int) catalog.meters().values().stream()
                .filter(m -> circuitId.equals(catalog.circuitOf(m.transformerId()))).count();
    }

    public int totalMeters() {
        return catalog.meters().size();
    }
}
