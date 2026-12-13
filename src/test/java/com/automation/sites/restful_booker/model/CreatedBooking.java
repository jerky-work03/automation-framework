package com.automation.sites.restful_booker.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Response of {@code POST /booking}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CreatedBooking(int bookingid, Booking booking) {
}
