package co.edu.icesi.ami.simulator.transport.impl;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.ObjectMapper;

import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

/**
 * Transmisor HTTP (Gateway → ingesta). Acepta cualquier respuesta 2xx: el monolito responde
 * 200/201 y la versión distribuida 202 Accepted.
 */
public class HttpTransmitter implements IDatagramTransmitter {

    public static final String DEFAULT_URL = "http://localhost:8080/api/ingestion";

    private final URI target;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Duration requestTimeout;

    public HttpTransmitter(String targetUrl) {
        this(targetUrl, Duration.ofSeconds(5));
    }

    public HttpTransmitter(String targetUrl, Duration requestTimeout) {
        this.target = URI.create(targetUrl != null && !targetUrl.isBlank() ? targetUrl : DEFAULT_URL);
        this.requestTimeout = requestTimeout;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Override
    public int sendDatagram(DatagramAMI datagram) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(target)
                .timeout(requestTimeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(datagram)))
                .build();
        HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IOException("Respuesta HTTP " + status + " de " + target);
        }
        return status;
    }

    public URI getTarget() {
        return target;
    }
}
