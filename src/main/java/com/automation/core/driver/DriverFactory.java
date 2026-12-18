package com.automation.core.driver;

import java.net.MalformedURLException;
import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.chromium.ChromiumOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;
import org.openqa.selenium.remote.RemoteWebDriver;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Creates WebDriver instances (local or remote) from configuration.
 * Drivers are resolved automatically by Selenium Manager — no manual driver download needed.
 */
public final class DriverFactory {

    private static final Logger LOG = LogManager.getLogger(DriverFactory.class);

    /** Chromium capability that keeps the browser console log readable via driver.manage().logs(). */
    private static final String CHROME_LOGGING_PREFS = "goog:loggingPrefs";
    private static final String EDGE_LOGGING_PREFS = "ms:loggingPrefs";

    private static final int START_ATTEMPTS = 2;
    /** Browsers being started right now, across test threads; permits fixed by the first start. */
    private static final Semaphore STARTS = new Semaphore(0);
    private static final AtomicBoolean STARTS_SIZED = new AtomicBoolean();

    private DriverFactory() {
    }

    private static void acquire(int maxStarts) {
        if (STARTS_SIZED.compareAndSet(false, true)) {
            STARTS.release(maxStarts);
        }
        STARTS.acquireUninterruptibly();
    }

    private static void quitQuietly(WebDriver driver) {
        try {
            driver.quit();
        } catch (WebDriverException e) {
            LOG.debug("Quit after a failed start: {}", e.getMessage());
        }
    }

    /** Creates a driver for the browser defined in config ({@code browser}). */
    public static WebDriver createDriver() {
        return createDriver(BrowserType.from(ConfigManager.getInstance().get(ConfigKeys.BROWSER)));
    }

    public static WebDriver createDriver(BrowserType browser) {
        String device = ConfigManager.getInstance().get(ConfigKeys.DEVICE, "").trim();
        return createDriver(browser, device.isEmpty() ? null : DeviceProfile.of(device));
    }

    /**
     * @param device phone / tablet to emulate, or null for a desktop window. Chrome and Edge only: Firefox has
     *               no device emulation in WebDriver.
     */
    public static WebDriver createDriver(BrowserType browser, DeviceProfile device) {
        if (device != null && browser == BrowserType.FIREFOX) {
            throw new IllegalStateException("Device emulation (" + ConfigKeys.DEVICE + "=" + device.id()
                    + ") needs Chrome or Edge; Firefox cannot emulate a phone");
        }
        ConfigManager config = ConfigManager.getInstance();
        boolean headless = config.getBoolean(ConfigKeys.HEADLESS, false);
        boolean remote = config.getBoolean(ConfigKeys.REMOTE, false);

        PageLoadStrategy loadStrategy = PageLoadStrategy.fromString(
                config.get(ConfigKeys.PAGE_LOAD_STRATEGY, "eager").trim().toLowerCase(Locale.ROOT));
        if (loadStrategy == null) {
            throw new IllegalStateException("Invalid " + ConfigKeys.PAGE_LOAD_STRATEGY + ": use eager, normal or none");
        }
        List<String> chromiumArgs = Arrays.stream(config.get(ConfigKeys.CHROMIUM_ARGS, "").split(","))
                .map(String::trim)
                .filter(arg -> !arg.isEmpty())
                .toList();
        Dimension size = new Dimension(config.getInt(ConfigKeys.WINDOW_WIDTH, 1920),
                config.getInt(ConfigKeys.WINDOW_HEIGHT, 1080));
        Capabilities options = buildOptions(browser, headless, loadStrategy, chromiumArgs, size);
        if (device != null && options instanceof ChromiumOptions<?> chromium) {
            chromium.setExperimentalOption("mobileEmulation", device.mobileEmulation());
        }
        LOG.info("Starting {} (headless={}, remote={}, pageLoad={}, chromiumArgs={}, device={})",
                browser, headless, remote, loadStrategy, chromiumArgs, device == null ? "desktop" : device.id());

        // Many browsers starting at the same moment on a small CI runner left a fresh window unresponsive
        // ("Timed out receiving message from renderer" on its first command). Limit concurrent starts and
        // retry a start that did not answer once.
        int maxStarts = Math.max(1, config.getInt(ConfigKeys.BROWSER_START_PARALLEL, 2));
        acquire(maxStarts);
        try {
            for (int attempt = 1; ; attempt++) {
                WebDriver driver = remote ? createRemote(options, config.getRequired(ConfigKeys.GRID_URL))
                        : createLocal(browser, options);
                try {
                    configure(driver, config, size);
                    return driver;
                } catch (TimeoutException e) {
                    quitQuietly(driver);
                    if (attempt >= START_ATTEMPTS) {
                        throw e;
                    }
                    LOG.warn("{} did not answer after starting, starting it again ({})", browser,
                            e.getMessage().lines().findFirst().orElse(""));
                }
            }
        } finally {
            STARTS.release();
        }
    }

