package co.edu.icesi.ami.monolith.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.model.AMIReading;
import co.edu.icesi.ami.monolith.repository.IAMIReadingRepository;
import co.edu.icesi.ami.monolith.service.EventManagmentService;
import co.edu.icesi.ami.shared.model.DatagramAMI;

@RestController 
@RequestMapping("/api/ingestion")
public class ControllerIngestion {

    private final IAMIReadingRepository readingRepository;
    private final EventManagmentService eventManagmentService;

    public ControllerIngestion(IAMIReadingRepository readingRepository, EventManagmentService eventManagmentService) {
        this.readingRepository = readingRepository;
        this.eventManagmentService = eventManagmentService;
    }

    @PostMapping
    public ResponseEntity<String> receiveDatagram(@RequestBody DatagramAMI datagramAMI) {

        AMIReading amiReading = new AMIReading(
            datagramAMI.getMeterId(), 
            datagramAMI.getTransformerId(), 
            datagramAMI.getTimestamp(), 
            datagramAMI.getVoltageRms(), 
            datagramAMI.getActivePower(), 
            datagramAMI.getCumulativeKwh(), 
            datagramAMI.getEventCode()
        );

        readingRepository.save(amiReading);

        eventManagmentService.processCriticalEvents(datagramAMI);

        // Síncrono: la respuesta sale solo después de guardar la lectura y la alerta
        return ResponseEntity.status(HttpStatus.CREATED).body("Datagram Processed");
    }
}
