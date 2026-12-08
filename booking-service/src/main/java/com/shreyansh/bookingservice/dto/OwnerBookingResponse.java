package com.shreyansh.bookingservice.dto;

import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;

import java.time.LocalDateTime;

/**
 * What an owner sees for a request on one of their hostels. The student's e-mail is the only
 * student detail included, since the owner needs to know who is asking.
 */
public record OwnerBookingResponse(
        Long id,
        Long hostelId,
        String hostelName,
        String hostelCity,
        Double rentPerMonth,
        String studentEmail,
        String notes,
        BookingStatus status,
        String rejectReason,
        LocalDateTime decidedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static OwnerBookingResponse from(Booking booking) {
        return new OwnerBookingResponse(
                booking.getId(),
                booking.getHostelId(),
                booking.getHostelName(),
                booking.getHostelCity(),
                booking.getRentPerMonth(),
                booking.getStudentEmail(),
                booking.getNotes(),
                booking.getStatus(),
                booking.getRejectReason(),
                booking.getDecidedAt(),
                booking.getCreatedAt(),
                booking.getUpdatedAt());
    }
}
