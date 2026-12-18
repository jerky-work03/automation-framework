package com.automation.runnerui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates the starting files of a new site: config + one page object / API client + one smoke test that runs
 * right away. Never overwrites: a site whose config, package or test data already exists is refused.
 */
public class SiteScaffolder {

    private static final Logger LOG = LoggerFactory.getLogger(SiteScaffolder.class);
    private static final String CONFIG_DIR = "src/test/resources/sites/";
    private static final String CODE_DIR = "src/test/java/com/automation/sites/";
    private static final String DATA_DIR = "src/test/resources/testdata/";

    private final Path root;

    public SiteScaffolder(Path root) {
        this.root = root;
    }

    /**
     * Writes the files of a validated request.
     *
     * @return created files, relative to the project, with forward slashes
     * @throws SiteExistsException when any part of the site is already there
     */
    public synchronized List<String> create(SiteRequest request) {
        String site = request.name();
        for (String path : List.of(CONFIG_DIR + site + ".properties", CODE_DIR + site, DATA_DIR + site)) {
            if (Files.exists(root.resolve(path))) {
                throw new SiteExistsException(path);
            }
        }
        Map<String, String> files = files(request);
        Deque<Path> created = new ArrayDeque<>();
        try {
            for (Map.Entry<String, String> file : files.entrySet()) {
                Path target = root.resolve(file.getKey());
                createFolders(target.getParent(), created);
                Files.writeString(target, file.getValue(), StandardOpenOption.CREATE_NEW);
                created.push(target);
            }
        } catch (IOException e) {
            rollBack(created);
            throw new IllegalStateException("Cannot create site " + site, e);
        }
        LOG.info("Created site '{}': {}", site, files.keySet());
        return List.copyOf(files.keySet());
    }

    private static Map<String, String> files(SiteRequest request) {
        String code = CODE_DIR + request.name();
        Map<String, String> files = new LinkedHashMap<>();
        files.put(CONFIG_DIR + request.name() + ".properties", fill(SiteTemplates.CONFIG, request));
        if (SiteRequest.API.equals(request.type())) {
            files.put(code + "/api/HealthApi.java", fill(SiteTemplates.API_CLIENT, request));
            files.put(code + "/tests/HealthApiTest.java", fill(SiteTemplates.API_TEST, request));
        } else {
            files.put(code + "/pages/HomePage.java", fill(SiteTemplates.PAGE, request));
            files.put(code + "/tests/HomePageTest.java", fill(SiteTemplates.PAGE_TEST, request));
        }
        return files;
    }

    private static String fill(String template, SiteRequest request) {
        return template.replace("{{site}}", request.name()).replace("{{baseUrl}}", request.baseUrl());
    }

    /** Like {@link Files#createDirectories}, but remembers which folders are new. */
    private static void createFolders(Path dir, Deque<Path> created) throws IOException {
        if (Files.isDirectory(dir)) {
            return;
        }
        createFolders(dir.getParent(), created);
        Files.createDirectory(dir);
        created.push(dir);
    }

    /** Removes only what this call created, newest first. */
    private static void rollBack(Deque<Path> created) {
        for (Path path : created) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                LOG.warn("Cannot remove {}: {}", path, e.getMessage());
            }
        }
    }

    /** Part of the site is already in the project. */
    public static class SiteExistsException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final String path;

        SiteExistsException(String path) {
            super("Already exists: " + path);
            this.path = path;
        }

        public String path() {
            return path;
        }
    }
}
