package com.automation.runnerui;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Runs the GitHub CLI ({@code gh}) in the project folder, without a shell. It uses the login stored by
 * {@code gh auth login}: the dashboard never sees or stores a token.
 */
public class GhCli implements GitHubActions.Cli {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final Path executable;
    private final Path projectRoot;

    GhCli(Path executable, Path projectRoot) {
        this.executable = executable;
        this.projectRoot = projectRoot;
    }

    /** Empty when gh is not installed (not on the PATH). */
    public static Optional<GitHubActions.Cli> detect(Path projectRoot, Map<String, String> env) {
        String path = env.getOrDefault("PATH", env.getOrDefault("Path", ""));
        for (String dir : path.split(java.io.File.pathSeparator)) {
            for (String exe : List.of("gh.exe", "gh")) {
                // Absolute folders only: a gh lying in the current folder must never be started
                if (!dir.isBlank() && Path.of(dir.trim()).isAbsolute()
                        && Files.isRegularFile(Path.of(dir.trim(), exe))) {
                    return Optional.of(new GhCli(Path.of(dir.trim(), exe), projectRoot));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public GitHubActions.Output run(List<String> args) {
        List<String> cmd = new ArrayList<>(List.of(executable.toString()));
        cmd.addAll(args);
        ProcessBuilder builder = new ProcessBuilder(cmd).directory(projectRoot.toFile());
        builder.environment().putAll(Map.of("GH_PROMPT_DISABLED", "1", "NO_COLOR", "1",
                "GH_NO_UPDATE_NOTIFIER", "1"));
        try {
            Process process = builder.start();
            process.getOutputStream().close();
            CompletableFuture<String> out = readAsync(process.getInputStream());
            CompletableFuture<String> err = readAsync(process.getErrorStream());
            if (!process.waitFor(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new GitHubActions.GitHubException(
                        "GitHub không phản hồi sau " + TIMEOUT.toSeconds() + " giây");
            }
            return new GitHubActions.Output(process.exitValue(), out.join(), err.join());
        } catch (IOException e) {
            throw new GitHubActions.GitHubException("Không chạy được gh: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GitHubActions.GitHubException("Bị ngắt khi đang gọi GitHub");
        }
    }

    private static CompletableFuture<String> readAsync(InputStream stream) {
        return CompletableFuture.supplyAsync(() -> {
            try (stream) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
