package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.demo_site.data.LoginCase;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.pages.LoginPage;
import com.automation.utils.FakerUtils;
import com.automation.utils.JsonReader;
import com.automation.utils.TestDataPaths;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Authentication")
public class LoginTest extends BaseTest {

    @DataProvider(name = "invalidLogins", parallel = true)
    public Object[][] invalidLogins() {
        return JsonReader.toDataProvider(TestDataPaths.forCurrentSite("login-data.json"), LoginCase.class);
    }

    @Test(groups = {"smoke", "regression"}, description = "Login thành công với tài khoản hợp lệ")
    @Severity(SeverityLevel.BLOCKER)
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
    @Severity(SeverityLevel.CRITICAL)
    public void verifyLoginFailsWhenUserIsLockedOut() {
        LoginPage loginPage = new LoginPage().open();

        loginPage.loginExpectingError(
                config.getRequired("demo_site.username.locked"),
                config.getRequired("demo_site.password"));

        assertThat(loginPage.getErrorMessage())
                .as("Thông báo lỗi khi user bị khóa")
                .contains("locked out");
    }

    @Test(groups = {"regression"}, dataProvider = "invalidLogins",
            description = "Login thất bại với dữ liệu không hợp lệ (data-driven từ JSON)")
    @Severity(SeverityLevel.NORMAL)
    public void verifyLoginShowsErrorForInvalidCredentials(LoginCase loginCase) {
        LoginPage loginPage = new LoginPage().open();

        loginPage.loginExpectingError(loginCase.username(), loginCase.password());

        assertThat(loginPage.getErrorMessage())
                .as("Thông báo lỗi cho case '%s'", loginCase.caseName())
                .contains(loginCase.expectedError());
    }

    @Test(groups = {"regression"}, description = "Login thất bại với user ngẫu nhiên không tồn tại")
    @Severity(SeverityLevel.NORMAL)
    public void verifyLoginFailsWhenUserDoesNotExist() {
        LoginPage loginPage = new LoginPage().open();

        loginPage.loginExpectingError(FakerUtils.username(), FakerUtils.strongPassword());

        assertThat(loginPage.getErrorMessage())
                .as("Thông báo lỗi khi user không tồn tại")
                .contains("Username and password do not match");
    }
}
