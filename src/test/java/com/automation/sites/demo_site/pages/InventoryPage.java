package com.automation.sites.demo_site.pages;

import org.openqa.selenium.By;

import com.automation.core.base.BasePage;

/** Product list page shown after a successful login. */
public class InventoryPage extends BasePage {

    private final By pageTitle = By.cssSelector("[data-test='title']");
    private final By inventoryItems = By.cssSelector("[data-test='inventory-item']");

    @Override
    public boolean isLoaded() {
        return actions.isDisplayed(pageTitle);
    }

    public String getPageTitle() {
        return actions.getText(pageTitle);
    }

    public int getProductCount() {
        return actions.getTexts(inventoryItems).size();
    }
}
