package com.automation.generic.tests;

import static com.automation.generic.tests.GenericCheckSupport.skipIfDisabled;
import static com.automation.generic.tests.GenericCheckSupport.verify;

import java.time.Duration;

import org.openqa.selenium.WebDriver;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.base.BaseTest;
import com.automation.core.actions.WebActions;
import com.automation.core.config.ConfigKeys;
import com.automation.core.driver.DriverManager;
import com.automation.core.waits.WaitUtils;
import com.automation.generic.AccessibilityChecker;
import com.automation.generic.ConsoleLogChecker;
import com.automation.generic.FaviconAndNotFoundChecker;
import com.automation.generic.GenericConfig;
import com.automation.generic.GenericUrls;
import com.automation.generic.HttpProbe;
import com.automation.generic.ImageChecker;
import com.automation.generic.LinkChecker;
import com.automation.generic.PageLoadChecker;
import com.automation.generic.ResponsiveChecker;
import com.automation.generic.SeoChecker;
import com.automation.utils.DataProviders;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

/**
 * Generic checks that need a browser. Each check runs in its own fresh browser for every URL
 * (independent tests, per TEAM_RULES), so one failure never hides another.
 */
@Feature("Generic checks")
public class GenericBrowserChecksTest extends BaseTest {

    private final GenericConfig generic = GenericConfig.load();
    private final HttpProbe probe = new HttpProbe(generic.httpTimeout());
    private final WebActions actions = new WebActions();

    @DataProvider(name = "urls", parallel = true)
    public Object[][] urls() {
        return DataProviders.oneColumn(GenericUrls.resolve());
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-01 Trang tải được: HTTP 200, có <title>")
    @Severity(SeverityLevel.BLOCKER)
    public void verifyPageLoadsWithHttp200AndTitle(String url) {
        skipIfDisabled(generic, "GEN-01");
        openFully(url);
        verify(PageLoadChecker.checkAvailability(driver(), url, probe));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-02 Thời gian tải trang dưới ngưỡng")
    @Severity(SeverityLevel.NORMAL)
    public void verifyPageLoadTimeIsUnderLimit(String url) {
        skipIfDisabled(generic, "GEN-02");
        openFully(url);
        verify(PageLoadChecker.checkLoadTime(driver(), generic.loadMaxMillis(), pageLoadTimeout()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-03 Không có link gãy (4xx/5xx)")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyNoBrokenLinks(String url) {
        skipIfDisabled(generic, "GEN-03");
        openFully(url);
        verify(LinkChecker.check(driver(), probe, generic));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-04 Không có ảnh lỗi")
    @Severity(SeverityLevel.NORMAL)
    public void verifyNoBrokenImages(String url) {
        skipIfDisabled(generic, "GEN-04");
        openFully(url);
        verify(ImageChecker.check(driver(), probe, Duration.ofSeconds(10)));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-05 Không có lỗi JavaScript trên console")
    @Severity(SeverityLevel.NORMAL)
    public void verifyNoConsoleErrors(String url) {
        skipIfDisabled(generic, "GEN-05");
        openFully(url);
        verify(ConsoleLogChecker.check(driver(), generic.consoleIgnore()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-06 SEO cơ bản: title, meta description, 1 h1")
    @Severity(SeverityLevel.MINOR)
    public void verifyBasicSeo(String url) {
        skipIfDisabled(generic, "GEN-06");
        openFully(url);
        verify(SeoChecker.check(driver()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-07 Responsive: không có scroll ngang")
    @Severity(SeverityLevel.NORMAL)
    public void verifyNoHorizontalScrollOnViewports(String url) {
        skipIfDisabled(generic, "GEN-07");
        openFully(url);
        verify(ResponsiveChecker.check(driver(), generic.viewports(), pageLoadTimeout()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-08 Accessibility: không có vi phạm critical")
    @Severity(SeverityLevel.NORMAL)
    public void verifyNoCriticalAccessibilityViolations(String url) {
        skipIfDisabled(generic, "GEN-08");
        openFully(url);
        verify(AccessibilityChecker.check(driver(), generic.a11yFailImpacts()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-10a Có favicon và tải được")
    @Severity(SeverityLevel.MINOR)
    public void verifyFaviconLoads(String url) {
        skipIfDisabled(generic, "GEN-10");
        openFully(url);
        verify(FaviconAndNotFoundChecker.checkFavicon(driver(), probe));
    }

    /** Generic checks measure the whole page, so wait for the full load event (not just DOM ready). */
    private void openFully(String url) {
        actions.open(url);
        WaitUtils.fullyLoaded(pageLoadTimeout());
    }

    private WebDriver driver() {
        return DriverManager.getDriver();
    }

    private Duration pageLoadTimeout() {
        return Duration.ofSeconds(config.getInt(ConfigKeys.TIMEOUT_PAGE_LOAD, 30));
    }
}
