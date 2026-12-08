package com.shreyansh.bookingservice.dto;

import jakarta.validation.constraints.Size;

public record RejectBookingRequest(
        @Size(max = 255, message = "reason must be at most 255 characters")
        String reason
) {
}
