package com.automation.generic.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.SkipException;

import com.automation.core.reporting.AllureAttachments;
import com.automation.generic.CheckResult;
import com.automation.generic.GenericConfig;

/** Shared helpers for generic check tests: skip handling, Allure report, assertion. */
final class GenericCheckSupport {

    private GenericCheckSupport() {
    }

    /** Skips the test when the check is listed in {@code generic.skip}. */
    static void skipIfDisabled(GenericConfig config, String checkId) {
        if (config.isSkipped(checkId)) {
            throw new SkipException(checkId + " disabled via generic.skip");
        }
    }

    /** Attaches the check report, then skips or asserts that no problem was found. */
    static void verify(CheckResult result) {
        AllureAttachments.text(result.id() + " report", result.report());
        if (result.isSkipped()) {
            throw new SkipException(result.id() + ": " + result.skipReason());
        }
        assertThat(result.problems())
                .as("%s %s - problems found", result.id(), result.title())
                .isEmpty();
    }
}
