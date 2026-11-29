package co.edu.icesi.ami.monolith.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.monolith.model.HistoricalBalance;
import co.edu.icesi.ami.monolith.repository.IHistoricalBalanceRepository;
import co.edu.icesi.ami.monolith.service.BatchHistoricalService;

@RestController 
@RequestMapping("/api/batch")
public class BatchHistoricalController {

    private final BatchHistoricalService batchService;
    private final IHistoricalBalanceRepository balanceRepository;

    public BatchHistoricalController(BatchHistoricalService batchService,
            IHistoricalBalanceRepository balanceRepository) {
        this.batchService = batchService;
        this.balanceRepository = balanceRepository;
    }

    @GetMapping("/ranking/month/{month}")
    public ResponseEntity<List<HistoricalBalance>> getRankingMonth (@PathVariable("month") int month) {

        List<HistoricalBalance> ranking = balanceRepository.findByMonthOrderByLoseRateDesc(month);
        return ResponseEntity.ok(ranking);

    }

    @GetMapping("/circuit/{circuitId}")
    public ResponseEntity<List<HistoricalBalance>> getByCircuit(@PathVariable("circuitId") String circuitId) {
        List<HistoricalBalance> historical = balanceRepository.findByCircuitIdOrderByMonthAsc(circuitId);
        return ResponseEntity.ok(historical);

    }

    @PostMapping("/process-real-dataset")
    public ResponseEntity<String> procesarDatasetReal(
            @RequestParam("dir") String dir,
            @RequestParam("month") int month) {
        String res = batchService.processHistoricalCSVFile(dir, month);
        return ResponseEntity.ok(res);
    }
    
}
