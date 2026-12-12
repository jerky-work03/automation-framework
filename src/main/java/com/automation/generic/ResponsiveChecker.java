package com.automation.generic;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.automation.core.reporting.AllureAttachments;

/**
 * GEN-07: no horizontal scrollbar at each configured viewport (default 1920 / 768 / 375 px).
 * <ul>
 *   <li>Chrome/Edge (local): exact device emulation via CDP, mobile mode below 768 px.</li>
 *   <li>Other browsers / Grid: window resize, corrected for browser chrome. Desktop windows usually
 *       cannot shrink below ~500 px; the width actually tested is reported in the notes.</li>
 * </ul>
 * The page is reloaded at each size so layouts computed on load are measured too.
 * A screenshot per viewport is attached to the report.
 */
public final class ResponsiveChecker {

    private static final int TOLERANCE_PX = 1;
    private static final int MOBILE_BREAKPOINT = 768;

    private static final String MEASURE = String.join("\n",
            "const de = document.documentElement;",
            "const cw = de.clientWidth;",
            "const offenders = [];",
            "if (de.scrollWidth > cw + 1 && document.body) {",
            "  for (const el of document.body.querySelectorAll('*')) {",
            "    const r = el.getBoundingClientRect();",
            "    if (r.width > 0 && r.right > cw + 1) {",
            "      const cls = typeof el.className === 'string' && el.className.trim()",
            "        ? '.' + el.className.trim().split(/\\s+/).slice(0, 2).join('.') : '';",
            "      offenders.push(el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') + cls",
            "        + ' (right edge ' + Math.round(r.right) + 'px)');",
            "      if (offenders.length >= 5) { break; }",
            "    }",
            "  }",
            "}",
            "return { scrollWidth: de.scrollWidth, clientWidth: cw, innerWidth: window.innerWidth,",
            "         offenders: offenders };");

    private ResponsiveChecker() {
    }

    public static CheckResult check(WebDriver driver, List<int[]> viewports, Duration waitForLoad) {
        CheckResult result = CheckResult.of("GEN-07", "No horizontal scroll at responsive viewports");
        JavascriptExecutor js = (JavascriptExecutor) driver;
        try {
            for (int[] viewport : viewports) {
                int width = viewport[0];
                int height = viewport[1];
                applyViewport(driver, width, height);
                driver.navigate().refresh();
                new WebDriverWait(driver, waitForLoad).until(
                        d -> "complete".equals(js.executeScript("return document.readyState")));

                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) js.executeScript(MEASURE);
                long scrollWidth = ((Number) m.get("scrollWidth")).longValue();
                long clientWidth = ((Number) m.get("clientWidth")).longValue();
                long innerWidth = ((Number) m.get("innerWidth")).longValue();

                if (Math.abs(innerWidth - width) > 20) {
                    result.note("%dpx: browser could not apply this width exactly, tested at %dpx", width,
                            innerWidth);
                }
                if (scrollWidth > clientWidth + TOLERANCE_PX) {
                    result.problem("%dpx: horizontal scroll - content is %dpx wide, viewport %dpx. Widest: %s",
                            width, scrollWidth, clientWidth, m.get("offenders"));
                } else {
                    result.note("%dx%d: OK (content %dpx, viewport %dpx)", width, height, scrollWidth, clientWidth);
                }
                AllureAttachments.screenshot(driver, "Viewport " + width + "x" + height);
            }
        } finally {
            resetViewport(driver);
        }
        return result;
    }

    private static void applyViewport(WebDriver driver, int width, int height) {
        if (driver instanceof ChromiumDriver chromium) {
            chromium.executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of(
                    "width", width, "height", height, "deviceScaleFactor", 1, "mobile", width < MOBILE_BREAKPOINT));
            return;
        }
        driver.manage().window().setSize(new Dimension(width, height));
        long inner = ((Number) ((JavascriptExecutor) driver).executeScript("return window.innerWidth;")).longValue();
        long chromeWidth = width - inner;
        if (chromeWidth > 0) {
            driver.manage().window().setSize(new Dimension((int) (width + chromeWidth), height));
        }
    }

    private static void resetViewport(WebDriver driver) {
        if (driver instanceof ChromiumDriver chromium) {
            chromium.executeCdpCommand("Emulation.clearDeviceMetricsOverride", Map.of());
        }
    }
}
