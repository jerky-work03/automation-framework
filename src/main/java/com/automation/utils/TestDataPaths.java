package com.automation.utils;

import java.io.InputStream;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/** Resolves test data files from the classpath: {@code <testdata.dir>/<site>/<file>}. */
public final class TestDataPaths {

    private TestDataPaths() {
    }

    /** Classpath path of a data file for the current site, e.g. {@code testdata/demo_site/login-data.json}. */
    public static String forCurrentSite(String fileName) {
        ConfigManager config = ConfigManager.getInstance();
        String root = config.get(ConfigKeys.TEST_DATA_DIR, "testdata");
        return root + "/" + config.getRequired(ConfigKeys.SITE) + "/" + fileName;
    }

    /** Opens a classpath resource or throws a clear error when it is missing. Caller must close the stream. */
    public static InputStream open(String classpathPath) {
        InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(classpathPath);
        if (in == null) {
            throw new IllegalStateException("Test data file not found on classpath: " + classpathPath);
        }
        return in;
    }
}
