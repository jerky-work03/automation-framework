package com.automation.runnerui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.http.sse.SseClient;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;

/**
 * HTTP API + static dashboard. Listens on 127.0.0.1 only.
 * <ul>
 *   <li>Host header must be localhost/127.0.0.1 (blocks DNS-rebinding pages from reaching the API).</li>
 *   <li>POST needs header {@value #CSRF_HEADER} and, when sent, a local Origin: another website open in the
 *       same browser cannot start or stop runs, or add sites
 *       (a custom header forces a CORS preflight we never answer).</li>
 * </ul>
 */
public class WebServer {

    static final String CSRF_HEADER = "X-Runner-UI";
    private static final Logger LOG = LoggerFactory.getLogger(WebServer.class);
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");
    private static final int MAX_QUEUED_EVENTS = 10_000;
    private static final int HEARTBEAT_SECONDS = 15;

    private final ProjectCatalog catalog;
    private final RunStore store;
    private final RunManager manager;
    private final ObjectMapper mapper;
    private final String mavenHome;
    private final GridProbe gridProbe;
    private final SiteScaffolder scaffolder;
    private final GitHubActions github;
    private Javalin app;

    public WebServer(ProjectCatalog catalog, RunStore store, RunManager manager, ObjectMapper mapper,
                     String mavenHome, GridProbe gridProbe, GitHubActions github) {
        this.catalog = catalog;
        this.scaffolder = new SiteScaffolder(catalog.root());
        this.gridProbe = gridProbe;
        this.github = github;
        this.store = store;
        this.manager = manager;
        this.mapper = mapper;
        this.mavenHome = mavenHome;
    }

