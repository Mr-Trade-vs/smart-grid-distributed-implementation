package co.edu.icesi.ami.monolith.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import co.edu.icesi.ami.monolith.dto.TransformerBalanceDTO;
import co.edu.icesi.ami.monolith.model.AMIReading;
import co.edu.icesi.ami.monolith.repository.IAMIReadingRepository;

/**
 * Balance de energía por transformador (R7) con las lecturas recibidas en tiempo real:
 * E_Macro = energía del macromedidor (MACRO-xxx) del transformador,
 * E_Consumo = suma de los medidores inteligentes del transformador,
 * Pérdida = E_Macro − E_Consumo y %Pérdidas = Pérdida / E_Macro × 100.
 * Antes se estimaba E_Macro como consumo × 1.12, lo que siempre daba 10,7 %.
 */
@Service
public class EnergyBalanceService {

    public static final double FRAUD_THRESHOLD_PCT = 10.0;
    private static final String MACRO_PREFIX = "MACRO-";

    private final IAMIReadingRepository readingRepository;

    public EnergyBalanceService(IAMIReadingRepository readingRepository) {
        this.readingRepository = readingRepository;
    }

    public TransformerBalanceDTO calculateTransformerBalance(String transformerId) {

        List<String> deviceIds = readingRepository.findDistinctMeterIdsByTransformerId(transformerId);
        if (deviceIds.isEmpty()) {
            return new TransformerBalanceDTO(transformerId, 0, 0, 0, 0, "NO DATA");
        }

        double consumedKwh = 0.0;
        double injectedKwh = 0.0;
        boolean hasMacro = false;
        for (String deviceId : deviceIds) {
            double delta = deltaKwh(deviceId);
            if (deviceId.startsWith(MACRO_PREFIX)) {
                injectedKwh += delta;
                hasMacro = true;
            } else {
                consumedKwh += delta;
            }
        }

        if (!hasMacro) {
            return new TransformerBalanceDTO(transformerId, 0, consumedKwh, 0, 0, "NO MACROMETER DATA");
        }

        double balanceKwh = injectedKwh - consumedKwh;
        double loseRate = injectedKwh > 0 ? balanceKwh / injectedKwh * 100.0 : 0.0;
        String state = loseRate > FRAUD_THRESHOLD_PCT ? "FRAUD_SUSPICION" : "NORMAL";

        return new TransformerBalanceDTO(transformerId, injectedKwh, consumedKwh, balanceKwh, loseRate, state);
    }

    /** Energía registrada por un dispositivo: última lectura acumulada − primera. */
    private double deltaKwh(String deviceId) {
        Optional<AMIReading> first = readingRepository.findFirstByMeterIdOrderByIdAsc(deviceId);
        Optional<AMIReading> last = readingRepository.findFirstByMeterIdOrderByIdDesc(deviceId);
        if (first.isPresent() && last.isPresent()) {
            return Math.max(0, last.get().getCumulativeKwh() - first.get().getCumulativeKwh());
        }
        return 0;
    }

    public List<TransformerBalanceDTO> getAllTransformerBalance() {
        List<TransformerBalanceDTO> balances = new ArrayList<>();
        for (String transformer : readingRepository.findDistinctTransformerIds()) {
            balances.add(calculateTransformerBalance(transformer));
        }
        balances.sort((b1, b2) -> Double.compare(b2.getloseRate(), b1.getloseRate()));
        return balances;
    }
}
