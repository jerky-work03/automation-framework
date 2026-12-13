package com.automation.sites.demo_site.data;

import java.math.BigDecimal;

/** A product as shown in the inventory, cart or checkout overview. */
public record Product(String name, BigDecimal price) {

    /** Parses a price label such as {@code "$29.99"} or {@code "Item total: $29.99"}. */
    public static BigDecimal parsePrice(String label) {
        int dollar = label.lastIndexOf('$');
        if (dollar < 0) {
            throw new IllegalArgumentException("No $ amount in label: " + label);
        }
        return new BigDecimal(label.substring(dollar + 1).trim());
    }
}
