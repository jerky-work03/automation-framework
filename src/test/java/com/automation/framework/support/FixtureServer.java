package com.automation.framework.support;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Tiny local web server with known-good and known-bad pages, used to self-test the generic checkers
 * without depending on any external website. Binds to 127.0.0.1 on a random free port.
 */
public final class FixtureServer implements AutoCloseable {

    /** 1x1 transparent PNG. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    public static final String GOOD_PAGE = String.join("\n",
            "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">",
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">",
            "<title>Good fixture page</title>",
            "<meta name=\"description\" content=\"A well-formed page used to self-test the generic checks.\">",
            "<link rel=\"icon\" href=\"/favicon.png\"></head>",
            "<body><main><h1>Good page</h1><p>Everything here is fine.</p>",
            "<img src=\"/pixel.png\" alt=\"Transparent pixel\" width=\"1\" height=\"1\">",
            "<p><a href=\"/good\">Home</a> <a href=\"/other\">Other page</a> <a href=\"/protected\">Login area</a></p>",
            "</main></body></html>");

    public static final String BAD_PAGE = String.join("\n",
            "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title></title></head>",
            "<body><h1>First heading</h1><h1>Second heading</h1>",
            "<img src=\"/missing.png\">",
            "<a href=\"/missing-page\">Broken link</a>",
            "<div id=\"too-wide\" style=\"width:3000px\">Too wide</div>",
            "<script>console.error('fixture boom');</script>",
            "</body></html>");

    private final HttpServer server;
    private final ExecutorService executor;

    private FixtureServer(HttpServer server, ExecutorService executor) {
        this.server = server;
        this.executor = executor;
    }

    /** Normal server: known pages get 200, everything else 404. */
    public static FixtureServer start() throws IOException {
        return start(false);
    }

    /** {@code soft404 = true}: every path returns 200 (to test the soft-404 detection). */
    public static FixtureServer start(boolean soft404) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> handle(exchange, soft404));
        // Thread pool: the default executor handles requests one at a time, which stalls when several
        // browsers (parallel tests) and the link checker hit the server at once.
        ExecutorService executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "fixture-server");
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(executor);
        server.start();
        return new FixtureServer(server, executor);
    }

    public String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    private static void handle(HttpExchange exchange, boolean soft404) throws IOException {
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/good", "/other" -> send(exchange, 200, "text/html; charset=utf-8", GOOD_PAGE, Map.of(
                    "X-Content-Type-Options", "nosniff",
                    "Strict-Transport-Security", "max-age=31536000"));
            case "/bad" -> send(exchange, 200, "text/html; charset=utf-8", BAD_PAGE, Map.of());
            case "/protected" -> send(exchange, 401, "text/plain; charset=utf-8", "Login required",
                    Map.of("WWW-Authenticate", "Basic realm=\"fixture\""));
            case "/pixel.png", "/favicon.png" -> send(exchange, 200, "image/png", PNG, Map.of());
            default -> {
                if (soft404) {
                    send(exchange, 200, "text/html; charset=utf-8", GOOD_PAGE, Map.of());
                } else {
                    send(exchange, 404, "text/plain; charset=utf-8", "Not found", Map.of());
                }
            }
        }
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body,
                             Map<String, String> headers) throws IOException {
        send(exchange, status, contentType, body.getBytes(StandardCharsets.UTF_8), headers);
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body,
                             Map<String, String> headers) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        headers.forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
        boolean head = "HEAD".equalsIgnoreCase(exchange.getRequestMethod());
        exchange.sendResponseHeaders(status, head ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            if (!head) {
                out.write(body);
            }
        }
    }
}
