package com.automation.core.actions;

import java.time.Duration;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

import com.automation.core.driver.DriverManager;
import com.automation.core.waits.WaitUtils;

import io.qameta.allure.Allure;
import io.qameta.allure.Step;

/**
 * Element interactions with built-in waits and logging.
 * Page objects must interact with elements through this class only.
 */
public class WebActions {

    private static final Logger LOG = LogManager.getLogger(WebActions.class);
    private static final int STALE_RETRIES = 2;

    protected WebDriver driver() {
        return DriverManager.getDriver();
    }

    @Step("Open {url}")
    public void open(String url) {
        LOG.info("Open URL: {}", url);
        driver().get(url);
        WaitUtils.domReady();
    }

    @Step("Click {locator}")
    public void click(By locator) {
        LOG.info("Click: {}", locator);
        retryOnStale(() -> WaitUtils.clickable(locator).click());
    }

    @Step("Type '{text}' into {locator}")
    public void type(By locator, String text) {
        LOG.info("Type into {}: '{}'", locator, text);
        retryOnStale(() -> {
            WebElement element = WaitUtils.visible(locator);
            element.clear();
            element.sendKeys(text);
        });
    }

    /**
     * Same as {@link #type} but the value never reaches logs or Allure results.
     * Deliberately NOT annotated with {@code @Step}: Allure stores every step parameter in the result
     * JSON in plain text (even with {@code Parameter.Mode.MASKED}, which only hides it in the UI).
     */
    public void typeSecret(By locator, String secret) {
        LOG.info("Type secret into {}: '******'", locator);
        Allure.step("Type secret into " + locator, () -> retryOnStale(() -> {
            WebElement element = WaitUtils.visible(locator);
            element.clear();
            element.sendKeys(secret);
        }));
    }

    public String getText(By locator) {
        String text = WaitUtils.visible(locator).getText().trim();
        LOG.debug("Text of {}: '{}'", locator, text);
        return text;
    }

    public String getAttribute(By locator, String attribute) {
        return WaitUtils.present(locator).getDomAttribute(attribute);
    }

    public List<String> getTexts(By locator) {
        return WaitUtils.allVisible(locator).stream().map(e -> e.getText().trim()).toList();
    }

    public int count(By locator) {
        return driver().findElements(locator).size();
    }

    @Step("Select '{text}' in {locator}")
    public void selectByVisibleText(By locator, String text) {
        LOG.info("Select '{}' in {}", text, locator);
        new Select(WaitUtils.visible(locator)).selectByVisibleText(text);
    }

    @Step("Select value '{value}' in {locator}")
    public void selectByValue(By locator, String value) {
        LOG.info("Select value '{}' in {}", value, locator);
        new Select(WaitUtils.visible(locator)).selectByValue(value);
    }

    /** Returns true if the element becomes visible within the given timeout, without throwing. */
    public boolean isDisplayed(By locator, Duration timeout) {
        try {
            WaitUtils.visible(locator, timeout);
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    public boolean isDisplayed(By locator) {
        return isDisplayed(locator, WaitUtils.defaultTimeout());
    }

    /**
     * Scrolls the element to the middle of the viewport. {@code behavior: 'instant'} overrides a page's CSS
     * {@code scroll-behavior: smooth}: otherwise the element is still moving when the next click lands.
     */
    public void scrollIntoView(By locator) {
        WebElement element = WaitUtils.present(locator);
        ((JavascriptExecutor) driver()).executeScript(
                "arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
    }

    public String currentUrl() {
        return driver().getCurrentUrl();
    }

    public String title() {
        return driver().getTitle();
    }

    private void retryOnStale(Runnable action) {
        for (int attempt = 0; ; attempt++) {
            try {
                action.run();
                return;
            } catch (StaleElementReferenceException e) {
                if (attempt >= STALE_RETRIES) {
                    throw e;
                }
                LOG.debug("Stale element, retrying ({}/{})", attempt + 1, STALE_RETRIES);
            }
        }
    }
}
