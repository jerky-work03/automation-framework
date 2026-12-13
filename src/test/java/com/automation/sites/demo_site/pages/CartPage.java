package com.automation.sites.demo_site.pages;

import java.util.List;

import org.openqa.selenium.By;

import com.automation.core.waits.WaitUtils;
import com.automation.sites.demo_site.data.Product;

import io.qameta.allure.Step;

/** Shopping cart ({@code /cart.html}). */
public class CartPage extends DemoSitePage {

    private static final By CHECKOUT_BUTTON = By.cssSelector("[data-test='checkout']");
    private final By continueShoppingButton = By.cssSelector("[data-test='continue-shopping']");

    public CartPage() {
        super("/cart.html", CHECKOUT_BUTTON);
    }

    public List<Product> getItems() {
        return readProducts();
    }

    @Step("Remove '{productName}' from cart (cart page)")
    public CartPage remove(String productName) {
        actions.click(rowButton(productName, "remove"));
        WaitUtils.invisible(By.xpath(rowXpath(productName)));
        return this;
    }

    @Step("Continue shopping")
    public InventoryPage continueShopping() {
        actions.click(continueShoppingButton);
        return new InventoryPage();
    }

    @Step("Checkout")
    public CheckoutInformationPage checkout() {
        actions.click(CHECKOUT_BUTTON);
        return new CheckoutInformationPage();
    }
}
