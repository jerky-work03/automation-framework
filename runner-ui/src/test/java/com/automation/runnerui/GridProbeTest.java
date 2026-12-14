package com.automation.runnerui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

/** {@link GridProbe} against a tiny local HTTP server playing a Grid, a website, or nothing at all. */
class GridProbeTest {

    private final GridProbe probe = new GridProbe(RunnerUiApp.objectMapper(), Duration.ofSeconds(2));
    private HttpServer server;

    /** Starts a server whose every path answers {@code status} with {@code body}; returns its base URL. */
    static HttpServer serve(int status, String contentType, String body) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        return server;
    }

    static String baseUrl(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void readyGridPassesWithOrWithoutTrailingSlash() throws IOException {
        server = serve(200, "application/json", "{\"value\":{\"ready\":true,\"message\":\"Selenium Grid ready.\"}}");
        assertThat(probe.check(baseUrl(server))).isEmpty();
        assertThat(probe.check(baseUrl(server) + "/")).isEmpty();
    }

    @Test
    void gridNotReadyShowsItsMessage() throws IOException {
        server = serve(503, "application/json", "{\"value\":{\"ready\":false,\"message\":\"No nodes\"}}");
        assertThat(probe.check(baseUrl(server))).singleElement().asString()
                .contains("chưa sẵn sàng", "No nodes");
    }

    @Test
    void websiteInsteadOfGridIsExplained() throws IOException {
        server = serve(404, "text/html", "<!DOCTYPE html><html><title>404</title></html>");
        List<String> errors = probe.check(baseUrl(server));
        assertThat(errors.get(0)).contains("không phải Selenium Grid", "HTTP 404");
        assertThat(errors.get(1)).contains("không phải website cần test");
    }

    @Test
    void otherJsonIsNotAGrid() throws IOException {
        server = serve(200, "application/json", "{\"value\":\"hello\"}");
        assertThat(probe.check(baseUrl(server)).get(0)).contains("không phải Selenium Grid");
    }

    @Test
    void nothingListeningSaysGridIsOff() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        List<String> errors = probe.check("http://127.0.0.1:" + freePort);
        assertThat(errors.get(0)).contains("Không kết nối được");
        assertThat(errors.get(1)).contains("bỏ chọn ô Selenium Grid");
    }
}
