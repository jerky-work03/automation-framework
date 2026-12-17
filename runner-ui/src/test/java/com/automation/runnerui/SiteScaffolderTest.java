package com.automation.runnerui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Validation and generated files of the "add site" form. */
class SiteScaffolderTest {

    private static final String URL = "https://shop.example.com";
    private static final String SITES_CODE = "src/test/java/com/automation/sites/";

    @TempDir
    Path tmp;
    private SiteScaffolder scaffolder;

    @BeforeEach
    void setUp() throws IOException {
        scaffolder = new SiteScaffolder(TestProjects.create(tmp));
    }

    private static SiteRequest request(String name, String type, String url) {
        return new SiteRequest(name, type, url, true).normalized();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a", "Shop", "shop-abc", "1shop", "shop abc", "../evil", "shop.abc", "cửa_hàng",
            "class", "true", "con", "com1"})
    void badNamesAreRejected(String name) {
        assertThat(request(name, "ui", URL).validate()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "shop.example.com", "ftp://shop.example.com", "https://user:pw@shop.example.com",
            "https://shop.example.com/?a=1", "https://shop.example.com/#top", "https://a.com\nenv=prod"})
    void badUrlsAreRejected(String url) {
        assertThat(request("shop_abc", "ui", url).validate()).hasSize(1);
    }

    @Test
    void typeAndPermissionAreRequired() {
        assertThat(request("shop_abc", "soap", URL).validate()).hasSize(1);
        assertThat(new SiteRequest("shop_abc", "ui", URL, false).validate()).singleElement().asString()
                .contains("được phép");
        assertThat(new SiteRequest(null, null, null, true).normalized().validate()).hasSize(3);
        assertThat(request(" shop_abc ", "API", URL + "/v1/").validate()).isEmpty();
    }

    @Test
    void uiSiteGetsConfigPageAndTest() throws IOException {
        List<String> files = scaffolder.create(request("shop_abc", "ui", URL + "/"));

        assertThat(files).containsExactly("src/test/resources/sites/shop_abc.properties",
                SITES_CODE + "shop_abc/pages/HomePage.java", SITES_CODE + "shop_abc/tests/HomePageTest.java");
        for (String file : files) {
            assertThat(Files.readString(tmp.resolve(file))).as(file)
                    .doesNotContain("{{").doesNotContain("\r").endsWith("\n");
        }
        assertThat(Files.readString(tmp.resolve(files.get(0)))).contains("\nbase.url=" + URL + "\n");
        assertThat(Files.readString(tmp.resolve(files.get(2))))
                .startsWith("package com.automation.sites.shop_abc.tests;\n");
        assertThat(new ProjectCatalog(tmp).hasSite("shop_abc")).isTrue();
    }

    @Test
    void apiSiteGetsClientAndTestWithoutBrowser() throws IOException {
        List<String> files = scaffolder.create(request("shop_api", "api", URL));

        assertThat(files).contains(SITES_CODE + "shop_api/api/HealthApi.java",
                SITES_CODE + "shop_api/tests/HealthApiTest.java");
        assertThat(Files.readString(tmp.resolve(files.get(2)))).doesNotContain("BaseTest");
    }

    @Test
    void existingCodeIsNeverTouched() throws IOException {
        assertThatThrownBy(() -> scaffolder.create(request("shop", "ui", URL)))
                .isInstanceOf(SiteScaffolder.SiteExistsException.class);
        assertThat(Files.readString(tmp.resolve("src/test/resources/sites/shop.properties")))
                .isEqualTo("base.url=https://shop.example.com\n");

        // Code without a config file also counts as existing
        Files.createDirectories(tmp.resolve(SITES_CODE + "old_site"));
        assertThatThrownBy(() -> scaffolder.create(request("old_site", "ui", URL)))
                .isInstanceOf(SiteScaffolder.SiteExistsException.class);
        assertThat(tmp.resolve("src/test/resources/sites/old_site.properties")).doesNotExist();
    }

    @Test
    void failureHalfwayLeavesNothingBehind() throws IOException {
        // A file where the code folder must go: config is written first, then creating the package fails
        Files.createDirectories(tmp.resolve("src/test/java/com/automation"));
        Files.writeString(tmp.resolve("src/test/java/com/automation/sites"), "not a folder");

        assertThatThrownBy(() -> scaffolder.create(request("shop_abc", "ui", URL)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(tmp.resolve("src/test/resources/sites/shop_abc.properties")).doesNotExist();
        assertThat(tmp.resolve("src/test/java/com/automation/sites")).hasContent("not a folder");
    }
}
