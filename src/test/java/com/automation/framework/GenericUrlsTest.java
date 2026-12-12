package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.testng.annotations.Test;

import com.automation.generic.GenericConfig;
import com.automation.generic.GenericUrls;

/**
 * Self-test of URL resolution for the generic checks. Uses JVM system properties, so all cases run
 * sequentially inside one method and always restore the previous values.
 */
public class GenericUrlsTest {

    @Test(groups = {"framework"}, description = "GenericUrls: đọc từ -D, từ file, fallback base.url, báo lỗi URL sai")
    public void verifyUrlResolutionOrderAndValidation() {
        String oldUrls = System.getProperty(GenericConfig.URLS);
        String oldFile = System.getProperty(GenericConfig.URLS_FILE);
        try {
            System.setProperty(GenericConfig.URLS, " https://a.example ,https://b.example/x, https://a.example ");
            assertThat(GenericUrls.resolve()).as("Danh sách inline, bỏ khoảng trắng và trùng lặp")
                    .containsExactly("https://a.example", "https://b.example/x");

            System.setProperty(GenericConfig.URLS, "");
            System.setProperty(GenericConfig.URLS_FILE, "generic/urls-example.txt");
            assertThat(GenericUrls.resolve()).as("Đọc file trên classpath, bỏ comment và dòng trống")
                    .hasSize(3).allMatch(u -> u.startsWith("https://"));

            System.setProperty(GenericConfig.URLS_FILE, "");
            assertThat(GenericUrls.resolve()).as("Fallback về base.url của site")
                    .containsExactly("https://www.saucedemo.com");

            System.setProperty(GenericConfig.URLS, "ftp://files.example");
            assertThatThrownBy(GenericUrls::resolve).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("must be absolute http(s)");

            System.setProperty(GenericConfig.URLS, "");
            System.setProperty(GenericConfig.URLS_FILE, "no/such/file.txt");
            assertThatThrownBy(GenericUrls::resolve).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("URL file not found");
        } finally {
            restore(GenericConfig.URLS, oldUrls);
            restore(GenericConfig.URLS_FILE, oldFile);
        }
    }

    private static void restore(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }
}
