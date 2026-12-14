package com.automation.runnerui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Startup settings. Command-line options win over environment variables:
 * <pre>
 *   --project=&lt;dir&gt;   test framework root (default: current dir, or its parent when started inside runner-ui/)
 *   --port=&lt;n&gt;        HTTP port (env RUNNER_UI_PORT, default 8080)
 *   --open             open the dashboard in the default browser once started
 * </pre>
 */
public record AppSettings(Path projectRoot, Path dataDir, int port, boolean openBrowser) {

    static final int DEFAULT_PORT = 8080;
    static final String DATA_DIR_NAME = ".runner-ui";

    public static AppSettings from(String[] args, Map<String, String> env, Path workingDir) {
        Path project = null;
        int port = parsePort(env.getOrDefault("RUNNER_UI_PORT", String.valueOf(DEFAULT_PORT)));
        boolean open = false;
        for (String arg : args) {
            if (arg.startsWith("--project=")) {
                project = Path.of(arg.substring("--project=".length()));
            } else if (arg.startsWith("--port=")) {
                port = parsePort(arg.substring("--port=".length()));
            } else if ("--open".equals(arg)) {
                open = true;
            } else {
                throw new IllegalArgumentException("Unknown option: " + arg + " (use --project=, --port=, --open)");
            }
        }
        Path root = (project != null ? project : detectProjectRoot(workingDir)).toAbsolutePath().normalize();
        if (!ProjectCatalog.isFrameworkProject(root)) {
            throw new IllegalArgumentException("Not the test framework root (no src/test/resources/testng): " + root
                    + ". Start from the project folder or pass --project=<dir>.");
        }
        return new AppSettings(root, root.resolve(DATA_DIR_NAME), port, open);
    }

    private static Path detectProjectRoot(Path workingDir) {
        Path dir = workingDir.toAbsolutePath().normalize();
        if (!ProjectCatalog.isFrameworkProject(dir) && dir.getParent() != null
                && ProjectCatalog.isFrameworkProject(dir.getParent())) {
            return dir.getParent();
        }
        return dir;
    }

    private static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value.trim());
            if (port < 1 || port > 65_535) {
                throw new IllegalArgumentException("Port out of range: " + value);
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid port: " + value, e);
        }
    }

    /** True when the data folder can be created (used for a clear startup error). */
    boolean dataDirWritable() {
        try {
            Files.createDirectories(dataDir);
            return Files.isWritable(dataDir);
        } catch (java.io.IOException e) {
            return false;
        }
    }
}
