package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.demo_site.data.Product;
import com.automation.sites.demo_site.pages.CartPage;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.support.DemoSiteSession;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Cart")
public class CartTest extends BaseTest {

    @Test(groups = {"smoke", "regression"}, description = "Thêm sản phẩm vào giỏ cập nhật số trên icon giỏ hàng")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyAddingProductsUpdatesCartBadge() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        List<String> names = inventory.getProductNames();

        inventory.addToCart(names.get(0)).addToCart(names.get(1));

        assertThat(inventory.header().getCartCount()).as("Số trên icon giỏ hàng").isEqualTo(2);
        assertThat(inventory.isInCart(names.get(0))).as("Nút đổi thành Remove").isTrue();
    }

    @Test(groups = {"regression"}, description = "Bỏ sản phẩm ngay ở trang danh sách cập nhật lại giỏ hàng")
    @Severity(SeverityLevel.NORMAL)
    public void verifyRemovingProductOnInventoryUpdatesBadge() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        List<String> names = inventory.getProductNames();
        inventory.addToCart(names.get(0)).addToCart(names.get(1));

        inventory.removeFromCart(names.get(0));

        assertThat(inventory.header().getCartCount()).as("Số trên icon sau khi bỏ 1 sản phẩm").isEqualTo(1);
        assertThat(inventory.isInCart(names.get(0))).as("Sản phẩm đã bỏ").isFalse();
    }

    @Test(groups = {"regression"}, description = "Giỏ hàng hiển thị đúng sản phẩm và giá đã thêm")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyCartListsAddedProductsWithPrices() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        List<Product> products = inventory.getProducts();
        Product first = products.get(0);
        Product last = products.get(products.size() - 1);
        inventory.addToCart(first.name()).addToCart(last.name());

        CartPage cart = inventory.header().openCart();

        assertThat(cart.getItems()).as("Sản phẩm trong giỏ (tên + giá)").containsExactlyInAnyOrder(first, last);
    }

    @Test(groups = {"regression"}, description = "Xóa sản phẩm trong trang giỏ hàng")
    @Severity(SeverityLevel.NORMAL)
    public void verifyRemovingProductInCart() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        List<String> names = inventory.getProductNames();
        inventory.addToCart(names.get(0)).addToCart(names.get(1));
        CartPage cart = inventory.header().openCart();

        cart.remove(names.get(0));

        assertThat(cart.getItems()).extracting(Product::name).as("Sản phẩm còn lại trong giỏ")
                .containsExactly(names.get(1));
        assertThat(cart.header().getCartCount()).as("Số trên icon giỏ hàng").isEqualTo(1);
    }

    @Test(groups = {"regression"}, description = "Tiếp tục mua sắm không làm mất giỏ hàng")
    @Severity(SeverityLevel.NORMAL)
    public void verifyContinueShoppingKeepsCart() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        String product = inventory.getProductNames().get(2);
        inventory.addToCart(product);

        InventoryPage back = inventory.header().openCart().continueShopping();

        assertThat(back.header().getCartCount()).as("Giỏ hàng sau khi quay lại").isEqualTo(1);
        assertThat(back.isInCart(product)).as("Sản phẩm vẫn ở trạng thái Remove").isTrue();
    }
}
