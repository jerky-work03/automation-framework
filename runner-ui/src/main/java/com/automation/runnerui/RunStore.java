package com.automation.runnerui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Run history on disk, one folder per run:
 * <pre>
 *   .runner-ui/runs/&lt;id&gt;/run.json   the {@link RunRecord}
 *   .runner-ui/runs/&lt;id&gt;/log.txt    full Maven output
 *   .runner-ui/runs/&lt;id&gt;/report/   Allure HTML report
 * </pre>
 * Only the newest {@code maxRuns} folders are kept.
 */
public class RunStore {

    private static final Logger LOG = LoggerFactory.getLogger(RunStore.class);
    private static final Pattern RUN_ID = Pattern.compile("\\d{8}-\\d{6}-\\d{3}");

    private final Path runsDir;
    private final ObjectMapper mapper;
    private final int maxRuns;

    public RunStore(Path dataDir, ObjectMapper mapper, int maxRuns) {
        this.runsDir = dataDir.resolve("runs");
        this.mapper = mapper;
        this.maxRuns = maxRuns;
        try {
            Files.createDirectories(runsDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + runsDir, e);
        }
    }

    public static boolean isValidId(String id) {
        return id != null && RUN_ID.matcher(id).matches();
    }

    public Path runsDir() {
        return runsDir;
    }

    public Path runDir(String id) {
        if (!isValidId(id)) {
            throw new IllegalArgumentException("Invalid run id: " + id);
        }
        return runsDir.resolve(id);
    }

    public Path logFile(String id) {
        return runDir(id).resolve("log.txt");
    }

    public Path reportDir(String id) {
        return runDir(id).resolve("report");
    }

    /** Synchronized with {@link #find}: on Windows a file being read cannot be replaced (and vice versa). */
    public synchronized void save(RunRecord run) {
        Path dir = runDir(run.id());
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve("run.json.tmp");
            mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), run);
            Files.move(tmp, dir.resolve("run.json"), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save run " + run.id(), e);
        }
    }

    public synchronized Optional<RunRecord> find(String id) {
        if (!isValidId(id)) {
            return Optional.empty();
        }
        Path file = runsDir.resolve(id).resolve("run.json");
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(file.toFile(), RunRecord.class));
        } catch (IOException e) {
            LOG.warn("Unreadable run file {}: {}", file, e.getMessage());
            return Optional.empty();
        }
    }

    /** Newest first. */
    public List<RunRecord> list() {
        List<RunRecord> runs = new ArrayList<>();
        for (String id : ids()) {
            find(id).ifPresent(runs::add);
        }
        runs.sort(Comparator.comparing(RunRecord::id).reversed());
        return runs;
    }

    /** Runs left RUNNING/REPORTING by a dashboard that was closed mid-run are marked ERROR on startup. */
    public void markInterrupted(Instant now) {
        for (RunRecord run : list()) {
            if (!run.status().finished()) {
                save(run.finished(RunRecord.Status.ERROR, now, run.exitCode(), run.summary(), false,
                        "Dashboard đã bị tắt khi đang chạy"));
            }
        }
    }

    /** Deletes the oldest run folders beyond {@code maxRuns}. */
    public void prune() {
        List<String> ids = ids().stream().sorted(Comparator.reverseOrder()).toList();
        for (String id : ids.subList(Math.min(maxRuns, ids.size()), ids.size())) {
            deleteRecursively(runsDir.resolve(id));
        }
    }

    private List<String> ids() {
        try (Stream<Path> dirs = Files.list(runsDir)) {
            return dirs.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(RunStore::isValidId)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list " + runsDir, e);
        }
    }

    static void deleteRecursively(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException e) {
                    LOG.warn("Cannot delete {}: {}", p, e.getMessage());
                }
            });
        } catch (IOException e) {
            LOG.warn("Cannot delete {}: {}", dir, e.getMessage());
        }
    }

    static void copyRecursively(Path source, Path target) throws IOException {
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path p : (Iterable<Path>) paths::iterator) {
                Path dest = target.resolve(source.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(dest);
                } else {
                    Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
