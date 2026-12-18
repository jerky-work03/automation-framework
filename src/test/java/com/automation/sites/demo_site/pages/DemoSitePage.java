package com.automation.sites.demo_site.pages;

import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;

import com.automation.core.actions.WebActions;
import com.automation.core.base.BasePage;
import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.waits.WaitUtils;
import com.automation.sites.demo_site.components.HeaderComponent;
import com.automation.sites.demo_site.data.Product;

/**
 * Shared parts of demo_site pages after login: header and product rows.
 * demo_site is a single-page app, so every page waits in its constructor until its URL and key element
 * are there. Create a page only after navigating to it (or use the page's static {@code open()}).
 */
abstract class DemoSitePage extends BasePage {

    protected static final By ITEM_NAME = By.cssSelector("[data-test='inventory-item-name']");
    protected static final By ITEM_PRICE = By.cssSelector("[data-test='inventory-item-price']");
    protected static final By PAGE_TITLE = By.cssSelector("[data-test='title']");
    private static final By COPYRIGHT = By.cssSelector("[data-test='footer-copy']");

    private final HeaderComponent header = new HeaderComponent();
    private final By keyElement;

    protected DemoSitePage(String urlPath, By keyElement) {
        this.keyElement = keyElement;
        WaitUtils.urlContains(urlPath);
        WaitUtils.visible(keyElement);
    }

    @Override
    public boolean isLoaded() {
        return actions.isDisplayed(keyElement);
    }

    /** Footer line "© <year> Sauce Labs...": changes every year, so visual checks ignore it. */
    public By copyrightNotice() {
        return COPYRIGHT;
    }

    public HeaderComponent header() {
        return header;
    }

    public String getPageTitle() {
        return actions.getText(PAGE_TITLE);
    }

    /** Product rows on the page (inventory, cart or overview), in display order. */
    protected List<Product> readProducts() {
        if (actions.count(ITEM_NAME) == 0) {
            return List.of();
        }
        List<String> names = actions.getTexts(ITEM_NAME);
        List<String> prices = actions.getTexts(ITEM_PRICE);
        List<Product> products = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            products.add(new Product(names.get(i), Product.parsePrice(prices.get(i))));
        }
        return products;
    }

    /** Opens {@code base.url + path} (for pages reachable by URL once logged in). */
    protected static void navigate(String path) {
        String base = ConfigManager.getInstance().getRequired(ConfigKeys.BASE_URL).replaceAll("/+$", "");
        new WebActions().open(base + path);
    }

    /** Relative XPath to the product row whose name is exactly {@code name}. */
    protected static String rowXpath(String name) {
        return "//*[@data-test='inventory-item'][.//*[@data-test='inventory-item-name'][normalize-space()="
                + xpathLiteral(name) + "]]";
    }

    /** Element with the given data-test inside the row of {@code name}. */
    protected static By rowElement(String name, String dataTest) {
        return By.xpath(rowXpath(name) + "//*[@data-test='" + dataTest + "']");
    }

    /** Button inside the row of {@code name} whose data-test starts with {@code prefix} (add-to-cart / remove). */
    protected static By rowButton(String name, String prefix) {
        return By.xpath(rowXpath(name) + "//button[starts-with(@data-test, '" + prefix + "')]");
    }

    private static String xpathLiteral(String text) {
        if (!text.contains("'")) {
            return "'" + text + "'";
        }
        if (!text.contains("\"")) {
            return "\"" + text + "\"";
        }
        return "concat('" + text.replace("'", "', \"'\", '") + "')";
    }
}
