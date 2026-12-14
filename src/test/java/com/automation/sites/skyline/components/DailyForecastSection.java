package com.automation.sites.skyline.components;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import com.automation.core.base.BaseComponent;
import com.automation.core.driver.DriverManager;
import com.automation.core.waits.WaitUtils;
import com.automation.sites.skyline.data.DayForecast;
import com.automation.sites.skyline.support.SkylineWaits;

import io.qameta.allure.Step;

/** "Kế hoạch 7 ngày tới" section (#daily): one row per day, click a row to select it, °C / °F toggle. */
public class DailyForecastSection extends BaseComponent {

    public static final String CELSIUS = "°C";
    public static final String FAHRENHEIT = "°F";

    private final By rows = By.cssSelector("#daily .day-row");
    private final By rainDetailDate = By.cssSelector("#rain-sun-detail p");
    private final By hourlyLabel = By.cssSelector("#hourly .section-label");

    public DailyForecastSection() {
        super(By.id("daily"));
    }

    /** All rows in display order, once the list has been rendered. */
    public List<DayForecast> getDays() {
        WaitUtils.allVisible(rows);
        return DriverManager.getDriver().findElements(rows).stream().map(DailyForecastSection::toDay).toList();
    }

    /** Clicks the row at {@code index} (0 = today) and waits until it is marked as selected. */
    @Step("Select forecast day #{index}")
    public DailyForecastSection selectDay(int index) {
        By row = By.cssSelector("#daily .day-row:nth-child(" + (index + 1) + ")");
        actions.scrollIntoView(row);
        actions.click(row);
        SkylineWaits.until(d -> d.findElement(row).getText().contains(DayForecast.SELECTED_MARK));
        return this;
    }

    @Step("Show temperatures in {unit}")
    public DailyForecastSection showUnit(String unit) {
        By button = unitButton(unit);
        actions.scrollIntoView(button);
        actions.click(button);
        SkylineWaits.until(d -> isSelectedUnit(d.findElement(button)));
        return this;
    }

    public String getSelectedUnit() {
        return isSelectedUnit(WaitUtils.visible(unitButton(FAHRENHEIT))) ? FAHRENHEIT : CELSIUS;
    }

    /** Intro line of the rain / sun detail panel, e.g. "Ngày: 16 thg 12 (16 thg 12) · ...". */
    public String getRainDetailText() {
        return actions.getText(rainDetailDate);
    }

    /** Label of the hourly forecast, e.g. "DỰ BÁO THEO GIỜ (16 thg 12)". */
    public String getHourlyLabel() {
        return actions.getText(hourlyLabel);
    }

    private static By unitButton(String unit) {
        return By.xpath("//section[@id='daily']//button[normalize-space()='" + unit + "']");
    }

    private static boolean isSelectedUnit(WebElement button) {
        return List.of(button.getAttribute("class").split("\\s+")).contains("selected");
    }

    private static DayForecast toDay(WebElement row) {
        return DayForecast.parse(
                row.findElement(By.cssSelector(".day-name strong")).getText(),
                row.findElement(By.cssSelector(".day-name span")).getText(),
                row.findElement(By.cssSelector(".day-condition")).getText(),
                row.findElement(By.cssSelector(".day-rain")).getText(),
                row.findElement(By.cssSelector(".day-temp strong")).getText(),
                row.findElement(By.cssSelector(".day-temp span")).getText());
    }
}
