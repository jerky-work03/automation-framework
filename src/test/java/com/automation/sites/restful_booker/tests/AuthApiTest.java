package com.automation.sites.restful_booker.tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.testng.annotations.Test;

import com.automation.core.config.ConfigManager;
import com.automation.sites.restful_booker.api.AuthApi;
import com.automation.utils.FakerUtils;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.restassured.response.Response;

@Feature("API - Auth")
public class AuthApiTest {

    private final AuthApi authApi = new AuthApi();
    private final ConfigManager config = ConfigManager.getInstance();

    @Test(groups = {"smoke", "regression", "api"}, description = "API cấp token cho tài khoản hợp lệ")
    @Severity(SeverityLevel.BLOCKER)
    public void verifyTokenIsIssuedForValidCredentials() {
        Response response = authApi.createToken(config.getRequired("restful_booker.username"),
                config.getRequired("restful_booker.password"));

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        assertThat(response.jsonPath().getString("token")).as("Token được cấp").isNotBlank();
    }

    @Test(groups = {"regression", "api"}, description = "API từ chối cấp token khi sai mật khẩu")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyBadCredentialsAreRejected() {
        Response response = authApi.createToken(config.getRequired("restful_booker.username"),
                FakerUtils.strongPassword());

        assertThat(response.jsonPath().getString("token")).as("Không có token khi sai mật khẩu").isNull();
        assertThat(response.jsonPath().getString("reason")).as("Lý do từ chối").isEqualTo("Bad credentials");
    }
}
