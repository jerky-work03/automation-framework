package com.automation.sites.restful_booker.model;

import java.time.LocalDate;

import com.automation.utils.FakerUtils;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Booking payload as defined by the restful-booker API (field names match the JSON). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Booking(String firstname, String lastname, int totalprice, boolean depositpaid,
                      BookingDates bookingdates, String additionalneeds) {

    /** Random, unique booking — safe for parallel tests on a shared public API. */
    public static Booking random() {
        LocalDate checkin = LocalDate.now().plusDays(FakerUtils.numberBetween(1, 60));
        return new Booking(
                FakerUtils.firstName(),
                "QA-" + FakerUtils.shortId(),
                FakerUtils.numberBetween(50, 1000),
                true,
                new BookingDates(checkin.toString(), checkin.plusDays(FakerUtils.numberBetween(1, 14)).toString()),
                "Breakfast");
    }

    public Booking withLastname(String newLastname) {
        return new Booking(firstname, newLastname, totalprice, depositpaid, bookingdates, additionalneeds);
    }

    public Booking withTotalprice(int newTotalprice) {
        return new Booking(firstname, lastname, newTotalprice, depositpaid, bookingdates, additionalneeds);
    }
}
