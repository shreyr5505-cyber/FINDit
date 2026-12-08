package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Student-facing booking endpoints. Access is restricted to role STUDENT in SecurityConfig.
 * The student's identity is always the verified JWT subject, never anything from the request.
 */
@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            Authentication authentication) {

        BookingResponse created = bookingService.createBooking(authentication.getName(), request);
        return ResponseEntity.created(URI.create("/bookings/" + created.id())).body(created);
    }

    @GetMapping("/my")
    public PagedResponse<BookingResponse> getMyBookings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        Pagination.validate(page, size);
        return bookingService.getMyBookings(authentication.getName(), page, size);
    }

    @GetMapping("/{id}")
    public BookingResponse getMyBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.getMyBooking(authentication.getName(), id);
    }

    @PatchMapping("/{id}/cancel")
    public BookingResponse cancelMyBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.cancelMyBooking(authentication.getName(), id);
    }
}
