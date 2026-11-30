package co.edu.icesi.ami.distributed.analytics.externa;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST para la CREG / Superintendencia (Sistema CREG en el diagrama). Solo conoce la interfaz
 * {@link ConsultaExterna}; Spring le inyecta el Proxy (@Primary), no el objeto real.
 * Ej.: curl -H "X-API-Key: creg-demo-key" "http://localhost:8083/api/v1/externa/balance?mes=3"
 */
@RestController
@RequestMapping("/api/v1/externa")
@Profile("analytics")
public class ConsultaExternaController {

    private final ConsultaExterna consulta;

    public ConsultaExternaController(ConsultaExterna consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/balance")
    public List<Map<String, Object>> balance(@RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestParam("mes") int mes, @RequestParam(value = "circuito", required = false) String circuito) {
        return consulta.balance(apiKey, mes, circuito);
    }

    @GetMapping("/indicadores")
    public List<Map<String, Object>> indicadores(@RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        return consulta.indicadores(apiKey);
    }

    @ExceptionHandler(AccesoExternoException.class)
    public ResponseEntity<Map<String, String>> rechazo(AccesoExternoException e) {
        HttpStatus status = e.getStatus() == 429 ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(status).body(Map.of("error", e.getMessage()));
    }
}
