package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import com.automation.sites.demo_site.data.CheckoutInfo;

import io.qameta.allure.Step;

/** Checkout step one: customer information ({@code /checkout-step-one.html}). */
public class CheckoutInformationPage extends DemoSitePage {

    private static final By FIRST_NAME = By.cssSelector("[data-test='firstName']");
    private final By lastName = By.cssSelector("[data-test='lastName']");
    private final By postalCode = By.cssSelector("[data-test='postalCode']");
    private final By continueButton = By.cssSelector("[data-test='continue']");
    private final By cancelButton = By.cssSelector("[data-test='cancel']");
    private final By errorMessage = By.cssSelector("[data-test='error']");

    public CheckoutInformationPage() {
        super("/checkout-step-one.html", FIRST_NAME);
    }

    @Step("Enter customer information and continue")
    public CheckoutOverviewPage continueWith(CheckoutInfo info) {
        fill(info);
        actions.click(continueButton);
        return new CheckoutOverviewPage();
    }

    @Step("Enter customer information (expecting an error)")
    public CheckoutInformationPage continueExpectingError(CheckoutInfo info) {
        fill(info);
        actions.click(continueButton);
        return this;
    }

    public String getErrorMessage() {
        return actions.getText(errorMessage);
    }

    @Step("Cancel checkout")
    public CartPage cancel() {
        actions.click(cancelButton);
        return new CartPage();
    }

    private void fill(CheckoutInfo info) {
        actions.type(FIRST_NAME, info.firstName());
        actions.type(lastName, info.lastName());
        actions.type(postalCode, info.postalCode());
    }
}
