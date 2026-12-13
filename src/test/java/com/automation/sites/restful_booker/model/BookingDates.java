package com.automation.sites.restful_booker.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Check-in / check-out dates in ISO format {@code yyyy-MM-dd}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingDates(String checkin, String checkout) {
}
