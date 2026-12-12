package com.automation.generic;

import java.net.URI;
import java.util.UUID;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

/**
 * GEN-10: the site has a favicon, and an unknown URL returns a real 404 (not a "soft 404" with HTTP 200).
 * Split in two methods so the 404 part can run without a browser.
 */
public final class FaviconAndNotFoundChecker {

    private static final String FIND_ICON = String.join("\n",
            "const l = document.querySelector('link[rel~=\"icon\" i]');",
            "return l ? l.href : null;");

    private FaviconAndNotFoundChecker() {
    }

    /** GEN-10a. The page must already be open in {@code driver}. */
    public static CheckResult checkFavicon(WebDriver driver, HttpProbe probe) {
        CheckResult result = CheckResult.of("GEN-10a", "Favicon is present and loads");
        Object declared = ((JavascriptExecutor) driver).executeScript(FIND_ICON);
        String iconUrl;
        if (declared != null && !declared.toString().isBlank()) {
            iconUrl = declared.toString();
            result.note("Declared icon: %s", abbreviate(iconUrl));
        } else {
            iconUrl = origin(driver.getCurrentUrl()) + "/favicon.ico";
            result.note("No <link rel=\"icon\">, trying default %s", iconUrl);
        }
        if (iconUrl.startsWith("data:")) {
            return result.note("Icon is an inline data: URI");
        }

        HttpProbe.Response response = probe.get(iconUrl);
        if (response.hasError()) {
            result.problem("Favicon %s -> no response (%s)", iconUrl, response.error());
        } else if (response.status() != 200) {
            result.problem("Favicon %s -> HTTP %d", iconUrl, response.status());
        } else {
            result.note("Favicon HTTP 200, content-type '%s'", response.contentType());
        }
        return result;
    }

    /** GEN-10b. Requests a random path on the same origin and expects 404 or 410. */
    public static CheckResult checkNotFoundPage(String url, HttpProbe probe) {
        CheckResult result = CheckResult.of("GEN-10b", "Unknown URL returns HTTP 404");
        String missing = origin(url) + "/automation-404-check-" + UUID.randomUUID().toString().substring(0, 8);
        HttpProbe.Response response = probe.get(missing);
        if (response.hasError()) {
            return result.problem("Request to %s failed: %s", missing, response.error());
        }
        int status = response.status();
        if (status == 404 || status == 410) {
            result.note("%s -> HTTP %d", missing, status);
        } else if (status >= 200 && status < 300) {
            result.problem("Soft 404: %s returned HTTP %d (final URL %s)", missing, status, response.finalUrl());
        } else {
            result.problem("%s returned HTTP %d (expected 404)", missing, status);
        }
        return result;
    }

    static String origin(String url) {
        URI uri = URI.create(url);
        return uri.getScheme() + "://" + uri.getRawAuthority();
    }

    private static String abbreviate(String value) {
        return value.length() > 120 ? value.substring(0, 117) + "..." : value;
    }
}
