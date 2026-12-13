package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import io.qameta.allure.Step;

/** Order confirmation ({@code /checkout-complete.html}). */
public class CheckoutCompletePage extends DemoSitePage {

    private static final By COMPLETE_HEADER = By.cssSelector("[data-test='complete-header']");
    private final By backHomeButton = By.cssSelector("[data-test='back-to-products']");

    public CheckoutCompletePage() {
        super("/checkout-complete.html", COMPLETE_HEADER);
    }

    public String getConfirmationHeader() {
        return actions.getText(COMPLETE_HEADER);
    }

    @Step("Back home")
    public InventoryPage backHome() {
        actions.click(backHomeButton);
        return new InventoryPage();
    }
}
