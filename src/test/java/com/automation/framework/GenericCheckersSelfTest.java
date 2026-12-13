package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.core.actions.WebActions;
import com.automation.core.driver.DriverManager;
import com.automation.framework.support.FixtureServer;
import com.automation.generic.AccessibilityChecker;
import com.automation.generic.CheckResult;
import com.automation.generic.ConsoleLogChecker;
import com.automation.generic.FaviconAndNotFoundChecker;
import com.automation.generic.GenericConfig;
import com.automation.generic.HttpProbe;
import com.automation.generic.ImageChecker;
import com.automation.generic.LinkChecker;
import com.automation.generic.PageLoadChecker;
import com.automation.generic.ResponsiveChecker;
import com.automation.generic.SecurityChecker;
import com.automation.generic.SeoChecker;

/**
 * Proves every generic checker passes on a known-good page and catches the defect on a known-bad page
 * (no false positives, no false negatives). Uses a local {@link FixtureServer} - no external site.
 * Needs a browser (Chrome by default); console check is Chrome/Edge only.
 */
public class GenericCheckersSelfTest extends BaseTest {

    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final List<int[]> VIEWPORTS = List.of(new int[] {1280, 800}, new int[] {375, 812});

    private final HttpProbe probe = new HttpProbe(Duration.ofSeconds(5));
    private final WebActions actions = new WebActions();
    private FixtureServer server;
    private FixtureServer soft404Server;

    @BeforeClass(alwaysRun = true)
    public void startServers() throws IOException {
        server = FixtureServer.start();
        soft404Server = FixtureServer.start(true);
    }

    @AfterClass(alwaysRun = true)
    public void stopServers() {
        if (server != null) {
            server.close();
        }
        if (soft404Server != null) {
            soft404Server.close();
        }
    }

    @Test(groups = {"framework"}, description = "GEN-01/02: trang tốt pass, trang không có title bị bắt")
    public void verifyPageLoadChecks() {
        actions.open(server.url("/good"));
        assertPassed(PageLoadChecker.checkAvailability(driver(), server.url("/good"), probe));
        // Generous limit: this self-test checks the logic (pass under limit, fail over it), not machine speed.
        assertPassed(PageLoadChecker.checkLoadTime(driver(), 60_000, WAIT));
        assertThat(PageLoadChecker.checkLoadTime(driver(), -1, WAIT).problems())
                .as("Ngưỡng âm phải luôn fail").singleElement().asString().contains("limit -1 ms");

        actions.open(server.url("/bad"));
        assertFailedWith(PageLoadChecker.checkAvailability(driver(), server.url("/bad"), probe), "<title> is empty");
        assertFailedWith(PageLoadChecker.checkAvailability(driver(), server.url("/nope"), probe), "HTTP status 404");
    }

    @Test(groups = {"framework"}, description = "GEN-03: link gãy bị bắt, link tốt pass")
    public void verifyLinkChecker() {
        GenericConfig config = GenericConfig.load();
        actions.open(server.url("/good"));
        CheckResult good = LinkChecker.check(driver(), probe, config);
        assertPassed(good);
        assertThat(good.notes()).as("Link 401 (cần đăng nhập) chỉ là note, không phải link gãy")
                .anyMatch(n -> n.contains("/protected -> HTTP 401"));

        actions.open(server.url("/bad"));
        assertFailedWith(LinkChecker.check(driver(), probe, config), "/missing-page -> HTTP 404");
    }

    @Test(groups = {"framework"}, description = "GEN-04: ảnh lỗi bị bắt, ảnh tốt pass")
    public void verifyImageChecker() {
        actions.open(server.url("/good"));
        assertPassed(ImageChecker.check(driver(), probe, WAIT));

        actions.open(server.url("/bad"));
        assertFailedWith(ImageChecker.check(driver(), probe, WAIT), "/missing.png -> HTTP 404");
    }

