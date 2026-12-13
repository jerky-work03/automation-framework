package com.automation.generic;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.automation.core.config.ConfigManager;

/**
 * Settings of the generic checks. Defaults live in {@code config/default.properties} and can be
 * overridden per site ({@code sites/<site>.properties}), with {@code -D} or with environment variables.
 */
public final class GenericConfig {

    public static final String URLS = "generic.urls";
    public static final String URLS_FILE = "generic.urls.file";
    public static final String SKIP = "generic.skip";
    public static final String HTTP_TIMEOUT = "generic.http.timeout";
    public static final String LOAD_MAX_MS = "generic.load.max.ms";
    public static final String LINKS_MAX = "generic.links.max";
    public static final String LINKS_THREADS = "generic.links.threads";
    public static final String LINKS_EXTERNAL = "generic.links.external";
    public static final String LINKS_IGNORE = "generic.links.ignore";
    public static final String LINKS_NOT_BROKEN_STATUSES = "generic.links.not.broken.statuses";
    public static final String CONSOLE_IGNORE = "generic.console.ignore";
    public static final String VIEWPORTS = "generic.viewports";
    public static final String A11Y_FAIL_IMPACTS = "generic.a11y.fail.impacts";
    public static final String SECURITY_REQUIRED_HEADERS = "generic.security.required.headers";

    private final ConfigManager config;

    private GenericConfig(ConfigManager config) {
        this.config = config;
    }

    public static GenericConfig load() {
        return new GenericConfig(ConfigManager.getInstance());
    }

    /** True when the check id (e.g. {@code GEN-05}) is listed in {@code generic.skip}. */
    public boolean isSkipped(String checkId) {
        return list(SKIP).stream().anyMatch(id -> id.equalsIgnoreCase(checkId));
    }

    public Duration httpTimeout() {
        return Duration.ofSeconds(config.getInt(HTTP_TIMEOUT, 10));
    }

    public long loadMaxMillis() {
        return config.getInt(LOAD_MAX_MS, 5000);
    }

    public int linksMax() {
        return config.getInt(LINKS_MAX, 100);
    }

    public int linksThreads() {
        return Math.max(1, config.getInt(LINKS_THREADS, 4));
    }

    public boolean linksIncludeExternal() {
        return config.getBoolean(LINKS_EXTERNAL, true);
    }

    public Optional<Pattern> linksIgnore() {
        return pattern(LINKS_IGNORE);
    }

    /** HTTP statuses >= 400 reported as notes instead of broken links (auth required, bot protection...). */
    public Set<Integer> linksNotBrokenStatuses() {
        try {
            return list(LINKS_NOT_BROKEN_STATUSES).stream().map(Integer::valueOf).collect(Collectors.toSet());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(LINKS_NOT_BROKEN_STATUSES + " must be a comma list of HTTP codes", e);
        }
    }

    public Optional<Pattern> consoleIgnore() {
        return pattern(CONSOLE_IGNORE);
    }

    /** Viewports as {@code [width, height]} pairs, from e.g. {@code 1920x1080,768x1024,375x812}. */
    public List<int[]> viewports() {
        return list(VIEWPORTS).stream().map(GenericConfig::parseViewport).toList();
    }

    public Set<String> a11yFailImpacts() {
        return list(A11Y_FAIL_IMPACTS).stream().map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    public List<String> securityRequiredHeaders() {
        return list(SECURITY_REQUIRED_HEADERS);
    }

    List<String> list(String key) {
        String value = config.get(key, "");
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private Optional<Pattern> pattern(String key) {
        String regex = config.get(key, "");
        return regex.isBlank() ? Optional.empty() : Optional.of(Pattern.compile(regex));
    }

    private static int[] parseViewport(String spec) {
        String[] parts = spec.toLowerCase(Locale.ROOT).split("x");
        try {
            if (parts.length == 2) {
                return new int[] {Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
            }
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Invalid viewport '" + spec + "' in " + VIEWPORTS
                    + ", expected WIDTHxHEIGHT", e);
        }
        throw new IllegalStateException("Invalid viewport '" + spec + "' in " + VIEWPORTS + ", expected WIDTHxHEIGHT");
    }
}
