package co.edu.icesi.ami.simulator.device;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import co.edu.icesi.ami.shared.topology.TopologyCatalog;

/** Construye las terminales, medidores y macromedidores a partir de la topología. */
public final class NetworkFactory {

    private NetworkFactory() {
    }

    /**
     * @param maxMeters cantidad máxima de medidores (se toman en orden de topología)
     * @param seed      semilla para que las corridas sean repetibles
     */
    public static List<FieldTerminalDevice> build(TopologyCatalog topology, int maxMeters, long seed) {
        Random random = new Random(seed);
        List<FieldTerminalDevice> terminals = new ArrayList<>();
        int created = 0;
        int index = 0;
        for (TopologyCatalog.Transformer t : topology.transformers().values()) {
            if (created >= maxMeters) {
                break;
            }
            List<SmartMeterDevice> meters = new ArrayList<>();
            for (TopologyCatalog.Meter m : topology.metersOf(t.id())) {
                if (created >= maxMeters) {
                    break;
                }
                meters.add(new SmartMeterDevice(m.id(), t.id(), random));
                created++;
            }
            if (meters.isEmpty()) {
                continue;
            }
            // 1 de cada 8 transformadores con pérdidas no técnicas (fraude)
            boolean fraud = index % 8 == 5;
            String macroId = t.macrometerId() == null || t.macrometerId().isBlank() ? "MACRO-" + t.id() : t.macrometerId();
            MacroMeterDevice macro = new MacroMeterDevice(macroId, t.id(), fraud, random);
            terminals.add(new FieldTerminalDevice("TERM-" + t.id(), t.circuitId(), meters, macro, seed + index));
            index++;
        }
        return terminals;
    }
}
