package co.edu.icesi.ami.monolith.dto;

public class TransformerBalanceDTO {

    private String transformerId;
    private double injectedEnergyKwh;
    private double energyConsumedKwh;
    private double balanceKwh;
    private double loseRate;
    private String lossState;
    
    public TransformerBalanceDTO(String transformerId, double injectedEnergyKwh, double energyConsumedKwh,
            double balanceKwh, double loseRate, String lossState) {
        this.transformerId = transformerId;
        this.injectedEnergyKwh = injectedEnergyKwh;
        this.energyConsumedKwh = energyConsumedKwh;
        this.balanceKwh = balanceKwh;
        this.loseRate = loseRate;
        this.lossState = lossState;
    }

    public String getTransformerId() {
        return transformerId;
    }

    public void setTransformerId(String transformerId) {
        this.transformerId = transformerId;
    }

    public double getInjectedEnergyKwh() {
        return injectedEnergyKwh;
    }

    public void setInjectedEnergyKwh(double injectedEnergyKwh) {
        this.injectedEnergyKwh = injectedEnergyKwh;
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

    public double getloseRate() {
        return loseRate;
    }

    public void setloseRate(double loseRate) {
        this.loseRate = loseRate;
    }

    public String getLossState() {
        return lossState;
    }

    public void setLossState(String lossState) {
        this.lossState = lossState;
    }
    
}
