package co.edu.icesi.ami.distributed.analytics.externa;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * C9 Interfaz de Consulta Externa – patrón Proxy (protection + caching proxy).
 * Tiene la misma interfaz que el objeto real y, antes de delegar:
 * <ol>
 * <li>valida la API key del ente externo (401 si no es válida);</li>
 * <li>limita la tasa por cliente con una ventana de 1 minuto (429 si se excede);</li>
 * <li>responde desde caché si la misma consulta se hizo hace menos de ami.creg.cache-seconds.</li>
 * </ol>
 * Así una auditoría masiva de la CREG no llega a saturar la base de datos (DRV7).
 */
@Component
@Primary
@Profile("analytics")
public class ConsultaExternaProxy implements ConsultaExterna {

    private record Entrada(long expiraEn, List<Map<String, Object>> datos) {
    }

    private static final class Ventana {
        long inicio;
        int usadas;
    }

    private final ConsultaExterna real;
    private final Set<String> apiKeys;
    private final int ratePerMinute;
    private final long cacheMs;
    private final Map<String, Entrada> cache = new ConcurrentHashMap<>();
    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    public ConsultaExternaProxy(@Qualifier("consultaExternaReal") ConsultaExterna real,
            @Value("${ami.creg.api-keys}") String apiKeys, @Value("${ami.creg.rate-per-minute:60}") int ratePerMinute,
            @Value("${ami.creg.cache-seconds:60}") long cacheSeconds) {
        this.real = real;
        this.apiKeys = Arrays.stream(apiKeys.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        this.ratePerMinute = ratePerMinute;
        this.cacheMs = cacheSeconds * 1000;
    }

    @Override
    public List<Map<String, Object>> balance(String apiKey, int mes, String circuito) {
        controlar(apiKey);
        return cacheado("balance|" + mes + "|" + circuito, () -> real.balance(apiKey, mes, circuito));
    }

    @Override
    public List<Map<String, Object>> indicadores(String apiKey) {
        controlar(apiKey);
        return cacheado("indicadores", () -> real.indicadores(apiKey));
    }

    private void controlar(String apiKey) {
        if (apiKey == null || !apiKeys.contains(apiKey)) {
            throw new AccesoExternoException(401, "API key inválida");
        }
        Ventana v = ventanas.computeIfAbsent(apiKey, k -> new Ventana());
        synchronized (v) {
            long now = System.currentTimeMillis();
            if (now - v.inicio >= 60_000) {
                v.inicio = now;
                v.usadas = 0;
            }
            if (++v.usadas > ratePerMinute) {
                throw new AccesoExternoException(429, "Límite de " + ratePerMinute + " consultas por minuto excedido");
            }
        }
    }

    private List<Map<String, Object>> cacheado(String clave, java.util.function.Supplier<List<Map<String, Object>>> origen) {
        long now = System.currentTimeMillis();
        Entrada e = cache.get(clave);
        if (e != null && e.expiraEn() > now) {
            return e.datos();
        }
        List<Map<String, Object>> datos = origen.get();
        cache.put(clave, new Entrada(now + cacheMs, datos));
        return datos;
    }
}
