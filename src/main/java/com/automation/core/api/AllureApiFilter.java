package com.automation.core.api;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.automation.core.reporting.AllureAttachments;
import com.automation.core.reporting.SecretMasker;

import io.qameta.allure.Allure;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.http.Cookie;
import io.restassured.http.Header;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

/**
 * Records every API call as an Allure step ("POST /booking -> 200") with request and response attached.
 * Replaces allure-rest-assured on purpose: secrets (Authorization/Cookie headers, password/token fields)
 * are masked with {@link SecretMasker} before anything is written (TEAM_RULES.md section 5.1).
 */
public class AllureApiFilter implements Filter {

    private static final Logger LOG = LogManager.getLogger(AllureApiFilter.class);
    private static final int MAX_BODY_CHARS = 20_000;

    @Override
    public Response filter(FilterableRequestSpecification request, FilterableResponseSpecification responseSpec,
                           FilterContext context) {
        String call = request.getMethod() + " " + SecretMasker.maskUrl(request.getURI());
        return Allure.step(step -> {
            step.name(call);
            AllureAttachments.text("Request", describeRequest(request));
            Response response = context.next(request, responseSpec);
            step.name(call + " -> " + response.statusCode());
            AllureAttachments.text("Response", describeResponse(response));
            LOG.info("{} -> {} ({} ms)", call, response.statusCode(), response.time());
            return response;
        });
    }

    private static String describeRequest(FilterableRequestSpecification request) {
        StringBuilder sb = new StringBuilder()
                .append(request.getMethod()).append(' ').append(SecretMasker.maskUrl(request.getURI())).append("\n\n");
        for (Header header : request.getHeaders()) {
            sb.append(header.getName()).append(": ")
                    .append(SecretMasker.maskHeader(header.getName(), header.getValue())).append('\n');
        }
        for (Cookie cookie : request.getCookies()) {
            sb.append("Cookie: ").append(cookie.getName()).append('=').append(SecretMasker.MASK).append('\n');
        }
        Object body = request.getBody();
        if (body != null) {
            sb.append('\n').append(truncate(SecretMasker.maskBody(String.valueOf(body))));
        }
        return sb.toString();
    }

    private static String describeResponse(Response response) {
        StringBuilder sb = new StringBuilder()
                .append(response.getStatusLine()).append(" (").append(response.time()).append(" ms)\n\n");
        for (Header header : response.getHeaders()) {
            sb.append(header.getName()).append(": ")
                    .append(SecretMasker.maskHeader(header.getName(), header.getValue())).append('\n');
        }
        sb.append('\n').append(truncate(SecretMasker.maskBody(response.asString())));
        return sb.toString();
    }

    private static String truncate(String text) {
        return text.length() <= MAX_BODY_CHARS ? text
                : text.substring(0, MAX_BODY_CHARS) + "\n... (truncated, " + text.length() + " chars)";
    }
}
