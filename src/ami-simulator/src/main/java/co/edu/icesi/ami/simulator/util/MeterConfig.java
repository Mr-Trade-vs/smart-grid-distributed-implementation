package co.edu.icesi.ami.simulator.util;

public class MeterConfig {
    
    private final String meterId;
    private final String transformerId;
    private final double initialKwh;
    
    public MeterConfig(String meterId, String transformerId, double initialKwh) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.initialKwh = initialKwh;
    }

    public String getMeterId() {
        return meterId;
    }

    public String getTransformerId() {
        return transformerId;
    }

    public double getInitialKwh() {
        return initialKwh;
    }
}
