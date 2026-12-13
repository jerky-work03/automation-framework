package com.automation.sites.demo_site.pages;

import java.util.List;

import org.openqa.selenium.By;

import com.automation.sites.demo_site.data.Product;
import com.automation.sites.demo_site.data.SortOption;

import io.qameta.allure.Step;

/** Product list ("Products"), shown after login. */
public class InventoryPage extends DemoSitePage {

    private static final String PATH = "/inventory.html";
    private static final By SORT_DROPDOWN = By.cssSelector("[data-test='product-sort-container']");

    public InventoryPage() {
        super(PATH, SORT_DROPDOWN);
    }

    /** Opens the inventory directly; the user must already be logged in. */
    @Step("Open inventory page")
    public static InventoryPage open() {
        navigate(PATH);
        return new InventoryPage();
    }

    public List<Product> getProducts() {
        return readProducts();
    }

    public List<String> getProductNames() {
        return getProducts().stream().map(Product::name).toList();
    }

    @Step("Sort products by {option}")
    public InventoryPage sortBy(SortOption option) {
        actions.selectByValue(SORT_DROPDOWN, option.value());
        return this;
    }

    @Step("Add '{productName}' to cart")
    public InventoryPage addToCart(String productName) {
        actions.click(rowButton(productName, "add-to-cart"));
        actions.isDisplayed(rowButton(productName, "remove"));
        return this;
    }

    @Step("Remove '{productName}' from cart (inventory page)")
    public InventoryPage removeFromCart(String productName) {
        actions.click(rowButton(productName, "remove"));
        actions.isDisplayed(rowButton(productName, "add-to-cart"));
        return this;
    }

    /** True when the row shows "Remove" (product is in the cart). */
    public boolean isInCart(String productName) {
        return actions.count(rowButton(productName, "remove")) > 0;
    }

    @Step("Open product '{productName}'")
    public ProductDetailsPage openProduct(String productName) {
        actions.click(rowElement(productName, "inventory-item-name"));
        return new ProductDetailsPage();
    }
}
