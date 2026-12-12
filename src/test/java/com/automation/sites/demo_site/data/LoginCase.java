package com.automation.sites.demo_site.data;

/** One row of {@code testdata/demo_site/login-data.json}. */
public record LoginCase(String caseName, String username, String password, String expectedError) {

    /** Shown as the test parameter in TestNG/Allure — the password is deliberately left out. */
    @Override
    public String toString() {
        return caseName;
    }
}
