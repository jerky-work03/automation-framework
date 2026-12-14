package com.automation.runnerui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Starts Maven the same way the {@code mvn} script does (java + plexus-classworlds launcher), but without
 * {@code cmd.exe} / {@code sh}: on Windows, arguments passed to a .cmd file are parsed by cmd and could
 * be abused; here each argument goes straight to the JVM.
 */
public class MavenLauncher implements CommandFactory {

    private final Path javaExecutable;
    private final Path mavenHome;
    private final Path projectRoot;
    private final Path classworldsJar;

    public MavenLauncher(Path javaExecutable, Path mavenHome, Path projectRoot) {
        this.javaExecutable = javaExecutable;
        this.mavenHome = mavenHome;
        this.projectRoot = projectRoot;
        this.classworldsJar = findClassworldsJar(mavenHome);
    }

    /** Uses the JVM running the dashboard and the Maven found by {@link #findMavenHome}. */
    public static MavenLauncher detect(Path projectRoot, Map<String, String> env) {
        Path java = Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java");
        Path maven = findMavenHome(env).orElseThrow(() -> new IllegalStateException(
                "Maven not found: set MAVEN_HOME or put mvn on the PATH"));
        return new MavenLauncher(java, maven, projectRoot);
    }

    @Override
    public List<String> command(List<String> mavenArgs) {
        List<String> cmd = new ArrayList<>(List.of(
                javaExecutable.toString(),
                "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8",
                "-classpath", classworldsJar.toString(),
                "-Dclassworlds.conf=" + mavenHome.resolve("bin/m2.conf"),
                "-Dmaven.home=" + mavenHome,
                "-Dlibrary.jansi.path=" + mavenHome.resolve("lib/jansi-native"),
                "-Dmaven.multiModuleProjectDirectory=" + projectRoot,
                "org.codehaus.plexus.classworlds.launcher.Launcher"));
        cmd.addAll(mavenArgs);
        return cmd;
    }

    public Path mavenHome() {
        return mavenHome;
    }

    /** MAVEN_HOME, then M2_HOME, then the folder above the {@code mvn} found on the PATH. */
    static Optional<Path> findMavenHome(Map<String, String> env) {
        for (String key : List.of("MAVEN_HOME", "M2_HOME")) {
            String value = env.get(key);
            if (value != null && !value.isBlank() && isMavenHome(Path.of(value))) {
                return Optional.of(Path.of(value));
            }
        }
        String path = env.getOrDefault("PATH", env.getOrDefault("Path", ""));
        for (String dir : path.split(java.io.File.pathSeparator)) {
            if (dir.isBlank()) {
                continue;
            }
            for (String exe : List.of("mvn", "mvn.cmd")) {
                Path candidate = Path.of(dir.trim(), exe);
                if (Files.isRegularFile(candidate)) {
                    try {
                        Path home = candidate.toRealPath().getParent().getParent();
                        if (home != null && isMavenHome(home)) {
                            return Optional.of(home);
                        }
                    } catch (IOException e) {
                        // broken link on the PATH: try the next entry
                    }
                }
            }
        }
        return Optional.empty();
    }

    static boolean isMavenHome(Path dir) {
        return Files.isRegularFile(dir.resolve("bin/m2.conf")) && Files.isDirectory(dir.resolve("boot"));
    }

    private static Path findClassworldsJar(Path mavenHome) {
        try (Stream<Path> files = Files.list(mavenHome.resolve("boot"))) {
            return files.filter(p -> p.getFileName().toString().startsWith("plexus-classworlds-"))
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No plexus-classworlds jar in " + mavenHome));
        } catch (IOException e) {
            throw new IllegalStateException("Not a Maven installation: " + mavenHome, e);
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
    }
}
