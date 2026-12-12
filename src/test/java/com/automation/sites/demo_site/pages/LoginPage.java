package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import com.automation.core.base.BasePage;

/** Login page of demo_site (saucedemo.com). */
public class LoginPage extends BasePage {

    private final By usernameInput = By.cssSelector("[data-test='username']");
    private final By passwordInput = By.cssSelector("[data-test='password']");
    private final By loginButton = By.cssSelector("[data-test='login-button']");
    private final By errorMessage = By.cssSelector("[data-test='error']");

    public LoginPage open() {
        openPath("/");
        return this;
    }

    @Override
    public boolean isLoaded() {
        return actions.isDisplayed(loginButton);
    }

    /** Logs in with valid credentials and lands on the inventory page. */
    public InventoryPage loginAs(String username, String password) {
        submitCredentials(username, password);
        return new InventoryPage();
    }

    /** Submits credentials that are expected to be rejected; stays on the login page. */
    public LoginPage loginExpectingError(String username, String password) {
        submitCredentials(username, password);
        return this;
    }

    public String getErrorMessage() {
        return actions.getText(errorMessage);
    }

    private void submitCredentials(String username, String password) {
        actions.type(usernameInput, username);
        actions.typeSecret(passwordInput, password);
        actions.click(loginButton);
    }
}
