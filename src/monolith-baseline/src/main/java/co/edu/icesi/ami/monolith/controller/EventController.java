package co.edu.icesi.ami.monolith.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.model.AMIAlert;
import co.edu.icesi.ami.monolith.repository.IAMIAlertRepository;

@RestController
@RequestMapping("api/events")
public class EventController {

    private final IAMIAlertRepository alertRepository;

    public EventController(IAMIAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    @GetMapping("/alerts")
    public ResponseEntity<List<AMIAlert>> getAllAlerts() {
        return ResponseEntity.ok(alertRepository.findAll());
    }

    @GetMapping("/alerts/transformers/{transformerId}")
    public ResponseEntity<List<AMIAlert>> getAlertsByTransformerId(@PathVariable("transformerId") String transformerId) {
        return ResponseEntity.ok(alertRepository.findByTransformerId(transformerId));
    }
    
}
