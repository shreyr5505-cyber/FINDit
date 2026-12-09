package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.dto.RoomReservationRequest;
import com.shreyansh.hostelfinderbackend.dto.RoomReservationResponse;
import com.shreyansh.hostelfinderbackend.service.ReservationResult;
import com.shreyansh.hostelfinderbackend.service.RoomReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Room operations for the Booking Service only. SecurityConfig lets in nothing but a valid
 * service token on /internal/**; user tokens of any role are refused.
 */
@RestController
@RequestMapping("/internal/hostels/{hostelId}/rooms")
@RequiredArgsConstructor
public class InternalRoomController {

    private final RoomReservationService roomReservationService;

    @PostMapping("/reserve")
    public ResponseEntity<RoomReservationResponse> reserve(
            @PathVariable Long hostelId,
            @Valid @RequestBody RoomReservationRequest request) {

        return toResponse(roomReservationService.reserve(hostelId, request.getBookingId(), request.getAttempt()));
    }

    @PostMapping("/release")
    public ResponseEntity<RoomReservationResponse> release(
            @PathVariable Long hostelId,
            @Valid @RequestBody RoomReservationRequest request) {

        // Every release outcome is a success for the caller: the room is back, was already back,
        // or the attempt is now fenced so it can never take one.
        ReservationResult result = roomReservationService.release(hostelId, request.getBookingId(), request.getAttempt());
        return ResponseEntity.ok(new RoomReservationResponse(result.name()));
    }

    // For a reserve, NO_ROOMS and FENCED are refusals (409); the other outcomes succeeded (200).
    private ResponseEntity<RoomReservationResponse> toResponse(ReservationResult result) {
        HttpStatus status = (result == ReservationResult.NO_ROOMS || result == ReservationResult.FENCED)
                ? HttpStatus.CONFLICT
                : HttpStatus.OK;
        return ResponseEntity.status(status).body(new RoomReservationResponse(result.name()));
    }
}
