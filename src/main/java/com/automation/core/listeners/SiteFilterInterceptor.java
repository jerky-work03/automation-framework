package com.automation.core.listeners;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.IMethodInstance;
import org.testng.IMethodInterceptor;
import org.testng.ITestContext;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Runs only the tests of the current site: a test under {@code com.automation.sites.<name>} is kept only when
 * {@code <name>} equals {@code -Dsite}. Tests outside {@code com.automation.sites} are never filtered.
 * This lets one suite (smoke, regression...) serve every site: {@code mvn test -Dsite=restful_booker}.
 */
public class SiteFilterInterceptor implements IMethodInterceptor {

    private static final Logger LOG = LogManager.getLogger(SiteFilterInterceptor.class);
    private static final String SITES_PACKAGE = "com.automation.sites.";

    @Override
    public List<IMethodInstance> intercept(List<IMethodInstance> methods, ITestContext context) {
        String site = ConfigManager.getInstance().getRequired(ConfigKeys.SITE);
        List<IMethodInstance> kept = new ArrayList<>();
        int filtered = 0;
        for (IMethodInstance method : methods) {
            String pkg = method.getMethod().getRealClass().getPackageName();
            if (!pkg.startsWith(SITES_PACKAGE) || site.equals(siteOf(pkg))) {
                kept.add(method);
            } else {
                filtered++;
            }
        }
        if (filtered > 0) {
            LOG.info("Site '{}': running {} test(s), skipped {} test(s) of other sites", site, kept.size(), filtered);
        }
        return kept;
    }

    private static String siteOf(String pkg) {
        String rest = pkg.substring(SITES_PACKAGE.length());
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }
}
