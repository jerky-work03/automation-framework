package com.automation.sites.demo_site.pages;

import java.math.BigDecimal;
import java.util.List;

import org.openqa.selenium.By;

import com.automation.sites.demo_site.data.Product;

import io.qameta.allure.Step;

/** Checkout step two: order overview with totals ({@code /checkout-step-two.html}). */
public class CheckoutOverviewPage extends DemoSitePage {

    private static final By FINISH_BUTTON = By.cssSelector("[data-test='finish']");
    private final By subtotalLabel = By.cssSelector("[data-test='subtotal-label']");
    private final By taxLabel = By.cssSelector("[data-test='tax-label']");
    private final By totalLabel = By.cssSelector("[data-test='total-label']");
    private final By cancelButton = By.cssSelector("[data-test='cancel']");

    public CheckoutOverviewPage() {
        super("/checkout-step-two.html", FINISH_BUTTON);
    }

    public List<Product> getItems() {
        return readProducts();
    }

    /** "Item total" before tax. */
    public BigDecimal getItemTotal() {
        return Product.parsePrice(actions.getText(subtotalLabel));
    }

    public BigDecimal getTax() {
        return Product.parsePrice(actions.getText(taxLabel));
    }

    public BigDecimal getTotal() {
        return Product.parsePrice(actions.getText(totalLabel));
    }

    @Step("Finish order")
    public CheckoutCompletePage finish() {
        actions.click(FINISH_BUTTON);
        return new CheckoutCompletePage();
    }

    @Step("Cancel on overview")
    public InventoryPage cancel() {
        actions.click(cancelButton);
        return new InventoryPage();
    }
}
