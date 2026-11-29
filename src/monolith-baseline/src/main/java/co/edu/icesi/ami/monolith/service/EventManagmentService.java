package co.edu.icesi.ami.monolith.service;

import org.springframework.stereotype.Service;

import co.edu.icesi.ami.monolith.model.AMIAlert;
import co.edu.icesi.ami.monolith.repository.IAMIAlertRepository;
import co.edu.icesi.ami.shared.model.DatagramAMI;

@Service 
public class EventManagmentService {
    
    private final IAMIAlertRepository alertRepository;

    public EventManagmentService(IAMIAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    public void processCriticalEvents(DatagramAMI datagramAMI) {

        int code = datagramAMI.getEventCode();
        if (code == 0) return; //No alert generated

        String category;
        String priority;

        switch (code) {
            case 1:
                
                category = "VOLTAGE_SAG";
                priority = "MEDIUM";
                break;
            case 2:
                category = "OVERLOAD";
                priority = "HIGH";
                break;
            case 3:
                category = "LAST_GAP";
                priority = "CRITICAL";
                break;
            case 4:
                category = "TAMPER";
                priority = "CRITICAL";
                break;
        
            default:
                category = "UNKNOWN_EVENT";
                priority = "LOW";
                break;
        }

        AMIAlert alert = new AMIAlert(
            datagramAMI.getMeterId(), 
            datagramAMI.getTransformerId(), 
            datagramAMI.getTimestamp(), 
            code, category, 
            priority, 
            "REGISTERED"
        );

        alertRepository.save(alert);

        System.out.println("Alert processed with a prior: [" + priority + "] Meter: " + datagramAMI.getMeterId() + " ---> " + category);

    }

}
