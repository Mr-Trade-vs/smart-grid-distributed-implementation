package co.edu.icesi.ami.simulator.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;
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

    public void runBurstSimulation(String csvPath, int datagramsPerMeter, EventCode eventCode) {
        List<MeterConfig> meterConfigs = topologyLoader.loadTopology(csvPath);
        if (meterConfigs == null || meterConfigs.isEmpty()) {
            System.err.println("Topology empty or invalid: " + csvPath);
            return;
        }

        ExecutorService burstExecutor = Executors.newFixedThreadPool(meterConfigs.size());
        AtomicLong successCounter = new AtomicLong(0);
        AtomicLong errorCounter = new AtomicLong(0);

        long startTime = System.currentTimeMillis();
        System.out.println("Starting burst load test (" + datagramsPerMeter + " datagrams/meter, event: " + eventCode.name() + " [" + eventCode.getCode() + "])...");

        for (MeterConfig meterConfig : meterConfigs) {
            burstExecutor.submit(() -> {
                for (int i = 0; i < datagramsPerMeter; i++) {
                    try {
                        DatagramAMI datagram = new DatagramAMI();
                        datagram.setMeterId(meterConfig.getMeterId());
                        datagram.setTransformerId(meterConfig.getTransformerId());
                        datagram.setTimestamp(java.time.LocalDateTime.now().toString());
                        datagram.setVoltageRms(eventCode == EventCode.LAST_GASP ? 0.0 : 120.0);
                        datagram.setActivePower(1.5);
                        datagram.setCumulativeKwh(meterConfig.getInitialKwh() + (i * 0.05));
                        datagram.setEventCode(eventCode.getCode());

                        datagramTransmitter.sendDatagram(datagram);
                        successCounter.incrementAndGet();
                    } catch (Exception e) {
                        errorCounter.incrementAndGet();
                    }
                }
            });
        }

        burstExecutor.shutdown();
        try {
            burstExecutor.awaitTermination(30, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        double seconds = (System.currentTimeMillis() - startTime) / 1000.0;
        long total = successCounter.get() + errorCounter.get();
        double throughput = seconds > 0 ? (total / seconds) : 0;

        System.out.println("\n--- BURST LOAD TEST METRICS ---");
        System.out.println("Total Time: " + String.format(java.util.Locale.US, "%.2f", seconds) + " s");
        System.out.println("Success (200/201 OK): " + successCounter.get());
        System.out.println("Failures: " + errorCounter.get());
        System.out.println("Throughput: " + String.format(java.util.Locale.US, "%.2f", throughput) + " datagrams/s\n");
    }

}