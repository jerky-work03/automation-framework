package com.automation.base;

import java.lang.reflect.Method;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.WebDriver;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Optional;
import org.testng.annotations.Parameters;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.BrowserType;
import com.automation.core.driver.DriverFactory;
import com.automation.core.driver.DriverManager;

/**
 * Parent of every UI test. Creates a fresh browser before each test method and quits it afterwards.
 * Browser priority: {@code -Dbrowser} > TestNG suite parameter {@code browser} > config file.
 */
public abstract class BaseTest {

    protected final Logger log = LogManager.getLogger(getClass());
    protected final ConfigManager config = ConfigManager.getInstance();

    @Parameters("browser")
    @BeforeMethod(alwaysRun = true)
    public void setUpDriver(@Optional String suiteBrowser, Method method) {
        String browserName = System.getProperty(ConfigKeys.BROWSER);
        if (browserName == null || browserName.isBlank()) {
            browserName = suiteBrowser != null ? suiteBrowser : config.get(ConfigKeys.BROWSER);
        }
        log.info("===== START {}.{} [{}] =====", getClass().getSimpleName(), method.getName(), browserName);
        WebDriver driver = DriverFactory.createDriver(BrowserType.from(browserName));
        DriverManager.setDriver(driver);
    }

    @AfterMethod(alwaysRun = true)
    public void tearDownDriver(ITestResult result) {
        log.info("===== END {} -> {} =====", result.getMethod().getMethodName(), statusOf(result));
        DriverManager.quitDriver();
    }

    private static String statusOf(ITestResult result) {
        return switch (result.getStatus()) {
            case ITestResult.SUCCESS -> "PASSED";
            case ITestResult.FAILURE -> "FAILED";
            case ITestResult.SKIP -> "SKIPPED";
            default -> "UNKNOWN";
        };
    }
}
