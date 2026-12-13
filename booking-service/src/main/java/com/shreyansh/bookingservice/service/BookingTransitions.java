package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Every booking status change, each as one short transaction on a locked row.
 *
 * The row lock is held until the transaction ends and the status is re-checked after taking it, so
 * two requests changing the same booking at the same time run one after the other and the second
 * sees the first one's result. While an acceptance is waiting for the Hostel Service (the accept
 * marker is set) no one can cancel, reject or accept the booking: they get a 409.
 *
 * These methods never call the Hostel Service, with one deliberate exception documented on
 * {@link #fenceStaleAccept}. Callers do their remote calls between these steps, never inside one.
 */
@Service
public class BookingTransitions {

    static final String ACCEPT_IN_PROGRESS = "Acceptance is being processed. Please try again shortly.";

    /** Result of a student cancellation; the room only has to be released if one was held. */
    public record CancelOutcome(BookingResponse booking, boolean releaseNeeded, Long hostelId, int attempt) {
    }

    /** Result of starting an acceptance: the attempt to reserve with, or a booking already confirmed. */
    public record AcceptStart(Long hostelId, int attempt, OwnerBookingResponse alreadyConfirmed) {
    }

    private final BookingRepository bookingRepository;
    private final RoomReservationClient roomClient;

    public BookingTransitions(BookingRepository bookingRepository, RoomReservationClient roomClient) {
        this.bookingRepository = bookingRepository;
        this.roomClient = roomClient;
    }

    // ── student ───────────────────────────────────────────────────────────────

    /**
     * Cancels a PENDING or CONFIRMED booking of this student. Someone else's booking is a 404.
     * A CONFIRMED booking is left with its room release still to do (release_pending).
     */
    @Transactional
    public CancelOutcome cancel(String studentEmail, Long id) {
        Booking booking = bookingRepository.findByIdAndStudentEmailForUpdate(id, studentEmail)
                .orElseThrow(BookingNotFoundException::new);

        BookingStatus status = booking.getStatus();
        if (status != BookingStatus.PENDING && status != BookingStatus.CONFIRMED) {
            throw new InvalidBookingStateException(
                    "Only PENDING or CONFIRMED bookings can be cancelled (current status: " + status + ").");
        }
        if (booking.isAcceptInProgress()) {
            throw new InvalidBookingStateException(ACCEPT_IN_PROGRESS);
        }

        booking.cancel();
        Booking saved = bookingRepository.saveAndFlush(booking);
        return new CancelOutcome(
                BookingResponse.from(saved), saved.isReleasePending(), saved.getHostelId(), saved.getAcceptAttempt());
    }

    // ── owner ─────────────────────────────────────────────────────────────────

    /**
     * Rejects a PENDING booking on one of the owner's hostels. The caller has already worked out,
     * through the Hostel Service, which hostels these are; any other booking is a 404 so owners
     * cannot probe each other's bookings. Rejecting never touches room availability.
     */
    @Transactional
    public OwnerBookingResponse reject(Long id, String ownerEmail, Set<Long> ownedHostelIds, String reason) {
        Booking booking = lockOwnedBooking(id, ownedHostelIds);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new InvalidBookingStateException(
                    "Only PENDING bookings can be rejected (current status: " + booking.getStatus() + ").");
        }
        if (booking.isAcceptInProgress()) {
            throw new InvalidBookingStateException(ACCEPT_IN_PROGRESS);
        }

        booking.reject(ownerEmail, trimToNull(reason));
        return OwnerBookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    /**
     * First step of accepting: marks the acceptance as in progress and numbers the attempt. An
     * already CONFIRMED booking is returned as is (repeating an accept is harmless). Committed
     * before the Hostel Service is called, so the marker is visible to every other request.
     */
    @Transactional
    public AcceptStart beginAccept(Long id, String ownerEmail, Set<Long> ownedHostelIds) {
        Booking booking = lockOwnedBooking(id, ownedHostelIds);

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return new AcceptStart(booking.getHostelId(), booking.getAcceptAttempt(),
                    OwnerBookingResponse.from(booking));
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new InvalidBookingStateException(
                    "Only PENDING bookings can be accepted (current status: " + booking.getStatus() + ").");
        }
        if (booking.isAcceptInProgress()) {
            throw new InvalidBookingStateException(ACCEPT_IN_PROGRESS);
        }

        booking.beginAccept();
        Booking saved = bookingRepository.saveAndFlush(booking);
        return new AcceptStart(saved.getHostelId(), saved.getAcceptAttempt(), null);
    }

    /**
     * Last step of accepting, after the Hostel Service reserved a room. Confirms the booking only if
     * this very attempt is still the one in progress. If recovery gave the attempt up in the
     * meantime, the room was released, so the booking must not become CONFIRMED.
     */
    @Transactional
    public OwnerBookingResponse completeAccept(Long id, int attempt, String ownerEmail) {
        Booking booking = bookingRepository.findByIdForUpdate(id).orElseThrow(BookingNotFoundException::new);

        if (booking.getStatus() != BookingStatus.PENDING
                || !booking.isAcceptInProgress()
                || booking.getAcceptAttempt() != attempt) {
            throw new InvalidBookingStateException(
                    "Acceptance was interrupted and rolled back. Please try again.");
        }

        booking.confirm(ownerEmail);
        return OwnerBookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    /** The Hostel Service refused, so give this attempt up. Does nothing if it is no longer current. */
    @Transactional
    public void abortAccept(Long id, int attempt) {
        bookingRepository.findByIdForUpdate(id).ifPresent(booking -> {
            if (booking.getStatus() == BookingStatus.PENDING
                    && booking.isAcceptInProgress()
                    && booking.getAcceptAttempt() == attempt) {
                booking.clearAcceptMarker();
                bookingRepository.saveAndFlush(booking);
            }
        });
    }

    // ── recovery ──────────────────────────────────────────────────────────────

    /** The Hostel Service confirmed the room of a cancelled booking is back. */
    @Transactional
    public void markRoomReleased(Long id) {
        bookingRepository.findByIdForUpdate(id).ifPresent(booking -> {
            booking.markRoomReleased();
            bookingRepository.saveAndFlush(booking);
        });
    }

    /**
     * Gives up an acceptance that started before {@code staleBefore} and never finished: asks the
     * Hostel Service to release (and so fence) that attempt, and only then clears the marker.
     * Once the release has been answered, a reservation for that attempt can never complete, so
     * clearing the marker cannot strand a room. If the release fails the marker stays and the
     * transaction rolls back; recovery tries again later.
     *
     * This is the one place a transaction spans a remote call: the row lock is what keeps a late
     * completion of the same attempt from confirming while it is being fenced. The call is one
     * idempotent request bounded by the client timeouts.
     *
     * @return true if an attempt was given up
     */
    @Transactional
    public boolean fenceStaleAccept(Long id, LocalDateTime staleBefore) {
        Booking booking = bookingRepository.findByIdForUpdate(id).orElse(null);
        if (booking == null
                || booking.getStatus() != BookingStatus.PENDING
                || !booking.isAcceptInProgress()
                || !booking.getAcceptStartedAt().isBefore(staleBefore)) {
            return false;
        }

        roomClient.release(booking.getHostelId(), booking.getId(), booking.getAcceptAttempt());

        booking.clearAcceptMarker();
        bookingRepository.saveAndFlush(booking);
        return true;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Booking lockOwnedBooking(Long id, Set<Long> ownedHostelIds) {
        if (ownedHostelIds.isEmpty()) {
            throw new BookingNotFoundException();
        }
        return bookingRepository.findByIdAndHostelIdInForUpdate(id, ownedHostelIds)
                .orElseThrow(BookingNotFoundException::new);
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
