package com.automation.generic;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * GEN-04: no image failed to load. Scrolls to the bottom first so lazy images start loading,
 * then reports images that finished loading with {@code naturalWidth == 0}. Each candidate is
 * confirmed over HTTP to avoid false positives (e.g. SVGs without intrinsic size).
 */
public final class ImageChecker {

    private static final String ALL_COMPLETE = "return Array.from(document.images).every(i => i.complete);";
    private static final String BROKEN_CANDIDATES = String.join("\n",
            "return Array.from(document.images)",
            "  .filter(i => i.complete && (i.currentSrc || i.getAttribute('src')) && i.naturalWidth === 0)",
            "  .map(i => i.currentSrc || i.src);");
    private static final String IMAGE_COUNT = "return document.images.length;";

    private ImageChecker() {
    }

    public static CheckResult check(WebDriver driver, HttpProbe probe, Duration waitForImages) {
        CheckResult result = CheckResult.of("GEN-04", "No broken images");
        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript("window.scrollTo(0, document.body ? document.body.scrollHeight : 0);");
        try {
            new WebDriverWait(driver, waitForImages).until(d -> Boolean.TRUE.equals(js.executeScript(ALL_COMPLETE)));
        } catch (TimeoutException e) {
            result.note("Some images were still loading after %d s; only finished images were checked",
                    waitForImages.toSeconds());
        }
        js.executeScript("window.scrollTo(0, 0);");

        long total = ((Number) js.executeScript(IMAGE_COUNT)).longValue();
        @SuppressWarnings("unchecked")
        List<Object> candidates = (List<Object>) js.executeScript(BROKEN_CANDIDATES);

        for (Object item : candidates) {
            String src = String.valueOf(item);
            if (src.startsWith("data:")) {
                result.problem("Inline data: image could not be decoded (%s...)",
                        src.substring(0, Math.min(40, src.length())));
                continue;
            }
            HttpProbe.Response response = probe.get(src);
            if (response.hasError()) {
                result.problem("%s -> no response (%s)", src, response.error());
            } else if (response.status() >= 400) {
                result.problem("%s -> HTTP %d", src, response.status());
            } else if (response.contentType().toLowerCase(Locale.ROOT).contains("svg")) {
                result.note("%s is an SVG without intrinsic size (not counted as broken)", src);
            } else {
                result.problem("%s -> HTTP %d but the browser could not render it (content-type '%s')",
                        src, response.status(), response.contentType());
            }
        }
        result.note("Images on page: %d", total);
        return result;
    }
}
