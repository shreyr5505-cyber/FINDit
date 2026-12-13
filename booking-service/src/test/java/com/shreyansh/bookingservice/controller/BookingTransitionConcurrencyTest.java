package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.TestTokens;
import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * Two requests transition the same PENDING booking at the same moment. Row locking must let
 * exactly one succeed (200) and answer the other with 409, leaving one consistent final state.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingTransitionConcurrencyTest {

    private static final String STUDENT = "student@example.com";
    private static final String OWNER = "owner@example.com";
    private static final int ROUNDS = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private HostelClient hostelClient;

    private ExecutorService executor;
    private String ownerAuth;
    private String studentAuth;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        executor = Executors.newFixedThreadPool(2);
        ownerAuth = "Bearer " + TestTokens.token(jwtSecret, OWNER, "OWNER", Duration.ofHours(1));
        studentAuth = "Bearer " + TestTokens.token(jwtSecret, STUDENT, "STUDENT", Duration.ofHours(1));
        when(hostelClient.getOwnedHostelIds(ownerAuth)).thenReturn(Set.of(1L));
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    private Booking seedPending() {
        return bookingRepository.saveAndFlush(Booking.createPending(
                STUDENT, new HostelSummary(1L, "Hostel 1", "Bhopal", 5000.0), null));
    }

    private Callable<Integer> reject(Long id) {
        return () -> mockMvc.perform(patch("/owner/bookings/{id}/reject", id).header("Authorization", ownerAuth))
                .andReturn().getResponse().getStatus();
    }

    private Callable<Integer> cancel(Long id) {
        return () -> mockMvc.perform(patch("/bookings/{id}/cancel", id).header("Authorization", studentAuth))
                .andReturn().getResponse().getStatus();
    }

    /** Runs both calls together and returns their HTTP statuses in the order given. */
    private List<Integer> runTogether(Callable<Integer> first, Callable<Integer> second) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        Future<Integer> a = executor.submit(() -> {
            go.await();
            return first.call();
        });
        Future<Integer> b = executor.submit(() -> {
            go.await();
            return second.call();
        });
        go.countDown();
        return List.of(a.get(), b.get());
    }

    @Test
    void ownerRejectionAndStudentCancellation_exactlyOneWins() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            bookingRepository.deleteAll();
            Booking booking = seedPending();

            List<Integer> results = runTogether(reject(booking.getId()), cancel(booking.getId()));

            List<Integer> sorted = new ArrayList<>(results);
            Collections.sort(sorted);
            assertEquals(List.of(200, 409), sorted, "round " + round + ": " + results);

            Booking saved = bookingRepository.findById(booking.getId()).orElseThrow();
            BookingStatus expected = results.get(0) == 200 ? BookingStatus.REJECTED : BookingStatus.CANCELLED;
            assertEquals(expected, saved.getStatus(), "final status must match whoever won");
            assertNull(saved.getActiveFlag());
            if (expected == BookingStatus.REJECTED) {
                assertEquals(OWNER, saved.getDecidedByEmail());
            } else {
                assertNull(saved.getDecidedByEmail());
            }
        }
    }

    @Test
    void twoSimultaneousRejections_exactlyOneWins() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            bookingRepository.deleteAll();
            Booking booking = seedPending();

            List<Integer> results = runTogether(reject(booking.getId()), reject(booking.getId()));

            List<Integer> sorted = new ArrayList<>(results);
            Collections.sort(sorted);
            assertEquals(List.of(200, 409), sorted, "round " + round + ": " + results);
            assertEquals(BookingStatus.REJECTED,
                    bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
        }
    }

    @Test
    void twoSimultaneousCancellations_exactlyOneWins() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            bookingRepository.deleteAll();
            Booking booking = seedPending();

            List<Integer> results = runTogether(cancel(booking.getId()), cancel(booking.getId()));

            List<Integer> sorted = new ArrayList<>(results);
            Collections.sort(sorted);
            assertEquals(List.of(200, 409), sorted, "round " + round + ": " + results);
            assertEquals(BookingStatus.CANCELLED,
                    bookingRepository.findById(booking.getId()).orElseThrow().getStatus());
        }
    }
}
