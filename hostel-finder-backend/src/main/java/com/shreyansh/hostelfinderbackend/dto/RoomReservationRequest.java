package com.shreyansh.hostelfinderbackend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class RoomReservationRequest {

    @NotNull(message = "bookingId is required")
    @Positive(message = "bookingId must be a positive number")
    private Long bookingId;

    @NotNull(message = "attempt is required")
    @Positive(message = "attempt must be a positive number")
    private Integer attempt;
}
