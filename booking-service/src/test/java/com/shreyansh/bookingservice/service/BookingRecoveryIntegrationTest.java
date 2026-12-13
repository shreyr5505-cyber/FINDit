package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Recovery of unfinished acceptances and unconfirmed releases, on the real database (H2). */
@SpringBootTest
@ActiveProfiles("test")
class BookingRecoveryIntegrationTest {

    @Autowired
    private BookingRecoveryService recoveryService;

    @Autowired
    private BookingRepository bookingRepository;

    @MockitoBean
    private RoomReservationClient roomClient;

    @BeforeEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
    }

    private Booking save(String student, long hostelId, BookingStatus status, int attempt,
                         LocalDateTime acceptStartedAt, boolean releasePending) {
        Booking booking = Booking.createPending(
                student, new HostelSummary(hostelId, "Hostel " + hostelId, "Bhopal", 5000.0), null);
        booking.setStatus(status);
        if (status == BookingStatus.REJECTED || status == BookingStatus.CANCELLED) {
            booking.setActiveFlag(null);
        }
        booking.setAcceptAttempt(attempt);
        booking.setAcceptStartedAt(acceptStartedAt);
        booking.setReleasePending(releasePending);
        return bookingRepository.saveAndFlush(booking);
    }

    private Booking reload(Booking booking) {
        return bookingRepository.findById(booking.getId()).orElseThrow();
    }

    // ── stale acceptances ─────────────────────────────────────────────────────

    @Test
    void recoverStaleAccepts_releasesThatAttemptAndClearsTheMarker() {
        Booking stale = save("a@example.com", 1, BookingStatus.PENDING, 3, LocalDateTime.now().minusMinutes(5), false);

        int recovered = recoveryService.recoverStaleAccepts(LocalDateTime.now().minusMinutes(1));

        assertEquals(1, recovered);
        verify(roomClient).release(1L, stale.getId(), 3);
        Booking saved = reload(stale);
        assertFalse(saved.isAcceptInProgress());
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(3, saved.getAcceptAttempt(), "the attempt number is kept so the next attempt is 4");
    }

    @Test
    void recoverStaleAccepts_leavesRecentAcceptancesAlone() {
        Booking recent = save("a@example.com", 1, BookingStatus.PENDING, 1, LocalDateTime.now(), false);

        int recovered = recoveryService.recoverStaleAccepts(LocalDateTime.now().minusMinutes(1));

        assertEquals(0, recovered);
        verifyNoInteractions(roomClient);
        assertTrue(reload(recent).isAcceptInProgress());
    }

    @Test
    void recoverStaleAccepts_ignoresBookingsWithoutAMarker() {
        save("a@example.com", 1, BookingStatus.PENDING, 0, null, false);
        save("b@example.com", 1, BookingStatus.CONFIRMED, 1, null, false);

        assertEquals(0, recoveryService.recoverStaleAccepts(LocalDateTime.now().plusMinutes(1)));

        verifyNoInteractions(roomClient);
    }

    @Test
    void recoverStaleAccepts_keepsTheMarkerWhenTheReleaseFails_andStillHandlesTheOthers() {
        Booking failing = save("a@example.com", 1, BookingStatus.PENDING, 1, LocalDateTime.now().minusMinutes(5), false);
        Booking working = save("b@example.com", 2, BookingStatus.PENDING, 1, LocalDateTime.now().minusMinutes(5), false);
        doThrow(new HostelServiceUnavailableException("down"))
                .when(roomClient).release(eq(1L), eq(failing.getId()), any(Integer.class));

        int recovered = recoveryService.recoverStaleAccepts(LocalDateTime.now().minusMinutes(1));

        assertEquals(1, recovered);
        assertTrue(reload(failing).isAcceptInProgress(), "not fenced, so the marker must stay");
        assertFalse(reload(working).isAcceptInProgress());

        // once the Hostel Service is back, the next run finishes the job
        org.mockito.Mockito.reset(roomClient);
        assertEquals(1, recoveryService.recoverStaleAccepts(LocalDateTime.now().minusMinutes(1)));
        assertFalse(reload(failing).isAcceptInProgress());
    }

    @Test
    void runOnce_usesTheConfiguredStaleness() {
        Booking old = save("a@example.com", 1, BookingStatus.PENDING, 1, LocalDateTime.now().minusMinutes(10), false);
        Booking fresh = save("b@example.com", 1, BookingStatus.PENDING, 1, LocalDateTime.now().minusSeconds(10), false);

        recoveryService.runOnce();

        assertFalse(reload(old).isAcceptInProgress());
        assertTrue(reload(fresh).isAcceptInProgress());
    }

    // ── unconfirmed releases ──────────────────────────────────────────────────

    @Test
    void retryPendingReleases_releasesWithTheAttemptThatReservedAndClearsTheFlag() {
        Booking cancelled = save("a@example.com", 1, BookingStatus.CANCELLED, 2, null, true);

        int released = recoveryService.retryPendingReleases();

        assertEquals(1, released);
        verify(roomClient, times(1)).release(1L, cancelled.getId(), 2);
        assertFalse(reload(cancelled).isReleasePending());
    }

    @Test
    void retryPendingReleases_keepsTheFlagWhenTheReleaseFails() {
        Booking cancelled = save("a@example.com", 1, BookingStatus.CANCELLED, 1, null, true);
        doThrow(new HostelServiceUnavailableException("down"))
                .when(roomClient).release(any(), any(), any(Integer.class));

        assertEquals(0, recoveryService.retryPendingReleases());

        assertTrue(reload(cancelled).isReleasePending());
    }

    @Test
    void retryPendingReleases_doesNothingOnceReleasesAreConfirmed() {
        save("a@example.com", 1, BookingStatus.CANCELLED, 1, null, false);
        save("b@example.com", 1, BookingStatus.CONFIRMED, 1, null, false);

        assertEquals(0, recoveryService.retryPendingReleases());

        verify(roomClient, never()).release(any(), any(), any(Integer.class));
    }
}
