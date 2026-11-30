package co.edu.icesi.ami.shared.model;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import co.edu.icesi.ami.shared.enums.EventCode;

/**
 * Datagrama de telemetría AMI (requerimiento R12):
 * meter_id, transformer_id, timestamp, voltage_rms, active_power, cumulative_kwh, event_code.
 * El event_code viaja como texto, igual que en el dataset anual (NORMAL, VOLTAGE_SAG, ...).
 */
public class DatagramAMI implements Serializable {

    private static final long serialVersionUID = 1L;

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
    @JsonDeserialize(using = EventCodeDeserializer.class)
    private String eventCode = EventCode.NORMAL.name();

    public DatagramAMI() {
    }

    public DatagramAMI(String meterId, String transformerId, String timestamp, double voltageRms, double activePower,
            double cumulativeKwh, EventCode eventCode) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.timestamp = timestamp;
        this.voltageRms = voltageRms;
        this.activePower = activePower;
        this.cumulativeKwh = cumulativeKwh;
        this.eventCode = eventCode.name();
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

    public String getEventCode() {
        return eventCode;
    }

    public void setEventCode(String eventCode) {
        this.eventCode = EventCode.parse(eventCode).name();
    }

    @JsonIgnore
    public void setEvent(EventCode eventCode) {
        this.eventCode = eventCode.name();
    }

    @JsonIgnore
    public EventCode getEvent() {
        return EventCode.parse(eventCode);
    }

    @JsonIgnore
    public boolean isMacrometer() {
        return meterId != null && meterId.startsWith("MACRO-");
    }

    @Override
    public String toString() {
        return meterId + "," + transformerId + "," + timestamp + "," + voltageRms + "," + activePower + ","
                + cumulativeKwh + "," + eventCode;
    }
}
