package co.edu.icesi.ami.simulator.device;

import java.util.Random;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * Medidor inteligente residencial/comercial. Cada lectura representa 30 s de consumo
 * (la misma resolución del dataset anual), aunque el simulador las emita más rápido.
 */
public class SmartMeterDevice {

    static final double READING_HOURS = 30.0 / 3600.0;

    private final String meterId;
    private final String transformerId;
    private final double basePowerKw;
    private double cumulativeKwh;
    private double lastDeltaKwh;

    public SmartMeterDevice(String meterId, String transformerId, Random random) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.basePowerKw = 0.4 + random.nextDouble() * 2.6; // entre 0,4 y 3 kW
        this.cumulativeKwh = 1000 + random.nextDouble() * 9000;
    }

    /** Genera la siguiente lectura. Si {@code forced} no es null, se usa ese evento. */
    public DatagramAMI nextReading(String timestamp, Random random, double eventRate, EventCode forced) {
        EventCode event = forced != null ? forced : randomEvent(random, eventRate);
        double voltage = 120 + random.nextGaussian() * 1.5;
        double power = Math.max(0.05, basePowerKw * (0.7 + random.nextDouble() * 0.6));
        switch (event) {
            case LAST_GASP -> {
                voltage = 0;
                power = 0;
            }
            case VOLTAGE_SAG -> voltage = 95 + random.nextDouble() * 10;
            case OVERLOAD -> power = basePowerKw * 2.5;
            case TAMPER -> power = power * 0.3; // el medidor manipulado registra menos
            default -> {
            }
        }
        lastDeltaKwh = power * READING_HOURS;
        cumulativeKwh += lastDeltaKwh;
        return new DatagramAMI(meterId, transformerId, timestamp, round(voltage, 2), round(power, 3),
                round(cumulativeKwh, 4), event);
    }

    /** ~98 % NORMAL; los críticos se reparten entre caída de tensión, sobrecarga y manipulación. */
    static EventCode randomEvent(Random random, double eventRate) {
        if (random.nextDouble() >= eventRate) {
            return EventCode.NORMAL;
        }
        double r = random.nextDouble();
        if (r < 0.5) {
            return EventCode.VOLTAGE_SAG;
        }
        if (r < 0.8) {
            return EventCode.OVERLOAD;
        }
        return EventCode.TAMPER;
    }

    static double round(double v, int decimals) {
        double f = Math.pow(10, decimals);
        return Math.round(v * f) / f;
    }

    public String getMeterId() {
        return meterId;
    }

    public String getTransformerId() {
        return transformerId;
    }

    /** Energía (kWh) registrada en la última lectura. */
    public double getLastDeltaKwh() {
        return lastDeltaKwh;
    }
}
