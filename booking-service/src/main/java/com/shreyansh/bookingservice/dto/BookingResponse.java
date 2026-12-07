package com.shreyansh.bookingservice.dto;

import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;

import java.time.LocalDateTime;

/**
 * What a student sees. Deliberately omits internal bookkeeping (active flag, accept marker,
 * release flag) and the deciding owner's e-mail.
 */
public record BookingResponse(
        Long id,
        Long hostelId,
        String hostelName,
        String hostelCity,
        Double rentPerMonth,
        String notes,
        BookingStatus status,
        String rejectReason,
        LocalDateTime decidedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getHostelId(),
                booking.getHostelName(),
                booking.getHostelCity(),
                booking.getRentPerMonth(),
                booking.getNotes(),
                booking.getStatus(),
                booking.getRejectReason(),
                booking.getDecidedAt(),
                booking.getCreatedAt(),
                booking.getUpdatedAt());
    }
}
