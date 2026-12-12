package com.automation.core.config;

/** Central list of configuration keys used by the core. */
public final class ConfigKeys {

    public static final String SITE = "site";
    public static final String ENV = "env";
    public static final String BASE_URL = "base.url";

    public static final String BROWSER = "browser";
    public static final String HEADLESS = "headless";
    public static final String WINDOW_WIDTH = "window.width";
    public static final String WINDOW_HEIGHT = "window.height";

    public static final String REMOTE = "remote";
    public static final String GRID_URL = "grid.url";

    public static final String TIMEOUT_EXPLICIT = "timeout.explicit";
    public static final String TIMEOUT_PAGE_LOAD = "timeout.page.load";
    public static final String TIMEOUT_SCRIPT = "timeout.script";

    private ConfigKeys() {
    }
}
