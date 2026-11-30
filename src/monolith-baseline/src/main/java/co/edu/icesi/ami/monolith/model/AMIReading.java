package co.edu.icesi.ami.monolith.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "ami_readings", indexes = {
        @Index(name = "idx_readings_meter", columnList = "meterId"),
        @Index(name = "idx_readings_transformer", columnList = "transformerId") })
public class AMIReading {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String meterId;
    private String transformerId;
    private String timestamp;
    private double voltageRms;
    private double activePower;
    private double cumulativeKwh;
    private String eventCode;
    
    public AMIReading() {
    }

    public AMIReading(String meterId, String transformerId, String timestamp, double voltageRms,
            double activePower, double cumulativeKwh, String eventCode) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.timestamp = timestamp;
        this.voltageRms = voltageRms;
        this.activePower = activePower;
        this.cumulativeKwh = cumulativeKwh;
        this.eventCode = eventCode;
    }

    public Long getId() {
        return id;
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
        this.eventCode = eventCode;
    }

}
