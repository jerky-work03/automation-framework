package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.pages.LoginPage;

public class LoginTest extends BaseTest {

    @Test(groups = {"smoke", "regression"}, description = "Login thành công với tài khoản hợp lệ")
    public void verifyLoginSucceedsWithValidCredentials() {
        // Arrange
        LoginPage loginPage = new LoginPage().open();

        // Act
        InventoryPage inventoryPage = loginPage.loginAs(
                config.getRequired("demo_site.username.standard"),
                config.getRequired("demo_site.password"));

        // Assert
        assertThat(inventoryPage.isLoaded())
                .as("Trang danh sách sản phẩm hiển thị sau khi login")
                .isTrue();
        assertThat(inventoryPage.getPageTitle())
                .as("Tiêu đề trang sau khi login")
                .isEqualTo("Products");
        assertThat(inventoryPage.getProductCount())
                .as("Số sản phẩm hiển thị")
                .isPositive();
    }

    @Test(groups = {"regression"}, description = "Login thất bại khi tài khoản bị khóa")
    public void verifyLoginFailsWhenUserIsLockedOut() {
        LoginPage loginPage = new LoginPage().open();

        loginPage.loginExpectingError(
                config.getRequired("demo_site.username.locked"),
                config.getRequired("demo_site.password"));

        assertThat(loginPage.getErrorMessage())
                .as("Thông báo lỗi khi user bị khóa")
                .contains("locked out");
    }

    @Test(groups = {"regression"}, description = "Login thất bại khi để trống username")
    public void verifyLoginFailsWhenUsernameIsEmpty() {
        LoginPage loginPage = new LoginPage().open();

        loginPage.loginExpectingError("", config.getRequired("demo_site.password"));

        assertThat(loginPage.getErrorMessage())
                .as("Thông báo lỗi khi bỏ trống username")
                .contains("Username is required");
    }
}
