package co.edu.icesi.ami.simulator;

import java.util.Scanner;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.simulator.engine.SimulatorEngine;
import co.edu.icesi.ami.simulator.transport.impl.HttpTransmitter;

@SpringBootApplication
public class SimulatorApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(SimulatorApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        String targetUrl = "http://localhost:8080/api/ingestion";
        String csvPath = "src/main/resources/topologia.csv";
        int datagrams = 0;
        EventCode eventCode = EventCode.LAST_GASP;
        boolean burstMode = false;

        for (String arg : args) {
            if (arg.startsWith("--target=")) {
                targetUrl = arg.substring(9);
            } else if (arg.startsWith("--datagrams=")) {
                datagrams = Integer.parseInt(arg.substring(12));
                burstMode = true;
            } else if (arg.startsWith("--event=")) {
                String eventStr = arg.substring(8).toUpperCase();
                try {
                    eventCode = EventCode.valueOf(eventStr);
                } catch (IllegalArgumentException e) {
                    System.err.println("Unknown event code, using LAST_GASP by default.");
                }
            }
        }

        HttpTransmitter httpTransmitter = new HttpTransmitter(targetUrl);
        SimulatorEngine simulatorEngine = new SimulatorEngine(httpTransmitter);

        if (burstMode && datagrams > 0) {
            simulatorEngine.runBurstSimulation(csvPath, datagrams, eventCode);
        } else {
            simulatorEngine.startSimulation(csvPath);
            
            System.out.println("Press Enter or write 'EXIT' to stop simulation...");
            Scanner sc = new Scanner(System.in);
            sc.nextLine();

            simulatorEngine.stopSimulation();
            System.out.println("Simulator ended...");
            sc.close();
        }
    }

}