    public WebServer start(int port) {
        app = Javalin.create(config -> {
            config.jetty.host = "127.0.0.1";
            config.jetty.port = port;
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.staticFiles.add("/public", Location.CLASSPATH);
            config.staticFiles.add(files -> {
                files.hostedPath = "/runs";
                files.directory = store.runsDir().toString();
                files.location = Location.EXTERNAL;
            });

            config.routes.before(this::guard);
            config.routes.get("/api/options", this::options);
            config.routes.get("/api/runs", ctx -> ctx.json(store.list()));
            config.routes.get("/api/runs/{id}", this::getRun);
            config.routes.get("/api/runs/{id}/log", this::getLog);
            config.routes.post("/api/runs", this::startRun);
            config.routes.post("/api/runs/{id}/stop", this::stopRun);
            config.routes.post("/api/sites", this::addSite);
            config.routes.get("/api/github/branches", ctx -> ctx.json(github.branches()));
            config.routes.get("/api/github/runs", ctx -> ctx.json(github.runs()));
            config.routes.post("/api/github/runs", this::startGitHubRun);
            config.routes.post("/api/github/nightly", ctx ->
                    ctx.status(HttpStatus.CREATED).json(Map.of("url", github.startNightly())));
            config.routes.exception(GitHubActions.GitHubException.class, (e, ctx) ->
                    ctx.status(HttpStatus.BAD_GATEWAY).json(Map.of("errors", List.of(e.getMessage()))));
            config.routes.sse("/api/runs/{id}/stream", this::stream);
            config.routes.exception(IllegalArgumentException.class, (e, ctx) ->
                    ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("errors", List.of(e.getMessage()))));
        }).start();
        return this;
    }

    public int port() {
        return app.port();
    }

    public void stop() {
        if (app != null) {
            app.stop();
        }
    }

    private void guard(Context ctx) {
        if (!isLocalHost(ctx.header("Host"))) {
            ctx.status(HttpStatus.FORBIDDEN).result("Forbidden host");
            ctx.skipRemainingHandlers();
            return;
        }
        if ("POST".equals(ctx.method().name())) {
            String origin = ctx.header("Origin");
            boolean originOk = origin == null || isLocalHost(stripScheme(origin));
            if (!originOk || !"1".equals(ctx.header(CSRF_HEADER))) {
                ctx.status(HttpStatus.FORBIDDEN).json(Map.of("errors", List.of("Request bị chặn (CSRF)")));
                ctx.skipRemainingHandlers();
            }
        }
    }

    static boolean isLocalHost(String hostHeader) {
        if (hostHeader == null || hostHeader.isBlank()) {
            return false;
        }
        String host = hostHeader.trim().toLowerCase(java.util.Locale.ROOT);
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.indexOf(']') < colon) {
            host = host.substring(0, colon);
        }
        return LOCAL_HOSTS.contains(host);
    }

    private static String stripScheme(String origin) {
        int idx = origin.indexOf("://");
        return idx >= 0 ? origin.substring(idx + 3) : origin;
    }

    private void options(Context ctx) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("projectRoot", catalog.root().toString());
        body.put("mavenHome", mavenHome);
        body.put("sites", catalog.sites());
        body.put("suites", catalog.suites());
        body.put("browsers", ProjectCatalog.BROWSERS);
        body.put("devices", catalog.devices());
        body.put("defaultEnv", catalog.defaultEnv());
        body.put("defaultGridUrl", RunRequest.DEFAULT_GRID_URL);
        body.put("activeRunId", manager.activeRun().map(RunRecord::id).orElse(null));
        ctx.json(body);
    }

    private void getRun(Context ctx) {
        store.find(ctx.pathParam("id")).ifPresentOrElse(ctx::json,
                () -> ctx.status(HttpStatus.NOT_FOUND).json(Map.of("errors", List.of("Không tìm thấy lần chạy"))));
    }

    private void getLog(Context ctx) throws IOException {
        String id = ctx.pathParam("id");
        Path log = RunStore.isValidId(id) ? store.logFile(id) : null;
        if (log == null || !Files.isRegularFile(log)) {
            ctx.status(HttpStatus.NOT_FOUND).result("");
            return;
        }
        ctx.contentType("text/plain; charset=utf-8").result(Files.newInputStream(log));
    }

    private void startRun(Context ctx) {
        RunRequest request = ctx.bodyAsClass(RunRequest.class).normalized();
        List<String> errors = request.validate(catalog);
        if (errors.isEmpty() && request.grid()) {
            errors = gridProbe.check(request.gridUrl());
        }
        if (!errors.isEmpty()) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("errors", errors));
            return;
        }
        try {
            ctx.status(HttpStatus.CREATED).json(manager.start(request));
        } catch (RunManager.BusyException e) {
            ctx.status(HttpStatus.CONFLICT).json(Map.of(
                    "errors", List.of("Đang có một lần chạy khác, hãy chờ hoặc dừng nó trước"),
                    "activeRunId", e.activeRunId()));
        }
    }

    private void startGitHubRun(Context ctx) {
        GitHubRunRequest body = ctx.bodyAsClass(GitHubRunRequest.class);
        RunRequest request = body.toRunRequest();
        List<String> errors = request.validate(catalog);
        if (errors.isEmpty()) {
            errors = github.validate(request, body.branch());
        }
        if (!errors.isEmpty()) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("errors", errors));
            return;
        }
        ctx.status(HttpStatus.CREATED).json(Map.of("url", github.startManual(request, body.branch())));
    }

    private void addSite(Context ctx) {
        SiteRequest request = ctx.bodyAsClass(SiteRequest.class).normalized();
        List<String> errors = request.validate();
        if (!errors.isEmpty()) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("errors", errors));
            return;
        }
        // Maven may be compiling: new source files in the middle of a build give confusing results
        if (manager.activeRun().isPresent()) {
            ctx.status(HttpStatus.CONFLICT).json(Map.of("errors",
                    List.of("Đang có một lần chạy, hãy chờ hoặc dừng nó trước khi thêm site")));
            return;
        }
        try {
            List<String> files = scaffolder.create(request);
            ctx.status(HttpStatus.CREATED).json(Map.of("site", request.name(), "files", files));
        } catch (SiteScaffolder.SiteExistsException e) {
            ctx.status(HttpStatus.CONFLICT).json(Map.of("errors",
                    List.of("Site '" + request.name() + "' đã tồn tại: " + e.path())));
        } catch (IllegalStateException e) {
            LOG.error(e.getMessage(), e);
            ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).json(Map.of("errors",
                    List.of("Không ghi được file của site, xem log của dashboard")));
        }
    }

    private void stopRun(Context ctx) {
        if (manager.stop(ctx.pathParam("id"))) {
            ctx.json(Map.of("stopping", true));
        } else {
            ctx.status(HttpStatus.CONFLICT).json(Map.of("errors", List.of("Lần chạy này không còn chạy")));
        }
    }

    /**
     * Events: "line" {text} for each output line, "status" {RunRecord} on every status change.
     * The run thread only drops events into this client's queue (never blocks on the network); this handler
     * thread does the sending until the run finishes or the browser disconnects.
     */
    private void stream(SseClient client) {
        String id = client.ctx().pathParam("id");
        BlockingQueue<SseEvent> queue = new LinkedBlockingQueue<>(MAX_QUEUED_EVENTS);
        RunManager.RunListener listener = new RunManager.RunListener() {
            @Override
            public void onLine(String line) {
                queue.offer(new SseEvent("line", Map.of("text", line)));
            }

            @Override
            public void onStatus(RunRecord run) {
                // A status change must never be lost, even when a flood of lines filled the queue
                while (!queue.offer(new SseEvent("status", run))) {
                    queue.poll();
                }
            }
        };
        try {
            if (!manager.subscribe(id, listener)) {
                // Not live: send the stored status once; the page loads the full log from /api/runs/{id}/log
                store.find(id).ifPresent(run -> send(client, "status", run));
                return;
            }
            while (!client.terminated()) {
                SseEvent event = queue.poll(HEARTBEAT_SECONDS, TimeUnit.SECONDS);
                if (event == null) {
                    client.sendComment("heartbeat");
                    continue;
                }
                send(client, event.name(), event.data());
                if (event.data() instanceof RunRecord run && run.status().finished()) {
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            manager.unsubscribe(id, listener);
            client.close();
        }
    }

    /** The run form + branch. CI is always headless and starts its own Grid, so it has no Grid URL. */
    private record GitHubRunRequest(String site, String suite, String browser, String env, boolean grid,
                                    String genericUrls, String device, String branch) {
        RunRequest toRunRequest() {
            return new RunRequest(site, suite, browser, env, true, grid, "", genericUrls, device).normalized();
        }
    }

    private record SseEvent(String name, Object data) {
    }
    private void send(SseClient client, String event, Object data) {
        if (client.terminated()) {
            return;
        }
        try {
            client.sendEvent(event, mapper.writeValueAsString(data));
        } catch (JsonProcessingException | RuntimeException e) {
            LOG.debug("SSE send failed: {}", e.getMessage());
        }
    }
}
