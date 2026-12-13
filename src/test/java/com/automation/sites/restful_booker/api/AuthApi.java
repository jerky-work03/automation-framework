package com.automation.sites.restful_booker.api;

import java.util.Map;

import com.automation.core.base.BaseApiClient;

import io.restassured.response.Response;

/** {@code POST /auth} — issues a token used by update and delete calls. */
public class AuthApi extends BaseApiClient {

    public Response createToken(String username, String password) {
        return request()
                .body(Map.of("username", username, "password", password))
                .post("/auth");
    }

    /** Token for the configured admin account; fails fast when the API does not return one. */
    public String adminToken() {
        Response response = createToken(config.getRequired("restful_booker.username"),
                config.getRequired("restful_booker.password"));
        String token = response.jsonPath().getString("token");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("restful-booker did not issue a token (HTTP " + response.statusCode()
                    + ", reason: " + response.jsonPath().getString("reason") + ")");
        }
        return token;
    }
}
