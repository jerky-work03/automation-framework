package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.core.visual.VisualCheck;
import com.automation.sites.demo_site.pages.CartPage;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.pages.LoginPage;
import com.automation.sites.demo_site.support.DemoSiteSession;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

/**
 * Screenshots compared with baselines in src/test/resources/visual/demo_site/. Group "visual" only (suite
 * visual.xml): baselines exist per browser and OS, so these tests are not part of smoke / regression.
 */
@Feature("Giao diện (visual)")
public class VisualTest extends BaseTest {

    private static final String PRODUCT = "Sauce Labs Backpack";

    @Test(groups = {"visual"}, description = "Trang login hiển thị đúng như ảnh chuẩn")
    @Severity(SeverityLevel.NORMAL)
    public void verifyLoginPageLooksUnchanged() {
        new LoginPage().open();

        VisualCheck.page("login-page");
    }

    @Test(groups = {"visual"}, description = "Khung đăng nhập hiển thị đúng như ảnh chuẩn")
    @Severity(SeverityLevel.NORMAL)
    public void verifyLoginBoxLooksUnchanged() {
        LoginPage loginPage = new LoginPage().open();

        VisualCheck.element("login-box", loginPage.loginBox());
    }

    @Test(groups = {"visual"}, description = "Trang danh sách sản phẩm hiển thị đúng như ảnh chuẩn")
    @Severity(SeverityLevel.NORMAL)
    public void verifyInventoryPageLooksUnchanged() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        assertThat(inventory.isLoaded()).as("Trang sản phẩm hiển thị").isTrue();

        VisualCheck.page("inventory-page", inventory.copyrightNotice());
    }

    @Test(groups = {"visual"}, description = "Giỏ hàng có 1 sản phẩm hiển thị đúng như ảnh chuẩn")
    @Severity(SeverityLevel.NORMAL)
    public void verifyCartWithOneItemLooksUnchanged() {
        CartPage cart = DemoSiteSession.loginAsStandardUser().addToCart(PRODUCT).header().openCart();
        assertThat(cart.getItems()).as("Sản phẩm trong giỏ").hasSize(1);

        VisualCheck.page("cart-one-item", cart.copyrightNotice());
    }
}
