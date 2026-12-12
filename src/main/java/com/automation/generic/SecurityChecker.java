package com.automation.generic;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * GEN-09: HTTPS and security headers.
 * Fails when the page is not served over HTTPS or a header from {@code generic.security.required.headers}
 * is missing (default: X-Content-Type-Options, Strict-Transport-Security). Other recommended headers are notes.
 */
public final class SecurityChecker {

    private static final List<String> RECOMMENDED = List.of(
            "Content-Security-Policy", "X-Frame-Options", "Referrer-Policy", "Permissions-Policy");

    private SecurityChecker() {
    }

    public static CheckResult check(String url, HttpProbe probe, List<String> requiredHeaders) {
        CheckResult result = CheckResult.of("GEN-09", "HTTPS and security headers");
        if (!isHttps(url)) {
            result.problem("URL is not HTTPS: %s", url);
        }

        HttpProbe.Response response = probe.get(url);
        if (response.hasError()) {
            return result.problem("HTTP request failed: %s", response.error());
        }
        if (isHttps(url) && !isHttps(response.finalUrl())) {
            result.problem("HTTPS page redirects to non-HTTPS: %s", response.finalUrl());
        }

        for (String header : requiredHeaders) {
            Optional<String> value = response.header(header);
            if (value.isEmpty()) {
                result.problem("Missing header: %s", header);
            } else if (header.equalsIgnoreCase("X-Content-Type-Options")
                    && !value.get().trim().equalsIgnoreCase("nosniff")) {
                result.problem("X-Content-Type-Options should be 'nosniff' but is '%s'", value.get());
            } else {
                result.note("%s: %s", header, value.get());
            }
        }

        for (String header : RECOMMENDED) {
            if (requiredHeaders.stream().noneMatch(h -> h.equalsIgnoreCase(header))) {
                Optional<String> value = response.header(header);
                result.note(value.isPresent() ? header + ": " + value.get() : "Recommended header missing: " + header);
            }
        }
        return result;
    }

    private static boolean isHttps(String url) {
        return url.toLowerCase(Locale.ROOT).startsWith("https://");
    }
}
