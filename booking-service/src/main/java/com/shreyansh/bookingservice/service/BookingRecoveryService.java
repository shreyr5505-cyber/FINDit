package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Finishes work that a failure left half done. Safe to run at any time and as often as wanted:
 * every step is idempotent, and a failure on one booking never stops the others.
 *
 * <ul>
 *   <li>Acceptances whose answer from the Hostel Service never arrived: the attempt is released
 *       (fenced) and the accept marker cleared, so the booking can be cancelled, rejected or
 *       accepted again.</li>
 *   <li>Cancelled bookings whose room release was not confirmed: the release is retried.</li>
 * </ul>
 */
@Service
public class BookingRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(BookingRecoveryService.class);

    private final BookingRepository bookingRepository;
    private final BookingTransitions transitions;
    private final RoomReservationClient roomClient;
    private final Duration staleAfter;

    public BookingRecoveryService(BookingRepository bookingRepository,
                                  BookingTransitions transitions,
                                  RoomReservationClient roomClient,
                                  @Value("${booking.recovery.stale-after:PT60S}") Duration staleAfter) {
        this.bookingRepository = bookingRepository;
        this.transitions = transitions;
        this.roomClient = roomClient;
        this.staleAfter = staleAfter;
    }

    public void runOnce() {
        recoverStaleAccepts(LocalDateTime.now().minus(staleAfter));
        retryPendingReleases();
    }

    /** Gives up acceptances that started before {@code staleBefore}. Returns how many were given up. */
    public int recoverStaleAccepts(LocalDateTime staleBefore) {
        int recovered = 0;
        for (Long id : bookingRepository.findStaleAcceptIds(staleBefore)) {
            try {
                if (transitions.fenceStaleAccept(id, staleBefore)) {
                    recovered++;
                }
            } catch (RuntimeException e) {
                log.warn("Could not give up the unfinished acceptance of booking {} yet: {}",
                        id, e.getClass().getSimpleName());
            }
        }
        return recovered;
    }

    /** Retries room releases that were not confirmed. Returns how many are now confirmed. */
    public int retryPendingReleases() {
        int released = 0;
        for (Long id : bookingRepository.findPendingReleaseIds()) {
            try {
                Booking booking = bookingRepository.findById(id).orElse(null);
                if (booking == null || !booking.isReleasePending()) {
                    continue;
                }
                roomClient.release(booking.getHostelId(), booking.getId(), booking.getAcceptAttempt());
                transitions.markRoomReleased(id);
                released++;
            } catch (RuntimeException e) {
                log.warn("Room release for booking {} is still pending: {}", id, e.getClass().getSimpleName());
            }
        }
        return released;
    }
}
