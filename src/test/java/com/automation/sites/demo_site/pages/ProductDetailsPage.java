package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import com.automation.sites.demo_site.data.Product;

import io.qameta.allure.Step;

/** Detail page of one product ({@code /inventory-item.html?id=N}). */
public class ProductDetailsPage extends DemoSitePage {

    private static final By BACK_BUTTON = By.cssSelector("[data-test='back-to-products']");
    private final By addToCartButton = By.cssSelector("[data-test='add-to-cart']");
    private final By removeButton = By.cssSelector("[data-test='remove']");

    public ProductDetailsPage() {
        super("/inventory-item.html", BACK_BUTTON);
    }

    public Product getProduct() {
        return new Product(actions.getText(ITEM_NAME), Product.parsePrice(actions.getText(ITEM_PRICE)));
    }

    @Step("Add product to cart (details page)")
    public ProductDetailsPage addToCart() {
        actions.click(addToCartButton);
        actions.isDisplayed(removeButton);
        return this;
    }

    @Step("Back to products")
    public InventoryPage backToProducts() {
        actions.click(BACK_BUTTON);
        return new InventoryPage();
    }
}
