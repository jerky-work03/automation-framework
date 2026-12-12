package com.automation.core.base;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;

import com.automation.core.actions.WebActions;

/**
 * Parent of reusable UI parts that appear on several pages (header, footer, modal...).
 * Each component is anchored to a root locator.
 */
public abstract class BaseComponent {

    protected final Logger log = LogManager.getLogger(getClass());
    protected final WebActions actions = new WebActions();
    protected final By root;

    protected BaseComponent(By root) {
        this.root = root;
    }

    public boolean isDisplayed() {
        return actions.isDisplayed(root);
    }
}
