package com.shreyansh.bookingservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The part of the Hostel Service's HostelResponse (GET /hostels/{id}) that this service stores as
 * a snapshot. Field names match HostelResponse exactly; every other field is ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HostelSummary(Long id, String name, String city, Double rentPerMonth) {
}
