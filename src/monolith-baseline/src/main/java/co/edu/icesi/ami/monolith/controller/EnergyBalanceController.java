package co.edu.icesi.ami.monolith.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.dto.TransformerBalanceDTO;
import co.edu.icesi.ami.monolith.service.EnergyBalanceService;

@RestController 
@RequestMapping("api/balance")
public class EnergyBalanceController {

    private final EnergyBalanceService energyBalanceService;

    public EnergyBalanceController(EnergyBalanceService energyBalanceService) {
        this.energyBalanceService = energyBalanceService;
    }

    @GetMapping("/transformers/{transformerId}")
    public ResponseEntity<TransformerBalanceDTO> getTransformerBalance(@PathVariable("transformerId") String transformerId) {
        TransformerBalanceDTO dto = energyBalanceService.calculateTransformerBalance(transformerId);
        return ResponseEntity.ok(dto);
    }

    @GetMapping ("/transformers")
    public ResponseEntity<List<TransformerBalanceDTO>> getAllTransformerBalance() {
        List<TransformerBalanceDTO> list = energyBalanceService.getAllTransformerBalance();
        return ResponseEntity.ok(list);
    }
    
}
