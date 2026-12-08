package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Status-transition rules for student cancellation and owner rejection. */
@ExtendWith(MockitoExtension.class)
class BookingTransitionServiceTest {

    private static final String STUDENT = "student@example.com";
    private static final String OWNER = "owner@example.com";

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private HostelClient hostelClient;

    @InjectMocks
    private BookingService bookingService;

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

    // ── cancelMyBooking ───────────────────────────────────────────────────────

    @Test
    void cancelMyBooking_pendingBecomesCancelledAndInactive() {
        Booking booking = pending();
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));
        when(bookingRepository.saveAndFlush(booking)).thenReturn(booking);

        BookingResponse response = bookingService.cancelMyBooking(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, response.status());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertNull(booking.getActiveFlag());
        assertNull(booking.getDecidedByEmail());
    }

    @Test
    void cancelMyBooking_unknownOrNotOwned_isNotFound() {
        when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.empty());

        assertThrows(BookingNotFoundException.class, () -> bookingService.cancelMyBooking(STUDENT, 5L));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancelMyBooking_isRejectedForEveryStatusExceptPending() {
        for (BookingStatus status : new BookingStatus[]{
                BookingStatus.CONFIRMED, BookingStatus.REJECTED, BookingStatus.CANCELLED}) {
            Booking booking = withStatus(status);
            when(bookingRepository.findByIdAndStudentEmailForUpdate(5L, STUDENT)).thenReturn(Optional.of(booking));

            assertThrows(InvalidBookingStateException.class,
                    () -> bookingService.cancelMyBooking(STUDENT, 5L), status.name());

            assertEquals(status, booking.getStatus(), "status must be untouched");
        }
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    // ── rejectOwnedBooking ────────────────────────────────────────────────────

    @Test
    void rejectOwnedBooking_recordsDecisionAndReleasesTheActiveSlot() {
        Booking booking = pending();
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
        when(bookingRepository.saveAndFlush(booking)).thenReturn(booking);

        OwnerBookingResponse response = bookingService.rejectOwnedBooking(5L, OWNER, Set.of(1L), "  Fully booked ");

        assertEquals(BookingStatus.REJECTED, booking.getStatus());
        assertNull(booking.getActiveFlag());
        assertEquals(OWNER, booking.getDecidedByEmail());
        assertNotNull(booking.getDecidedAt());
        assertEquals("Fully booked", booking.getRejectReason());
        assertEquals("Fully booked", response.rejectReason());
        assertEquals(STUDENT, response.studentEmail());
    }

    @Test
    void rejectOwnedBooking_blankOrMissingReasonIsStoredAsNull() {
        for (String reason : new String[]{null, "", "   "}) {
            Booking booking = pending();
            when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));
            when(bookingRepository.saveAndFlush(booking)).thenReturn(booking);

            bookingService.rejectOwnedBooking(5L, OWNER, Set.of(1L), reason);

            assertNull(booking.getRejectReason());
        }
    }

    @Test
    void rejectOwnedBooking_ownerWithNoHostels_isNotFoundWithoutTouchingTheDatabase() {
        assertThrows(BookingNotFoundException.class,
                () -> bookingService.rejectOwnedBooking(5L, OWNER, Set.of(), null));

        verifyNoInteractions(bookingRepository);
    }

    @Test
    void rejectOwnedBooking_bookingOfAnotherOwnersHostel_isNotFound() {
        when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.empty());

        assertThrows(BookingNotFoundException.class,
                () -> bookingService.rejectOwnedBooking(5L, OWNER, Set.of(1L), null));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectOwnedBooking_isRejectedForEveryStatusExceptPending() {
        for (BookingStatus status : new BookingStatus[]{
                BookingStatus.CONFIRMED, BookingStatus.REJECTED, BookingStatus.CANCELLED}) {
            Booking booking = withStatus(status);
            when(bookingRepository.findByIdAndHostelIdInForUpdate(5L, Set.of(1L))).thenReturn(Optional.of(booking));

            assertThrows(InvalidBookingStateException.class,
                    () -> bookingService.rejectOwnedBooking(5L, OWNER, Set.of(1L), "no"), status.name());

            assertEquals(status, booking.getStatus(), "status must be untouched");
            assertNull(booking.getDecidedByEmail());
        }
        verify(bookingRepository, never()).saveAndFlush(any());
    }
}
