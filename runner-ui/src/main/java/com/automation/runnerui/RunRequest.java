package com.automation.runnerui;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What the user picked in the form. Every value is checked against the project catalog / a strict pattern
 * before it becomes a Maven argument; the process is started without a shell, so nothing is interpreted.
 */
public record RunRequest(String site, String suite, String browser, String env, boolean headless,
                         boolean grid, String gridUrl, String genericUrls, String device) {

    /** Desktop run (no device emulation). */
    public RunRequest(String site, String suite, String browser, String env, boolean headless, boolean grid,
                      String gridUrl, String genericUrls) {
        this(site, suite, browser, env, headless, grid, gridUrl, genericUrls, "");
    }

    public static final String DEFAULT_GRID_URL = "http://localhost:4444";
    static final int MAX_GENERIC_URLS = 20;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,50}");
    private static final Pattern URL_CHARS = Pattern.compile("[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+;=%-]{1,500}");

    /** Fills defaults for optional fields so the rest of the code never sees null. */
    public RunRequest normalized() {
        return new RunRequest(trim(site), trim(suite), trim(browser).toLowerCase(Locale.ROOT), trim(env),
                headless, grid, trim(gridUrl).isEmpty() ? DEFAULT_GRID_URL : trim(gridUrl), trim(genericUrls),
                trim(device));
    }

    /** Validation errors in Vietnamese for the UI; empty = valid. Call on a {@link #normalized()} request. */
    public List<String> validate(ProjectCatalog catalog) {
        List<String> errors = new ArrayList<>();
        boolean siteNeeded = !"generic".equals(suite) && !"framework".equals(suite);
        if (!NAME.matcher(site).matches() || (siteNeeded && !catalog.hasSite(site))) {
            errors.add("Site không hợp lệ: '" + site + "'");
        }
        if (!NAME.matcher(suite).matches() || !catalog.hasSuite(suite)) {
            errors.add("Suite không hợp lệ: '" + suite + "'");
        }
        if (!isCrossBrowser() && !ProjectCatalog.BROWSERS.contains(browser)) {
            errors.add("Trình duyệt không hợp lệ: '" + browser + "'");
        }
        if (!NAME.matcher(env).matches() || (catalog.hasSite(site) && !catalog.hasEnv(site, env))) {
            errors.add("Môi trường không hợp lệ: '" + env + "'");
        }
        if (!device.isEmpty()) {
            if (!NAME.matcher(device).matches() || !catalog.hasDevice(device)) {
                errors.add("Thiết bị không hợp lệ: '" + device + "'");
            } else if (isCrossBrowser() || "firefox".equals(browser)) {
                errors.add("Giả lập điện thoại chỉ chạy trên Chrome hoặc Edge");
            }
        }
        if (grid && !isHttpUrl(gridUrl)) {
            errors.add("Grid URL phải là http(s)://...: '" + gridUrl + "'");
        }
        if (!genericUrls.isEmpty()) {
            if (!"generic".equals(suite)) {
                errors.add("Chỉ nhập URL khi chạy suite 'generic'");
            }
            List<String> urls = genericUrlList();
            if (urls.size() > MAX_GENERIC_URLS) {
                errors.add("Tối đa " + MAX_GENERIC_URLS + " URL mỗi lần chạy");
            }
            urls.stream().filter(u -> !isHttpUrl(u)).forEach(u -> errors.add("URL không hợp lệ: '" + u + "'"));
        }
        return errors;
    }

    /** cross-browser sets the browser per test in its XML: -Dbrowser would override all of them. */
    public boolean isCrossBrowser() {
        return "cross-browser".equals(suite);
    }

    /** URLs typed one per line or comma-separated. */
    public List<String> genericUrlList() {
        return Arrays.stream(genericUrls.split("[,\\s]+")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    static boolean isHttpUrl(String value) {
        if (value == null || !URL_CHARS.matcher(value).matches()) {
            return false;
        }
        try {
            URI uri = new URI(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
