package com.automation.runnerui;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs one test job at a time (all runs share the project's {@code target/} folder) and streams its output.
 * Flow: RUNNING (mvn clean test) -> REPORTING (mvn allure:report, copied into the run folder) -> PASSED/FAILED,
 * or ERROR when no test results were produced, or STOPPED by the user.
 */
public class RunManager implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(RunManager.class);
    private static final DateTimeFormatter ID_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    static final int MAX_LIVE_LINES = 5_000;

    private final ProjectCatalog catalog;
    private final RunStore store;
    private final CommandFactory commands;
    private final Clock clock;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "test-run");
        t.setDaemon(true);
        return t;
    });

    private final Object lock = new Object();
    private LiveRun active;

    public RunManager(ProjectCatalog catalog, RunStore store, CommandFactory commands, Clock clock) {
        this.catalog = catalog;
        this.store = store;
        this.commands = commands;
        this.clock = clock;
    }

    /** Validated request in, new run out. Throws {@link BusyException} while another run is in progress. */
    public RunRecord start(RunRequest request) {
        synchronized (lock) {
            if (active != null && !active.record.status().finished()) {
                throw new BusyException(active.record.id());
            }
            Instant now = clock.instant();
            String id = ID_FORMAT.format(now.atZone(ZoneId.systemDefault()));
            RunRecord record = RunRecord.started(id, request, now);
            store.save(record);
            active = new LiveRun(record);
            LiveRun run = active;
            executor.submit(() -> execute(run));
            LOG.info("Run {} started: {}", id, request);
            return record;
        }
    }

    /** Stops the active run (Maven, the forked test JVM and every browser/driver it started). */
    public boolean stop(String id) {
        synchronized (lock) {
            if (active == null || !active.record.id().equals(id) || active.record.status().finished()) {
                return false;
            }
            active.stopRequested = true;
            Process process = active.process;
            if (process != null) {
                destroyTree(process);
            }
            return true;
        }
    }

    public Optional<RunRecord> activeRun() {
        synchronized (lock) {
            return Optional.ofNullable(active).map(r -> r.record).filter(r -> !r.status().finished());
        }
    }

    /**
     * Subscribes to a live run: the listener first gets the lines printed so far, then every new line and
     * status change. Returns false when the run is not live (read its log file instead).
     */
    public boolean subscribe(String id, RunListener listener) {
        synchronized (lock) {
            if (active == null || !active.record.id().equals(id)) {
                return false;
            }
            if (active.dropped > 0) {
                listener.onLine("… (" + active.dropped + " dòng đầu đã lược bớt, xem log đầy đủ sau khi chạy xong)");
            }
            active.lines.forEach(listener::onLine);
            listener.onStatus(active.record);
            if (active.record.status().finished()) {
                return true;
            }
            active.listeners.add(listener);
            return true;
        }
    }

    public void unsubscribe(String id, RunListener listener) {
        synchronized (lock) {
            if (active != null && active.record.id().equals(id)) {
                active.listeners.remove(listener);
            }
        }
    }

    private void execute(LiveRun run) {
        String id = run.record.id();
        try (BufferedWriter log = Files.newBufferedWriter(store.logFile(id), StandardCharsets.UTF_8)) {
            List<String> mavenArgs = MavenArgs.testRun(run.record.request());
            emit(run, log, "$ mvn " + String.join(" ", mavenArgs));
            int exitCode = runProcess(run, log, commands.command(mavenArgs));
            if (run.stopRequested) {
                finish(run, RunRecord.Status.STOPPED, exitCode, null, false, "Đã dừng theo yêu cầu");
                return;
            }
            Path resultsFile = catalog.root().resolve("target/surefire-reports/testng-results.xml");
            Optional<TestNgResults.Summary> summary = freshFile(resultsFile, run.record.startedAt())
                    .flatMap(TestNgResults::read);
            if (summary.isEmpty()) {
                finish(run, RunRecord.Status.ERROR, exitCode, null, false,
                        "Build lỗi trước khi chạy test (compile, Checkstyle, cấu hình...). Xem log.");
                return;
            }
            boolean report = generateReport(run, log);
            if (run.stopRequested) {
                finish(run, RunRecord.Status.STOPPED, exitCode, summary.get(), false, "Đã dừng theo yêu cầu");
                return;
            }
            boolean failed = exitCode != 0 || summary.get().failed() > 0;
            finish(run, failed ? RunRecord.Status.FAILED : RunRecord.Status.PASSED, exitCode, summary.get(), report,
                    null);
        } catch (IOException | RuntimeException e) {
            if (run.stopRequested) {
                finish(run, RunRecord.Status.STOPPED, null, null, false, "Đã dừng theo yêu cầu");
                return;
            }
            LOG.error("Run {} crashed", id, e);
            finish(run, RunRecord.Status.ERROR, null, null, false, "Lỗi dashboard: " + e.getMessage());
        }
    }

    private boolean generateReport(LiveRun run, BufferedWriter log) throws IOException {
        Path results = catalog.root().resolve("target/allure-results");
        if (!hasFiles(results)) {
            emit(run, log, "(Không có kết quả Allure - bỏ qua bước tạo báo cáo)");
            return false;
        }
        update(run, run.record.withStatus(RunRecord.Status.REPORTING));
        emit(run, log, "");
        emit(run, log, "$ mvn " + String.join(" ", MavenArgs.allureReport()) + "   (tạo báo cáo Allure)");
        int code = runProcess(run, log, commands.command(MavenArgs.allureReport()));
        Path generated = catalog.root().resolve("target/site/allure-maven-plugin");
        if (code != 0 || !Files.isRegularFile(generated.resolve("index.html"))) {
            emit(run, log, "(Tạo báo cáo Allure thất bại - kết quả test vẫn hợp lệ)");
            return false;
        }
        RunStore.copyRecursively(generated, store.reportDir(run.record.id()));
        return true;
    }

    private int runProcess(LiveRun run, BufferedWriter log, List<String> command) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(catalog.root().toFile())
                .redirectErrorStream(true);
        Process process;
        synchronized (lock) {
            if (run.stopRequested) {
                return -1;
            }
            process = builder.start();
            run.process = process;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                emit(run, log, line);
            }
        } catch (IOException e) {
            // On Linux/macOS destroying the process closes its output stream: "Stream closed" is expected
            if (!run.stopRequested) {
                throw e;
            }
        }
        try {
            return process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            destroyTree(process);
            return -1;
        }
    }

    private void emit(LiveRun run, BufferedWriter log, String line) throws IOException {
        log.write(line);
        log.newLine();
        log.flush();
        synchronized (lock) {
            run.lines.addLast(line);
            if (run.lines.size() > MAX_LIVE_LINES) {
                run.lines.removeFirst();
                run.dropped++;
            }
            for (RunListener listener : run.listeners) {
                listener.onLine(line);
            }
        }
    }

    private void finish(LiveRun run, RunRecord.Status status, Integer exitCode, TestNgResults.Summary summary,
                        boolean report, String error) {
        update(run, run.record.finished(status, clock.instant(), exitCode, summary, report, error));
        store.prune();
        LOG.info("Run {} finished: {}", run.record.id(), status);
    }

    private void update(LiveRun run, RunRecord record) {
        store.save(record);
        synchronized (lock) {
            run.record = record;
            for (RunListener listener : run.listeners) {
                listener.onStatus(record);
            }
            if (record.status().finished()) {
                run.listeners.clear();
                run.process = null;
            }
        }
    }

    private static Optional<Path> freshFile(Path file, Instant notBefore) {
        try {
            if (Files.isRegularFile(file)
                    && !Files.getLastModifiedTime(file).toInstant().isBefore(notBefore.minusSeconds(2))) {
                return Optional.of(file);
            }
        } catch (IOException e) {
            LOG.warn("Cannot read {}: {}", file, e.getMessage());
        }
        return Optional.empty();
    }

    private static boolean hasFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.findAny().isPresent();
        } catch (IOException e) {
            return false;
        }
    }

    /** Children first (browsers, drivers, the forked test JVM), then Maven itself. */
    static void destroyTree(Process process) {
        List<ProcessHandle> descendants = new ArrayList<>(process.descendants().toList());
        descendants.forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    /** Called when the dashboard shuts down: do not leave Maven and browsers running. */
    @Override
    public void close() {
        synchronized (lock) {
            if (active != null && active.process != null) {
                active.stopRequested = true;
                destroyTree(active.process);
            }
        }
        executor.shutdownNow();
    }

    /** Thrown by {@link #start} while another run is in progress. */
    public static class BusyException extends RuntimeException {
        private final String activeRunId;

        BusyException(String activeRunId) {
            super("Run " + activeRunId + " is still in progress");
            this.activeRunId = activeRunId;
        }

        public String activeRunId() {
            return activeRunId;
        }
    }

    /** Receives a live run's output. Called while holding the manager's lock: keep it fast. */
    public interface RunListener {
        void onLine(String line);

        void onStatus(RunRecord run);
    }

    private static final class LiveRun {
        private volatile RunRecord record;
        private volatile Process process;
        private volatile boolean stopRequested;
        private final Deque<String> lines = new ArrayDeque<>();
        private final List<RunListener> listeners = new CopyOnWriteArrayList<>();
        private long dropped;

        LiveRun(RunRecord record) {
            this.record = record;
        }
    }
}
