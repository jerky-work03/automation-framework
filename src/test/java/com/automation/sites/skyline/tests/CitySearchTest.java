package com.automation.sites.skyline.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.assertj.core.api.SoftAssertions;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.skyline.data.CityCase;
import com.automation.sites.skyline.data.SearchResult;
import com.automation.sites.skyline.pages.WeatherHomePage;
import com.automation.utils.JsonReader;
import com.automation.utils.TestDataPaths;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

@Feature("Tìm kiếm thành phố")
public class CitySearchTest extends BaseTest {

    private static final String NO_RESULT_MESSAGE = "Không tìm thấy địa điểm phù hợp.";

    @DataProvider(name = "cities", parallel = true)
    public Object[][] cities() {
        return JsonReader.toDataProvider(TestDataPaths.forCurrentSite("cities.json"), CityCase.class);
    }

    @Test(groups = {"smoke", "regression"}, description = "Gõ tên thành phố hiện danh sách gợi ý phù hợp")
    @Severity(SeverityLevel.CRITICAL)
    public void verifySearchSuggestsMatchingCities() {
        WeatherHomePage home = new WeatherHomePage().open();

        List<SearchResult> results = home.searchFor("Tokyo");

        assertThat(results).as("Danh sách gợi ý khi tìm 'Tokyo'").isNotEmpty();
        assertThat(results.get(0)).as("Gợi ý đầu tiên").isEqualTo(new SearchResult("Tokyo", "Nhật Bản"));
        assertThat(results).as("Mọi gợi ý đều có tên và quốc gia")
                .allSatisfy(r -> {
                    assertThat(r.name()).isNotBlank();
                    assertThat(r.country()).isNotBlank();
                });
    }

    @Test(groups = {"smoke", "regression"}, dataProvider = "cities",
            description = "Chọn thành phố trong gợi ý thì hiển thị thời tiết của thành phố đó")
    @Severity(SeverityLevel.BLOCKER)
    public void verifySelectingCityShowsItsWeather(CityCase city) {
        WeatherHomePage home = new WeatherHomePage().open();

        home.searchFor(city.query());
        home.selectResult(city.name(), city.country());

        SoftAssertions soft = new SoftAssertions();
        soft.assertThat(home.getLocationName()).as("Tên địa điểm đang xem").isEqualTo(city.name());
        soft.assertThat(home.getLocationCountry()).as("Quốc gia").isEqualTo(city.country());
        soft.assertThat(home.getLocationTimezone()).as("Múi giờ").isEqualTo(city.timezone());
        soft.assertThat(home.getCurrentWeatherLabel()).as("Tiêu đề thẻ thời tiết hiện tại")
                .contains(city.name().toUpperCase(new Locale("vi")));
        soft.assertThat(home.areSearchResultsShown()).as("Danh sách gợi ý đóng lại sau khi chọn").isFalse();
        soft.assertAll();
    }

    @Test(groups = {"regression"}, description = "Tìm tên không tồn tại thì báo không tìm thấy")
    @Severity(SeverityLevel.NORMAL)
    public void verifyUnknownCityShowsNoResultMessage() {
        WeatherHomePage home = new WeatherHomePage().open();
        String before = home.getLocationName();

        List<SearchResult> results = home.searchFor("qwxzqwxz");

        assertThat(results).as("Không có gợi ý nào").isEmpty();
        assertThat(home.getNoResultMessage()).as("Thông báo không tìm thấy").isEqualTo(NO_RESULT_MESSAGE);
        assertThat(home.getLocationName()).as("Địa điểm đang xem không đổi").isEqualTo(before);
    }

    @Test(groups = {"regression"}, description = "Nút xóa làm trống ô tìm kiếm và đóng gợi ý")
    @Severity(SeverityLevel.MINOR)
    public void verifyClearButtonEmptiesSearch() {
        WeatherHomePage home = new WeatherHomePage().open();
        home.searchFor("Paris");

        home.clearSearch();

        assertThat(home.getSearchText()).as("Nội dung ô tìm kiếm").isEmpty();
        assertThat(home.areSearchResultsShown()).as("Danh sách gợi ý").isFalse();
    }

    @Test(groups = {"regression"}, description = "Bấm nút thành phố nhanh thì chuyển sang thành phố đó")
    @Severity(SeverityLevel.NORMAL)
    public void verifyQuickCityButtonSwitchesCity() {
        WeatherHomePage home = new WeatherHomePage().open();

        home.pickQuickCity("Hà Nội");

        assertThat(home.getLocationName()).as("Tên địa điểm đang xem").isEqualTo("Hà Nội");
        assertThat(home.getLocationCountry()).as("Quốc gia").isEqualTo("Việt Nam");
    }
}
