package co.edu.icesi.ami.monolith.service;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.icesi.ami.monolith.model.HistoricalBalance;
import co.edu.icesi.ami.monolith.repository.IHistoricalBalanceRepository;

@Service 
public class BatchHistoricalService {

    private final IHistoricalBalanceRepository historicalBalanceRepository;

    public BatchHistoricalService(IHistoricalBalanceRepository historicalBalanceRepository) {
        this.historicalBalanceRepository = historicalBalanceRepository;
    }

    @Transactional 
    public String processHistoricalCSVFile(String path, int month) {

        long initialTime = System.currentTimeMillis();

        String pathTransformers = path + "/transformadores.csv";
        String pathTelemetry = path + "/telemetria_ami_piloto.csv";

        File fileTransformers = new File(pathTransformers);
        File fileTelemetry = new File(pathTelemetry);
        if (!fileTransformers.exists() || !fileTelemetry.exists()) return "Files didn't find in the path: " + path;

        Map<String, String> transformerToCircuit = new HashMap<>();
        Map<String, String> transformerToMacro = new HashMap<>();
        Set<String> macrometerSet = new HashSet<>();

        try (BufferedReader br = new BufferedReader(new FileReader(fileTransformers))) {

            String line;
            boolean header = true;

            while ((line = br.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }

                String[] parts = line.split(",");

                if (parts.length >= 3) {
                    String transformerId = parts[0].trim();
                    String circuitId = parts[1].trim();
                    String macroId = parts[2].trim();

                    transformerToCircuit.put(transformerId, circuitId);
                    transformerToMacro.put(transformerId, macroId);
                    macrometerSet.add(macroId);
                }
            }
        } catch (IOException e) {
            return "Problem reading the CSV Transformer file: " + e.getMessage();
        }

        String prefixMonth = String.format("2025-%02d-", month);

        Map<String, Double> initialReadMap = new HashMap<>();
        Map<String, Double> finalReadMap = new HashMap<>();
        Map<String, String> meterToTransformer = new HashMap<>();

        try (BufferedReader br = new BufferedReader(new FileReader(fileTelemetry))) {
            
            String line;
            boolean header = true;
            while ((line = br.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }

                String[] parts = line.split(",");
                if (parts.length < 6)
                    continue;

                String timestamp = parts[2].trim();
                if (!timestamp.startsWith(prefixMonth))
                    continue;

                String meterId = parts[0].trim();
                String transformerId = parts[1].trim();
                double cumulativeKwh = Double.parseDouble(parts[5].trim());

                meterToTransformer.put(meterId, transformerId);
                initialReadMap.putIfAbsent(meterId, cumulativeKwh);
                finalReadMap.put(meterId, cumulativeKwh);
            }
        } catch (IOException e) {
            return "Problem reading the CSV Telemetry file: " + e.getMessage();
        }

        Map<String, Double> consumeTransformer = new HashMap<>();
        Map<String, Double> injectedTransformer = new HashMap<>();

        for (String meterId : initialReadMap.keySet()) {
            String transformerId = meterToTransformer.get(meterId);
            double deltaKwh = Math.max(0, finalReadMap.get(meterId) - initialReadMap.get(meterId));

            if (macrometerSet.contains(meterId)) 
                injectedTransformer.put(transformerId, injectedTransformer.getOrDefault(transformerId, 0.0) + deltaKwh);
            else
                consumeTransformer.put(transformerId, consumeTransformer.getOrDefault(transformerId, 0.0) + deltaKwh);
        }

        historicalBalanceRepository.deleteByMonth(month);
        List<HistoricalBalance> balances = new ArrayList<HistoricalBalance>();

        for (String transformerId : transformerToCircuit.keySet()) {
            
            double consumed = consumeTransformer.getOrDefault(transformerId, 0.0);
            double injected = injectedTransformer.getOrDefault(transformerId, 0.0);
            double balance = injected - consumed;
            double loseRate = (injected > 0) ? (balance/injected) * 100.0 : 0.0;
            String state = (loseRate > 10.0) ? "SUSPICION_FRAUD" : "NORMAL";

            balances.add(new HistoricalBalance(
                month, 
                transformerToCircuit.get(transformerId), 
                transformerId, 
                injected, 
                consumed, 
                balance, 
                loseRate, 
                state
            ));
        }

        historicalBalanceRepository.saveAll(balances);
        long totalTimeMs = System.currentTimeMillis() - initialTime;

        return String.format("Batch Process of month %d was ended in %.1f seconds. %d transformers processed",
                month, totalTimeMs / 1000.0, balances.size());

    }
    
}
