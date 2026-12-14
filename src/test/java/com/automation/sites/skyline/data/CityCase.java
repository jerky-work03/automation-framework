package com.automation.sites.skyline.data;

/** One row of {@code testdata/skyline/cities.json}: what to type and which suggestion to pick. */
public record CityCase(String query, String name, String country, String timezone) {

    /** Shown as the test parameter in TestNG/Allure. */
    @Override
    public String toString() {
        return name + " (" + country + ")";
    }
}
