package co.edu.icesi.ami.monolith.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.shared.model.DatagramAMI;

@RestController 
@RequestMapping("/api/ingestion")
public class ControllerIngestion {
    
    @PostMapping
    public ResponseEntity<String> receiveDatagram(@RequestBody DatagramAMI datagramAMI) {
        System.out.println(
            "Datagram received from: " + 
            datagramAMI.getMeterId() + 
            " Consumption: " + 
            datagramAMI.getCumulativeKwh()
        );

        return ResponseEntity.ok("Datagram Processed");
    }
}
