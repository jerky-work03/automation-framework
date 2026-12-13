package com.automation.sites.demo_site.components;

import org.openqa.selenium.By;

import com.automation.core.base.BaseComponent;
import com.automation.sites.demo_site.pages.CartPage;
import com.automation.sites.demo_site.pages.LoginPage;

import io.qameta.allure.Step;

/** Header shown on every logged-in page: cart icon with badge and the burger menu. */
public class HeaderComponent extends BaseComponent {

    private final By cartLink = By.cssSelector("[data-test='shopping-cart-link']");
    private final By cartBadge = By.cssSelector("[data-test='shopping-cart-badge']");
    private final By menuButton = By.id("react-burger-menu-btn");
    private final By logoutLink = By.cssSelector("[data-test='logout-sidebar-link']");
    private final By resetAppStateLink = By.cssSelector("[data-test='reset-sidebar-link']");
    private final By closeMenuButton = By.id("react-burger-cross-btn");

    public HeaderComponent() {
        super(By.cssSelector("[data-test='primary-header']"));
    }

    /** Number on the cart badge; 0 when the badge is not shown. */
    public int getCartCount() {
        if (actions.count(cartBadge) == 0) {
            return 0;
        }
        return Integer.parseInt(actions.getText(cartBadge));
    }

    @Step("Open cart")
    public CartPage openCart() {
        actions.click(cartLink);
        return new CartPage();
    }

    @Step("Logout")
    public LoginPage logout() {
        actions.click(menuButton);
        actions.click(logoutLink);
        return new LoginPage();
    }

    @Step("Reset app state")
    public void resetAppState() {
        actions.click(menuButton);
        actions.click(resetAppStateLink);
        actions.click(closeMenuButton);
    }
}
