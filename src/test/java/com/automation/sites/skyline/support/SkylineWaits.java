package com.automation.sites.skyline.support;

import java.util.function.Function;

import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.automation.core.driver.DriverManager;
import com.automation.core.waits.WaitUtils;

/** Skyline re-renders on every data load (React), so waits retry when an element is replaced mid-check. */
public final class SkylineWaits {

    private SkylineWaits() {
    }

    public static void until(Function<WebDriver, Boolean> condition) {
        new WebDriverWait(DriverManager.getDriver(), WaitUtils.defaultTimeout())
                .ignoring(StaleElementReferenceException.class)
                .until(condition);
    }
}
