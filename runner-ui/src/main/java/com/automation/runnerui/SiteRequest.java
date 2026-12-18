package com.automation.runnerui;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import javax.lang.model.SourceVersion;

/**
 * The "add site" form. The name becomes a file name and a Java package, the URL a line in a properties file:
 * both must match a strict pattern before anything is written.
 */
public record SiteRequest(String name, String type, String baseUrl, boolean permitted) {

    public static final String UI = "ui";
    public static final String API = "api";
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{1,39}");
    /** Windows cannot create folders with these names. */
    private static final Pattern WINDOWS_RESERVED = Pattern.compile("con|prn|aux|nul|com[0-9]|lpt[0-9]");

    public SiteRequest normalized() {
        return new SiteRequest(trim(name), trim(type).toLowerCase(Locale.ROOT),
                trim(baseUrl).replaceAll("/+$", ""), permitted);
    }

    /** Validation errors in Vietnamese for the UI; empty = valid. Call on a {@link #normalized()} request. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (!NAME.matcher(name).matches()) {
            errors.add("Tên site phải là snake_case: 2-40 ký tự a-z, 0-9, _ và bắt đầu bằng chữ (ví dụ shop_abc)");
        } else if (SourceVersion.isKeyword(name) || WINDOWS_RESERVED.matcher(name).matches()) {
            errors.add("Tên site '" + name + "' là từ khóa của Java hoặc Windows, hãy chọn tên khác");
        }
        if (!Set.of(UI, API).contains(type)) {
            errors.add("Loại site phải là 'ui' hoặc 'api'");
        }
        if (!RunRequest.isHttpUrl(baseUrl)) {
            errors.add("Base URL phải là http(s)://...: '" + baseUrl + "'");
        } else {
            URI uri = URI.create(baseUrl);
            if (uri.getRawUserInfo() != null) {
                errors.add("Không ghi tài khoản/mật khẩu trong Base URL");
            }
            if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
                errors.add("Base URL không được có phần ?... hoặc #...");
            }
        }
        if (!permitted) {
            errors.add("Cần xác nhận team được phép kiểm thử website này");
        }
        return errors;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
