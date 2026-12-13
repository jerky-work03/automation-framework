package com.automation.utils;

import java.util.List;

/** Converts collections to the {@code Object[][]} shape TestNG {@code @DataProvider} expects. */
public final class DataProviders {

    private DataProviders() {
    }

    /** One test parameter per row: {@code [[item1], [item2], ...]}. */
    public static Object[][] oneColumn(List<?> items) {
        Object[][] rows = new Object[items.size()][1];
        for (int i = 0; i < items.size(); i++) {
            rows[i][0] = items.get(i);
        }
        return rows;
    }
}
