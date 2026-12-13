package com.shreyansh.hostelfinderbackend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RoomReservationResponse {

    /** Name of the ReservationResult, for example RESERVED or NO_ROOMS. */
    private String result;
}
