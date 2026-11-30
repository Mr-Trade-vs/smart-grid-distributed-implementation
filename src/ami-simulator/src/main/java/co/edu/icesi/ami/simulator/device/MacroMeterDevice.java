package co.edu.icesi.ami.simulator.device;

import java.util.Random;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * Macromedidor a la salida del transformador. Su energía es la suma de lo que consumen los
 * medidores del transformador más las pérdidas: técnicas (~3 %) o, si el transformador tiene
 * fraude, no técnicas (~20 %). Así el balance de energía (R7) del monolito y del análisis
 * Fork/Join da resultados con sentido.
 */
public class MacroMeterDevice {

    private final String macrometerId;
    private final String transformerId;
    private final double lossFactor;
    private double cumulativeKwh;

    public MacroMeterDevice(String macrometerId, String transformerId, boolean fraud, Random random) {
        this.macrometerId = macrometerId;
        this.transformerId = transformerId;
        this.lossFactor = fraud ? 0.18 + random.nextDouble() * 0.06 : 0.01 + random.nextDouble() * 0.025;
        this.cumulativeKwh = 50000 + random.nextDouble() * 50000;
    }

    /** @param metersDeltaKwh energía que registraron los medidores del transformador en este ciclo */
    public DatagramAMI nextReading(String timestamp, double metersDeltaKwh, Random random, EventCode forced) {
        double injected = metersDeltaKwh * (1 + lossFactor);
        cumulativeKwh += injected;
        double power = injected / SmartMeterDevice.READING_HOURS;
        EventCode event = forced != null ? forced : EventCode.NORMAL;
        double voltage = event == EventCode.LAST_GASP ? 0 : 13200 / Math.sqrt(3) / 60 + random.nextGaussian() * 0.5;
        return new DatagramAMI(macrometerId, transformerId, timestamp, SmartMeterDevice.round(voltage, 2),
                SmartMeterDevice.round(event == EventCode.LAST_GASP ? 0 : power, 3),
                SmartMeterDevice.round(cumulativeKwh, 4), event);
    }

    public String getMacrometerId() {
        return macrometerId;
    }

    public String getTransformerId() {
        return transformerId;
    }

    public double getLossFactor() {
        return lossFactor;
    }
}
