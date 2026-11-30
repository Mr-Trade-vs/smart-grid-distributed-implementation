package co.edu.icesi.ami.monolith.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.repository.IAMIAlertRepository;
import co.edu.icesi.ami.monolith.repository.IAMIReadingRepository;

/** Contadores que usa el simulador para calcular el Missing rate de una corrida. */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final IAMIReadingRepository readingRepository;
    private final IAMIAlertRepository alertRepository;

    public StatsController(IAMIReadingRepository readingRepository, IAMIAlertRepository alertRepository) {
        this.readingRepository = readingRepository;
        this.alertRepository = alertRepository;
    }

    @GetMapping
    public Map<String, Long> stats() {
        return Map.of("lecturas", readingRepository.count(), "alertas", alertRepository.count());
    }
}
