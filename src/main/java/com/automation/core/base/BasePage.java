package com.automation.core.base;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.automation.core.actions.WebActions;
import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Parent of every page object.
 * <ul>
 *   <li>Declare locators as {@code private final By} fields.</li>
 *   <li>Expose business actions (login, addToCart...), not raw element operations.</li>
 *   <li>No assertions here — only state queries such as {@link #isLoaded()}.</li>
 * </ul>
 */
public abstract class BasePage {

    protected final Logger log = LogManager.getLogger(getClass());
    protected final WebActions actions = new WebActions();
    protected final ConfigManager config = ConfigManager.getInstance();

    /** Returns true when the page's key element is visible. */
    public abstract boolean isLoaded();

    protected String baseUrl() {
        return config.getRequired(ConfigKeys.BASE_URL);
    }

    /** Opens {@code base.url + path}. */
    protected void openPath(String path) {
        String base = baseUrl().replaceAll("/+$", "");
        String suffix = path == null || path.isEmpty() ? "" : (path.startsWith("/") ? path : "/" + path);
        actions.open(base + suffix);
    }

    public String getTitle() {
        return actions.title();
    }

    public String getCurrentUrl() {
        return actions.currentUrl();
    }
}
