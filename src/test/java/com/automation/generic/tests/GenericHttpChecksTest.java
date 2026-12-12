package com.automation.generic.tests;

import static com.automation.generic.tests.GenericCheckSupport.skipIfDisabled;
import static com.automation.generic.tests.GenericCheckSupport.verify;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.automation.generic.FaviconAndNotFoundChecker;
import com.automation.generic.GenericConfig;
import com.automation.generic.GenericUrls;
import com.automation.generic.HttpProbe;
import com.automation.generic.SecurityChecker;
import com.automation.utils.DataProviders;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;

/** Generic checks that only need HTTP (no browser) — fast and cheap. */
@Feature("Generic checks")
public class GenericHttpChecksTest {

    private final GenericConfig generic = GenericConfig.load();
    private final HttpProbe probe = new HttpProbe(generic.httpTimeout());

    @DataProvider(name = "urls", parallel = true)
    public Object[][] urls() {
        return DataProviders.oneColumn(GenericUrls.resolve());
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-09 Dùng HTTPS và có security headers")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyHttpsAndSecurityHeaders(String url) {
        skipIfDisabled(generic, "GEN-09");
        verify(SecurityChecker.check(url, probe, generic.securityRequiredHeaders()));
    }

    @Test(groups = {"generic"}, dataProvider = "urls", description = "GEN-10b URL không tồn tại trả về 404")
    @Severity(SeverityLevel.MINOR)
    public void verifyUnknownUrlReturns404(String url) {
        skipIfDisabled(generic, "GEN-10");
        verify(FaviconAndNotFoundChecker.checkNotFoundPage(url, probe));
    }
}
