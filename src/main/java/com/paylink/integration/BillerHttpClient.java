package com.paylink.integration;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.stereotype.Component;

import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/** HTTP with one deadline for the whole call: connecting, sending and reading the full answer. */
@Component
public class BillerHttpClient {

    public record Response(int status, String body) {
    }

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private final SettingsService settings;

    public BillerHttpClient(SettingsService settings) {
        this.settings = settings;
    }

    public Response get(String url, Map<String, String> headers) {
        return send(request(url, headers).GET().build());
    }

    public Response post(String url, String body, Map<String, String> headers) {
        return send(request(url, headers).POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private static HttpRequest.Builder request(String url, Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url));
        headers.forEach(builder::header);
        return builder;
    }

    private Response send(HttpRequest request) {
        int timeoutMs = settings.getInt(SettingKey.BILLER_TIMEOUT_MS);
        CompletableFuture<HttpResponse<String>> call =
                client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            HttpResponse<String> response = call.get(timeoutMs, TimeUnit.MILLISECONDS);
            if (response.statusCode() >= 500) {
                throw new BillerCallException("The biller answered with HTTP " + response.statusCode());
            }
            return new Response(response.statusCode(), response.body());
        } catch (TimeoutException ex) {
            call.cancel(true);
            throw new BillerCallException("No answer within " + timeoutMs + " ms", ex);
        } catch (InterruptedException ex) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw new BillerCallException("Interrupted while waiting for the biller", ex);
        } catch (ExecutionException ex) {
            throw translate(ex.getCause());
        }
    }

    private static RuntimeException translate(Throwable cause) {
        if (cause instanceof ConnectException || cause instanceof HttpConnectTimeoutException) {
            return new BillerUnreachableException("The biller cannot be reached", cause);
        }
        String kind = cause instanceof IOException ? "Connection problem" : "Unexpected problem";
        return new BillerCallException(kind + " while calling the biller", cause);
    }
}
