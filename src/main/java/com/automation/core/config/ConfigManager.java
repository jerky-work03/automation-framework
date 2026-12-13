package com.automation.core.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Reads configuration with the following priority (high -> low).
 * <ol>
 *   <li>JVM system property ({@code -Dkey=value})</li>
 *   <li>Environment variable ({@code KEY_NAME}, e.g. {@code base.url -> BASE_URL})</li>
 *   <li>{@code sites/<site>.local.properties} — personal secrets on a developer machine, git-ignored</li>
 *   <li>{@code sites/<site>-<env>.properties}</li>
 *   <li>{@code sites/<site>.properties}</li>
 *   <li>{@code config/default.properties}</li>
 * </ol>
 * Files are loaded from the classpath once and shared across threads (read-only).
 */
public final class ConfigManager {

    private static final Logger LOG = LogManager.getLogger(ConfigManager.class);

    private static final String DEFAULT_FILE = "config/default.properties";
    private static final String SITES_DIR = "sites/";

    private static volatile ConfigManager instance;

    private final Properties fileProperties = new Properties();

    private ConfigManager() {
        loadFromClasspath(DEFAULT_FILE, true);
        String site = resolve(ConfigKeys.SITE);
        String env = resolve(ConfigKeys.ENV);
        if (site != null && !site.isBlank()) {
            loadFromClasspath(SITES_DIR + site + ".properties", false);
            if (env != null && !env.isBlank()) {
                loadFromClasspath(SITES_DIR + site + "-" + env + ".properties", false);
            }
            if (loadFromClasspath(SITES_DIR + site + ".local.properties", false)) {
                LOG.info("Loaded local overrides sites/{}.local.properties (git-ignored)", site);
            }
        }
        LOG.info("Configuration loaded: site={}, env={}", site, env);
    }

    public static ConfigManager getInstance() {
        if (instance == null) {
            synchronized (ConfigManager.class) {
                if (instance == null) {
                    instance = new ConfigManager();
                }
            }
        }
        return instance;
    }

    /** Returns the value or {@code null} when the key is not defined anywhere. */
    public String get(String key) {
        return resolve(key);
    }

    public String get(String key, String defaultValue) {
        String value = resolve(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    /** Returns the value or throws when the key is missing — use for mandatory settings. */
    public String getRequired(String key) {
        String value = resolve(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required config '" + key
                    + "'. Set it in sites/<site>.properties, as -D" + key
                    + " or as env var " + toEnvName(key));
        }
        return value;
    }

    public int getInt(String key, int defaultValue) {
        String value = resolve(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Config '" + key + "' must be an integer but was: " + value, e);
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = resolve(key);
        return value == null || value.isBlank() ? defaultValue : Boolean.parseBoolean(value.trim());
    }

    private String resolve(String key) {
        String value = System.getProperty(key);
        if (value != null) {
            return value;
        }
        value = System.getenv(toEnvName(key));
        if (value != null) {
            return value;
        }
        return fileProperties.getProperty(key);
    }

    private static String toEnvName(String key) {
        return key.replace('.', '_').replace('-', '_').toUpperCase(Locale.ROOT);
    }

    /** Returns true when the file existed and was loaded. */
    private boolean loadFromClasspath(String path, boolean required) {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                if (required) {
                    throw new IllegalStateException("Config file not found on classpath: " + path);
                }
                LOG.debug("Optional config file not found: {}", path);
                return false;
            }
            Properties props = new Properties();
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            fileProperties.putAll(props);
            LOG.debug("Loaded config file: {}", path);
            return true;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read config file: " + path, e);
        }
    }
}
