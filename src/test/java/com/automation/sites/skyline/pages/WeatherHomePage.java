package com.automation.sites.skyline.pages;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import com.automation.core.base.BasePage;
import com.automation.core.driver.DriverManager;
import com.automation.sites.skyline.components.DailyForecastSection;
import com.automation.sites.skyline.data.SearchResult;
import com.automation.sites.skyline.support.SkylineWaits;

import io.qameta.allure.Step;

/**
 * Skyline's single page: city search, quick city buttons, the selected location and its weather.
 * Data is loaded client-side from Open-Meteo, so every action waits for the page to show the new state.
 */
public class WeatherHomePage extends BasePage {

    private static final String LOADING_TEXT = "Đang tải";
    /** Shown in the results box while a search request is in flight. */
    private static final String SEARCHING_TEXT = "Đang tra cứu";

    private final By searchInput = By.cssSelector(".search-box input");
    private final By clearButton = By.cssSelector(".search-box .clear-btn");
    private final By resultsBox = By.cssSelector(".search-results");
    private final By resultItems = By.cssSelector(".search-results .result-item");
    private final By emptyResult = By.cssSelector(".search-results .empty-result");
    private final By locationName = By.cssSelector(".current-location strong");
    private final By locationDetail = By.cssSelector(".current-location span");
    private final By currentCardLabel = By.cssSelector(".current-card .section-label");
    private final By statusTag = By.cssSelector(".location-strip .status-tag");

    private final DailyForecastSection dailyForecast = new DailyForecastSection();

    @Step("Open Skyline home page")
    public WeatherHomePage open() {
        openPath("/");
        // The page re-renders while loading: a plain visibility wait fails on the replaced element
        SkylineWaits.until(d -> d.findElement(searchInput).isDisplayed());
        waitForWeatherLoaded();
        return this;
    }

    @Override
    public boolean isLoaded() {
        return actions.isDisplayed(searchInput);
    }

    public DailyForecastSection dailyForecast() {
        return dailyForecast;
    }

    /** Types {@code query} and waits for suggestions or the "no result" message. */
    @Step("Search for '{query}'")
    public List<SearchResult> searchFor(String query) {
        actions.type(searchInput, query);
        // Results come from a debounced API call; meanwhile the box says "Đang tra cứu...". Wait until it is
        // done and the list (or the "no result" message) stays the same for one polling interval.
        AtomicReference<String> previous = new AtomicReference<>();
        SkylineWaits.until(d -> {
            String current = d.findElements(resultsBox).stream().map(WebElement::getText).findFirst().orElse("");
            return !current.isBlank() && !current.startsWith(SEARCHING_TEXT)
                    && current.equals(previous.getAndSet(current));
        });
        return getSearchResults();
    }

    public List<SearchResult> getSearchResults() {
        return DriverManager.getDriver().findElements(resultItems).stream().map(WeatherHomePage::toResult).toList();
    }

    private static SearchResult toResult(WebElement item) {
        return SearchResult.parse(item.findElement(By.tagName("b")).getText(),
                item.findElement(By.tagName("small")).getText());
    }

    /** Text shown when nothing matches, or "" when it is not shown. */
    public String getNoResultMessage() {
        return actions.count(emptyResult) == 0 ? "" : actions.getText(emptyResult);
    }

    public boolean areSearchResultsShown() {
        return actions.count(resultItems) + actions.count(emptyResult) > 0;
    }

    public String getSearchText() {
        return actions.getAttribute(searchInput, "value");
    }

    @Step("Clear the search box")
    public WeatherHomePage clearSearch() {
        actions.click(clearButton);
        SkylineWaits.until(d -> d.findElements(resultItems).isEmpty() && d.findElements(emptyResult).isEmpty());
        return this;
    }

    /** Clicks the suggestion with this name and country, then waits for that location's weather. */
    @Step("Select '{name}, {country}' in the suggestions")
    public WeatherHomePage selectResult(String name, String country) {
        SearchResult wanted = new SearchResult(name, country);
        AtomicReference<WebElement> match = new AtomicReference<>();
        try {
            SkylineWaits.until(d -> {
                match.set(d.findElements(resultItems).stream()
                        .filter(item -> toResult(item).equals(wanted)).findFirst().orElse(null));
                return match.get() != null;
            });
        } catch (TimeoutException e) {
            throw new IllegalStateException("No suggestion '" + name + ", " + country + "' in "
                    + getSearchResults(), e);
        }
        match.get().click();
        waitForLocation(name);
        return this;
    }

    /** Clicks one of the quick city buttons under the search box (Hồ Chí Minh, Tokyo, Paris...). */
    @Step("Pick quick city '{city}'")
    public WeatherHomePage pickQuickCity(String city) {
        By button = By.xpath("//section[contains(@aria-label,'Tra cứu nhanh')]//button[normalize-space()='"
                + city + "']");
        actions.scrollIntoView(button);
        actions.click(button);
        waitForLocation(city);
        return this;
    }

    public String getLocationName() {
        return actions.getText(locationName);
    }

    /** Country of the selected location, from "Nhật Bản · Múi giờ: Asia/Tokyo". */
    public String getLocationCountry() {
        return actions.getText(locationDetail).split("·")[0].trim();
    }

    /** IANA time zone of the selected location, e.g. "Asia/Tokyo". */
    public String getLocationTimezone() {
        String detail = actions.getText(locationDetail);
        return detail.substring(detail.lastIndexOf(':') + 1).trim();
    }

    /** Heading of the current-weather card, e.g. "HIỆN TẠI TẠI TOKYO". */
    public String getCurrentWeatherLabel() {
        return actions.getText(currentCardLabel);
    }

    private void waitForLocation(String name) {
        String upper = name.toUpperCase(new Locale("vi"));
        SkylineWaits.until(d -> d.findElement(locationName).getText().trim().equals(name)
                && d.findElement(currentCardLabel).getText().contains(upper));
        waitForWeatherLoaded();
    }

    private void waitForWeatherLoaded() {
        SkylineWaits.until(d -> !d.findElement(statusTag).getText().contains(LOADING_TEXT)
                && !d.findElements(By.cssSelector("#daily .day-row")).isEmpty());
    }
}
