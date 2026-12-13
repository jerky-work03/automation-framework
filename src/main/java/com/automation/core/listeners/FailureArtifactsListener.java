package com.automation.core.listeners;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.WebDriver;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestResult;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.DriverManager;
import com.automation.core.reporting.AllureAttachments;

/**
 * Captures screenshot, page source and URL when a test method fails.
 * Runs right after the test method and BEFORE {@code @AfterMethod}, so the browser is still open
 * (an {@code ITestListener.onTestFailure} would run too late, after the driver has been quit).
 */
public class FailureArtifactsListener implements IInvokedMethodListener {

    private static final Logger LOG = LogManager.getLogger(FailureArtifactsListener.class);

    @Override
    public void afterInvocation(IInvokedMethod method, ITestResult result) {
        if (!method.isTestMethod() || result.getThrowable() == null) {
            return;
        }
        if (!ConfigManager.getInstance().getBoolean(ConfigKeys.SCREENSHOT_ON_FAILURE, true)) {
            return;
        }
        if (!DriverManager.hasDriver()) {
            LOG.debug("No browser for {}, skipping failure artifacts", result.getName());
            return;
        }
        WebDriver driver = DriverManager.getDriver();
        LOG.info("Test '{}' failed: capturing screenshot, URL and page source", result.getName());
        AllureAttachments.screenshot(driver, "Screenshot on failure");
        AllureAttachments.currentUrl(driver);
        AllureAttachments.pageSource(driver);
    }
}
