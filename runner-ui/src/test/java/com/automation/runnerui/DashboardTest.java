package com.automation.runnerui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

/** Real HTTP server + real child processes ({@link FakeMaven} instead of Maven). */
class DashboardTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    @TempDir
    Path tmp;

    private final ObjectMapper mapper = RunnerUiApp.objectMapper();
    private final HttpClient http = HttpClient.newHttpClient();
    private RunManager manager;
    private WebServer server;
    private RunStore store;
    private final List<List<String>> ghCalls = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() throws IOException {
        Path project = TestProjects.create(tmp);
        ProjectCatalog catalog = new ProjectCatalog(project);
        store = new RunStore(project.resolve(".runner-ui"), mapper, 10);
        manager = new RunManager(catalog, store, TestProjects.fakeMaven(), Clock.systemUTC());
        server = new WebServer(catalog, store, manager, mapper, "fake-maven",
                new GridProbe(mapper, Duration.ofSeconds(2)), new GitHubActions(args -> {
                    ghCalls.add(args);
                    return new GitHubActions.Output(0, "https://github.com/o/r/actions/runs/42", "");
                }, mapper)).start(0);
    }

    @AfterEach
    void stop() {
        manager.close();
        server.stop();
    }

    private String url(String path) {
        return "http://localhost:" + server.port() + path;
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create(url(path))).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json, boolean csrfHeader)
            throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (csrfHeader) {
            b.header(WebServer.CSRF_HEADER, "1");
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private RunRecord startRun(String suite) throws IOException, InterruptedException {
        HttpResponse<String> res = post("/api/runs", """
                {"site":"demo","suite":"%s","browser":"chrome","env":"qa","headless":true}""".formatted(suite), true);
        assertThat(res.statusCode()).as(res.body()).isEqualTo(201);
        return mapper.readValue(res.body(), RunRecord.class);
    }

    private RunRecord waitFinished(String id) throws IOException, InterruptedException {
        Instant deadline = Instant.now().plus(TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            HttpResponse<String> res = get("/api/runs/" + id);
            assertThat(res.statusCode()).as(res.body()).isEqualTo(200);
            RunRecord run = mapper.readValue(res.body(), RunRecord.class);
            if (run.status().finished()) {
                return run;
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(200));
        }
        throw new AssertionError("Run " + id + " did not finish in " + TIMEOUT);
    }

    @Test
    void optionsAndStaticPageAreServed() throws Exception {
        HttpResponse<String> options = get("/api/options");
        assertThat(options.statusCode()).isEqualTo(200);
        assertThat(options.body()).contains("\"demo\"", "\"smoke\"", "fake-maven");
        assertThat(get("/").body()).contains("Test Runner");
        assertThat(get("/app.js").statusCode()).isEqualTo(200);
    }

    @Test
    void postWithoutCsrfHeaderOrInvalidInputIsRejected() throws Exception {
        assertThat(post("/api/runs", "{}", false).statusCode()).isEqualTo(403);
        HttpResponse<String> invalid = post("/api/runs",
                "{\"site\":\"demo\",\"suite\":\"smoke\",\"browser\":\"opera\",\"env\":\"qa\"}", true);
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(invalid.body()).contains("Trình duyệt không hợp lệ");
        assertThat(store.list()).isEmpty();
    }

    @Test
    void gridUrlThatIsAWebsiteIsRejectedBeforeRunning() throws Exception {
        HttpServer website = GridProbeTest.serve(404, "text/html", "<!DOCTYPE html><html></html>");
        try {
            HttpResponse<String> res = post("/api/runs", """
                    {"site":"demo","suite":"smoke","browser":"chrome","env":"qa","headless":true,
                     "grid":true,"gridUrl":"%s"}""".formatted(GridProbeTest.baseUrl(website)), true);
            assertThat(res.statusCode()).isEqualTo(400);
            assertThat(res.body()).contains("không phải Selenium Grid");
            assertThat(store.list()).isEmpty();
        } finally {
            website.stop(0);
        }
    }

    @Test
    void addedSiteShowsUpAndCannotBeAddedTwice() throws Exception {
        String json = """
                {"name":"new_shop","type":"ui","baseUrl":"https://new.example.com/","permitted":true}""";
        assertThat(post("/api/sites", json, false).statusCode()).as("without CSRF header").isEqualTo(403);

        HttpResponse<String> created = post("/api/sites", json, true);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        assertThat(created.body()).contains("sites/new_shop.properties", "HomePageTest.java");
        assertThat(get("/api/options").body()).contains("\"new_shop\"", "\"https://new.example.com\"");

        HttpResponse<String> again = post("/api/sites", json, true);
        assertThat(again.statusCode()).isEqualTo(409);
        assertThat(again.body()).contains("đã tồn tại");
        assertThat(post("/api/sites", "{\"name\":\"../evil\"}", true).statusCode()).isEqualTo(400);
    }

    @Test
    void gitHubRunIsValidatedThenStarted() throws Exception {
        String json = """
                {"site":"demo","suite":"smoke","browser":"%s","env":"qa","branch":"develop"}""";
        assertThat(post("/api/github/runs", json.formatted("chrome"), false).statusCode()).isEqualTo(403);
        assertThat(post("/api/github/nightly", "", false).statusCode()).isEqualTo(403);
        assertThat(post("/api/github/runs", json.formatted("opera"), true).statusCode()).isEqualTo(400);
        assertThat(ghCalls).isEmpty();

        HttpResponse<String> res = post("/api/github/runs", json.formatted("chrome"), true);
        assertThat(res.statusCode()).as(res.body()).isEqualTo(201);
        assertThat(res.body()).contains("/actions/runs/42");
        assertThat(ghCalls).last().asList().contains("manual-run.yml", "develop", "site=demo");
    }

    @Test
    void siteCannotBeAddedDuringARun() throws Exception {
        RunRecord slow = startRun("slow");
        HttpResponse<String> res = post("/api/sites", """
                {"name":"new_shop","type":"api","baseUrl":"https://new.example.com","permitted":true}""", true);
        assertThat(res.statusCode()).isEqualTo(409);
        assertThat(tmp.resolve("src/test/resources/sites/new_shop.properties")).doesNotExist();
        post("/api/runs/" + slow.id() + "/stop", "", true);
        waitFinished(slow.id());
    }

    @Test
    void passingRunStreamsLogParsesResultsAndPublishesReport() throws Exception {
        RunRecord run = startRun("passing");

        HttpResponse<String> sse = http.send(HttpRequest.newBuilder(URI.create(url("/api/runs/" + run.id()
                + "/stream"))).header("Accept", "text/event-stream").timeout(TIMEOUT).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(sse.body()).contains("event: line", "-Dsuite=passing", "Tiếng Việt có dấu",
                "\"status\":\"PASSED\"");

        RunRecord done = waitFinished(run.id());
        assertThat(done.status()).isEqualTo(RunRecord.Status.PASSED);
        assertThat(done.summary().total()).isEqualTo(2);
        assertThat(done.summary().failedTests()).isEmpty();
        assertThat(done.reportAvailable()).isTrue();
        assertThat(get("/runs/" + run.id() + "/report/index.html").body()).contains("fake report");
        assertThat(get("/api/runs/" + run.id() + "/log").body()).contains("BUILD SUCCESS", "allure:report");
        assertThat(get("/api/runs").body()).contains(run.id());
    }

    @Test
    void failingRunListsFailedTests() throws Exception {
        RunRecord done = waitFinished(startRun("failing").id());
        assertThat(done.status()).isEqualTo(RunRecord.Status.FAILED);
        assertThat(done.summary().failed()).isEqualTo(1);
        assertThat(done.summary().failedTests()).singleElement().satisfies(f -> {
            assertThat(f.method()).isEqualTo("cartWorks");
            assertThat(f.message()).isEqualTo("expected 2 but was 1");
        });
    }

    @Test
    void buildErrorWithoutResultsIsError() throws Exception {
        RunRecord done = waitFinished(startRun("broken").id());
        assertThat(done.status()).isEqualTo(RunRecord.Status.ERROR);
        assertThat(done.error()).contains("Build lỗi");
        assertThat(done.reportAvailable()).isFalse();
    }

    @Test
    void onlyOneRunAtATimeAndStopKillsIt() throws Exception {
        RunRecord slow = startRun("slow");
        HttpResponse<String> busy = post("/api/runs",
                "{\"site\":\"demo\",\"suite\":\"smoke\",\"browser\":\"chrome\",\"env\":\"qa\"}", true);
        assertThat(busy.statusCode()).isEqualTo(409);
        assertThat(busy.body()).contains(slow.id());

        Instant deadline = Instant.now().plus(TIMEOUT);
        while (!get("/api/runs/" + slow.id() + "/log").body().contains("working 0")
                && Instant.now().isBefore(deadline)) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(100));
        }
        assertThat(post("/api/runs/" + slow.id() + "/stop", "", true).statusCode()).isEqualTo(200);
        RunRecord done = waitFinished(slow.id());
        assertThat(done.status()).isEqualTo(RunRecord.Status.STOPPED);
        assertThat(get("/api/runs/" + slow.id() + "/log").body()).contains("working 0");

        // A new run can start once the stopped one is finished
        assertThat(waitFinished(startRun("passing").id()).status()).isEqualTo(RunRecord.Status.PASSED);
    }
}
