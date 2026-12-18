package com.automation.core.config;

/** Central list of configuration keys used by the core. */
public final class ConfigKeys {

    public static final String SITE = "site";
    public static final String ENV = "env";
    public static final String BASE_URL = "base.url";
    /** Root of the site's API; falls back to {@link #BASE_URL} when empty. */
    public static final String API_BASE_URL = "api.base.url";
    public static final String API_TIMEOUT = "api.timeout";

    public static final String BROWSER = "browser";
    public static final String HEADLESS = "headless";
    /** Extra Chrome/Edge arguments, comma-separated (CI on Linux: --no-sandbox,--disable-dev-shm-usage). */
    public static final String CHROMIUM_ARGS = "chromium.args";
    public static final String WINDOW_WIDTH = "window.width";
    public static final String WINDOW_HEIGHT = "window.height";
    /** Phone / tablet to emulate (id in config/devices.properties); empty = desktop. Chrome and Edge only. */
    public static final String DEVICE = "device";

    public static final String REMOTE = "remote";
    public static final String GRID_URL = "grid.url";

    /** Selenium page load strategy: eager (default, DOM ready) | normal (all resources) | none. */
    public static final String PAGE_LOAD_STRATEGY = "page.load.strategy";
    public static final String TIMEOUT_EXPLICIT = "timeout.explicit";
    public static final String TIMEOUT_PAGE_LOAD = "timeout.page.load";
    public static final String TIMEOUT_SCRIPT = "timeout.script";
    public static final String TEST_THREADS = "test.threads";
    /** Max browsers starting at the same time (tests still run in parallel once started). */
    public static final String BROWSER_START_PARALLEL = "browser.start.parallel";

    // Visual regression (core/visual/VisualCheck)
    public static final String VISUAL_BASELINE_DIR = "visual.baseline.dir";
    public static final String VISUAL_UPDATE = "visual.update";
    public static final String VISUAL_TOLERANCE = "visual.tolerance";
    public static final String VISUAL_MAX_DIFF_RATIO = "visual.max.diff.ratio";

    /** Max retries of a failed test. Empty = auto: 1 on CI (env CI=true), 0 locally. */
    public static final String RETRY_COUNT = "retry.count";
    public static final String SCREENSHOT_ON_FAILURE = "screenshot.on.failure";
    public static final String TEST_DATA_DIR = "testdata.dir";

    private ConfigKeys() {
    }
}
