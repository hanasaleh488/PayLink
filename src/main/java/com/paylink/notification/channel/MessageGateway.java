package com.paylink.notification.channel;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.paylink.common.Json;

/** Sends a message to the (mock) SMS, email and push provider. */
@Component
public class MessageGateway {

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private final String baseUrl;

    public MessageGateway(@Value("${paylink.notifications.gateway-url}") String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public void send(String path, String address, String message) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Json.write(Map.of("to", address, "text", message))))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("Message provider answered with HTTP " + response.statusCode());
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Message provider cannot be reached", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending a message", ex);
        }
    }
}
