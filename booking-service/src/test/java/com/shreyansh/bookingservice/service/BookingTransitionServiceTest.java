package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Status-transition rules: cancel, reject and the three steps of accepting. */
@ExtendWith(MockitoExtension.class)
class BookingTransitionServiceTest {

    private static final String STUDENT = "student@example.com";
    private static final String OWNER = "owner@example.com";

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private RoomReservationClient roomClient;

    @InjectMocks
    private BookingTransitions transitions;

    private Booking pending() {
        return Booking.createPending(STUDENT, new HostelSummary(1L, "Sunrise Hostel", "Bhopal", 6500.0), "note");
    }

    private Booking withStatus(BookingStatus status) {
        Booking booking = pending();
        booking.setStatus(status);
        if (status == BookingStatus.REJECTED || status == BookingStatus.CANCELLED) {
            booking.setActiveFlag(null);
        }
        return booking;
    }

    private Booking acceptInProgress(int attempt) {
        Booking booking = pending();
        booking.setAcceptAttempt(attempt);
        booking.setAcceptStartedAt(LocalDateTime.now().minusMinutes(5));
        return booking;
    }

    private void saveReturnsArgument() {
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ── cancel ────────────────────────────────────────────────────────────────

    @Test
    void cancel_pendingBecomesCancelledInactiveAndNeedsNoRelease() {
        Booking booking = pending();
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        BookingTransitions.CancelOutcome outcome = transitions.cancel(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, outcome.booking().status());
        assertFalse(outcome.releaseNeeded());
        assertNull(booking.getActiveFlag());
        assertFalse(booking.isReleasePending());
        assertNull(booking.getDecidedByEmail());
    }

    @Test
    void cancel_confirmedBecomesCancelledAndOwesOneRoomRelease() {
        Booking booking = withStatus(BookingStatus.CONFIRMED);
        booking.setAcceptAttempt(2);
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        BookingTransitions.CancelOutcome outcome = transitions.cancel(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertNull(booking.getActiveFlag());
        assertTrue(booking.isReleasePending());
        assertTrue(outcome.releaseNeeded());
        assertEquals(1L, outcome.hostelId());
        assertEquals(2, outcome.attempt(), "the release must use the attempt that reserved the room");
    }

    @Test
    void cancel_unknownOrNotOwned_isNotFound() {
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.empty());

        assertThrows(BookingNotFoundException.class, () -> transitions.cancel(STUDENT, 5L));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancel_isRefusedForRejectedAndCancelledBookings() {
        for (BookingStatus status : new BookingStatus[]{BookingStatus.REJECTED, BookingStatus.CANCELLED}) {
            Booking booking = withStatus(status);
            when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));

            assertThrows(InvalidBookingStateException.class, () -> transitions.cancel(STUDENT, 5L), status.name());

            assertEquals(status, booking.getStatus(), "status must be untouched");
            assertFalse(booking.isReleasePending(), "a second cancel must not owe another release");
        }
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancel_isRefusedWhileAnAcceptanceIsInProgress() {
        Booking booking = acceptInProgress(1);
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> transitions.cancel(STUDENT, 5L));

        assertEquals(BookingStatus.PENDING, booking.getStatus());
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    // ── reject ────────────────────────────────────────────────────────────────

    @Test
    void reject_recordsDecisionAndReleasesTheActiveSlot() {
        Booking booking = pending();
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        OwnerBookingResponse response = transitions.reject(5L, OWNER, Set.of(1L), "  Fully booked ");

        assertEquals(BookingStatus.REJECTED, booking.getStatus());
        assertNull(booking.getActiveFlag());
        assertEquals(OWNER, booking.getDecidedByEmail());
        assertNotNull(booking.getDecidedAt());
        assertEquals("Fully booked", booking.getRejectReason());
        assertEquals("Fully booked", response.rejectReason());
        assertEquals(STUDENT, response.studentEmail());
    }

    @Test
    void reject_blankOrMissingReasonIsStoredAsNull() {
        for (String reason : new String[]{null, "", "   "}) {
            Booking booking = pending();
            when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
            saveReturnsArgument();

            transitions.reject(5L, OWNER, Set.of(1L), reason);

            assertNull(booking.getRejectReason());
        }
    }

    @Test
    void reject_ownerWithNoHostels_isNotFoundWithoutTouchingTheDatabase() {
        assertThrows(BookingNotFoundException.class, () -> transitions.reject(5L, OWNER, Set.of(), null));

        verifyNoInteractions(bookingRepository);
    }

    @Test
    void reject_bookingOfAnotherOwnersHostel_isNotFound() {
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.empty());

        assertThrows(BookingNotFoundException.class, () -> transitions.reject(5L, OWNER, Set.of(1L), null));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void reject_isRefusedForEveryStatusExceptPending() {
        for (BookingStatus status : new BookingStatus[]{
                BookingStatus.CONFIRMED, BookingStatus.REJECTED, BookingStatus.CANCELLED}) {
            Booking booking = withStatus(status);
            when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));

            assertThrows(InvalidBookingStateException.class,
                    () -> transitions.reject(5L, OWNER, Set.of(1L), "no"), status.name());

            assertEquals(status, booking.getStatus(), "status must be untouched");
            assertNull(booking.getDecidedByEmail());
        }
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void reject_isRefusedWhileAnAcceptanceIsInProgress() {
        Booking booking = acceptInProgress(1);
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> transitions.reject(5L, OWNER, Set.of(1L), null));

