package co.edu.icesi.ami.simulator.transport.impl;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

public class HttpTransmitter implements IDatagramTransmitter {
    
    private final String TARGET_URL = "http://localhost:8080/api/ingesta";
    private final HttpClient HTTP_CLIENT;
    private final ObjectMapper OBJECT_MAPPER;

    public HttpTransmitter() {
        this.HTTP_CLIENT = HttpClient.newHttpClient();
        this.OBJECT_MAPPER = new ObjectMapper();
    }

    @Override
    public void sendDatagram(DatagramAMI datagram) throws Exception {
        
        String jsonBody = OBJECT_MAPPER.writeValueAsString(datagram);

        HttpRequest request = 
        HttpRequest.newBuilder()
            .uri(URI.create(TARGET_URL))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200 && response.statusCode() != 201) 
            throw new RuntimeException("Error with the http ingest - Status Code: " + response.statusCode());
        
    }

}
