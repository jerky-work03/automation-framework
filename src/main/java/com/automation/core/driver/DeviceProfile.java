package com.automation.core.driver;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;

/**
 * A phone or tablet that Chrome / Edge emulate with {@code -Ddevice=<id>}: viewport in CSS pixels, pixel ratio,
 * touch and user agent. Devices are listed in {@code config/devices.properties}.
 */
public record DeviceProfile(String id, String name, int width, int height, double pixelRatio, String userAgent) {

    private static final String FILE = "config/devices.properties";

    /** Every device of {@code devices.properties}, sorted by id. */
    public static List<DeviceProfile> all() {
        Properties props = load();
        TreeSet<String> ids = new TreeSet<>();
        props.stringPropertyNames().forEach(key -> ids.add(key.substring(0, key.indexOf('.'))));
        return ids.stream().map(id -> parse(id, props)).toList();
    }

    /** The device with this id; the error lists the valid ids. */
    public static DeviceProfile of(String id) {
        return all().stream().filter(d -> d.id().equals(id)).findFirst().orElseThrow(() ->
                new IllegalArgumentException("Unknown device '" + id + "'. Use one of "
                        + all().stream().map(DeviceProfile::id).toList() + " (" + FILE + ")"));
    }

    /** ChromeDriver / EdgeDriver {@code mobileEmulation} option. */
    public Map<String, Object> mobileEmulation() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("width", width);
        metrics.put("height", height);
        metrics.put("pixelRatio", pixelRatio);
        metrics.put("touch", true);
        metrics.put("mobile", true);
        return Map.of("deviceMetrics", metrics, "userAgent", userAgent);
    }

    private static DeviceProfile parse(String id, Properties props) {
        try {
            return new DeviceProfile(id, required(props, id, "name"),
                    Integer.parseInt(required(props, id, "width")), Integer.parseInt(required(props, id, "height")),
                    Double.parseDouble(required(props, id, "pixelRatio")), required(props, id, "userAgent"));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Bad number for device '" + id + "' in " + FILE, e);
        }
    }

    private static String required(Properties props, String id, String field) {
        String value = props.getProperty(id + "." + field, "").trim();
        if (value.isEmpty()) {
            throw new IllegalStateException("Device '" + id + "' has no " + field + " in " + FILE);
        }
        return value;
    }

    private static Properties load() {
        Properties props = new Properties();
        try (InputStream in = DeviceProfile.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " not found on the classpath");
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + FILE, e);
        }
        return props;
    }
}
