package com.automation.runnerui;

/**
 * Files of a new site. Placeholders: {@code {{site}}}, {@code {{baseUrl}}}.
 * Generated code must pass the framework's Checkstyle rules and TEAM_RULES.md.
 */
final class SiteTemplates {

    static final String CONFIG = """
            # ==========================================================
            # {{site}}
            #   mvn clean test -Dsite={{site}} -Dsuite=smoke
            # ==========================================================
            base.url={{baseUrl}}

            # Override defaults when needed (full list: src/main/resources/config/default.properties)
            # timeout.explicit=15
            # generic.skip=GEN-05

            # NEVER put real credentials here: use {{site}}.local.properties (git-ignored),
            # environment variables or GitHub Secrets. See docs/ADD_NEW_SITE.md, step 2.
            """;

    static final String PAGE = """
            package com.automation.sites.{{site}}.pages;

            import org.openqa.selenium.By;

            import com.automation.core.base.BasePage;

            import io.qameta.allure.Step;

            /** Home page of {{site}}. */
            public class HomePage extends BasePage {

                // Starting point only: replace with an element unique to this page, e.g. [data-testid='main-menu']
                private final By keyElement = By.cssSelector("body");

                @Step("Open home page")
                public HomePage open() {
                    openPath("/");
                    return this;
                }

                @Override
                public boolean isLoaded() {
                    return actions.isDisplayed(keyElement);
                }
            }
            """;

    static final String PAGE_TEST = """
            package com.automation.sites.{{site}}.tests;

            import static org.assertj.core.api.Assertions.assertThat;

            import org.testng.annotations.Test;

            import com.automation.base.BaseTest;
            import com.automation.sites.{{site}}.pages.HomePage;

            import io.qameta.allure.Feature;
            import io.qameta.allure.Severity;
            import io.qameta.allure.SeverityLevel;

            @Feature("Home page")
            public class HomePageTest extends BaseTest {

                @Test(groups = {"smoke", "regression"}, description = "Trang chủ mở được và có tiêu đề")
                @Severity(SeverityLevel.BLOCKER)
                public void verifyHomePageOpens() {
                    HomePage homePage = new HomePage().open();

                    assertThat(homePage.isLoaded()).as("Trang chủ hiển thị").isTrue();
                    assertThat(homePage.getTitle()).as("Tiêu đề trang chủ").isNotBlank();
                }
            }
            """;

    static final String API_CLIENT = """
            package com.automation.sites.{{site}}.api;

            import com.automation.core.base.BaseApiClient;

            import io.restassured.response.Response;

            /** Availability of the {{site}} API. Add one client per resource next to this class. */
            public class HealthApi extends BaseApiClient {

                // Starting point only: replace "/" with the API's health endpoint, e.g. "/health"
                public Response check() {
                    return request().get("/");
                }
            }
            """;

    static final String API_TEST = """
            package com.automation.sites.{{site}}.tests;

            import static org.assertj.core.api.Assertions.assertThat;

            import org.testng.annotations.Test;

            import com.automation.sites.{{site}}.api.HealthApi;

            import io.qameta.allure.Feature;
            import io.qameta.allure.Severity;
            import io.qameta.allure.SeverityLevel;

            @Feature("API - Health")
            public class HealthApiTest {

                private final HealthApi healthApi = new HealthApi();

                // The root of many APIs answers 404: only a server error fails here. With a real health
                // endpoint in HealthApi, change this to isEqualTo(200).
                @Test(groups = {"smoke", "regression", "api"}, description = "API phản hồi, không lỗi server")
                @Severity(SeverityLevel.BLOCKER)
                public void verifyApiResponds() {
                    assertThat(healthApi.check().statusCode()).as("HTTP status").isLessThan(500);
                }
            }
            """;

    private SiteTemplates() {
    }
}
