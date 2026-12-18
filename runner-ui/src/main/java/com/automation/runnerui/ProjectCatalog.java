package com.automation.runnerui;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * What can be run, read from the test framework folders on every call (a new site or suite shows up
 * without restarting the dashboard).
 */
public class ProjectCatalog {

    public static final List<String> BROWSERS = List.of("chrome", "firefox", "edge");

    /** Short descriptions shown in the suite dropdown; unknown suites just show their name. */
    private static final Map<String, String> SUITE_DESCRIPTIONS = Map.of(
            "smoke", "Nhanh, các luồng chính",
            "regression", "Đầy đủ",
            "cross-browser", "Smoke trên Chrome + Firefox + Edge",
            "generic", "10 kiểm tra chung cho URL bất kỳ",
            "framework", "Self-test của framework",
            "visual", "So sánh ảnh chụp màn hình với ảnh chuẩn");

    private static final String LOCAL_SUFFIX = ".local.properties";

    private final Path root;

    public ProjectCatalog(Path root) {
        this.root = root;
    }

    public static boolean isFrameworkProject(Path dir) {
        return Files.isDirectory(dir.resolve("src/test/resources/testng"));
    }

    public Path root() {
        return root;
    }

    /** Sites: one per {@code sites/<site>.properties}, with its base URL and available environments. */
    public List<Site> sites() {
        Path dir = root.resolve("src/test/resources/sites");
        List<String> names = fileNames(dir, ".properties").stream()
                .filter(n -> !n.endsWith(LOCAL_SUFFIX))
                .map(n -> n.substring(0, n.length() - ".properties".length()))
                .toList();
        TreeSet<String> siteNames = new TreeSet<>();
        for (String name : names) {
            if (names.stream().noneMatch(other -> !other.equals(name) && name.startsWith(other + "-"))) {
                siteNames.add(name);
            }
        }
        String defaultEnv = defaultEnv();
        List<Site> sites = new ArrayList<>();
        for (String site : siteNames) {
            TreeSet<String> envs = new TreeSet<>();
            envs.add(defaultEnv);
            names.stream()
                    .filter(n -> n.startsWith(site + "-"))
                    .map(n -> n.substring(site.length() + 1))
                    .forEach(envs::add);
            String baseUrl = load(dir.resolve(site + ".properties")).getProperty("base.url", "");
            sites.add(new Site(site, baseUrl, List.copyOf(envs)));
        }
        return sites;
    }

    /** Suites: one per {@code testng/<suite>.xml}, the usual ones first. */
    public List<Suite> suites() {
        List<String> order = List.of("smoke", "regression", "cross-browser", "visual", "generic", "framework");
        TreeMap<Integer, List<Suite>> sorted = new TreeMap<>();
        for (String file : fileNames(root.resolve("src/test/resources/testng"), ".xml")) {
            String name = file.substring(0, file.length() - ".xml".length());
            int rank = order.contains(name) ? order.indexOf(name) : order.size();
            sorted.computeIfAbsent(rank, k -> new ArrayList<>())
                    .add(new Suite(name, SUITE_DESCRIPTIONS.getOrDefault(name, "")));
        }
        return sorted.values().stream().flatMap(List::stream).toList();
    }

    /** Phones / tablets of the framework's config/devices.properties ({@code <id>.name=...}). */
    public List<Device> devices() {
        Properties props = load(root.resolve("src/main/resources/config/devices.properties"));
        return new TreeSet<>(props.stringPropertyNames()).stream()
                .filter(key -> key.endsWith(".name"))
                .map(key -> new Device(key.substring(0, key.length() - ".name".length()), props.getProperty(key)))
                .toList();
    }

    public boolean hasDevice(String id) {
        return devices().stream().anyMatch(d -> d.id().equals(id));
    }

    public String defaultEnv() {
        return load(root.resolve("src/main/resources/config/default.properties")).getProperty("env", "staging").trim();
    }

    public boolean hasSite(String site) {
        return sites().stream().anyMatch(s -> s.name().equals(site));
    }

    public boolean hasSuite(String suite) {
        return suites().stream().anyMatch(s -> s.name().equals(suite));
    }

    public boolean hasEnv(String site, String env) {
        return sites().stream().filter(s -> s.name().equals(site)).anyMatch(s -> s.envs().contains(env));
    }

    private static List<String> fileNames(Path dir, String extension) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(extension))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot list " + dir, e);
        }
    }

    private static Properties load(Path file) {
        Properties props = new Properties();
        if (Files.isRegularFile(file)) {
            // InputStreamReader replaces bad bytes instead of failing on a non-UTF-8 file
            try (Reader reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + file, e);
            }
        }
        return props;
    }

    public record Site(String name, String baseUrl, List<String> envs) {
    }

    public record Suite(String name, String description) {
    }

    public record Device(String id, String name) {
    }
}
