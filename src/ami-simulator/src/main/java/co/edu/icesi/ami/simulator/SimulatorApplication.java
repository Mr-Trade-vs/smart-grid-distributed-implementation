package co.edu.icesi.ami.simulator;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import co.edu.icesi.ami.shared.topology.TopologyCatalog;
import co.edu.icesi.ami.simulator.config.SimulationConfig;
import co.edu.icesi.ami.simulator.device.FieldTerminalDevice;
import co.edu.icesi.ami.simulator.device.NetworkFactory;
import co.edu.icesi.ami.simulator.engine.SimulatorEngine;
import co.edu.icesi.ami.simulator.metrics.MetricsCollector;
import co.edu.icesi.ami.simulator.metrics.ServerStatsClient;
import co.edu.icesi.ami.simulator.transport.impl.HttpTransmitter;
import co.edu.icesi.ami.simulator.transport.impl.ReliableTransmitter;

/**
 * Simulador AMI: medidores, macromedidores y terminales de campo que envían datagramas R12.
 * Ejemplos:
 * <pre>
 * java -jar ami-simulator.jar --target=http://localhost:8080/api/ingestion --rate=500 --duration=60 --label=mono-500 --stats-url=http://localhost:8080/api/stats
 * java -jar ami-simulator.jar --target=http://localhost:8081/api/ingestion --mode=lastgasp --count=6700 --window=10 --label=dist-lastgasp
 * </pre>
 */
@SpringBootApplication
public class SimulatorApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(SimulatorApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        SimulationConfig config = SimulationConfig.fromArgs(args);
        System.out.println("Configuración: " + config);

        TopologyCatalog topology = config.getTopologyDir() != null
                ? TopologyCatalog.fromDirectory(config.getTopologyDir())
                : TopologyCatalog.fromClasspath();
        List<FieldTerminalDevice> terminals = NetworkFactory.build(topology, config.getMeters(), config.getSeed());

        ReliableTransmitter transmitter = new ReliableTransmitter(new HttpTransmitter(config.getTarget()),
                config.getRetries(), 100);
        int expected = (int) Math.min(Integer.MAX_VALUE,
                config.getMode() == SimulationConfig.Mode.CONTINUOUS
                        ? config.getRate() * Math.max(60, config.getDurationSeconds()) * 1.1
                        : config.getBurstCount());
        MetricsCollector metrics = new MetricsCollector(expected);

        ServerStatsClient stats = config.getStatsUrl() != null ? new ServerStatsClient(config.getStatsUrl()) : null;
        long before = stats != null ? stats.readings() : -1;

        SimulatorEngine engine = new SimulatorEngine(config, terminals, transmitter, metrics);
        engine.run();

        long received = -1;
        if (stats != null && before >= 0) {
            Thread.sleep(config.getSettleSeconds() * 1000L); // la distribuida persiste de forma asíncrona
            long after = stats.readings();
            received = after >= 0 ? after - before : -1;
        }

        MetricsCollector.Summary summary = metrics.summary();
        System.out.println();
        System.out.println("===== RESULTADOS " + config.getLabel() + " =====");
        System.out.println(summary);
        System.out.println("reintentos=" + transmitter.getRetries()
                + (received >= 0 ? " recibidos por el servidor=" + received : ""));
        MetricsCollector.appendCsv(config.getOut(), config.getLabel(), config.getTarget(),
                config.getMode().name().toLowerCase(),
                config.getMode() == SimulationConfig.Mode.CONTINUOUS ? config.getRate()
                        : config.getBurstCount() / (double) Math.max(1, config.getBurstWindowSeconds()),
                summary, transmitter.getRetries(), received);
        System.out.println("Fila agregada a " + config.getOut().toAbsolutePath());
        System.exit(0);
    }
}
