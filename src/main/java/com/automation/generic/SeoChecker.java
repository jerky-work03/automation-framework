package com.automation.generic;

import java.util.Map;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

/** GEN-06: basic SEO — non-empty title, meta description, exactly one {@code <h1>}. */
public final class SeoChecker {

    private static final int TITLE_RECOMMENDED_MAX = 60;
    private static final int DESCRIPTION_RECOMMENDED_MAX = 160;

    private static final String COLLECT = String.join("\n",
            "const d = document.querySelector('meta[name=\"description\" i]');",
            "const c = document.querySelector('link[rel=\"canonical\" i]');",
            "return {",
            "  title: document.title || '',",
            "  description: d ? (d.getAttribute('content') || '') : '',",
            "  h1: document.querySelectorAll('h1').length,",
            "  canonical: c ? c.href : '',",
            "  lang: document.documentElement.getAttribute('lang') || ''",
            "};");

    private SeoChecker() {
    }

    public static CheckResult check(WebDriver driver) {
        CheckResult result = CheckResult.of("GEN-06", "Basic SEO (title, meta description, one <h1>)");
        @SuppressWarnings("unchecked")
        Map<String, Object> seo = (Map<String, Object>) ((JavascriptExecutor) driver).executeScript(COLLECT);

        String title = String.valueOf(seo.get("title")).trim();
        String description = String.valueOf(seo.get("description")).trim();
        long h1 = ((Number) seo.get("h1")).longValue();

        if (title.isEmpty()) {
            result.problem("<title> is missing or empty");
        } else if (title.length() > TITLE_RECOMMENDED_MAX) {
            result.note("Title is %d chars (recommended <= %d)", title.length(), TITLE_RECOMMENDED_MAX);
        }

        if (description.isEmpty()) {
            result.problem("<meta name=\"description\"> is missing or empty");
        } else {
            result.note("Meta description: %d chars", description.length());
            if (description.length() > DESCRIPTION_RECOMMENDED_MAX) {
                result.note("Meta description longer than %d chars may be truncated", DESCRIPTION_RECOMMENDED_MAX);
            }
        }

        if (h1 != 1) {
            result.problem("Expected exactly 1 <h1>, found %d", h1);
        }

        String canonical = String.valueOf(seo.get("canonical"));
        result.note(canonical.isEmpty() ? "No <link rel=\"canonical\">" : "Canonical: " + canonical);
        String lang = String.valueOf(seo.get("lang"));
        result.note(lang.isEmpty() ? "<html> has no lang attribute" : "lang=\"" + lang + "\"");
        return result;
    }
}
