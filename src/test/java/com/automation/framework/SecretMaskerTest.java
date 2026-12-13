package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.Test;

import com.automation.core.reporting.SecretMasker;

/** Self-test: secrets never reach logs or Allure (TEAM_RULES 5.1). */
public class SecretMaskerTest {

    @Test(groups = {"framework"}, description = "SecretMasker che password/token trong JSON, form và URL")
    public void verifySecretsAreMaskedInBodiesAndUrls() {
        String json = "{\"username\":\"admin\",\"password\":\"p@ss\\\"word\",\"Token\" : \"abc123\",\"name\":\"x\"}";
        assertThat(SecretMasker.maskBody(json))
                .isEqualTo("{\"username\":\"admin\",\"password\":\"******\",\"Token\" : \"******\",\"name\":\"x\"}");

        assertThat(SecretMasker.maskBody("user=admin&password=secret&x=1"))
                .isEqualTo("user=admin&password=******&x=1");
        assertThat(SecretMasker.maskUrl("https://api.example/items?api_key=XYZ&page=2"))
                .isEqualTo("https://api.example/items?api_key=******&page=2");
        assertThat(SecretMasker.maskBody(null)).isEmpty();
    }

    @Test(groups = {"framework"}, description = "SecretMasker che header nhạy cảm, giữ nguyên header thường")
    public void verifySensitiveHeadersAreMasked() {
        assertThat(SecretMasker.maskHeader("Authorization", "Bearer abc")).isEqualTo(SecretMasker.MASK);
        assertThat(SecretMasker.maskHeader("cookie", "token=abc")).isEqualTo(SecretMasker.MASK);
        assertThat(SecretMasker.maskHeader("Set-Cookie", "sid=1")).isEqualTo(SecretMasker.MASK);
        assertThat(SecretMasker.maskHeader("Content-Type", "application/json")).isEqualTo("application/json");
    }
}
