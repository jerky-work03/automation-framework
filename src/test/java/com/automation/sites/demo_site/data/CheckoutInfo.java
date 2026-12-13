package com.automation.sites.demo_site.data;

import com.automation.utils.FakerUtils;

/** Customer data for checkout step one; also a row of {@code checkout-validation.json}. */
public record CheckoutInfo(String caseName, String firstName, String lastName, String postalCode,
                           String expectedError) {

    /** Valid random customer — unique per test so parallel runs never share data. */
    public static CheckoutInfo random() {
        return new CheckoutInfo("random", FakerUtils.firstName(), FakerUtils.lastName(), FakerUtils.postalCode(),
                null);
    }

    @Override
    public String toString() {
        return caseName;
    }
}
