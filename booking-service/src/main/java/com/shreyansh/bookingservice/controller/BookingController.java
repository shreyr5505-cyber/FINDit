package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.exception.InvalidRequestException;
import com.shreyansh.bookingservice.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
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

    static final int MAX_PAGE_SIZE = 50;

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

        if (page < 0) {
            throw new InvalidRequestException("page must be 0 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return bookingService.getMyBookings(authentication.getName(), page, size);
    }

    @GetMapping("/{id}")
    public BookingResponse getMyBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.getMyBooking(authentication.getName(), id);
    }
}
