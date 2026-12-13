package com.automation.core.base;

import java.time.Duration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.automation.core.api.AllureApiFilter;
import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/**
 * Parent of every API client (service object). One subclass per API resource, e.g. {@code BookingApi}.
 * <ul>
 *   <li>Base URI from {@code api.base.url}, falling back to {@code base.url} of the site.</li>
 *   <li>JSON in/out, timeouts from {@code api.timeout}, every call recorded in Allure with secrets masked.</li>
 *   <li>Methods return the raw {@code Response}: assertions belong in tests, not in clients.</li>
 * </ul>
 */
public abstract class BaseApiClient {

    protected final Logger log = LogManager.getLogger(getClass());
    protected final ConfigManager config = ConfigManager.getInstance();

    /** Fresh request specification for one call. */
    protected RequestSpecification request() {
        Duration timeout = Duration.ofSeconds(config.getInt(ConfigKeys.API_TIMEOUT, 30));
        RestAssuredConfig restConfig = RestAssuredConfig.config().httpClient(
                HttpClientConfig.httpClientConfig().connectTimeout(timeout).readTimeout(timeout));
        return RestAssured.given()
                .config(restConfig)
                .baseUri(baseUri())
                .contentType(ContentType.JSON)
                // Plain "application/json": ContentType.JSON would send 4 MIME types, which strict APIs reject
                .accept("application/json")
                .filter(new AllureApiFilter());
    }

    protected String baseUri() {
        String api = config.get(ConfigKeys.API_BASE_URL, "");
        return api.isBlank() ? config.getRequired(ConfigKeys.BASE_URL) : api;
    }
}
