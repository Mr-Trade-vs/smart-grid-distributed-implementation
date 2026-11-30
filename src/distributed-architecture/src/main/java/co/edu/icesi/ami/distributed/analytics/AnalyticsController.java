package co.edu.icesi.ami.distributed.analytics;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Interfaces internas del Clúster Analítico (las usa el COD; la CREG entra por /api/v1/externa). */
@RestController
@RequestMapping("/api/analitica")
@Profile("analytics")
public class AnalyticsController {

    private final BalanceService balance;
    private final IndicadoresService indicadores;

    public AnalyticsController(BalanceService balance, IndicadoresService indicadores) {
        this.balance = balance;
        this.indicadores = indicadores;
    }

    /** Ejecuta el análisis anual con Fork/Join. Ej.: POST /api/analitica/balance?threads=8 */
    @PostMapping("/balance")
    public Map<String, Object> run(@RequestParam(value = "dir", required = false) String dir,
            @RequestParam(value = "threads", defaultValue = "8") int threads,
            @RequestParam(value = "rule", defaultValue = "A") String rule,
            @RequestParam(value = "threshold", defaultValue = "10") double threshold) throws IOException {
        return balance.run(dir, threads, Character.toUpperCase(rule.charAt(0)), threshold);
    }

    @GetMapping("/balance/ultimo")
    public Map<String, Object> last() {
        return balance.lastRun();
    }

    @GetMapping("/balance")
    public List<Map<String, Object>> query(@RequestParam(value = "mes", required = false) Integer mes,
            @RequestParam(value = "circuito", required = false) String circuito) {
        return balance.query(mes, circuito);
    }

    @GetMapping("/indicadores")
    public List<Map<String, Object>> indicadores() {
        return indicadores.porCircuito();
    }
}
