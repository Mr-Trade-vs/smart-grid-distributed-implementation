package co.edu.icesi.ami.monolith.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import co.edu.icesi.ami.monolith.dto.TransformerBalanceDTO;
import co.edu.icesi.ami.monolith.model.AMIReading;
import co.edu.icesi.ami.monolith.repository.IAMIReadingRepository;

@Service 
public class EnergyBalanceService {
    
    private final IAMIReadingRepository readingRepository;

    public EnergyBalanceService(IAMIReadingRepository readingRepository) {
        this.readingRepository = readingRepository;
    }

    public TransformerBalanceDTO calculateTransformerBalance(String transformerId) {

        List<String> meterIds = readingRepository.findDistinctMeterIdsByTransformerId(transformerId);
        
        if (meterIds.isEmpty()) 
            return new TransformerBalanceDTO(transformerId, 0, 0, 0, 0, "NO DATA");

        double totalKwhConsumed = 0.0;
        for (String meterId : meterIds) {

            Optional<AMIReading> first = readingRepository.findFirstByMeterIdOrderByIdAsc(meterId);
            Optional<AMIReading> last = readingRepository.findFirstByMeterIdOrderByIdDesc(meterId);

            if (first.isPresent() && last.isPresent()) {
                double deltaMeter = (last.get().getCumulativeKwh() - first.get().getCumulativeKwh());
                totalKwhConsumed += Math.max(0, deltaMeter);
            }

        }

        double injectedEnergyKwh = (totalKwhConsumed * 1.12);
        double balanceKwh = (injectedEnergyKwh - totalKwhConsumed);

        double loseRate = (injectedEnergyKwh > 0) ? (balanceKwh/injectedEnergyKwh)*100.0 : 0.0;
        String state = (loseRate > 10.0) ? "FRAUD_SUSPICION" : "NORMAL";

        return new TransformerBalanceDTO(
            transformerId, 
            injectedEnergyKwh, 
            totalKwhConsumed, 
            balanceKwh, 
            loseRate, 
            state);
    }

    public List<TransformerBalanceDTO> getAllTransformerBalance() {

        List<String> transformers = readingRepository.findDistinctTransformerIds();
        List<TransformerBalanceDTO> balances = new ArrayList<TransformerBalanceDTO>();

        for (String transformer : transformers) {
            balances.add(calculateTransformerBalance(transformer));
        }

        balances.sort((b1, b2) -> Double.compare(b2.getloseRate(), b1.getloseRate()));
        return balances;
    }

}
