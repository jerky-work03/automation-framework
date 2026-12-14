package com.automation.sites.skyline.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import org.assertj.core.api.SoftAssertions;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.sites.skyline.components.DailyForecastSection;
import com.automation.sites.skyline.data.DayForecast;
import com.automation.sites.skyline.pages.WeatherHomePage;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

/**
 * Forecast values are live (Open-Meteo), so the tests check structure and consistency: 7 consecutive days
 * starting today in the city's time zone, sane ranges, selection and unit conversion.
 */
@Feature("Dự báo 7 ngày")
public class DailyForecastTest extends BaseTest {

    private static final int DAYS = 7;

    /** Opens the page on Tokyo: a time zone different from the runner's, so "today" is really checked. */
    private WeatherHomePage openTokyo() {
        WeatherHomePage home = new WeatherHomePage().open();
        home.searchFor("Tokyo");
        return home.selectResult("Tokyo", "Nhật Bản");
    }

    /** Date as the site writes it, e.g. "14 thg 12". */
    private static String siteDate(LocalDate date) {
        return date.getDayOfMonth() + " thg " + date.getMonthValue();
    }

    @Test(groups = {"smoke", "regression"}, description = "Dự báo có 7 ngày liên tiếp bắt đầu từ hôm nay")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyForecastShowsSevenConsecutiveDays() {
        WeatherHomePage home = openTokyo();
        LocalDate today = LocalDate.now(ZoneId.of(home.getLocationTimezone()));

        List<DayForecast> days = home.dailyForecast().getDays();

        assertThat(days).as("Số ngày dự báo").hasSize(DAYS);
        assertThat(days).extracting(DayForecast::date).as("Ngày của từng dòng (theo giờ Tokyo)")
                .containsExactlyElementsOf(IntStream.range(0, DAYS)
                        .mapToObj(i -> siteDate(today.plusDays(i))).toList());
        assertThat(days.get(0).label()).as("Nhãn dòng đầu").isEqualTo("Hôm nay");
        assertThat(days.get(1).label()).as("Nhãn dòng thứ hai").isEqualTo("Ngày mai");
        assertThat(days).filteredOn(DayForecast::selected).as("Mặc định chọn hôm nay")
                .extracting(DayForecast::label).containsExactly("Hôm nay");
    }

    @Test(groups = {"regression"}, description = "Mỗi ngày dự báo có dữ liệu hợp lệ")
    @Severity(SeverityLevel.NORMAL)
    public void verifyEachDayHasValidValues() {
        List<DayForecast> days = openTokyo().dailyForecast().getDays();

        SoftAssertions soft = new SoftAssertions();
        for (DayForecast day : days) {
            String name = "[" + day.date() + "] ";
            soft.assertThat(day.condition()).as(name + "Mô tả thời tiết").isNotBlank();
            soft.assertThat(day.rainChance()).as(name + "Khả năng mưa (%)").isBetween(0, 100);
            soft.assertThat(day.rainMm()).as(name + "Lượng mưa (mm)").isGreaterThanOrEqualTo(0.0);
            soft.assertThat(day.high()).as(name + "Nhiệt độ cao nhất >= thấp nhất").isGreaterThanOrEqualTo(day.low());
            soft.assertThat(day.high()).as(name + "Nhiệt độ cao nhất (°C) trong khoảng thực tế").isBetween(-60, 60);
            soft.assertThat(day.low()).as(name + "Nhiệt độ thấp nhất (°C) trong khoảng thực tế").isBetween(-60, 60);
        }
        soft.assertAll();
    }

    @Test(groups = {"regression"}, description = "Bấm vào một ngày thì hiển thị chi tiết của ngày đó")
    @Severity(SeverityLevel.NORMAL)
    public void verifySelectingDayShowsItsDetails() {
        DailyForecastSection forecast = openTokyo().dailyForecast();
        int index = 2;

        forecast.selectDay(index);

        List<DayForecast> days = forecast.getDays();
        String date = days.get(index).date();
        assertThat(days).filteredOn(DayForecast::selected).as("Chỉ ngày được bấm được chọn")
                .extracting(DayForecast::date).containsExactly(date);
        assertThat(forecast.getRainDetailText()).as("Chi tiết mưa - nắng").contains("Ngày: " + date);
        assertThat(forecast.getHourlyLabel()).as("Dự báo theo giờ").contains("(" + date + ")");
    }

    @Test(groups = {"regression"}, description = "Đổi °C sang °F thì nhiệt độ được quy đổi đúng")
    @Severity(SeverityLevel.NORMAL)
    public void verifyFahrenheitToggleConvertsTemperatures() {
        DailyForecastSection forecast = openTokyo().dailyForecast();
        assertThat(forecast.getSelectedUnit()).as("Đơn vị mặc định").isEqualTo(DailyForecastSection.CELSIUS);
        List<DayForecast> celsius = forecast.getDays();

        List<DayForecast> fahrenheit = forecast.showUnit(DailyForecastSection.FAHRENHEIT).getDays();

        // Both units are rounded from the same raw value: |F - (C * 1.8 + 32)| <= 0.5 * 1.8 + 0.5 = 1.4
        SoftAssertions soft = new SoftAssertions();
        for (int i = 0; i < celsius.size(); i++) {
            DayForecast c = celsius.get(i);
            DayForecast f = fahrenheit.get(i);
            soft.assertThat((double) f.high()).as("[" + c.date() + "] Cao nhất " + c.high() + "°C -> °F")
                    .isCloseTo(c.high() * 1.8 + 32, within(1.4));
            soft.assertThat((double) f.low()).as("[" + c.date() + "] Thấp nhất " + c.low() + "°C -> °F")
                    .isCloseTo(c.low() * 1.8 + 32, within(1.4));
        }
        soft.assertAll();

        List<DayForecast> back = forecast.showUnit(DailyForecastSection.CELSIUS).getDays();
        assertThat(back).as("Đổi lại °C thì về giá trị ban đầu").isEqualTo(celsius);
    }
}
