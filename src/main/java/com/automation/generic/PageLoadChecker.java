package com.automation.generic;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

/** GEN-01 (page loads with HTTP 200 and a title) and GEN-02 (load time under threshold). */
public final class PageLoadChecker {

    /** Navigation Timing Level 2 with Level 1 fallback; returns 0 until the load event has finished. */
    private static final String LOAD_TIMING_SCRIPT = String.join("\n",
            "const n = performance.getEntriesByType('navigation')[0];",
            "if (n) { return n.loadEventEnd > 0",
            "  ? [Math.round(n.loadEventEnd), Math.round(n.domContentLoadedEventEnd), Math.round(n.responseStart)]",
            "  : null; }",
            "const t = performance.timing;",
            "return t.loadEventEnd > 0 ? [t.loadEventEnd - t.navigationStart,",
            "  t.domContentLoadedEventEnd - t.navigationStart, t.responseStart - t.navigationStart] : null;");

    private PageLoadChecker() {
    }

    /** GEN-01. The page must already be open in {@code driver}. */
    public static CheckResult checkAvailability(WebDriver driver, String url, HttpProbe probe) {
        CheckResult result = CheckResult.of("GEN-01", "Page loads (HTTP 200, non-empty <title>)");
        HttpProbe.Response response = probe.get(url);
        if (response.hasError()) {
            result.problem("HTTP request failed: %s", response.error());
        } else if (response.status() != 200) {
            result.problem("HTTP status %d (expected 200) for %s", response.status(), response.finalUrl());
        } else {
            result.note("HTTP 200 from %s", response.finalUrl());
        }
        if (!response.hasError() && !response.finalUrl().equals(url)) {
            result.note("Redirected: %s -> %s", url, response.finalUrl());
        }

        String title = driver.getTitle();
        if (title == null || title.isBlank()) {
            result.problem("<title> is empty");
        } else {
            result.note("Title: '%s'", title.trim());
        }
        return result;
    }

    /** GEN-02. Measures the navigation that opened the current page. */
    public static CheckResult checkLoadTime(WebDriver driver, long maxMillis, Duration waitForLoad) {
        CheckResult result = CheckResult.of("GEN-02", "Page load time under " + maxMillis + " ms");
        Object timing;
        try {
            timing = new WebDriverWait(driver, waitForLoad)
                    .until(d -> ((JavascriptExecutor) d).executeScript(LOAD_TIMING_SCRIPT));
        } catch (TimeoutException e) {
            return result.problem("Load event did not finish within %d s", waitForLoad.toSeconds());
        }
        List<?> values = (List<?>) timing;
        long load = ((Number) values.get(0)).longValue();
        long domContentLoaded = ((Number) values.get(1)).longValue();
        long firstByte = ((Number) values.get(2)).longValue();

        result.note("Time to first byte: %d ms", firstByte);
        result.note("DOMContentLoaded: %d ms", domContentLoaded);
        result.note("Load event end: %d ms", load);
        if (load > maxMillis) {
            result.problem("Page loaded in %d ms (limit %d ms)", load, maxMillis);
        }
        return result;
    }
}
