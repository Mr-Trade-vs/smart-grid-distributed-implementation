package co.edu.icesi.ami.distributed.realtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * IIngestaAMI (Nodo 4). Recibe el datagrama R12, lo publica en el broker y responde 202 Accepted
 * sin esperar la persistencia. Los eventos críticos además van a la cola confiable.
 */
@RestController
@RequestMapping("/api/ingestion")
@Profile("realtime")
public class IngestionController {

    private static final Logger log = LoggerFactory.getLogger(IngestionController.class);

    private final TelemetryPublisher publisher;

    public IngestionController(TelemetryPublisher publisher) {
        this.publisher = publisher;
    }

    @PostMapping
    public ResponseEntity<String> receive(@RequestBody DatagramAMI d) {
        if (d.getMeterId() == null || d.getTransformerId() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("meter_id y transformer_id son obligatorios");
        }
        try {
            if (d.getEvent().isCritical()) {
                publisher.publishCriticalConfirmed(d);
            }
            publisher.publishReading(d);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body("Aceptado");
        } catch (RuntimeException e) {
            log.warn("Broker no disponible: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Broker no disponible, reintente");
        }
    }
}