        assertEquals(BookingStatus.PENDING, booking.getStatus());
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    // ── accept: beginAccept ───────────────────────────────────────────────────

    @Test
    void beginAccept_numbersTheAttemptAndSetsTheMarker() {
        Booking booking = pending();
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        BookingTransitions.AcceptStart start = transitions.beginAccept(5L, OWNER, Set.of(1L));

        assertEquals(1, start.attempt());
        assertEquals(1L, start.hostelId());
        assertNull(start.alreadyConfirmed());
        assertTrue(booking.isAcceptInProgress());
        assertEquals(BookingStatus.PENDING, booking.getStatus(), "never CONFIRMED before the room is reserved");
    }

    @Test
    void beginAccept_afterAnEarlierAbandonedAttempt_usesTheNextAttemptNumber() {
        Booking booking = pending();
        booking.setAcceptAttempt(3);
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        assertEquals(4, transitions.beginAccept(5L, OWNER, Set.of(1L)).attempt());
    }

    @Test
    void beginAccept_onAConfirmedBooking_changesNothing() {
        Booking booking = withStatus(BookingStatus.CONFIRMED);
        booking.setAcceptAttempt(1);
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));

        BookingTransitions.AcceptStart start = transitions.beginAccept(5L, OWNER, Set.of(1L));

        assertNotNull(start.alreadyConfirmed());
        assertEquals(BookingStatus.CONFIRMED, start.alreadyConfirmed().status());
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void beginAccept_isRefusedForRejectedAndCancelledBookings() {
        for (BookingStatus status : new BookingStatus[]{BookingStatus.REJECTED, BookingStatus.CANCELLED}) {
            when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L)))
                    .thenReturn(Optional.of(withStatus(status)));

            assertThrows(InvalidBookingStateException.class,
                    () -> transitions.beginAccept(5L, OWNER, Set.of(1L)), status.name());
        }
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void beginAccept_isRefusedWhileAnotherAcceptanceIsInProgress() {
        Booking booking = acceptInProgress(1);
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> transitions.beginAccept(5L, OWNER, Set.of(1L)));

        assertEquals(1, booking.getAcceptAttempt(), "the running attempt must not be renumbered");
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void beginAccept_ownerWithNoHostelsOrAnotherOwnersBooking_isNotFound() {
        assertThrows(BookingNotFoundException.class, () -> transitions.beginAccept(5L, OWNER, Set.of()));
        verifyNoInteractions(bookingRepository);

        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(2L))).thenReturn(Optional.empty());
        assertThrows(BookingNotFoundException.class, () -> transitions.beginAccept(5L, OWNER, Set.of(2L)));
    }

    // ── accept: completeAccept / abortAccept ──────────────────────────────────

    @Test
    void completeAccept_confirmsOnlyTheAttemptThatIsStillInProgress() {
        Booking booking = acceptInProgress(2);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        OwnerBookingResponse response = transitions.completeAccept(5L, 2, OWNER);

        assertEquals(BookingStatus.CONFIRMED, response.status());
        assertEquals(Booking.ACTIVE, booking.getActiveFlag(), "a confirmed booking stays active");
        assertEquals(OWNER, booking.getDecidedByEmail());
        assertNotNull(booking.getDecidedAt());
        assertFalse(booking.isAcceptInProgress());
        assertEquals(2, booking.getAcceptAttempt(), "the attempt is kept so a later release can name it");
    }

    @Test
    void completeAccept_isRefusedIfRecoveryGaveTheAttemptUp() {
        Booking booking = pending();
        booking.setAcceptAttempt(2); // marker already cleared
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> transitions.completeAccept(5L, 2, OWNER));

        assertEquals(BookingStatus.PENDING, booking.getStatus());
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void completeAccept_isRefusedForADifferentAttempt() {
        Booking booking = acceptInProgress(3);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> transitions.completeAccept(5L, 2, OWNER));

        assertEquals(BookingStatus.PENDING, booking.getStatus());
        assertTrue(booking.isAcceptInProgress());
    }

    @Test
    void completeAccept_neverConfirmsACancelledOrRejectedBooking() {
        for (BookingStatus status : new BookingStatus[]{BookingStatus.CANCELLED, BookingStatus.REJECTED}) {
            Booking booking = withStatus(status);
            booking.setAcceptAttempt(1);
            booking.setAcceptStartedAt(LocalDateTime.now());
            when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));

            assertThrows(InvalidBookingStateException.class, () -> transitions.completeAccept(5L, 1, OWNER));

            assertEquals(status, booking.getStatus());
        }
    }

    @Test
    void abortAccept_clearsTheMarkerOfTheCurrentAttemptOnly() {
        Booking current = acceptInProgress(2);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(current));
        saveReturnsArgument();

        transitions.abortAccept(5L, 2);

        assertFalse(current.isAcceptInProgress());
        assertEquals(BookingStatus.PENDING, current.getStatus());

        Booking newer = acceptInProgress(3);
        when(bookingRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(newer));

        transitions.abortAccept(6L, 2); // an old attempt must not clear a newer one's marker

        assertTrue(newer.isAcceptInProgress());
    }

    // ── recovery ──────────────────────────────────────────────────────────────

    @Test
    void fenceStaleAccept_releasesTheAttemptAndOnlyThenClearsTheMarker() {
        Booking booking = acceptInProgress(2);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        boolean gaveUp = transitions.fenceStaleAccept(5L, LocalDateTime.now().minusMinutes(1));

        assertTrue(gaveUp);
        verify(roomClient).release(1L, booking.getId(), 2);
        assertFalse(booking.isAcceptInProgress());
        assertEquals(BookingStatus.PENDING, booking.getStatus());
    }

    @Test
    void fenceStaleAccept_keepsTheMarkerIfTheReleaseFails() {
        Booking booking = acceptInProgress(2);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));
        doThrow(new HostelServiceUnavailableException("down")).when(roomClient).release(any(), any(), any(Integer.class));

        assertThrows(HostelServiceUnavailableException.class,
                () -> transitions.fenceStaleAccept(5L, LocalDateTime.now().minusMinutes(1)));

        assertTrue(booking.isAcceptInProgress(), "the attempt is not fenced, so the marker must stay");
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void fenceStaleAccept_leavesRecentOrFinishedAcceptancesAlone() {
        Booking recent = pending();
        recent.setAcceptAttempt(1);
        recent.setAcceptStartedAt(LocalDateTime.now());
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(recent));
        assertFalse(transitions.fenceStaleAccept(5L, LocalDateTime.now().minusMinutes(1)));

        Booking confirmed = withStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(confirmed));
        assertFalse(transitions.fenceStaleAccept(6L, LocalDateTime.now().plusMinutes(1)));

        verifyNoInteractions(roomClient);
    }

    @Test
    void markRoomReleased_clearsTheFlag() {
        Booking booking = withStatus(BookingStatus.CANCELLED);
        booking.setReleasePending(true);
        when(bookingRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(booking));
        saveReturnsArgument();

        transitions.markRoomReleased(5L);

        assertFalse(booking.isReleasePending());
    }
}
