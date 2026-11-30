package co.edu.icesi.ami.monolith.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import co.edu.icesi.ami.monolith.model.AMIAlert;
import co.edu.icesi.ami.monolith.repository.IAMIAlertRepository;
import co.edu.icesi.ami.shared.enums.EventCode;
import co.edu.icesi.ami.shared.model.DatagramAMI;

/**
 * Gestión de eventos críticos del monolito: se procesa en el mismo hilo de la petición HTTP
 * (síncrono), que es justamente lo que se compara contra la versión distribuida.
 */
@Service
public class EventManagmentService {

    private static final Logger log = LoggerFactory.getLogger(EventManagmentService.class);

    private final IAMIAlertRepository alertRepository;

    public EventManagmentService(IAMIAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    public void processCriticalEvents(DatagramAMI datagramAMI) {
        EventCode event = datagramAMI.getEvent();
        if (!event.isCritical()) {
            return; // lectura normal: no genera alerta
        }

        String priority = switch (event) {
            case LAST_GASP, TAMPER -> "CRITICAL";
            case OVERLOAD -> "HIGH";
            case VOLTAGE_SAG -> "MEDIUM";
            default -> "LOW";
        };

        AMIAlert alert = new AMIAlert(
                datagramAMI.getMeterId(),
                datagramAMI.getTransformerId(),
                datagramAMI.getTimestamp(),
                event.name(),
                event.name(),
                priority,
                "REGISTERED");

        alertRepository.save(alert);

        // DEBUG para no frenar las pruebas de carga (antes era un System.out.println por alerta)
        log.debug("Alerta [{}] medidor {} -> {}", priority, datagramAMI.getMeterId(), event);
    }
}
