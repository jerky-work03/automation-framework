package com.automation.core.waits;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.DriverManager;

/** Explicit waits only. Never use Thread.sleep or implicit waits (see TEAM_RULES.md). */
public final class WaitUtils {

    private WaitUtils() {
    }

    public static Duration defaultTimeout() {
        return Duration.ofSeconds(ConfigManager.getInstance().getInt(ConfigKeys.TIMEOUT_EXPLICIT, 10));
    }

    private static WebDriverWait waiter(Duration timeout) {
        return new WebDriverWait(DriverManager.getDriver(), timeout);
    }

    public static WebElement visible(By locator) {
        return visible(locator, defaultTimeout());
    }

    public static WebElement visible(By locator, Duration timeout) {
        return waiter(timeout).until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    public static WebElement clickable(By locator) {
        return waiter(defaultTimeout()).until(ExpectedConditions.elementToBeClickable(locator));
    }

    public static WebElement present(By locator) {
        return waiter(defaultTimeout()).until(ExpectedConditions.presenceOfElementLocated(locator));
    }

    public static List<WebElement> allVisible(By locator) {
        return waiter(defaultTimeout()).until(ExpectedConditions.visibilityOfAllElementsLocatedBy(locator));
    }

    public static boolean invisible(By locator) {
        return waiter(defaultTimeout()).until(ExpectedConditions.invisibilityOfElementLocated(locator));
    }

    public static boolean urlContains(String fragment) {
        return waiter(defaultTimeout()).until(ExpectedConditions.urlContains(fragment));
    }

    /**
     * Waits until the DOM is parsed ({@code readyState} interactive or complete). Matches the default
     * {@code eager} page load strategy: page objects then wait for the elements they need.
     */
    public static void domReady() {
        waiter(defaultTimeout()).until((WebDriver d) -> {
            Object state = ((JavascriptExecutor) d).executeScript("return document.readyState");
            return "interactive".equals(state) || "complete".equals(state);
        });
    }

    /** Waits for the full load event (all images, scripts, fonts) - for checks that measure the whole page. */
    public static void fullyLoaded(Duration timeout) {
        waiter(timeout).until((WebDriver d) ->
                "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
    }
}
