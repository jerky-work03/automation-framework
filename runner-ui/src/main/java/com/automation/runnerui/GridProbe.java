package com.automation.runnerui;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Checks, before a run starts, that the Grid URL really is a ready Selenium Grid: GET {gridUrl}/status must
 * answer Grid's JSON ({"value": {"ready": true, ...}}). Without this a wrong URL (often the website under test
 * typed into the Grid field) only shows up as every browser test SKIPPED behind an unreadable stack trace.
 */
public class GridProbe {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final String FIELD_HINT = "Ô Grid URL là địa chỉ server Selenium Grid (vd "
            + RunRequest.DEFAULT_GRID_URL + "), không phải website cần test; website nhập ở ô \"URL cần kiểm tra\".";
    private static final String TURN_OFF_HINT = "Muốn chạy trên trình duyệt của máy này thì bỏ chọn ô Selenium Grid.";

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final Duration timeout;

    public GridProbe(ObjectMapper mapper) {
        this(mapper, DEFAULT_TIMEOUT);
    }

    GridProbe(ObjectMapper mapper, Duration timeout) {
        this.mapper = mapper;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /** Problems in Vietnamese for the UI; empty = the Grid is reachable and ready. */
    public List<String> check(String gridUrl) {
        URI statusUri;
        try {
            statusUri = URI.create(stripTrailingSlashes(gridUrl) + "/status");
        } catch (IllegalArgumentException e) {
            return List.of("Grid URL không hợp lệ: '" + gridUrl + "'");
        }

        HttpResponse<String> response;
        try {
            response = http.send(HttpRequest.newBuilder(statusUri).timeout(timeout)
                    .header("Accept", "application/json").GET().build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            return List.of("Selenium Grid tại " + gridUrl + " không phản hồi sau " + timeout.toSeconds() + " giây.",
                    TURN_OFF_HINT);
        } catch (IOException e) {
            return List.of("Không kết nối được Selenium Grid tại " + gridUrl
                    + ". Grid đã được bật chưa (docker compose up -d)?", TURN_OFF_HINT);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of("Bị ngắt khi đang kiểm tra Selenium Grid.");
        }

        JsonNode value = parseValue(response.body());
        if (value == null || !value.path("ready").isBoolean()) {
            return List.of(gridUrl + " không phải Selenium Grid (" + statusUri.getPath()
                    + " trả về HTTP " + response.statusCode() + ", không đúng định dạng của Grid).", FIELD_HINT);
        }
        if (!value.path("ready").asBoolean()) {
            String message = value.path("message").asText("");
            return List.of("Selenium Grid tại " + gridUrl + " chưa sẵn sàng"
                    + (message.isBlank() ? "" : ": " + message) + ". Chờ các node khởi động xong rồi chạy lại.");
        }
        return List.of();
    }

    private JsonNode parseValue(String body) {
        try {
            JsonNode value = mapper.readTree(body).path("value");
            return value.isObject() ? value : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static String stripTrailingSlashes(String url) {
        String result = url;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
