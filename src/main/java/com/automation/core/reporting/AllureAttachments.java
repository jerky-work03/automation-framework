package com.automation.core.reporting;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;

import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;

/** Helpers to attach browser artifacts (screenshot, HTML, URL, text) to the current Allure test/step. */
public final class AllureAttachments {

    private static final Logger LOG = LogManager.getLogger(AllureAttachments.class);

    /** Clones the DOM (the live page is untouched) and masks password inputs before serializing. */
    private static final String SANITIZED_DOM_SCRIPT = String.join("\n",
            "const root = document.documentElement.cloneNode(true);",
            "root.querySelectorAll('input[type=password], input[autocomplete*=password]').forEach(el => {",
            "  if (el.hasAttribute('value')) { el.setAttribute('value', '******'); }",
            "});",
            "return '<!DOCTYPE html>\\n' + root.outerHTML;");

    private AllureAttachments() {
    }

    public static void screenshot(WebDriver driver, String name) {
        try {
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            attach(name, "image/png", png, "png");
        } catch (WebDriverException | ClassCastException e) {
            LOG.warn("Could not take screenshot '{}': {}", name, e.getMessage());
        }
    }

    /**
     * Attaches the current DOM with every password field's value masked.
     * Frameworks such as React write typed text into the {@code value} attribute, so a raw
     * {@code driver.getPageSource()} would leak passwords into the report.
     * If the DOM cannot be sanitized, nothing is attached (never falls back to the raw source).
     */
    public static void pageSource(WebDriver driver) {
        if (!(driver instanceof JavascriptExecutor js)) {
            LOG.warn("Driver cannot run JavaScript; page source not attached (cannot mask passwords)");
            return;
        }
        try {
            Object html = js.executeScript(SANITIZED_DOM_SCRIPT);
            html("Page source", html == null ? "" : html.toString());
        } catch (WebDriverException e) {
            LOG.warn("Could not capture page source: {}", e.getMessage());
        }
    }

    public static void currentUrl(WebDriver driver) {
        try {
            text("URL", driver.getCurrentUrl());
        } catch (WebDriverException e) {
            LOG.warn("Could not read current URL: {}", e.getMessage());
        }
    }

    public static void text(String name, String content) {
        attach(name, "text/plain", bytesOf(content), "txt");
    }

    public static void png(String name, byte[] content) {
        attach(name, "image/png", content, "png");
    }

    public static void html(String name, String content) {
        attach(name, "text/html", bytesOf(content), "html");
    }

    private static void attach(String name, String mimeType, byte[] content, String extension) {
        Allure.attachment(name, mimeType, new ByteArrayInputStream(content),
                AttachmentOptions.withFileExtension(extension));
    }

    private static byte[] bytesOf(String content) {
        return (content == null ? "" : content).getBytes(StandardCharsets.UTF_8);
    }
}
