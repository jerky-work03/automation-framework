package com.automation.generic;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Resolves the URLs the generic checks run against, first match wins.
 * <ol>
 *   <li>{@code generic.urls} — comma separated: {@code -Dgeneric.urls=https://a.com,https://b.com}</li>
 *   <li>{@code generic.urls.file} — file path (filesystem or classpath), one URL per line, {@code #} comments</li>
 *   <li>{@code base.url} of the current site</li>
 * </ol>
 */
public final class GenericUrls {

    private GenericUrls() {
    }

    public static List<String> resolve() {
        ConfigManager config = ConfigManager.getInstance();
        Set<String> urls = new LinkedHashSet<>();

        String inline = config.get(GenericConfig.URLS, "");
        String file = config.get(GenericConfig.URLS_FILE, "");
        if (!inline.isBlank()) {
            for (String url : inline.split(",")) {
                addIfPresent(urls, url);
            }
        } else if (!file.isBlank()) {
            readFile(file).forEach(line -> addIfPresent(urls, line));
        } else {
            addIfPresent(urls, config.get(ConfigKeys.BASE_URL, ""));
        }

        if (urls.isEmpty()) {
            throw new IllegalStateException("No URL to check. Pass -D" + GenericConfig.URLS + "=https://example.com, "
                    + "-D" + GenericConfig.URLS_FILE + "=path/to/urls.txt or set base.url for the site.");
        }
        urls.forEach(GenericUrls::validate);
        return List.copyOf(urls);
    }

    private static void addIfPresent(Set<String> urls, String raw) {
        String url = raw.trim();
        if (!url.isEmpty() && !url.startsWith("#")) {
            urls.add(url);
        }
    }

    private static void validate(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((!scheme.equals("http") && !scheme.equals("https")) || uri.getHost() == null) {
                throw new IllegalStateException("Generic check URL must be absolute http(s): " + url);
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Invalid generic check URL: " + url, e);
        }
    }

    private static List<String> readFile(String location) {
        Path path = Paths.get(location);
        try {
            if (Files.isRegularFile(path)) {
                return Files.readAllLines(path, StandardCharsets.UTF_8);
            }
            try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(location)) {
                if (in == null) {
                    throw new IllegalStateException("URL file not found (filesystem or classpath): " + location);
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    return reader.lines().toList();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read URL file " + location, e);
        }
    }
}
