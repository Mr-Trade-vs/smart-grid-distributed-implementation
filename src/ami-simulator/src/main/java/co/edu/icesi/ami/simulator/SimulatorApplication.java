package co.edu.icesi.ami.simulator;

import java.util.Scanner;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import co.edu.icesi.ami.simulator.engine.SimulatorEngine;
import co.edu.icesi.ami.simulator.transport.impl.HttpTransmitter;

@SpringBootApplication
public class SimulatorApplication implements CommandLineRunner  {

    public static void main(String[] args) {
        SpringApplication.run(SimulatorApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        HttpTransmitter httpTransmitter = new HttpTransmitter();
        SimulatorEngine simulatorEngine = new SimulatorEngine(httpTransmitter);

        simulatorEngine.startSimulation("src/main/resources/topologia.csv");
        
        System.out.println("Press Enter or write 'EXIT' to stop simulation...");
        Scanner sc = new Scanner(System.in);
        sc.nextLine();

        simulatorEngine.stopSimulation();
        System.out.println("Simulator ended...");
        sc.close();
    }

}
