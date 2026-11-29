package co.edu.icesi.ami.simulator.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;
import co.edu.icesi.ami.simulator.util.MeterConfig;
import co.edu.icesi.ami.simulator.util.TopologyLoader;

public class SimulatorEngine {
    
    private List<SmartMeterTask> smartMeterTasks;
    private ExecutorService executorService;
    private TopologyLoader topologyLoader;
    private IDatagramTransmitter datagramTransmitter;

    public SimulatorEngine(IDatagramTransmitter datagramTransmitter) {
        this.datagramTransmitter = datagramTransmitter;
        this.smartMeterTasks = new ArrayList<SmartMeterTask>();
        this.topologyLoader = new TopologyLoader();
    }

    public void startSimulation(String csvPath) {
        List<MeterConfig> meterConfigs = topologyLoader.loadTopology(csvPath);
        if (meterConfigs != null && !meterConfigs.isEmpty()) {
            
        }
        this.executorService = Executors.newFixedThreadPool(meterConfigs.size());
        for (MeterConfig meterConfig : meterConfigs) {

            SmartMeterTask task = new SmartMeterTask(
                meterConfig.getMeterId(), 
                meterConfig.getTransformerId(), 
                meterConfig.getInitialKwh(), 
                datagramTransmitter
            );
            this.smartMeterTasks.add(task);
            executorService.submit(task);
        }
        System.out.println(meterConfigs.size() + " meters have started their transmision");
    }

    public void stopSimulation() {
        for (SmartMeterTask smartMeterTask : smartMeterTasks) 
            smartMeterTask.stop();

        if (executorService != null) 
            executorService.shutdown();

        System.out.println("Simulation have ended");
    }

}
