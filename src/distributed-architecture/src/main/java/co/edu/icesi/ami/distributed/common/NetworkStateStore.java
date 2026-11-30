package co.edu.icesi.ami.distributed.common;

import java.util.HashMap;
import java.util.Map;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Estado actual de la red en Redis (hash "estado-red": transformer_id → JSON). Lo comparten Nodo 4 y Nodo 5. */
@Component
public class NetworkStateStore {

    public static final String KEY = "estado-red";

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper = new ObjectMapper();

    public NetworkStateStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void put(EstadoTransformador estado) {
        try {
            redis.opsForHash().put(KEY, estado.transformerId(), mapper.writeValueAsString(estado));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public Map<String, EstadoTransformador> all() {
        Map<String, EstadoTransformador> out = new HashMap<>();
        for (Map.Entry<Object, Object> e : redis.opsForHash().entries(KEY).entrySet()) {
            try {
                out.put(e.getKey().toString(), mapper.readValue(e.getValue().toString(), EstadoTransformador.class));
            } catch (JsonProcessingException ex) {
                // entrada corrupta: se ignora
            }
        }
        return out;
    }
}
