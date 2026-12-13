package com.automation.sites.restful_booker.tests;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import com.automation.sites.restful_booker.api.AuthApi;
import com.automation.sites.restful_booker.api.BookingApi;
import com.automation.sites.restful_booker.model.Booking;
import com.automation.sites.restful_booker.model.CreatedBooking;
import com.automation.utils.TestDataPaths;

import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.restassured.response.Response;

/**
 * CRUD tests for {@code /booking}. Every booking a test creates is deleted afterwards
 * (TEAM_RULES: tests clean up their own data), tracked per thread so parallel runs stay independent.
 */
@Feature("API - Booking")
public class BookingApiTest {

    private static final Logger LOG = LogManager.getLogger(BookingApiTest.class);

    private final BookingApi bookingApi = new BookingApi();
    private final AuthApi authApi = new AuthApi();
    private final ThreadLocal<List<Integer>> createdIds = ThreadLocal.withInitial(ArrayList::new);

    @AfterMethod(alwaysRun = true)
    public void deleteCreatedBookings() {
        List<Integer> ids = createdIds.get();
        if (ids.isEmpty()) {
            return;
        }
        String token = authApi.adminToken();
        for (int id : ids) {
            int status = bookingApi.delete(id, token).statusCode();
            if (status != 201 && status != 404 && status != 405) {
                LOG.warn("Cleanup of booking {} returned HTTP {}", id, status);
            }
        }
        ids.clear();
    }

    @Test(groups = {"smoke", "regression", "api"}, description = "Health check của API")
    @Severity(SeverityLevel.BLOCKER)
    public void verifyHealthCheck() {
        assertThat(bookingApi.ping().statusCode()).as("GET /ping").isEqualTo(201);
    }

    @Test(groups = {"smoke", "regression", "api"}, description = "Tạo booking trả về id và đúng dữ liệu đã gửi")
    @Severity(SeverityLevel.BLOCKER)
    public void verifyCreateBookingReturnsIdAndSameData() {
        Booking booking = Booking.random();

        Response response = bookingApi.create(booking);

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        CreatedBooking created = track(response);
        assertThat(created.bookingid()).as("Booking id").isPositive();
        assertThat(created.booking()).as("Dữ liệu trả về").isEqualTo(booking);
    }

    @Test(groups = {"regression", "api"}, description = "Response tạo booking đúng JSON schema")
    @Severity(SeverityLevel.NORMAL)
    public void verifyCreateBookingResponseMatchesSchema() {
        Response response = bookingApi.create(Booking.random());
        track(response);

        response.then().assertThat().body(matchesJsonSchemaInClasspath(
                TestDataPaths.forCurrentSite("created-booking-schema.json")));
    }

    @Test(groups = {"regression", "api"}, description = "Lấy booking theo id trả đúng dữ liệu đã tạo")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyGetBookingReturnsCreatedData() {
        Booking booking = Booking.random();
        int id = track(bookingApi.create(booking)).bookingid();

        Response response = bookingApi.get(id);

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        assertThat(response.as(Booking.class)).as("Booking đọc lại").isEqualTo(booking);
    }

    @Test(groups = {"regression", "api"}, description = "Tìm booking theo tên trả về id vừa tạo")
    @Severity(SeverityLevel.NORMAL)
    public void verifyFilterByNameFindsBooking() {
        Booking booking = Booking.random();
        int id = track(bookingApi.create(booking)).bookingid();

        Response response = bookingApi.findIds(Map.of("firstname", booking.firstname(),
                "lastname", booking.lastname()));

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        assertThat(response.jsonPath().getList("bookingid", Integer.class)).as("Kết quả tìm kiếm").contains(id);
    }

    @Test(groups = {"regression", "api"}, description = "Cập nhật toàn bộ booking khi có token")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyUpdateBookingWithToken() {
        Booking original = Booking.random();
        int id = track(bookingApi.create(original)).bookingid();
        Booking changed = original.withLastname(original.lastname() + "-upd").withTotalprice(999);

        Response response = bookingApi.update(id, changed, authApi.adminToken());

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        assertThat(response.as(Booking.class)).as("Kết quả cập nhật").isEqualTo(changed);
        assertThat(bookingApi.get(id).as(Booking.class)).as("Booking đọc lại sau khi cập nhật").isEqualTo(changed);
    }

    @Test(groups = {"regression", "api"}, description = "Cập nhật một phần chỉ đổi các trường được gửi")
    @Severity(SeverityLevel.NORMAL)
    public void verifyPartialUpdateChangesOnlyGivenFields() {
        Booking original = Booking.random();
        int id = track(bookingApi.create(original)).bookingid();

        Response response = bookingApi.partialUpdate(id, Map.of("totalprice", 123), authApi.adminToken());

        assertThat(response.statusCode()).as("HTTP status").isEqualTo(200);
        assertThat(response.as(Booking.class)).as("Chỉ totalprice thay đổi").isEqualTo(original.withTotalprice(123));
    }

    @Test(groups = {"regression", "api"}, description = "Cập nhật không có token bị từ chối và dữ liệu không đổi")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyUpdateWithoutTokenIsForbidden() {
        Booking original = Booking.random();
        int id = track(bookingApi.create(original)).bookingid();

        Response response = bookingApi.updateWithoutAuth(id, original.withTotalprice(1));

        assertThat(response.statusCode()).as("HTTP status khi không có token").isEqualTo(403);
        assertThat(bookingApi.get(id).as(Booking.class)).as("Booking không bị thay đổi").isEqualTo(original);
    }

    @Test(groups = {"regression", "api"}, description = "Xóa booking, sau đó không đọc được nữa")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyDeleteBookingRemovesIt() {
        int id = track(bookingApi.create(Booking.random())).bookingid();

        Response response = bookingApi.delete(id, authApi.adminToken());

        assertThat(response.statusCode()).as("HTTP status của DELETE (restful-booker trả 201)").isEqualTo(201);
        assertThat(bookingApi.get(id).statusCode()).as("Đọc lại booking đã xóa").isEqualTo(404);
    }

    @Test(groups = {"regression", "api"}, description = "Đọc booking không tồn tại trả 404")
    @Severity(SeverityLevel.MINOR)
    public void verifyUnknownBookingReturns404() {
        assertThat(bookingApi.get(Integer.MAX_VALUE).statusCode()).as("HTTP status").isEqualTo(404);
    }

    /** Parses a create response and registers the booking for cleanup. */
    private CreatedBooking track(Response createResponse) {
        assertThat(createResponse.statusCode()).as("Tạo booking (chuẩn bị dữ liệu)").isEqualTo(200);
        CreatedBooking created = createResponse.as(CreatedBooking.class);
        createdIds.get().add(created.bookingid());
        return created;
    }
}
