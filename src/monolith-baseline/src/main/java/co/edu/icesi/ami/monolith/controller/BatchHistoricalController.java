package co.edu.icesi.ami.monolith.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        String res = batchService.processHistoricalCSVFile(expandHome(dir), month);
        return ResponseEntity.ok(res);
    }

    /**
     * Línea base del experimento B: los 12 meses, uno tras otro, en un solo hilo (12 pasadas
     * sobre el archivo). Cada mes corre en su propia transacción del servicio.
     */
    @PostMapping("/process-year")
    public ResponseEntity<Map<String, Object>> processYear(@RequestParam("dir") String dir) {
        String path = expandHome(dir);
        long start = System.currentTimeMillis();
        List<String> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            long t0 = System.currentTimeMillis();
            String res = batchService.processHistoricalCSVFile(path, month);
            months.add(String.format("mes %02d: %d ms - %s", month, System.currentTimeMillis() - t0, res));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("totalMs", System.currentTimeMillis() - start);
        body.put("hilos", 1);
        body.put("meses", months);
        return ResponseEntity.ok(body);
    }

    private static String expandHome(String dir) {
        return dir.startsWith("~") ? System.getProperty("user.home") + dir.substring(1) : dir;
    }
    
}
