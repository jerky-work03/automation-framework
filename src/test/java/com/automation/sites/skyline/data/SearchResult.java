package com.automation.sites.skyline.data;

/** One suggestion under the search box, e.g. name "Tokyo", country "Nhật Bản". */
public record SearchResult(String name, String country) {

    /** Parses the item's two lines: {@code name} and {@code "country · 35.69° N, 139.69° E"}. */
    public static SearchResult parse(String name, String detail) {
        int dot = detail.indexOf('·');
        String country = dot >= 0 ? detail.substring(0, dot) : detail;
        return new SearchResult(name.trim(), country.trim());
    }
}
