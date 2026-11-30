package co.edu.icesi.ami.simulator.metrics;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Lee GET /api/stats ({"lecturas": n, "alertas": m}) del sistema bajo prueba, antes y después de la
 * corrida, para calcular el Missing rate = (enviados OK − recibidos por el servidor) / enviados OK.
 */
public class ServerStatsClient {

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final URI uri;

    public ServerStatsClient(String url) {
        this.uri = URI.create(url);
    }

    /** @return lecturas registradas por el servidor, o -1 si no se pudo consultar */
    public long readings() {
        try {
            HttpResponse<String> r = client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 != 2) {
                return -1;
            }
            JsonNode node = mapper.readTree(r.body());
            return node.path("lecturas").asLong(-1);
        } catch (Exception e) {
            System.err.println("No se pudo consultar " + uri + ": " + e.getMessage());
            return -1;
        }
    }
}
