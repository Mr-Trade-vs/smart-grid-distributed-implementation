package co.edu.icesi.ami.monolith.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.model.AMIReading;
import co.edu.icesi.ami.monolith.repository.IAMIReadingRepository;
import co.edu.icesi.ami.shared.model.DatagramAMI;

@RestController 
@RequestMapping("/api/ingestion")
public class ControllerIngestion {

    private final IAMIReadingRepository readingRepository;
    
    public ControllerIngestion(IAMIReadingRepository readingRepository) {
        this.readingRepository = readingRepository;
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
            datagramAMI.getEventCode());

        readingRepository.save(amiReading);

        System.out.println("Record saved in DB from meter: " + datagramAMI.getMeterId());

        return ResponseEntity.ok("Datagram Processed and Saved in DB");
    }
}
