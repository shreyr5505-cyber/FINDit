package com.shreyansh.bookingservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Only these two fields are accepted from the client; identity always comes from the JWT. */
public record CreateBookingRequest(
        @NotNull(message = "hostelId is required")
        @Positive(message = "hostelId must be a positive number")
        Long hostelId,

        @Size(max = 500, message = "notes must be at most 500 characters")
        String notes
) {
}
