package com.automation.sites.demo_site.data;

import java.util.Comparator;

/** Options of the inventory sort dropdown, with the order each one must produce. */
public enum SortOption {
    NAME_A_TO_Z("az", Comparator.comparing(Product::name)),
    NAME_Z_TO_A("za", Comparator.comparing(Product::name).reversed()),
    PRICE_LOW_TO_HIGH("lohi", Comparator.comparing(Product::price)),
    PRICE_HIGH_TO_LOW("hilo", Comparator.comparing(Product::price).reversed());

    private final String value;
    private final Comparator<Product> expectedOrder;

    SortOption(String value, Comparator<Product> expectedOrder) {
        this.value = value;
        this.expectedOrder = expectedOrder;
    }

    /** {@code value} attribute of the {@code <option>}. */
    public String value() {
        return value;
    }

    public Comparator<Product> expectedOrder() {
        return expectedOrder;
    }
}
