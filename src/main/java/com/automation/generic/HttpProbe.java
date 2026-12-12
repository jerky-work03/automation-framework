package com.automation.generic;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight HTTP client for the generic checks (status codes and headers only, bodies are discarded).
 * Follows redirects except HTTPS to HTTP downgrades. Thread-safe.
 */
public final class HttpProbe {

    /** Identifies the checker honestly; some sites block the default Java user agent. */
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AutomationFramework-GenericChecks/1.0";

    private final HttpClient client;
    private final Duration timeout;

    public HttpProbe(Duration timeout) {
        this.timeout = timeout;
        this.client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(timeout)
                .build();
    }

    /** Result of one request. {@code error} is set (and {@code status} is -1) when no response was received. */
    public record Response(String requestedUrl, String finalUrl, int status, Map<String, List<String>> headers,
                           String error) {

        public boolean hasError() {
            return error != null;
        }

        public Optional<String> header(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase(name))
                    .flatMap(e -> e.getValue().stream())
                    .findFirst();
        }

        public String contentType() {
            return header("Content-Type").orElse("");
        }
    }

    public Response get(String url) {
        return send(url, "GET");
    }

    /** HEAD first (cheap); falls back to GET when the server rejects HEAD or the request fails. */
    public Response headOrGet(String url) {
        Response head = send(url, "HEAD");
        if (head.hasError() || head.status() == 405 || head.status() == 403 || head.status() == 501
                || head.status() == 400) {
            return send(url, "GET");
        }
        return head;
    }

    private Response send(String url, String method) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "*/*")
                    .method(method, HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            return new Response(url, response.uri().toString(), response.statusCode(),
                    response.headers().map(), null);
        } catch (IOException | IllegalArgumentException e) {
            return new Response(url, url, -1, Map.of(), e.getClass().getSimpleName() + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Response(url, url, -1, Map.of(), "Interrupted");
        }
    }
}