    /**
     * The window size is given at launch: resizing a fresh headless Chrome/Edge window on a busy CI runner
     * sometimes hangs ("Timed out receiving message from renderer" in setCurrentWindowSize).
     */
    private static Capabilities buildOptions(BrowserType browser, boolean headless, PageLoadStrategy loadStrategy,
                                             List<String> chromiumArgs, Dimension size) {
        String windowSize = "--window-size=" + size.getWidth() + "," + size.getHeight();
        return switch (browser) {
            case CHROME -> {
                ChromeOptions options = new ChromeOptions();
                options.setPageLoadStrategy(loadStrategy);
                options.addArguments("--disable-notifications", "--disable-search-engine-choice-screen", windowSize);
                options.addArguments(chromiumArgs);
                options.setCapability(CHROME_LOGGING_PREFS, browserLogPrefs());
                if (headless) {
                    options.addArguments("--headless=new");
                }
                yield options;
            }
            case EDGE -> {
                EdgeOptions options = new EdgeOptions();
                options.setPageLoadStrategy(loadStrategy);
                options.addArguments("--disable-notifications", windowSize);
                options.addArguments(chromiumArgs);
                options.setCapability(CHROME_LOGGING_PREFS, browserLogPrefs());
                options.setCapability(EDGE_LOGGING_PREFS, browserLogPrefs());
                if (headless) {
                    options.addArguments("--headless=new");
                }
                yield options;
            }
            case FIREFOX -> {
                FirefoxOptions options = new FirefoxOptions();
                options.setPageLoadStrategy(loadStrategy);
                options.addArguments("--width=" + size.getWidth(), "--height=" + size.getHeight());
                if (headless) {
                    options.addArguments("-headless");
                }
                yield options;
            }
        };
    }

    /** Captures every console entry; GEN-05 filters by level. Firefox does not support this log type. */
    private static LoggingPreferences browserLogPrefs() {
        LoggingPreferences prefs = new LoggingPreferences();
        prefs.enable(LogType.BROWSER, Level.ALL);
        return prefs;
    }

    private static WebDriver createLocal(BrowserType browser, Capabilities options) {
        return switch (browser) {
            case CHROME -> new ChromeDriver((ChromeOptions) options);
            case EDGE -> new EdgeDriver((EdgeOptions) options);
            case FIREFOX -> new FirefoxDriver((FirefoxOptions) options);
        };
    }

    private static WebDriver createRemote(Capabilities options, String gridUrl) {
        try {
            return new RemoteWebDriver(URI.create(gridUrl).toURL(), options);
        } catch (MalformedURLException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid grid.url: " + gridUrl, e);
        }
    }

    private static void configure(WebDriver driver, ConfigManager config, Dimension size) {
        WebDriver.Timeouts timeouts = driver.manage().timeouts();
        // Implicit wait is intentionally NOT set (team rule: explicit waits only).
        timeouts.pageLoadTimeout(Duration.ofSeconds(config.getInt(ConfigKeys.TIMEOUT_PAGE_LOAD, 30)));
        timeouts.scriptTimeout(Duration.ofSeconds(config.getInt(ConfigKeys.TIMEOUT_SCRIPT, 30)));

        // Usually already right from the launch arguments; resize only when the browser ignored them
        WebDriver.Window window = driver.manage().window();
        if (!size.equals(window.getSize())) {
            LOG.debug("Window is {}, resizing to {}", window.getSize(), size);
            window.setSize(size);
        }
    }
}
