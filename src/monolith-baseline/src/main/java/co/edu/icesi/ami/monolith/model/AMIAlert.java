package co.edu.icesi.ami.monolith.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity 
@Table(name = "ami_alerts")
public class AMIAlert {

    @Id 
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;
    private String meterId;
    private String transformerId;
    private String timestamp;
    private String eventCode;
    private String category;
    private String priority;
    private String attentionState;
    
    public AMIAlert() {
    }

    public AMIAlert(String meterId, String transformerId, String timestamp, String eventCode, String category,
            String priority, String attentionState) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.timestamp = timestamp;
        this.eventCode = eventCode;
        this.category = category;
        this.priority = priority;
        this.attentionState = attentionState;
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

    public String getEventCode() {
        return eventCode;
    }

    public void setEventCode(String eventCode) {
        this.eventCode = eventCode;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getAttentionState() {
        return attentionState;
    }

    public void setAttentionState(String attentionState) {
        this.attentionState = attentionState;
    }

    
    
}
