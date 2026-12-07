package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.TestTokens;
import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack tests (security, validation, JPA on H2). Only the HTTP boundary to the Hostel Service
 * is replaced, by mocking HostelClient; HostelClient itself is covered against a real local HTTP
 * server in HostelClientTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingControllerIntegrationTest {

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

    @BeforeEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String bearer(String email, String role) {
        return "Bearer " + TestTokens.token(jwtSecret, email, role, Duration.ofHours(1));
    }

    private HostelSummary hostel(long id) {
        return new HostelSummary(id, "Sunrise Hostel", "Bhopal", 6500.0);
    }

    private ResultActions createBooking(String authorization, String json) throws Exception {
        var request = post("/bookings").contentType(MediaType.APPLICATION_JSON).content(json);
        if (authorization != null) {
            request = request.header("Authorization", authorization);
        }
        return mockMvc.perform(request);
    }

    private Booking seed(String email, long hostelId) {
        return bookingRepository.saveAndFlush(Booking.createPending(email, hostel(hostelId), null));
    }

    // ── POST /bookings ────────────────────────────────────────────────────────

    @Test
    void createBooking_asStudent_returns201AndStoresHostelSnapshot() throws Exception {
        when(hostelClient.getHostel(1L)).thenReturn(hostel(1));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1,\"notes\":\"Near campus\"}")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.hostelId").value(1))
                .andExpect(jsonPath("$.hostelName").value("Sunrise Hostel"))
                .andExpect(jsonPath("$.hostelCity").value("Bhopal"))
                .andExpect(jsonPath("$.rentPerMonth").value(6500.0))
                .andExpect(jsonPath("$.notes").value("Near campus"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.studentEmail").doesNotExist())
                .andExpect(jsonPath("$.decidedByEmail").doesNotExist())
                .andExpect(jsonPath("$.activeFlag").doesNotExist());

        List<Booking> all = bookingRepository.findAll();
        assertEquals(1, all.size());
        Booking saved = all.get(0);
        assertEquals(STUDENT, saved.getStudentEmail());
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(Booking.ACTIVE, saved.getActiveFlag());
        assertEquals(0, saved.getAcceptAttempt());
        assertEquals(false, saved.isReleasePending());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
    }

    @Test
    void createBooking_ignoresStudentEmailSuppliedInTheBody() throws Exception {
        when(hostelClient.getHostel(1L)).thenReturn(hostel(1));

        createBooking(bearer(STUDENT, "STUDENT"),
                "{\"hostelId\":1,\"studentEmail\":\"victim@example.com\",\"status\":\"CONFIRMED\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        Booking saved = bookingRepository.findAll().get(0);
        assertEquals(STUDENT, saved.getStudentEmail());
        assertEquals(BookingStatus.PENDING, saved.getStatus());
    }

    @Test
    void createBooking_hostelDoesNotExist_returns404AndSavesNothing() throws Exception {
        when(hostelClient.getHostel(999L)).thenThrow(new HostelNotFoundException(999L));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":999}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));

        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_duplicateActiveBooking_returns409() throws Exception {
        when(hostelClient.getHostel(1L)).thenReturn(hostel(1));
        String token = bearer(STUDENT, "STUDENT");

        createBooking(token, "{\"hostelId\":1}").andExpect(status().isCreated());
        createBooking(token, "{\"hostelId\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertEquals(1, bookingRepository.count());
    }

    @Test
    void createBooking_sameHostelByDifferentStudent_isAllowed() throws Exception {
        when(hostelClient.getHostel(1L)).thenReturn(hostel(1));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1}").andExpect(status().isCreated());
        createBooking(bearer(OTHER_STUDENT, "STUDENT"), "{\"hostelId\":1}").andExpect(status().isCreated());

        assertEquals(2, bookingRepository.count());
    }

    @Test
    void createBooking_afterEarlierBookingBecameInactive_isAllowedAgain() throws Exception {
        when(hostelClient.getHostel(1L)).thenReturn(hostel(1));
        Booking old = seed(STUDENT, 1);
        old.setStatus(BookingStatus.CANCELLED);
        old.setActiveFlag(null);
        bookingRepository.saveAndFlush(old);

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1}").andExpect(status().isCreated());

        assertEquals(2, bookingRepository.count());
    }

    @Test
    void createBooking_withoutToken_returns401() throws Exception {
        createBooking(null, "{\"hostelId\":1}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(hostelClient);
        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_withTokenSignedByAnotherSecret_returns401() throws Exception {
        String forged = "Bearer " + TestTokens.token(
                "an-attacker-secret-that-is-long-enough-0123456789", STUDENT, "STUDENT", Duration.ofHours(1));

        createBooking(forged, "{\"hostelId\":1}").andExpect(status().isUnauthorized());

        verifyNoInteractions(hostelClient);
    }

    @Test
    void createBooking_withExpiredToken_returns401() throws Exception {
        String expired = "Bearer " + TestTokens.token(jwtSecret, STUDENT, "STUDENT", Duration.ofHours(-1));

        createBooking(expired, "{\"hostelId\":1}").andExpect(status().isUnauthorized());

        verifyNoInteractions(hostelClient);
    }

    @Test
    void createBooking_withUnknownRoleInToken_returns401() throws Exception {
        createBooking(bearer(STUDENT, "SERVICE"), "{\"hostelId\":1}").andExpect(status().isUnauthorized());

        verifyNoInteractions(hostelClient);
    }

    @Test
    void createBooking_asOwner_returns403() throws Exception {
        createBooking(bearer(OWNER, "OWNER"), "{\"hostelId\":1}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(hostelClient);
        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_asAdmin_returns403() throws Exception {
        createBooking(bearer(ADMIN, "ADMIN"), "{\"hostelId\":1}").andExpect(status().isForbidden());

        verifyNoInteractions(hostelClient);
    }

    @Test
    void createBooking_invalidBody_returns400WithFieldErrors() throws Exception {
        String token = bearer(STUDENT, "STUDENT");

        createBooking(token, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.hostelId").exists());
        createBooking(token, "{\"hostelId\":-5}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.hostelId").exists());
        createBooking(token, "{\"hostelId\":1,\"notes\":\"" + "x".repeat(501) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.notes").exists());
        createBooking(token, "{not json")
                .andExpect(status().isBadRequest());

        verifyNoInteractions(hostelClient);
        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_hostelServiceUnavailable_returns503AndSavesNothing() throws Exception {
        when(hostelClient.getHostel(1L)).thenThrow(new HostelServiceUnavailableException("connect timed out"));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                // the internal detail must not reach the client
                .andExpect(jsonPath("$.message").value(
                        "Hostel Service is temporarily unavailable. Please try again later."));

        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_hostelServiceReturnsGarbage_returns502AndSavesNothing() throws Exception {
        when(hostelClient.getHostel(1L)).thenThrow(new HostelServiceInvalidResponseException("bad body"));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1}")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502));

        assertEquals(0, bookingRepository.count());
    }

    @Test
    void createBooking_unexpectedFailure_returns500WithoutLeakingDetails() throws Exception {
        when(hostelClient.getHostel(1L)).thenThrow(new IllegalStateException("secret internal detail"));

        createBooking(bearer(STUDENT, "STUDENT"), "{\"hostelId\":1}")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."));
    }

    // ── GET /bookings/my ──────────────────────────────────────────────────────

    @Test
    void myBookings_returnsOnlyTheAuthenticatedStudentsBookings() throws Exception {
        seed(STUDENT, 1);
        seed(STUDENT, 2);
        seed(OTHER_STUDENT, 3);

        mockMvc.perform(get("/bookings/my").header("Authorization", bearer(STUDENT, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[?(@.hostelId == 3)]").isEmpty());

        mockMvc.perform(get("/bookings/my").header("Authorization", bearer(OTHER_STUDENT, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].hostelId").value(3));
    }

    @Test
    void myBookings_isPaginatedNewestFirst() throws Exception {
        for (long hostelId = 101; hostelId <= 105; hostelId++) {
            seed(STUDENT, hostelId);
        }
        String token = bearer(STUDENT, "STUDENT");

        mockMvc.perform(get("/bookings/my").param("page", "0").param("size", "2").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].hostelId").value(105))
                .andExpect(jsonPath("$.content[1].hostelId").value(104))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/bookings/my").param("page", "2").param("size", "2").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].hostelId").value(101))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void myBookings_emptyForStudentWithNoBookings() throws Exception {
        mockMvc.perform(get("/bookings/my").header("Authorization", bearer(STUDENT, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void myBookings_invalidPaginationParameters_return400() throws Exception {
        String token = bearer(STUDENT, "STUDENT");

        for (String[] bad : new String[][]{{"size", "0"}, {"size", "51"}, {"page", "-1"}, {"size", "abc"}}) {
            mockMvc.perform(get("/bookings/my").param(bad[0], bad[1]).header("Authorization", token))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void myBookings_withoutToken_returns401_andOwnerGets403() throws Exception {
        mockMvc.perform(get("/bookings/my")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/bookings/my").header("Authorization", bearer(OWNER, "OWNER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/bookings/my").header("Authorization", bearer(ADMIN, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    // ── GET /bookings/{id} ────────────────────────────────────────────────────

    @Test
    void getBookingById_returnsOwnBooking() throws Exception {
        Booking mine = seed(STUDENT, 1);

        mockMvc.perform(get("/bookings/" + mine.getId()).header("Authorization", bearer(STUDENT, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(mine.getId()))
                .andExpect(jsonPath("$.hostelId").value(1))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getBookingById_anotherStudentsBookingLooksIdenticalToMissingOne() throws Exception {
        Booking theirs = seed(OTHER_STUDENT, 1);
        String token = bearer(STUDENT, "STUDENT");

        String notOwnedBody = mockMvc.perform(get("/bookings/" + theirs.getId()).header("Authorization", token))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missingBody = mockMvc.perform(get("/bookings/999999").header("Authorization", token))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        // Same status and message: a student cannot tell "not yours" from "does not exist".
        assertEquals(messageOf(notOwnedBody), messageOf(missingBody));
    }

    @Test
    void getBookingById_nonNumericId_returns400_andOwnerGets403() throws Exception {
        mockMvc.perform(get("/bookings/abc").header("Authorization", bearer(STUDENT, "STUDENT")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/bookings/1").header("Authorization", bearer(OWNER, "OWNER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/bookings/1")).andExpect(status().isUnauthorized());
    }

    // ── public endpoints / misc ───────────────────────────────────────────────

    @Test
    void health_isPublic() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        verify(hostelClient, never()).getHostel(any());
    }

    @Test
    void unknownEndpoint_requiresAuthentication() throws Exception {
        mockMvc.perform(get("/nope")).andExpect(status().isUnauthorized());
    }

    private static String messageOf(String json) {
        int key = json.indexOf("\"message\":\"");
        int start = key + "\"message\":\"".length();
        return json.substring(start, json.indexOf('"', start));
    }
}
