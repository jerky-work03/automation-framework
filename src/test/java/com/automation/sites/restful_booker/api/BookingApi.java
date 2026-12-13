package com.automation.sites.restful_booker.api;

import java.util.Map;

import com.automation.core.base.BaseApiClient;
import com.automation.sites.restful_booker.model.Booking;

import io.restassured.response.Response;

/**
 * Service object for {@code /booking}. Returns raw responses; tests assert status and body.
 * Write operations authenticate with the {@code token} cookie, as documented by restful-booker.
 */
public class BookingApi extends BaseApiClient {

    private static final String BOOKING = "/booking";
    private static final String BOOKING_BY_ID = "/booking/{id}";

    public Response ping() {
        return request().get("/ping");
    }

    public Response create(Booking booking) {
        return request().body(booking).post(BOOKING);
    }

    public Response get(int id) {
        return request().pathParam("id", id).get(BOOKING_BY_ID);
    }

    /** {@code GET /booking?firstname=..&lastname=..} — ids of matching bookings. */
    public Response findIds(Map<String, ?> filters) {
        return request().queryParams(filters).get(BOOKING);
    }

    public Response update(int id, Booking booking, String token) {
        return request().cookie("token", token).pathParam("id", id).body(booking).put(BOOKING_BY_ID);
    }

    /** Update without any credentials — used to verify the API rejects it. */
    public Response updateWithoutAuth(int id, Booking booking) {
        return request().pathParam("id", id).body(booking).put(BOOKING_BY_ID);
    }

    public Response partialUpdate(int id, Map<String, ?> fields, String token) {
        return request().cookie("token", token).pathParam("id", id).body(fields).patch(BOOKING_BY_ID);
    }

    public Response delete(int id, String token) {
        return request().cookie("token", token).pathParam("id", id).delete(BOOKING_BY_ID);
    }
}
