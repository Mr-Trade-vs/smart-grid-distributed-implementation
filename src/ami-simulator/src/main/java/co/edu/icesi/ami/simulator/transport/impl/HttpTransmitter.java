package co.edu.icesi.ami.simulator.transport.impl;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

public class HttpTransmitter implements IDatagramTransmitter {
    
    private String targetUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public HttpTransmitter() {
        this("http://localhost:8080/api/ingestion");
    }

    public HttpTransmitter(String targetUrl) {
        this.targetUrl = (targetUrl != null && !targetUrl.isBlank()) ? targetUrl : "http://localhost:8080/api/ingestion";
        this.httpClient = HttpClient.newHttpClient();
        this.objectMapper = new ObjectMapper();
    }

    public void setTargetUrl(String targetUrl) {
        if (targetUrl != null && !targetUrl.isBlank()) {
            this.targetUrl = targetUrl;
        }
    }

    @Override
    public void sendDatagram(DatagramAMI datagram) throws Exception {
        String jsonBody = objectMapper.writeValueAsString(datagram);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(targetUrl))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error with the http ingest - Status Code: " + response.statusCode());
        }
    }
}