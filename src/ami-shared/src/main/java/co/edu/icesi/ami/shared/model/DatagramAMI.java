package co.edu.icesi.ami.shared.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;

public class DatagramAMI implements Serializable {

    @JsonProperty("meter_id")
    private String meterId;
    @JsonProperty("transformer_id")
    private String transformerId;
    @JsonProperty("timestamp")
    private String timestamp;
    @JsonProperty("voltage_rms")
    private double voltageRms;
    @JsonProperty("active_power")
    private double activePower;
    @JsonProperty("comulative_kwh")
    private double comulativeKwh;
    @JsonProperty("event_code")
    private int eventCode;

    public DatagramAMI() {
    }

    public DatagramAMI(String meterId, String transformerId, String timestamp, double voltageRms, double activePower,
            double comulativeKwh, int eventCode) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.timestamp = timestamp;
        this.voltageRms = voltageRms;
        this.activePower = activePower;
        this.comulativeKwh = comulativeKwh;
        this.eventCode = eventCode;
    }

    

}
