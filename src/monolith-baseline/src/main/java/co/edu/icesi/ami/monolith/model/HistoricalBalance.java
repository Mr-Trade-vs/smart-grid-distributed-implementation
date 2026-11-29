package co.edu.icesi.ami.monolith.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "historical_balances")
public class HistoricalBalance {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "month_id")
    private int month;
    private String circuitId;
    private String transformId;
    private double energyInjectedKwh;
    private double energyConsumedKwh;
    private double balanceKwh;
    private double loseRate;
    private String loseState;
    
    public HistoricalBalance() {
    }

    public HistoricalBalance(int month, String circuitId, String transformId, double energyInjectedKwh,
            double energyConsumedKwh, double balanceKwh, double loseRate, String loseState) {
        this.month = month;
        this.circuitId = circuitId;
        this.transformId = transformId;
        this.energyInjectedKwh = energyInjectedKwh;
        this.energyConsumedKwh = energyConsumedKwh;
        this.balanceKwh = balanceKwh;
        this.loseRate = loseRate;
        this.loseState = loseState;
    }

    public Long getId() {
        return id;
    }

    public int getMonth() {
        return month;
    }

    public void setMonth(int month) {
        this.month = month;
    }

    public String getCircuitId() {
        return circuitId;
    }

    public void setCircuitId(String circuitId) {
        this.circuitId = circuitId;
    }

    public String getTransformId() {
        return transformId;
    }

    public void setTransformId(String transformId) {
        this.transformId = transformId;
    }

    public double getEnergyInjectedKwh() {
        return energyInjectedKwh;
    }

    public void setEnergyInjectedKwh(double energyInjectedKwh) {
        this.energyInjectedKwh = energyInjectedKwh;
    }

    public double getEnergyConsumedKwh() {
        return energyConsumedKwh;
    }

    public void setEnergyConsumedKwh(double energyConsumedKwh) {
        this.energyConsumedKwh = energyConsumedKwh;
    }

    public double getBalanceKwh() {
        return balanceKwh;
    }

    public void setBalanceKwh(double balanceKwh) {
        this.balanceKwh = balanceKwh;
    }

    public double getLoseRate() {
        return loseRate;
    }

    public void setLoseRate(double loseRate) {
        this.loseRate = loseRate;
    }

    public String getLoseState() {
        return loseState;
    }

    public void setLoseState(String loseState) {
        this.loseState = loseState;
    }

    

}
