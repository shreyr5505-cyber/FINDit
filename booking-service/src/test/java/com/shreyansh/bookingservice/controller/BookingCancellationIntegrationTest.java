package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.TestTokens;
import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingCancellationIntegrationTest {

    private static final String STUDENT = "student@example.com";
    private static final String OTHER_STUDENT = "other.student@example.com";
    private static final String OWNER = "owner@example.com";
    private static final String ADMIN = "admin@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private HostelClient hostelClient;

    @MockitoBean
    private RoomReservationClient roomClient;

    @BeforeEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
    }

    private String bearer(String email, String role) {
        return "Bearer " + TestTokens.token(jwtSecret, email, role, Duration.ofHours(1));
    }

    private Booking seed(String studentEmail, long hostelId, BookingStatus status) {
        Booking booking = Booking.createPending(
                studentEmail, new HostelSummary(hostelId, "Hostel " + hostelId, "Bhopal", 5000.0), null);
        booking.setStatus(status);
        if (status == BookingStatus.REJECTED || status == BookingStatus.CANCELLED) {
            booking.setActiveFlag(null);
        }
        return bookingRepository.saveAndFlush(booking);
    }

    private ResultActions cancel(String authorization, Object id) throws Exception {
        var request = patch("/bookings/{id}/cancel", id);
        if (authorization != null) {
            request = request.header("Authorization", authorization);
        }
        return mockMvc.perform(request);
    }

    private static String messageOf(String json) {
        int start = json.indexOf("\"message\":\"") + "\"message\":\"".length();
        return json.substring(start, json.indexOf('"', start));
    }

    @Test
    void cancel_ownPendingBooking_becomesCancelledAndInactive() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);

        cancel(bearer(STUDENT, "STUDENT"), booking.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking.getId()))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.studentEmail").doesNotExist());

        Booking saved = bookingRepository.findById(booking.getId()).orElseThrow();
        assertEquals(BookingStatus.CANCELLED, saved.getStatus());
        assertNull(saved.getActiveFlag());
        verifyNoInteractions(hostelClient);
        verifyNoInteractions(roomClient); // a PENDING booking holds no room
    }

    @Test
    void cancel_isVisibleWhenTheStudentReadsTheirBookingsAgain() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);
        String token = bearer(STUDENT, "STUDENT");

        cancel(token, booking.getId()).andExpect(status().isOk());

        mockMvc.perform(get("/bookings/{id}", booking.getId()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mockMvc.perform(get("/bookings/my").header("Authorization", token))
                .andExpect(jsonPath("$.content[0].status").value("CANCELLED"));
    }

    @Test
    void cancel_freesTheStudentToRequestTheSameHostelAgain() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);
        String token = bearer(STUDENT, "STUDENT");
        when(hostelClient.getHostel(1L)).thenReturn(new HostelSummary(1L, "Hostel 1", "Bhopal", 5000.0));

        cancel(token, booking.getId()).andExpect(status().isOk());

        mockMvc.perform(post("/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hostelId\":1}")
                        .header("Authorization", token))
                .andExpect(status().isCreated());
        assertEquals(2, bookingRepository.count());
    }

    @Test
    void cancel_anotherStudentsBooking_isNotFoundAndLooksLikeAMissingBooking() throws Exception {
        Booking theirs = seed(OTHER_STUDENT, 1, BookingStatus.PENDING);
        String token = bearer(STUDENT, "STUDENT");

        String notMine = cancel(token, theirs.getId())
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = cancel(token, 999_999L)
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertEquals(messageOf(missing), messageOf(notMine));
        Booking untouched = bookingRepository.findById(theirs.getId()).orElseThrow();
        assertEquals(BookingStatus.PENDING, untouched.getStatus());
        assertEquals(Booking.ACTIVE, untouched.getActiveFlag());
    }

    @Test
    void cancel_secondAttempt_returns409() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);
        String token = bearer(STUDENT, "STUDENT");

        cancel(token, booking.getId()).andExpect(status().isOk());
        cancel(token, booking.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void cancel_rejectedBooking_returns409AndStaysUntouched() throws Exception {
        Booking rejected = seed(STUDENT, 1, BookingStatus.REJECTED);

        cancel(bearer(STUDENT, "STUDENT"), rejected.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Only PENDING or CONFIRMED bookings can be cancelled (current status: REJECTED)."));

        assertEquals(BookingStatus.REJECTED, bookingRepository.findById(rejected.getId()).orElseThrow().getStatus());
        verifyNoInteractions(roomClient);
    }

    @Test
    void cancel_confirmedBooking_cancelsAndReleasesTheRoomExactlyOnce() throws Exception {
        Booking confirmed = seed(STUDENT, 1, BookingStatus.CONFIRMED);
        confirmed.setAcceptAttempt(2);
        bookingRepository.saveAndFlush(confirmed);
        String token = bearer(STUDENT, "STUDENT");

        cancel(token, confirmed.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Booking saved = bookingRepository.findById(confirmed.getId()).orElseThrow();
        assertEquals(BookingStatus.CANCELLED, saved.getStatus());
        assertNull(saved.getActiveFlag());
        assertEquals(false, saved.isReleasePending(), "the release was confirmed");
        verify(roomClient, times(1)).release(1L, confirmed.getId(), 2);

        // A repeat is refused and must not release a second time.
        cancel(token, confirmed.getId()).andExpect(status().isConflict());
        verify(roomClient, times(1)).release(any(), any(), any(Integer.class));
    }

    @Test
    void cancel_confirmedBooking_whenTheReleaseFails_stillCancelsAndKeepsTheReleasePending() throws Exception {
        Booking confirmed = seed(STUDENT, 1, BookingStatus.CONFIRMED);
        doThrow(new HostelServiceUnavailableException("down"))
                .when(roomClient).release(any(), any(), any(Integer.class));

        cancel(bearer(STUDENT, "STUDENT"), confirmed.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Booking saved = bookingRepository.findById(confirmed.getId()).orElseThrow();
        assertEquals(BookingStatus.CANCELLED, saved.getStatus());
        assertNull(saved.getActiveFlag());
        assertTrue(saved.isReleasePending(), "recovery must retry the release");
    }

    @Test
    void cancel_whileAnAcceptanceIsInProgress_returns409AndStaysUntouched() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);
        booking.setAcceptAttempt(1);
        booking.setAcceptStartedAt(java.time.LocalDateTime.now());
        bookingRepository.saveAndFlush(booking);

        cancel(bearer(STUDENT, "STUDENT"), booking.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Acceptance is being processed. Please try again shortly."));

        Booking saved = bookingRepository.findById(booking.getId()).orElseThrow();
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(Booking.ACTIVE, saved.getActiveFlag());
        verifyNoInteractions(roomClient);
    }

    @Test
    void cancel_isForbiddenForOwnersAndAdmins_andNeedsAToken() throws Exception {
        Booking booking = seed(STUDENT, 1, BookingStatus.PENDING);

        cancel(bearer(OWNER, "OWNER"), booking.getId()).andExpect(status().isForbidden());
        cancel(bearer(ADMIN, "ADMIN"), booking.getId()).andExpect(status().isForbidden());
        cancel(null, booking.getId()).andExpect(status().isUnauthorized());

        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void cancel_nonNumericId_returns400() throws Exception {
        cancel(bearer(STUDENT, "STUDENT"), "abc").andExpect(status().isBadRequest());
    }
}