    @Test(groups = {"framework"}, description = "GEN-05: console.error bị bắt, có thể ignore bằng regex")
    public void verifyConsoleLogChecker() {
        actions.open(server.url("/good"));
        CheckResult good = ConsoleLogChecker.check(driver(), Optional.empty());
        String browser = ((HasCapabilities) driver()).getCapabilities().getBrowserName();
        if (good.isSkipped()) {
            assertThat(browser).as("GEN-05 chỉ được skip trên trình duyệt không hỗ trợ console log")
                    .doesNotContainIgnoringCase("chrome").doesNotContainIgnoringCase("edge");
            return;
        }
        assertPassed(good);

        actions.open(server.url("/bad"));
        assertFailedWith(ConsoleLogChecker.check(driver(), Optional.of(Pattern.compile("favicon"))),
                "fixture boom");

        actions.open(server.url("/bad"));
        CheckResult ignored = ConsoleLogChecker.check(driver(),
                Optional.of(Pattern.compile("fixture boom|favicon|missing")));
        assertThat(ignored.problems()).as("Lỗi đã ignore không được tính").isEmpty();
    }

    @Test(groups = {"framework"}, description = "GEN-06: thiếu title/description, nhiều h1 bị bắt")
    public void verifySeoChecker() {
        actions.open(server.url("/good"));
        assertPassed(SeoChecker.check(driver()));

        actions.open(server.url("/bad"));
        CheckResult bad = SeoChecker.check(driver());
        assertThat(bad.problems()).as("Các lỗi SEO của trang xấu").hasSize(3)
                .anyMatch(p -> p.contains("<title>"))
                .anyMatch(p -> p.contains("description"))
                .anyMatch(p -> p.contains("found 2"));
    }

    @Test(groups = {"framework"}, description = "GEN-07: phần tử quá rộng gây scroll ngang bị bắt")
    public void verifyResponsiveChecker() {
        actions.open(server.url("/good"));
        assertPassed(ResponsiveChecker.check(driver(), VIEWPORTS, WAIT));

        actions.open(server.url("/bad"));
        CheckResult bad = ResponsiveChecker.check(driver(), VIEWPORTS, WAIT);
        assertThat(bad.problems()).as("Scroll ngang ở mọi viewport").hasSize(2)
                .allMatch(p -> p.contains("horizontal scroll") && p.contains("div#too-wide"));
    }

    @Test(groups = {"framework"}, description = "GEN-08: ảnh thiếu alt (critical) bị axe bắt")
    public void verifyAccessibilityChecker() {
        actions.open(server.url("/good"));
        assertPassed(AccessibilityChecker.check(driver(), Set.of("critical")));

        actions.open(server.url("/bad"));
        assertFailedWith(AccessibilityChecker.check(driver(), Set.of("critical")), "image-alt");
    }

    @Test(groups = {"framework"}, description = "GEN-09: HTTP thường và thiếu header bị bắt")
    public void verifySecurityChecker() {
        List<String> required = List.of("X-Content-Type-Options", "Strict-Transport-Security");

        CheckResult good = SecurityChecker.check(server.url("/good"), probe, required);
        assertThat(good.problems()).as("Trang tốt chỉ lỗi vì fixture chạy HTTP thường")
                .singleElement().asString().startsWith("URL is not HTTPS");

        CheckResult bad = SecurityChecker.check(server.url("/bad"), probe, required);
        assertThat(bad.problems()).hasSize(3)
                .anyMatch(p -> p.equals("Missing header: X-Content-Type-Options"))
                .anyMatch(p -> p.equals("Missing header: Strict-Transport-Security"));
    }

    @Test(groups = {"framework"}, description = "GEN-10: thiếu favicon và soft-404 bị bắt")
    public void verifyFaviconAndNotFoundChecker() {
        actions.open(server.url("/good"));
        assertPassed(FaviconAndNotFoundChecker.checkFavicon(driver(), probe));
        actions.open(server.url("/bad"));
        assertFailedWith(FaviconAndNotFoundChecker.checkFavicon(driver(), probe), "/favicon.ico -> HTTP 404");

        assertPassed(FaviconAndNotFoundChecker.checkNotFoundPage(server.url("/good"), probe));
        assertFailedWith(FaviconAndNotFoundChecker.checkNotFoundPage(soft404Server.url("/good"), probe), "Soft 404");
    }

    private static WebDriver driver() {
        return DriverManager.getDriver();
    }

    private static void assertPassed(CheckResult result) {
        assertThat(result.problems()).as("%s phải pass trên trang tốt. Report:%n%s", result.id(), result.report())
                .isEmpty();
    }

    private static void assertFailedWith(CheckResult result, String expectedProblem) {
        assertThat(result.problems()).as("%s phải bắt lỗi '%s'. Report:%n%s", result.id(), expectedProblem,
                result.report()).anyMatch(p -> p.contains(expectedProblem));
    }
}
