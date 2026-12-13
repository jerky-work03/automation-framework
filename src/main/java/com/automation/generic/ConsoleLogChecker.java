package com.automation.generic;

import java.util.Locale;
import java.util.Optional;
import java.util.logging.Level;
import java.util.regex.Pattern;

import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.logging.LogEntries;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;

/**
 * GEN-05: no SEVERE entries (JavaScript errors, failed resource loads) in the browser console.
 * Supported on Chrome and Edge (DriverFactory enables the browser log); skipped on other browsers.
 * Reading the log clears it, so call this once per page load.
 */
public final class ConsoleLogChecker {

    private ConsoleLogChecker() {
    }

    public static CheckResult check(WebDriver driver, Optional<Pattern> ignore) {
        CheckResult result = CheckResult.of("GEN-05", "No JavaScript errors in the console");
        String browser = driver instanceof HasCapabilities caps
                ? caps.getCapabilities().getBrowserName().toLowerCase(Locale.ROOT) : "";
        if (!browser.contains("chrome") && !browser.contains("edge")) {
            return result.skip("Console log is only readable on Chrome/Edge (current: " + browser + ")");
        }

        LogEntries entries;
        try {
            entries = driver.manage().logs().get(LogType.BROWSER);
        } catch (WebDriverException e) {
            return result.skip("Browser console log is not available: " + e.getMessage());
        }

        int warnings = 0;
        for (LogEntry entry : entries) {
            if (entry.getLevel().intValue() >= Level.SEVERE.intValue()) {
                String message = entry.getMessage();
                if (ignore.isPresent() && ignore.get().matcher(message).find()) {
                    result.note("Ignored (generic.console.ignore): %s", message);
                } else {
                    result.problem("%s", message);
                }
            } else if (entry.getLevel().intValue() >= Level.WARNING.intValue()) {
                warnings++;
            }
        }
        if (warnings > 0) {
            result.note("%d console warning(s) (not counted as errors)", warnings);
        }
        return result;
    }
}
