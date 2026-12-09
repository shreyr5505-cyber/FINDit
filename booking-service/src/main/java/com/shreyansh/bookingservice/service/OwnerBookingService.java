package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.exception.NoRoomsAvailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Owner-side booking management. Which hostels an owner owns is never taken from the request: it
 * is read from the Hostel Service with the owner's own token, before any database work. Remote
 * calls happen between the short database steps in {@link BookingTransitions}, never inside one.
 */
@Service
public class OwnerBookingService {

    private final BookingRepository bookingRepository;
    private final BookingTransitions transitions;
    private final HostelClient hostelClient;
    private final RoomReservationClient roomClient;

    public OwnerBookingService(BookingRepository bookingRepository,
                               BookingTransitions transitions,
                               HostelClient hostelClient,
                               RoomReservationClient roomClient) {
        this.bookingRepository = bookingRepository;
        this.transitions = transitions;
        this.hostelClient = hostelClient;
        this.roomClient = roomClient;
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
        return transitions.reject(bookingId, ownerEmail, ownedHostelIds, reason);
    }

    /**
     * Accepts a PENDING booking: mark the acceptance in progress, reserve one room in the Hostel
     * Service, and only if that succeeds mark the booking CONFIRMED.
     *
     * <ul>
     *   <li>No room, a deleted hostel or an interrupted attempt: the marker is cleared and the
     *       booking stays PENDING, so the owner can try again or reject it.</li>
     *   <li>Hostel Service unreachable or answering nonsense: it is unknown whether a room was
     *       taken, so the marker stays. Cancelling and rejecting are blocked meanwhile, and
     *       recovery later releases that attempt and clears the marker.</li>
     * </ul>
     */
    public OwnerBookingResponse acceptBooking(String authorization, String ownerEmail, Long bookingId) {
        Set<Long> ownedHostelIds = hostelClient.getOwnedHostelIds(authorization);

        BookingTransitions.AcceptStart start = transitions.beginAccept(bookingId, ownerEmail, ownedHostelIds);
        if (start.alreadyConfirmed() != null) {
            return start.alreadyConfirmed();
        }

        RoomReservationClient.ReserveResult result;
        try {
            result = roomClient.reserve(start.hostelId(), bookingId, start.attempt());
        } catch (HostelNotFoundException e) {
            transitions.abortAccept(bookingId, start.attempt());
            throw e;
        }

        switch (result) {
            case RESERVED:
                return transitions.completeAccept(bookingId, start.attempt(), ownerEmail);
            case NO_ROOMS:
                transitions.abortAccept(bookingId, start.attempt());
                throw new NoRoomsAvailableException();
            default:
                transitions.abortAccept(bookingId, start.attempt());
                throw new InvalidBookingStateException("Acceptance was interrupted and rolled back. Please try again.");
        }
    }
}
