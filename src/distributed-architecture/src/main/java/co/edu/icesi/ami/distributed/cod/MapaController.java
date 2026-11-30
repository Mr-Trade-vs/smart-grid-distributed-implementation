package co.edu.icesi.ami.distributed.cod;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.icesi.ami.distributed.common.EstadoTransformador;

/** MVC – Controller del mapa (C5) y login (C7). Todo filtrado por el ámbito del token (C6). */
@RestController
@RequestMapping("/api")
@Profile("cod")
public class MapaController {

    private final TokenService tokens;
    private final MapaModel model;
    private final JdbcTemplate jdbc;

    public MapaController(TokenService tokens, MapaModel model, JdbcTemplate jdbc) {
        this.tokens = tokens;
        this.model = model;
        this.jdbc = jdbc;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String token = tokens.login(body.get("usuario"), body.get("clave"));
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Credenciales inválidas"));
        }
        TokenService.Usuario u = tokens.validate(token);
        return ResponseEntity.ok(Map.of("token", token, "usuario", u.nombre(), "circuitos", u.circuitos()));
    }

    /** Carga inicial del mapa: estado de los transformadores del ámbito del operador. */
    @GetMapping("/mapa/estado")
    public ResponseEntity<List<EstadoTransformador>> estado(@RequestHeader(value = "Authorization", required = false) String auth) {
        TokenService.Usuario u = tokens.validate(auth);
        if (u == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(model.estado(u.circuitos()));
    }

    /** Últimas alertas del ámbito (se leen de la base; en el diagrama, de la Réplica de Lectura). */
    @GetMapping("/mapa/alertas")
    public ResponseEntity<List<Map<String, Object>>> alertas(@RequestHeader(value = "Authorization", required = false) String auth) {
        TokenService.Usuario u = tokens.validate(auth);
        if (u == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String in = String.join(",", u.circuitos().stream().map(c -> "?").toList());
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT meter_id, transformer_id, circuit_id, ts, event_code, prioridad, estado FROM alertas "
                        + "WHERE circuit_id IN (" + in + ") ORDER BY id DESC LIMIT 50",
                u.circuitos().toArray()));
    }
}
