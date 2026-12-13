package com.automation.sites.demo_site.support;

import org.openqa.selenium.Cookie;

import com.automation.core.actions.WebActions;
import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.DriverManager;
import com.automation.sites.demo_site.pages.InventoryPage;

import io.qameta.allure.Allure;

/**
 * Fast login for tests whose subject is NOT the login itself (cart, checkout...).
 * demo_site keeps the session in the {@code session-username} cookie, so setting it skips the login form:
 * faster and keeps those tests independent from login UI changes. Login is still covered by {@code LoginTest}.
 */
public final class DemoSiteSession {

    private static final String SESSION_COOKIE = "session-username";

    private DemoSiteSession() {
    }

    /** Logs in as {@code demo_site.username.standard} and opens the inventory. */
    public static InventoryPage loginAsStandardUser() {
        return loginAs(ConfigManager.getInstance().getRequired("demo_site.username.standard"));
    }

    public static InventoryPage loginAs(String username) {
        Allure.step("Start session as '" + username + "' (cookie, no login form)", () -> {
            String base = ConfigManager.getInstance().getRequired(ConfigKeys.BASE_URL);
            new WebActions().open(base);
            DriverManager.getDriver().manage().addCookie(new Cookie(SESSION_COOKIE, username, "/"));
        });
        return InventoryPage.open();
    }
}
