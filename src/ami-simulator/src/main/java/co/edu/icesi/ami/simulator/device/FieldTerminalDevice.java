package co.edu.icesi.ami.simulator.device;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * Terminal de campo (concentrador) de un transformador: en cada ciclo recoge la lectura de sus
 * medidores y de su macromedidor y las entrega al Gateway (aquí, a la cola de envío).
 * Es el productor del esquema Producer-Consumer del simulador.
 */
public class FieldTerminalDevice {

    private final String terminalId;
    private final String circuitId;
    private final List<SmartMeterDevice> meters;
    private final MacroMeterDevice macro;
    private final Random random;

    public FieldTerminalDevice(String terminalId, String circuitId, List<SmartMeterDevice> meters,
            MacroMeterDevice macro, long seed) {
        this.terminalId = terminalId;
        this.circuitId = circuitId;
        this.meters = meters;
        this.macro = macro;
        this.random = new Random(seed);
    }

    /** Un ciclo de lectura: todos los medidores + el macromedidor (si existe). */
    public synchronized List<DatagramAMI> poll(String timestamp, double eventRate) {
        List<DatagramAMI> out = new ArrayList<>(meters.size() + 1);
        double delta = 0;
        for (SmartMeterDevice m : meters) {
            out.add(m.nextReading(timestamp, random, eventRate, null));
            delta += m.getLastDeltaKwh();
        }
        if (macro != null) {
            out.add(macro.nextReading(timestamp, delta, random, null));
        }
        return out;
    }

    /** Corte de energía en el transformador: todos sus dispositivos envían el mismo evento. */
    public synchronized List<DatagramAMI> outage(String timestamp, EventCode event) {
        List<DatagramAMI> out = new ArrayList<>(meters.size() + 1);
        for (SmartMeterDevice m : meters) {
            out.add(m.nextReading(timestamp, random, 0, event));
        }
        if (macro != null) {
            out.add(macro.nextReading(timestamp, 0, random, event));
        }
        return out;
    }

    public int deviceCount() {
        return meters.size() + (macro != null ? 1 : 0);
    }

    public String getTerminalId() {
        return terminalId;
    }

    public String getCircuitId() {
        return circuitId;
    }

    public List<SmartMeterDevice> getMeters() {
        return meters;
    }

    public MacroMeterDevice getMacro() {
        return macro;
    }
}
