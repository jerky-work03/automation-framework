package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import com.automation.core.base.BasePage;

import io.qameta.allure.Allure;
import io.qameta.allure.Step;

/** Login page of demo_site (saucedemo.com). */
public class LoginPage extends BasePage {

    private final By usernameInput = By.cssSelector("[data-test='username']");
    private final By passwordInput = By.cssSelector("[data-test='password']");
    private final By loginButton = By.cssSelector("[data-test='login-button']");
    private final By errorMessage = By.cssSelector("[data-test='error']");
    private final By loginBox = By.cssSelector(".login-box");

    @Step("Open login page")
    public LoginPage open() {
        openPath("/");
        return this;
    }

    @Override
    public boolean isLoaded() {
        return actions.isDisplayed(loginButton);
    }

    // Methods taking a password use Allure.step(...) instead of @Step so the password is never
    // recorded as a step parameter (see TEAM_RULES.md section 5).

    /** Logs in with valid credentials and lands on the inventory page. */
    public InventoryPage loginAs(String username, String password) {
        Allure.step("Login as '" + username + "'", () -> submitCredentials(username, password));
        return new InventoryPage();
    }

    /** Submits credentials that are expected to be rejected; stays on the login page. */
    public LoginPage loginExpectingError(String username, String password) {
        Allure.step("Login as '" + username + "' (expecting an error)", () -> submitCredentials(username, password));
        return this;
    }

    /** The form with its fields and button, for visual checks. */
    public By loginBox() {
        return loginBox;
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
