package com.automation.core.listeners;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Retries a failed test up to {@code retry.count} times.
 * Default: 1 retry on CI (env {@code CI=true}, set automatically by GitHub Actions), 0 locally.
 * Retry hides symptoms only — flaky tests must still be fixed (TEAM_RULES.md section 6).
 */
public class RetryAnalyzer implements IRetryAnalyzer {

    private static final Logger LOG = LogManager.getLogger(RetryAnalyzer.class);

    private final int maxRetries = resolveMaxRetries();
    private int attempts;

    @Override
    public boolean retry(ITestResult result) {
        if (attempts < maxRetries) {
            attempts++;
            LOG.warn("Retrying '{}' ({}/{}) after: {}", result.getName(), attempts, maxRetries,
                    result.getThrowable() == null ? "unknown" : result.getThrowable().getMessage());
            return true;
        }
        return false;
    }

    static int resolveMaxRetries() {
        String onCi = System.getenv("CI");
        int defaultRetries = "true".equalsIgnoreCase(onCi) ? 1 : 0;
        return Math.max(0, ConfigManager.getInstance().getInt(ConfigKeys.RETRY_COUNT, defaultRetries));
    }
}
