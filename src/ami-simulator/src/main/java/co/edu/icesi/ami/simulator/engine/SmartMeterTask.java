package co.edu.icesi.ami.simulator.engine;

import java.time.LocalDateTime;

import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

public class SmartMeterTask implements Runnable {

    private String meterId;
    private String transformerId;
    private double cumulativeKwh;
    private IDatagramTransmitter datagramTransmitter;
    private volatile boolean running;

    public SmartMeterTask(String meterId, String transformerId, double initialKwh,
            IDatagramTransmitter datagramTransmitter) {
        this.meterId = meterId;
        this.transformerId = transformerId;
        this.cumulativeKwh = initialKwh;
        this.datagramTransmitter = datagramTransmitter;
        this.running = true;
    }


    @Override
    public void run() {
        while (running) {
            try {

                this.cumulativeKwh += (0.05 + Math.random() * 0.1);
                String timestamp = LocalDateTime.now().toString();

                double voltageRms = (118.0 + Math.random() * 4.0);
                double activePower = (1.5 + Math.random());
                int[] options = {0, 101, 201, 301};
                int randomIndex = (int) (Math.random() * options.length);
                DatagramAMI datagramAMI = new DatagramAMI(meterId, transformerId, timestamp, voltageRms, activePower, cumulativeKwh, options[randomIndex]);

                datagramTransmitter.sendDatagram(datagramAMI);
                Thread.sleep(3000);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                this.running = false;
            } catch (Exception e) {
                System.err.println("We had a trouble sending the datagram from: " + meterId + ": " + e.getMessage());
            }
        }
    }

    public void stop() {
        this.running = false;
    }
    
}
