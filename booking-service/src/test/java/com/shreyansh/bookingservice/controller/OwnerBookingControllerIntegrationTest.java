package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.TestTokens;
import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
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
import java.util.Set;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Owner dashboard and rejection, end to end through security, validation and JPA on H2. Only the
 * Hostel Service is replaced (HostelClient mock): owner A owns hostels 1 and 2, owner B owns hostel 3.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerBookingControllerIntegrationTest {

    private static final String OWNER_A = "owner.a@example.com";
    private static final String OWNER_B = "owner.b@example.com";
    private static final String STUDENT = "student@example.com";
    private static final String OTHER_STUDENT = "other.student@example.com";
    private static final String ADMIN = "admin@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private HostelClient hostelClient;

    private String ownerAAuth;
    private String ownerBAuth;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        ownerAAuth = bearer(OWNER_A, "OWNER");
        ownerBAuth = bearer(OWNER_B, "OWNER");
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenReturn(Set.of(1L, 2L));
        when(hostelClient.getOwnedHostelIds(ownerBAuth)).thenReturn(Set.of(3L));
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

    private ResultActions dashboard(String authorization) throws Exception {
        return mockMvc.perform(get("/owner/bookings").header("Authorization", authorization));
    }

    private ResultActions reject(String authorization, Long id, String body) throws Exception {
        var request = patch("/owner/bookings/{id}/reject", id);
        if (authorization != null) {
            request = request.header("Authorization", authorization);
        }
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static String messageOf(String json) {
        int start = json.indexOf("\"message\":\"") + "\"message\":\"".length();
        return json.substring(start, json.indexOf('"', start));
    }

    // ── GET /owner/bookings ───────────────────────────────────────────────────

    @Test
    void dashboard_isForbiddenForStudentsAndAdmins_andNeedsAToken() throws Exception {
        dashboard(bearer(STUDENT, "STUDENT")).andExpect(status().isForbidden());
        dashboard(bearer(ADMIN, "ADMIN")).andExpect(status().isForbidden());
        mockMvc.perform(get("/owner/bookings")).andExpect(status().isUnauthorized());

        verifyNoInteractions(hostelClient);
    }

    @Test
    void dashboard_showsOnlyBookingsForTheOwnersOwnHostels() throws Exception {
        seed(STUDENT, 1);
        seed(OTHER_STUDENT, 2);
        seed(STUDENT, 3);

        dashboard(ownerAAuth)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].hostelId", containsInAnyOrder(1, 2)))
                .andExpect(jsonPath("$.content[0].studentEmail").isString());

        dashboard(ownerBAuth)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].hostelId").value(3));
    }

    @Test
    void dashboard_forwardsTheOwnersOwnTokenToTheHostelService() throws Exception {
        dashboard(ownerAAuth).andExpect(status().isOk());

        verify(hostelClient).getOwnedHostelIds(ownerAAuth);
    }

    @Test
    void dashboard_ignoresAHostelIdSuppliedByTheClient() throws Exception {
        seed(STUDENT, 1);
        seed(STUDENT, 3);

        mockMvc.perform(get("/owner/bookings").param("hostelId", "3").header("Authorization", ownerAAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].hostelId").value(1));
    }

    @Test
    void dashboard_filtersByStatus() throws Exception {
        seed(STUDENT, 1, BookingStatus.PENDING);
        seed(OTHER_STUDENT, 2, BookingStatus.REJECTED);

        mockMvc.perform(get("/owner/bookings").param("status", "PENDING").header("Authorization", ownerAAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"));

        mockMvc.perform(get("/owner/bookings").param("status", "REJECTED").header("Authorization", ownerAAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("REJECTED"));

        mockMvc.perform(get("/owner/bookings").param("status", "CONFIRMED").header("Authorization", ownerAAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        dashboard(ownerAAuth).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void dashboard_isPaginatedNewestFirst() throws Exception {
        for (int i = 1; i <= 5; i++) {
            seed("student" + i + "@example.com", 1);
        }

        mockMvc.perform(get("/owner/bookings").param("page", "0").param("size", "2")
                        .header("Authorization", ownerAAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].studentEmail").value("student5@example.com"))
                .andExpect(jsonPath("$.content[1].studentEmail").value("student4@example.com"))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/owner/bookings").param("page", "2").param("size", "2")
                        .header("Authorization", ownerAAuth))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].studentEmail").value("student1@example.com"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void dashboard_invalidParameters_return400() throws Exception {
        String[][] bad = {{"status", "BOGUS"}, {"size", "0"}, {"size", "51"}, {"page", "-1"}, {"page", "x"}};
        for (String[] parameter : bad) {
            mockMvc.perform(get("/owner/bookings").param(parameter[0], parameter[1])
                            .header("Authorization", ownerAAuth))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void dashboard_ownerWithoutHostels_getsAnEmptyPage() throws Exception {
        seed(STUDENT, 1);
        String newOwner = bearer("new.owner@example.com", "OWNER");
        when(hostelClient.getOwnedHostelIds(newOwner)).thenReturn(Set.of());

        dashboard(newOwner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void dashboard_doesNotExposeInternalFields() throws Exception {
        seed(STUDENT, 1);

        dashboard(ownerAAuth)
                .andExpect(jsonPath("$.content[0].activeFlag").doesNotExist())
                .andExpect(jsonPath("$.content[0].decidedByEmail").doesNotExist())
                .andExpect(jsonPath("$.content[0].acceptAttempt").doesNotExist())
                .andExpect(jsonPath("$.content[0].releasePending").doesNotExist());
    }

    @Test
    void dashboard_hostelServiceUnavailable_returns503() throws Exception {
        seed(STUDENT, 1);
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenThrow(new HostelServiceUnavailableException("down"));

        dashboard(ownerAAuth)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void dashboard_hostelServiceReturnsGarbage_returns502() throws Exception {
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenThrow(new HostelServiceInvalidResponseException("bad"));

        dashboard(ownerAAuth).andExpect(status().isBadGateway());
    }

    // ── PATCH /owner/bookings/{id}/reject ─────────────────────────────────────

    @Test
    void reject_pendingBooking_recordsTheDecision() throws Exception {
        Booking booking = seed(STUDENT, 1);

        reject(ownerAAuth, booking.getId(), "{\"reason\":\"  Fully booked  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking.getId()))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("Fully booked"))
                .andExpect(jsonPath("$.decidedAt").isNotEmpty())
                .andExpect(jsonPath("$.studentEmail").value(STUDENT));

        Booking saved = bookingRepository.findById(booking.getId()).orElseThrow();
        assertEquals(BookingStatus.REJECTED, saved.getStatus());
        assertNull(saved.getActiveFlag());
        assertEquals(OWNER_A, saved.getDecidedByEmail());
        assertNotNull(saved.getDecidedAt());
        assertEquals("Fully booked", saved.getRejectReason());
        verify(hostelClient).getOwnedHostelIds(ownerAAuth);
    }

    @Test
    void reject_freesTheStudentToRequestTheSameHostelAgain() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(hostelClient.getHostel(1L)).thenReturn(new HostelSummary(1L, "Hostel 1", "Bhopal", 5000.0));

        reject(ownerAAuth, booking.getId(), null).andExpect(status().isOk());

        mockMvc.perform(post("/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hostelId\":1}")
                        .header("Authorization", bearer(STUDENT, "STUDENT")))
                .andExpect(status().isCreated());
        assertEquals(2, bookingRepository.count());
    }

    @Test
    void reject_bodyIsOptional_andBlankReasonBecomesNull() throws Exception {
        Booking noBody = seed(STUDENT, 1);
        Booking emptyObject = seed(OTHER_STUDENT, 1);
        Booking blank = seed("third@example.com", 1);

        reject(ownerAAuth, noBody.getId(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectReason").doesNotExist());
        reject(ownerAAuth, emptyObject.getId(), "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectReason").doesNotExist());
        reject(ownerAAuth, blank.getId(), "{\"reason\":\"   \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectReason").doesNotExist());
    }

    @Test
    void reject_invalidBody_returns400AndChangesNothing() throws Exception {
        Booking booking = seed(STUDENT, 1);

        reject(ownerAAuth, booking.getId(), "{\"reason\":\"" + "x".repeat(256) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.reason").exists());
        reject(ownerAAuth, booking.getId(), "{not json").andExpect(status().isBadRequest());

        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void reject_anotherOwnersBooking_isNotFoundAndLooksLikeAMissingBooking() throws Exception {
        Booking onOwnerBsHostel = seed(STUDENT, 3);

        String notMine = reject(ownerAAuth, onOwnerBsHostel.getId(), "{\"reason\":\"no\"}")
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = reject(ownerAAuth, 999_999L, null)
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertEquals(messageOf(missing), messageOf(notMine));
        Booking untouched = bookingRepository.findById(onOwnerBsHostel.getId()).orElseThrow();
        assertEquals(BookingStatus.PENDING, untouched.getStatus());
        assertEquals(Booking.ACTIVE, untouched.getActiveFlag());
        assertNull(untouched.getDecidedByEmail());
    }

    @Test
    void reject_isOnlyPossibleForTheOwnerOfThatHostel() throws Exception {
        Booking booking = seed(STUDENT, 1);

        reject(ownerBAuth, booking.getId(), null).andExpect(status().isNotFound());
        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());

        reject(ownerAAuth, booking.getId(), null).andExpect(status().isOk());
    }

    @Test
    void reject_ownerWithoutHostels_isNotFound() throws Exception {
        Booking booking = seed(STUDENT, 1);
        String newOwner = bearer("new.owner@example.com", "OWNER");
        when(hostelClient.getOwnedHostelIds(newOwner)).thenReturn(Set.of());

        reject(newOwner, booking.getId(), null).andExpect(status().isNotFound());
    }

    @Test
    void reject_secondAttempt_returns409() throws Exception {
        Booking booking = seed(STUDENT, 1);

        reject(ownerAAuth, booking.getId(), "{\"reason\":\"first\"}").andExpect(status().isOk());
        reject(ownerAAuth, booking.getId(), "{\"reason\":\"second\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertEquals("first", bookingRepository.findById(booking.getId()).orElseThrow().getRejectReason());
    }

    @Test
    void reject_bookingThatIsNotPending_returns409AndStaysUntouched() throws Exception {
        Booking cancelled = seed(STUDENT, 1, BookingStatus.CANCELLED);
        Booking confirmed = seed(OTHER_STUDENT, 2, BookingStatus.CONFIRMED);

        reject(ownerAAuth, cancelled.getId(), null).andExpect(status().isConflict());
        reject(ownerAAuth, confirmed.getId(), null).andExpect(status().isConflict());

        assertEquals(BookingStatus.CANCELLED, bookingRepository.findById(cancelled.getId()).orElseThrow().getStatus());
        Booking stillConfirmed = bookingRepository.findById(confirmed.getId()).orElseThrow();
        assertEquals(BookingStatus.CONFIRMED, stillConfirmed.getStatus());
        assertEquals(Booking.ACTIVE, stillConfirmed.getActiveFlag());
        assertNull(stillConfirmed.getDecidedByEmail());
    }

    @Test
    void reject_isForbiddenForStudentsAndAdmins_andNeedsAToken() throws Exception {
        Booking booking = seed(STUDENT, 1);

        reject(bearer(STUDENT, "STUDENT"), booking.getId(), null).andExpect(status().isForbidden());
        reject(bearer(ADMIN, "ADMIN"), booking.getId(), null).andExpect(status().isForbidden());
        reject(null, booking.getId(), null).andExpect(status().isUnauthorized());

        verifyNoInteractions(hostelClient);
        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void reject_hostelServiceUnavailable_returns503AndChangesNothing() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenThrow(new HostelServiceUnavailableException("down"));

        reject(ownerAAuth, booking.getId(), null).andExpect(status().isServiceUnavailable());

        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void reject_hostelServiceReturnsGarbage_returns502AndChangesNothing() throws Exception {
        Booking booking = seed(STUDENT, 1);
        when(hostelClient.getOwnedHostelIds(ownerAAuth)).thenThrow(new HostelServiceInvalidResponseException("bad"));

        reject(ownerAAuth, booking.getId(), null).andExpect(status().isBadGateway());

        assertEquals(BookingStatus.PENDING, bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void reject_nonNumericId_returns400() throws Exception {
        mockMvc.perform(patch("/owner/bookings/abc/reject").header("Authorization", ownerAAuth))
                .andExpect(status().isBadRequest());
    }
}
