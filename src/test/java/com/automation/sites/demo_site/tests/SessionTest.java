package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.core.actions.WebActions;
import com.automation.core.config.ConfigKeys;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.pages.LoginPage;
import com.automation.sites.demo_site.support.DemoSiteSession;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Session")
public class SessionTest extends BaseTest {

    @Test(groups = {"smoke", "regression"}, description = "Trang sản phẩm yêu cầu đăng nhập")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyInventoryRequiresLogin() {
        new WebActions().open(config.getRequired(ConfigKeys.BASE_URL).replaceAll("/+$", "") + "/inventory.html");

        LoginPage loginPage = new LoginPage();

        assertThat(loginPage.isLoaded()).as("Bị chuyển về trang đăng nhập").isTrue();
        assertThat(loginPage.getErrorMessage()).as("Thông báo khi chưa đăng nhập")
                .contains("You can only access '/inventory.html' when you are logged in");
    }

    @Test(groups = {"regression"}, description = "Đăng xuất về trang đăng nhập, không vào lại được trang sản phẩm")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyLogoutEndsSession() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();

        LoginPage loginPage = inventory.header().logout();
        assertThat(loginPage.isLoaded()).as("Trang đăng nhập sau khi logout").isTrue();

        new WebActions().open(config.getRequired(ConfigKeys.BASE_URL).replaceAll("/+$", "") + "/inventory.html");
        assertThat(new LoginPage().getErrorMessage()).as("Không vào lại được trang sản phẩm sau logout")
                .contains("when you are logged in");
    }

    @Test(groups = {"regression"}, description = "Reset App State xóa giỏ hàng")
    @Severity(SeverityLevel.MINOR)
    public void verifyResetAppStateClearsCart() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        inventory.addToCart(inventory.getProductNames().get(0));
        assertThat(inventory.header().getCartCount()).as("Giỏ hàng trước khi reset").isEqualTo(1);

        inventory.header().resetAppState();

        assertThat(inventory.header().getCartCount()).as("Giỏ hàng sau khi reset").isZero();
    }
}
