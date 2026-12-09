package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.TestTokens;
import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.client.RoomReservationClient.ReserveResult;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import com.shreyansh.bookingservice.service.BookingRecoveryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Owner acceptance end to end (security, validation, JPA on H2). The Hostel Service is replaced at
 * its two client boundaries: HostelClient (who owns what) and RoomReservationClient (reserve and
 * release). Owner A owns hostel 1, owner B owns hostel 3.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingAcceptanceIntegrationTest {

    private static final String OWNER_A = "owner.a@example.com";
    private static final String OWNER_B = "owner.b@example.com";
    private static final String STUDENT = "student@example.com";
    private static final String OTHER_STUDENT = "other.student@example.com";
    private static final String ADMIN = "admin@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingRecoveryService recoveryService;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private HostelClient hostelClient;

    @MockitoBean
    private RoomReservationClient roomClient;

    private ExecutorService executor;
    private String ownerAAuth;
    private String ownerBAuth;
    private String studentAuth;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        executor = Executors.newFixedThreadPool(2);
        ownerAAuth = bearer(OWNER_A, "OWNER");
        ownerBAuth = bearer(OWNER_B, "OWNER");
        studentAuth = bearer(STUDENT, "STUDENT");
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenReturn(Set.of(1L));
        when(hostelClient.getOwnedHostelIds(ownerBAuth)).thenReturn(Set.of(3L));
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String bearer(String email, String role) {
        return "Bearer " + TestTokens.token(jwtSecret, email, role, Duration.ofHours(1));
    }

    private Booking seed(String studentEmail, long hostelId) {
        return bookingRepository.saveAndFlush(Booking.createPending(
                studentEmail, new HostelSummary(hostelId, "Hostel " + hostelId, "Bhopal", 5000.0), null));
    }

    private Booking seed(String studentEmail, long hostelId, BookingStatus status) {
        Booking booking = seed(studentEmail, hostelId);
        booking.setStatus(status);
        if (status == BookingStatus.REJECTED || status == BookingStatus.CANCELLED) {
            booking.setActiveFlag(null);
        }
        return bookingRepository.saveAndFlush(booking);
    }

    private ResultActions accept(String authorization, Object id) throws Exception {
        var request = patch("/owner/bookings/{id}/accept", id);
        if (authorization != null) {
            request = request.header("Authorization", authorization);
        }
        return mockMvc.perform(request);
    }

    private ResultActions reject(String authorization, Long id) throws Exception {
        return mockMvc.perform(patch("/owner/bookings/{id}/reject", id).header("Authorization", authorization));
    }

    private ResultActions cancel(String authorization, Long id) throws Exception {
        return mockMvc.perform(patch("/bookings/{id}/cancel", id).header("Authorization", authorization));
    }

    private Booking reload(Booking booking) {
        return bookingRepository.findById(booking.getId()).orElseThrow();
    }

    // ── success ───────────────────────────────────────────────────────────────

    @Test
    void accept_reservesARoomAndConfirmsTheBooking() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.RESERVED);

        accept(ownerAAuth, booking.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking.getId()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.studentEmail").value(STUDENT))
                .andExpect(jsonPath("$.decidedAt").isNotEmpty());

        Booking saved = reload(booking);
        assertEquals(BookingStatus.CONFIRMED, saved.getStatus());
        assertEquals(Booking.ACTIVE, saved.getActiveFlag(), "a confirmed booking stays active");
        assertEquals(OWNER_A, saved.getDecidedByEmail());
        assertNotNull(saved.getDecidedAt());
        assertEquals(1, saved.getAcceptAttempt());
        assertFalse(saved.isAcceptInProgress());
        verify(roomClient, times(1)).reserve(1L, booking.getId(), 1);
        verify(roomClient, never()).release(any(), any(), any(Integer.class));
    }

    @Test
    void accept_confirmsOnlyAfterTheRoomIsReserved() throws Exception {
        Booking booking = seed(STUDENT, 1);
        AtomicReference<BookingStatus> statusWhileReserving = new AtomicReference<>();
        AtomicReference<Boolean> markedWhileReserving = new AtomicReference<>();
        when(roomClient.reserve(1L, booking.getId(), 1)).thenAnswer(invocation -> {
            Booking during = bookingRepository.findById(booking.getId()).orElseThrow();
            statusWhileReserving.set(during.getStatus());
            markedWhileReserving.set(during.isAcceptInProgress());
            return ReserveResult.RESERVED;
        });

        accept(ownerAAuth, booking.getId()).andExpect(status().isOk());

        assertEquals(BookingStatus.PENDING, statusWhileReserving.get(), "not CONFIRMED while the room is being reserved");
        assertEquals(true, markedWhileReserving.get(), "the acceptance is marked in progress while waiting");
    }

    @Test
    void accept_repeatedOnAConfirmedBooking_isHarmlessAndReservesNothingMore() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.RESERVED);

        accept(ownerAAuth, booking.getId()).andExpect(status().isOk());
        accept(ownerAAuth, booking.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        verify(roomClient, times(1)).reserve(any(), any(), any(Integer.class));
        assertEquals(1, reload(booking).getAcceptAttempt());
    }

    @Test
    void aConfirmedBooking_keepsTheStudentFromRequestingTheSameHostelAgain() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.RESERVED);
        when(hostelClient.getHostel(1L)).thenReturn(new HostelSummary(1L, "Hostel 1", "Bhopal", 5000.0));
        accept(ownerAAuth, booking.getId()).andExpect(status().isOk());

        mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content("{\"hostelId\":1}")
                        .header("Authorization", studentAuth))
                .andExpect(status().isConflict());
    }

    // ── the Hostel Service says no ────────────────────────────────────────────

    @Test
    void accept_noRooms_returns409AndTheBookingStaysPending() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.NO_ROOMS);

        accept(ownerAAuth, booking.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No rooms are available in this hostel."));

        Booking saved = reload(booking);
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(Booking.ACTIVE, saved.getActiveFlag());
        assertFalse(saved.isAcceptInProgress(), "the booking must not be left stuck");
        assertNull(saved.getDecidedByEmail());

        // not stuck: the owner can still reject it
        reject(ownerAAuth, booking.getId()).andExpect(status().isOk());
    }

    @Test
    void accept_afterNoRooms_triesAgainWithTheNextAttemptNumber() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.NO_ROOMS);
        when(roomClient.reserve(1L, booking.getId(), 2)).thenReturn(ReserveResult.RESERVED);

        accept(ownerAAuth, booking.getId()).andExpect(status().isConflict());
        accept(ownerAAuth, booking.getId()).andExpect(status().isOk());

        assertEquals(BookingStatus.CONFIRMED, reload(booking).getStatus());
        assertEquals(2, reload(booking).getAcceptAttempt());
    }

    @Test
    void accept_fencedAttempt_returns409AndTheBookingStaysPending() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenReturn(ReserveResult.FENCED);

        accept(ownerAAuth, booking.getId()).andExpect(status().isConflict());

        Booking saved = reload(booking);
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertFalse(saved.isAcceptInProgress());
    }

    @Test
    void accept_hostelNoLongerExists_returns404AndTheBookingStaysPending() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenThrow(new HostelNotFoundException(1L));

        accept(ownerAAuth, booking.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Hostel not found."));

        Booking saved = reload(booking);
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertFalse(saved.isAcceptInProgress());
    }

    // ── the Hostel Service cannot be reached or understood ────────────────────

    @Test
    void accept_hostelServiceUnavailable_returns503_neverConfirms_andBlocksOtherChangesUntilRecovered()
            throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenThrow(new HostelServiceUnavailableException("timeout"));

        accept(ownerAAuth, booking.getId()).andExpect(status().isServiceUnavailable());

        Booking stuck = reload(booking);
        assertEquals(BookingStatus.PENDING, stuck.getStatus(), "never CONFIRMED without a successful reservation");
        assertTrue(stuck.isAcceptInProgress(), "the outcome is unknown, so the attempt stays marked");
        assertEquals(1, stuck.getAcceptAttempt());

        // while the attempt may still complete, nothing else may change the booking
        cancel(studentAuth, booking.getId()).andExpect(status().isConflict());
        reject(ownerAAuth, booking.getId()).andExpect(status().isConflict());
        accept(ownerAAuth, booking.getId()).andExpect(status().isConflict());
        verify(roomClient, times(1)).reserve(any(), any(), any(Integer.class));
        assertEquals(BookingStatus.PENDING, reload(booking).getStatus());

        // recovery fences that very attempt and clears the marker
        assertEquals(1, recoveryService.recoverStaleAccepts(LocalDateTime.now().plusMinutes(1)));
        verify(roomClient).release(1L, booking.getId(), 1);
        assertFalse(reload(booking).isAcceptInProgress());

        // now the owner can accept again, with the next attempt number
        when(roomClient.reserve(1L, booking.getId(), 2)).thenReturn(ReserveResult.RESERVED);
        accept(ownerAAuth, booking.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertEquals(2, reload(booking).getAcceptAttempt());
    }

    @Test
    void accept_hostelServiceReturnsGarbage_returns502_neverConfirms_andKeepsTheAttemptMarked() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenThrow(new HostelServiceInvalidResponseException("bad"));

        accept(ownerAAuth, booking.getId()).andExpect(status().isBadGateway());

        Booking saved = reload(booking);
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertTrue(saved.isAcceptInProgress());
    }

    @Test
    void accept_ownershipCheckUnavailable_startsNothing() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenThrow(new HostelServiceUnavailableException("down"));

        accept(ownerAAuth, booking.getId()).andExpect(status().isServiceUnavailable());

        Booking saved = reload(booking);
        assertFalse(saved.isAcceptInProgress());
        assertEquals(0, saved.getAcceptAttempt());
        verifyNoInteractions(roomClient);
    }

    // ── races ─────────────────────────────────────────────────────────────────

    @Test
    void whileAnAcceptanceIsWaitingForTheHostelService_everyOtherChangeIsRefused() throws Exception {
        Booking booking = seed(STUDENT, 1);
        CountDownLatch reserveStarted = new CountDownLatch(1);
        CountDownLatch letReserveFinish = new CountDownLatch(1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenAnswer(invocation -> {
            reserveStarted.countDown();
            letReserveFinish.await(10, TimeUnit.SECONDS);
            return ReserveResult.RESERVED;
        });

        Future<Integer> firstAccept = executor.submit(
                () -> accept(ownerAAuth, booking.getId()).andReturn().getResponse().getStatus());
        assertTrue(reserveStarted.await(10, TimeUnit.SECONDS), "the first acceptance should be waiting");

        // a second, simultaneous acceptance does not reserve again
        accept(ownerAAuth, booking.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Acceptance is being processed. Please try again shortly."));
        // and neither the student nor the owner can cancel or reject it meanwhile
        cancel(studentAuth, booking.getId()).andExpect(status().isConflict());
        reject(ownerAAuth, booking.getId()).andExpect(status().isConflict());
        assertEquals(BookingStatus.PENDING, reload(booking).getStatus());

        letReserveFinish.countDown();
        assertEquals(200, firstAccept.get());

        Booking saved = reload(booking);
        assertEquals(BookingStatus.CONFIRMED, saved.getStatus());
        verify(roomClient, times(1)).reserve(any(), any(), any(Integer.class));
        verify(roomClient, never()).release(any(), any(), any(Integer.class));
    }

    @Test
    void ifRecoveryGivesTheAttemptUpWhileTheReservationIsInFlight_theBookingIsNotConfirmed() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(roomClient.reserve(1L, booking.getId(), 1)).thenAnswer(invocation -> {
            // recovery decides this attempt is stale and fences it, just before the answer arrives
            recoveryService.recoverStaleAccepts(LocalDateTime.now().plusMinutes(1));
            return ReserveResult.RESERVED;
        });

        accept(ownerAAuth, booking.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Acceptance was interrupted and rolled back. Please try again."));

        Booking saved = reload(booking);
        assertEquals(BookingStatus.PENDING, saved.getStatus(), "must not become CONFIRMED without a held room");
        assertFalse(saved.isAcceptInProgress());
        verify(roomClient).release(1L, booking.getId(), 1);
    }

    // ── authorization ─────────────────────────────────────────────────────────

    @Test
    void accept_anotherOwnersBooking_isNotFound_andReservesNothing() throws Exception {
        Booking onOwnerBsHostel = seed(STUDENT, 3);

        String notMine = accept(ownerAAuth, onOwnerBsHostel.getId())
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = accept(ownerAAuth, 999_999L)
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertEquals(notMine.replaceAll("\"timestamp\":\"[^\"]*\",", ""), missing.replaceAll("\"timestamp\":\"[^\"]*\",", ""));
        verifyNoInteractions(roomClient);
        Booking untouched = reload(onOwnerBsHostel);
        assertEquals(BookingStatus.PENDING, untouched.getStatus());
        assertFalse(untouched.isAcceptInProgress());
        assertEquals(0, untouched.getAcceptAttempt());
    }

    @Test
    void accept_ownerWithoutHostels_isNotFound() throws Exception {
        Booking booking = seed(STUDENT, 1);
        String newOwner = bearer("new.owner@example.com", "OWNER");
        when(hostelClient.getOwnedHostelIds(newOwner)).thenReturn(Set.of());

        accept(newOwner, booking.getId()).andExpect(status().isNotFound());

        verifyNoInteractions(roomClient);
    }

    @Test
    void accept_rejectedOrCancelledBooking_returns409AndReservesNothing() throws Exception {
        Booking rejected = seed(STUDENT, 1, BookingStatus.REJECTED);
        Booking cancelled = seed(OTHER_STUDENT, 1, BookingStatus.CANCELLED);

        accept(ownerAAuth, rejected.getId()).andExpect(status().isConflict());
        accept(ownerAAuth, cancelled.getId()).andExpect(status().isConflict());

        verifyNoInteractions(roomClient);
        assertEquals(BookingStatus.REJECTED, reload(rejected).getStatus());
        assertEquals(BookingStatus.CANCELLED, reload(cancelled).getStatus());
    }

    @Test
    void accept_isForbiddenForStudentsAndAdmins_andNeedsAToken() throws Exception {
        Booking booking = seed(STUDENT, 1);

        accept(studentAuth, booking.getId()).andExpect(status().isForbidden());
        accept(bearer(ADMIN, "ADMIN"), booking.getId()).andExpect(status().isForbidden());
        accept(null, booking.getId()).andExpect(status().isUnauthorized());

        verifyNoInteractions(roomClient);
        assertEquals(BookingStatus.PENDING, reload(booking).getStatus());
    }

    @Test
    void accept_nonNumericId_returns400() throws Exception {
        accept(ownerAAuth, "abc").andExpect(status().isBadRequest());
        verify(roomClient, never()).reserve(anyLong(), anyLong(), any(Integer.class));
    }
}
