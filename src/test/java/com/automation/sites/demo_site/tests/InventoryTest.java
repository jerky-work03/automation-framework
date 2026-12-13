package com.automation.sites.demo_site.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.demo_site.data.Product;
import com.automation.sites.demo_site.data.SortOption;
import com.automation.sites.demo_site.pages.InventoryPage;
import com.automation.sites.demo_site.pages.ProductDetailsPage;
import com.automation.sites.demo_site.support.DemoSiteSession;
import com.automation.utils.DataProviders;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Inventory")
public class InventoryTest extends BaseTest {

    private static final int EXPECTED_PRODUCT_COUNT = 6;

    @DataProvider(name = "sortOptions", parallel = true)
    public Object[][] sortOptions() {
        return DataProviders.oneColumn(Arrays.asList(SortOption.values()));
    }

    @Test(groups = {"smoke", "regression"}, description = "Trang sản phẩm hiển thị đủ sản phẩm, mỗi sản phẩm có giá")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyInventoryShowsAllProductsWithPrices() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();

        List<Product> products = inventory.getProducts();

        assertThat(products).as("Số sản phẩm").hasSize(EXPECTED_PRODUCT_COUNT);
        assertThat(products).as("Mọi sản phẩm có tên và giá > 0")
                .allSatisfy(p -> {
                    assertThat(p.name()).isNotBlank();
                    assertThat(p.price()).isGreaterThan(BigDecimal.ZERO);
                });
        assertThat(products).extracting(Product::name).as("Tên sản phẩm không trùng").doesNotHaveDuplicates();
    }

    @Test(groups = {"regression"}, dataProvider = "sortOptions", description = "Sắp xếp sản phẩm theo từng tiêu chí")
    @Severity(SeverityLevel.NORMAL)
    public void verifySortingOrdersProducts(SortOption option) {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();

        List<Product> sorted = inventory.sortBy(option).getProducts();

        assertThat(sorted).as("Thứ tự sản phẩm khi sort %s", option)
                .hasSize(EXPECTED_PRODUCT_COUNT)
                .isSortedAccordingTo(option.expectedOrder());
    }

    @Test(groups = {"regression"}, description = "Trang chi tiết hiển thị đúng tên và giá như trên danh sách")
    @Severity(SeverityLevel.NORMAL)
    public void verifyProductDetailsMatchInventory() {
        InventoryPage inventory = DemoSiteSession.loginAsStandardUser();
        Product listed = inventory.getProducts().get(0);

        ProductDetailsPage details = inventory.openProduct(listed.name());

        assertThat(details.getProduct()).as("Sản phẩm trên trang chi tiết").isEqualTo(listed);
        assertThat(details.backToProducts().isLoaded()).as("Quay lại danh sách sản phẩm").isTrue();
    }
}
