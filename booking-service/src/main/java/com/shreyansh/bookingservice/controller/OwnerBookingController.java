package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.dto.RejectBookingRequest;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.service.OwnerBookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-facing booking endpoints (role OWNER, enforced in SecurityConfig). The Authorization header
 * is passed on so the Hostel Service can say which hostels this owner owns.
 */
@RestController
@RequestMapping("/owner/bookings")
public class OwnerBookingController {

    private final OwnerBookingService ownerBookingService;

    public OwnerBookingController(OwnerBookingService ownerBookingService) {
        this.ownerBookingService = ownerBookingService;
    }

    @GetMapping
    public PagedResponse<OwnerBookingResponse> getBookings(
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {

        Pagination.validate(page, size);
        return ownerBookingService.getBookings(authorization, status, page, size);
    }

    @PatchMapping("/{id}/accept")
    public OwnerBookingResponse acceptBooking(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {

        return ownerBookingService.acceptBooking(authorization, authentication.getName(), id);
    }

    @PatchMapping("/{id}/reject")
    public OwnerBookingResponse rejectBooking(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid RejectBookingRequest request,
            Authentication authentication,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {

        String reason = (request == null) ? null : request.reason();
        return ownerBookingService.rejectBooking(authorization, authentication.getName(), id, reason);
    }
}
