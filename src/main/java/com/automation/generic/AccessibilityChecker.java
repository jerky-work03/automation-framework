package com.automation.generic;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.openqa.selenium.WebDriver;

import com.automation.core.reporting.AllureAttachments;
import com.deque.html.axecore.results.CheckedNode;
import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.results.Rule;
import com.deque.html.axecore.selenium.AxeBuilder;

/**
 * GEN-08: accessibility scan with axe-core. Violations whose impact is listed in
 * {@code generic.a11y.fail.impacts} (default: critical) fail the check; others are reported as notes.
 */
public final class AccessibilityChecker {

    private static final int MAX_TARGETS_SHOWN = 3;

    private AccessibilityChecker() {
    }

    public static CheckResult check(WebDriver driver, Set<String> failImpacts) {
        CheckResult result = CheckResult.of("GEN-08", "No accessibility violations with impact " + failImpacts);
        Results results = new AxeBuilder().analyze(driver);
        if (results.isErrored()) {
            return result.problem("axe-core could not analyze the page: %s", results.getErrorMessage());
        }

        List<Rule> violations = results.getViolations();
        StringBuilder details = new StringBuilder();
        for (Rule rule : violations) {
            String impact = rule.getImpact() == null ? "unknown" : rule.getImpact().toLowerCase(Locale.ROOT);
            String line = String.format("[%s] %s - %s (%d element(s), e.g. %s)", impact, rule.getId(), rule.getHelp(),
                    rule.getNodes().size(), targets(rule.getNodes()));
            if (failImpacts.contains(impact)) {
                result.problem("%s", line);
            } else {
                result.note("%s", line);
            }
            details.append(line).append("\n  ").append(rule.getHelpUrl()).append("\n\n");
        }
        if (violations.isEmpty()) {
            result.note("axe-core found no violations");
        } else {
            AllureAttachments.text("axe-core violations", details.toString());
        }
        return result;
    }

    private static String targets(List<CheckedNode> nodes) {
        return nodes.stream()
                .limit(MAX_TARGETS_SHOWN)
                .map(n -> String.valueOf(n.getTarget()))
                .toList()
                .toString();
    }
}
