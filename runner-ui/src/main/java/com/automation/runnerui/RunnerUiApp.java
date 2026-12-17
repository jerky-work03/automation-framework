package com.automation.runnerui;

import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/** Entry point: {@code java -jar runner-ui.jar [--project=<dir>] [--port=8080] [--open]}. */
public final class RunnerUiApp {

    private static final Logger LOG = LoggerFactory.getLogger(RunnerUiApp.class);
    static final int MAX_RUNS_KEPT = 50;

    private RunnerUiApp() {
    }

    public static void main(String[] args) {
        AppSettings settings;
        MavenLauncher maven;
        try {
            settings = AppSettings.from(args, System.getenv(), Path.of(""));
            if (!settings.dataDirWritable()) {
                throw new IllegalStateException("Cannot write to " + settings.dataDir());
            }
            maven = MavenLauncher.detect(settings.projectRoot(), System.getenv());
        } catch (IllegalArgumentException | IllegalStateException e) {
            LOG.error(e.getMessage());
            System.exit(2);
            return;
        }

        ObjectMapper mapper = objectMapper();
        ProjectCatalog catalog = new ProjectCatalog(settings.projectRoot());
        RunStore store = new RunStore(settings.dataDir(), mapper, MAX_RUNS_KEPT);
        store.markInterrupted(Clock.systemUTC().instant());
        RunManager manager = new RunManager(catalog, store, maven, Clock.systemUTC());

        WebServer server;
        try {
            server = new WebServer(catalog, store, manager, mapper, maven.mavenHome().toString(),
                    new GridProbe(mapper),
                    new GitHubActions(GhCli.detect(settings.projectRoot(), System.getenv()).orElse(null), mapper))
                    .start(settings.port());
        } catch (RuntimeException e) {
            LOG.error("Cannot start on port {} ({}). Is the dashboard already running? Try --port=8081",
                    settings.port(), e.getMessage());
            manager.close();
            System.exit(3);
            return;
        }
        WebServer running = server;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            manager.close();
            running.stop();
        }, "shutdown"));

        String url = "http://localhost:" + server.port() + "/";
        LOG.info("Test Runner UI: {}  (project {}, Maven {}). Ctrl+C to stop.",
                url, settings.projectRoot(), maven.mavenHome());
        if (settings.openBrowser()) {
            openBrowser(url);
        }
    }

    static ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    private static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (java.io.IOException | UnsupportedOperationException e) {
            LOG.debug("Cannot open browser: {}", e.getMessage());
        }
        LOG.info("Open {} in your browser", url);
    }
}
