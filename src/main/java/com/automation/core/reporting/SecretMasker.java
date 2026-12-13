package com.automation.core.reporting;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Masks secrets before anything is written to logs or Allure (TEAM_RULES.md section 5.1).
 * Covers sensitive HTTP headers, JSON fields, form fields and URL query parameters.
 */
public final class SecretMasker {

    public static final String MASK = "******";

    private static final Set<String> SENSITIVE_HEADERS = Set.of(
            "authorization", "proxy-authorization", "cookie", "set-cookie", "x-api-key", "x-auth-token");

    private static final String SECRET_NAMES =
            "password|passwd|pwd|token|access_token|refresh_token|id_token|secret|client_secret|api_key|apikey";

    /** {@code "password": "abc"} -> {@code "password": "******"} (handles escaped quotes in the value). */
    private static final Pattern JSON_SECRET = Pattern.compile(
            "(\"(?:" + SECRET_NAMES + ")\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"", Pattern.CASE_INSENSITIVE);

    /** {@code password=abc&x=1} in form bodies and {@code ?token=abc} in URLs. */
    private static final Pattern PARAM_SECRET = Pattern.compile(
            "((?:^|[?&])(?:" + SECRET_NAMES + ")=)[^&#\\s]*", Pattern.CASE_INSENSITIVE);

    private SecretMasker() {
    }

    public static boolean isSensitiveHeader(String name) {
        return name != null && SENSITIVE_HEADERS.contains(name.toLowerCase(Locale.ROOT));
    }

    public static String maskHeader(String name, String value) {
        return isSensitiveHeader(name) ? MASK : value;
    }

    /** Masks secret values in a JSON or form-encoded body. Returns "" for null. */
    public static String maskBody(String body) {
        if (body == null) {
            return "";
        }
        String masked = JSON_SECRET.matcher(body).replaceAll("$1\"" + MASK + "\"");
        return PARAM_SECRET.matcher(masked).replaceAll("$1" + MASK);
    }

    public static String maskUrl(String url) {
        return url == null ? "" : PARAM_SECRET.matcher(url).replaceAll("$1" + MASK);
    }
}
