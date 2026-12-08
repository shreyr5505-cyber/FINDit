package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Owner-side booking management. Which hostels an owner owns is never taken from the request: it
 * is read from the Hostel Service with the owner's own token, before any database work, so no
 * database transaction is open during that HTTP call.
 */
@Service
public class OwnerBookingService {

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;
    private final HostelClient hostelClient;

    public OwnerBookingService(BookingRepository bookingRepository,
                               BookingService bookingService,
                               HostelClient hostelClient) {
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
        this.hostelClient = hostelClient;
    }

    /** Bookings for the caller's hostels, newest first, optionally filtered by status. */
    public PagedResponse<OwnerBookingResponse> getBookings(String authorization, BookingStatus status,
                                                           int page, int size) {
        Set<Long> ownedHostelIds = hostelClient.getOwnedHostelIds(authorization);

        Pageable pageable = PageRequest.of(page, size, BookingService.NEWEST_FIRST);

        if (ownedHostelIds.isEmpty()) {
            return PagedResponse.from(Page.<OwnerBookingResponse>empty(pageable));
        }

        Page<Booking> result = (status == null)
                ? bookingRepository.findByHostelIdIn(ownedHostelIds, pageable)
                : bookingRepository.findByHostelIdInAndStatus(ownedHostelIds, status, pageable);

        return PagedResponse.from(result.map(OwnerBookingResponse::from));
    }

    public OwnerBookingResponse rejectBooking(String authorization, String ownerEmail,
                                              Long bookingId, String reason) {
        Set<Long> ownedHostelIds = hostelClient.getOwnedHostelIds(authorization);
        return bookingService.rejectOwnedBooking(bookingId, ownerEmail, ownedHostelIds, reason);
    }
}
