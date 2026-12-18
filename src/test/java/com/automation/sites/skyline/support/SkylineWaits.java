package com.automation.sites.skyline.support;

import java.time.Duration;
import java.util.function.Function;

import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.automation.core.config.ConfigManager;
import com.automation.core.driver.DriverManager;
import com.automation.core.waits.WaitUtils;

/**
 * Skyline re-renders on every data load (React), so waits retry when an element is replaced mid-check.
 * They wait up to {@code skyline.data.timeout} seconds: the data comes live from Open-Meteo.
 */
public final class SkylineWaits {

    private SkylineWaits() {
    }

    public static Duration timeout() {
        int seconds = ConfigManager.getInstance().getInt("skyline.data.timeout", 0);
        return seconds > 0 ? Duration.ofSeconds(seconds) : WaitUtils.defaultTimeout();
    }

    public static void until(Function<WebDriver, Boolean> condition) {
        new WebDriverWait(DriverManager.getDriver(), timeout())
                .ignoring(StaleElementReferenceException.class)
                .until(condition);
    }
}
