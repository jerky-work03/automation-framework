package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.demo_site.data.CheckoutInfo;
import com.automation.sites.demo_site.data.Product;
import com.automation.sites.demo_site.pages.CartPage;
import com.automation.sites.demo_site.pages.CheckoutCompletePage;
import com.automation.sites.demo_site.pages.CheckoutInformationPage;
import com.automation.sites.demo_site.pages.CheckoutOverviewPage;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.support.DemoSiteSession;
import com.automation.utils.JsonReader;
import com.automation.utils.TestDataPaths;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Checkout")
public class CheckoutTest extends BaseTest {

    /** demo_site charges 8% tax on the item total, rounded to cents. */
    private static final BigDecimal TAX_RATE = new BigDecimal("0.08");

    @DataProvider(name = "missingInformation", parallel = true)
    public Object[][] missingInformation() {
        return JsonReader.toDataProvider(TestDataPaths.forCurrentSite("checkout-validation.json"), CheckoutInfo.class);
    }

    @Test(groups = {"smoke", "regression"}, description = "Đặt hàng thành công: tổng tiền, thuế đúng và giỏ được xóa")
    @Severity(SeverityLevel.BLOCKER)
    public void verifyCompleteCheckoutWithCorrectTotals() {
        // Arrange
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        List<Product> products = inventory.getProducts();
        List<Product> ordered = List.of(products.get(0), products.get(3));
        ordered.forEach(p -> inventory.addToCart(p.name()));
        BigDecimal expectedItemTotal = ordered.stream().map(Product::price).reduce(BigDecimal.ZERO, BigDecimal::add);

        // Act
        CheckoutOverviewPage overview = inventory.header().openCart().checkout().continueWith(CheckoutInfo.random());

        // Assert overview
        assertThat(overview.getItems()).as("Sản phẩm ở bước xác nhận").containsExactlyInAnyOrderElementsOf(ordered);
        assertThat(overview.getItemTotal()).as("Item total = tổng giá sản phẩm")
                .isEqualByComparingTo(expectedItemTotal);
        assertThat(overview.getTax()).as("Thuế bằng 8 phần trăm item total")
                .isEqualByComparingTo(expectedItemTotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP));
        assertThat(overview.getTotal()).as("Total = item total + thuế")
                .isEqualByComparingTo(overview.getItemTotal().add(overview.getTax()));

        // Act + assert completion
        CheckoutCompletePage complete = overview.finish();
        assertThat(complete.getConfirmationHeader()).as("Thông báo đặt hàng").isEqualTo("Thank you for your order!");
        assertThat(complete.header().getCartCount()).as("Giỏ hàng sau khi đặt hàng").isZero();
    }

    @Test(groups = {"regression"}, dataProvider = "missingInformation",
            description = "Bước nhập thông tin báo lỗi khi thiếu trường bắt buộc (data-driven từ JSON)")
    @Severity(SeverityLevel.NORMAL)
    public void verifyCheckoutRequiresCustomerInformation(CheckoutInfo info) {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        inventory.addToCart(inventory.getProductNames().get(0));
        CheckoutInformationPage information = inventory.header().openCart().checkout();

        information.continueExpectingError(info);

        assertThat(information.getErrorMessage()).as("Thông báo lỗi cho case '%s'", info.caseName())
                .contains(info.expectedError());
    }

    @Test(groups = {"regression"}, description = "Hủy ở bước nhập thông tin quay về giỏ hàng, giỏ hàng giữ nguyên")
    @Severity(SeverityLevel.MINOR)
    public void verifyCancelCheckoutReturnsToCart() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        Product product = inventory.getProducts().get(1);
        inventory.addToCart(product.name());

        CartPage cart = inventory.header().openCart().checkout().cancel();

        assertThat(cart.getItems()).as("Giỏ hàng sau khi hủy checkout").containsExactly(product);
    }
}
