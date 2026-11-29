package co.edu.icesi.ami.simulator.util;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class TopologyLoader {

    List<MeterConfig> meterConfigs = new ArrayList<MeterConfig>();

    public List<MeterConfig> loadTopology(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))){

            String line;

            while ((line = br.readLine()) != null) {

                String blocks[] = line.split(",");
                if (blocks[0].equalsIgnoreCase("meter_id")) {
                    continue;
                }

                String meterId = blocks[0].trim();
                String transformerId = blocks[1].trim();
                double initialKwh = Double.parseDouble(blocks[2].trim());
                
                meterConfigs.add(new MeterConfig(meterId, transformerId, initialKwh));
            }

            return meterConfigs;
        } catch (IOException e) {
            List<MeterConfig> injectionMeterConfig = List.of(
                new MeterConfig("MED_001", "TRAFO_02", 150.5),
                new MeterConfig("MED_002", "TRAFO_01", 170.3),
                new MeterConfig("MED_003", "TRAFO_01", 100.0)
            );
           return injectionMeterConfig;
        }
    }
    
}
