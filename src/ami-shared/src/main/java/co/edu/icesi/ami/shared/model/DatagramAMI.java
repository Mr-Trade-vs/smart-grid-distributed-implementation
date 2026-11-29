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
    @JsonProperty("cumulative_kwh")
    private double cumulativeKwh;
    @JsonProperty("event_code")
    private int eventCode;

    public DatagramAMI() {
    }

    public DatagramAMI(String meterId, String transformerId, String timestamp, double voltageRms, double activePower,
            double cumulativeKwh, int eventCode) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.timestamp = timestamp;
        this.voltageRms = voltageRms;
        this.activePower = activePower;
        this.cumulativeKwh = cumulativeKwh;
        this.eventCode = eventCode;
    }

    public String getMeterId() {
        return meterId;
    }

    public void setMeterId(String meterId) {
        this.meterId = meterId;
    }

    public String getTransformerId() {
        return transformerId;
    }

    public void setTransformerId(String transformerId) {
        this.transformerId = transformerId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public double getVoltageRms() {
        return voltageRms;
    }

    public void setVoltageRms(double voltageRms) {
        this.voltageRms = voltageRms;
    }

    public double getActivePower() {
        return activePower;
    }

    public void setActivePower(double activePower) {
        this.activePower = activePower;
    }

    public double getCumulativeKwh() {
        return cumulativeKwh;
    }

    public void setCumulativeKwh(double cumulativeKwh) {
        this.cumulativeKwh = cumulativeKwh;
    }

    public int getEventCode() {
        return eventCode;
    }

    public void setEventCode(int eventCode) {
        this.eventCode = eventCode;
    }

}
