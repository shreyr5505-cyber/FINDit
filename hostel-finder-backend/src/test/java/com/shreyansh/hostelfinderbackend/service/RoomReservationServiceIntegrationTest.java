package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.ReservationStatus;
import com.shreyansh.hostelfinderbackend.entity.RoomReservation;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.exception.RoomStateException;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.RoomReservationRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Room reservation against the real service, repositories and database (H2 in MySQL mode).
 * Each test makes its own hostel and its own booking ids, so tests do not interfere.
 */
@SpringBootTest
@ActiveProfiles("test")
class RoomReservationServiceIntegrationTest {

    private static final AtomicLong BOOKING_IDS = new AtomicLong(10_000);

    @Autowired
    private RoomReservationService service;

    @Autowired
    private HostelRepository hostelRepository;

    @Autowired
    private RoomReservationRepository reservationRepository;

    @Autowired
    private UserRepository userRepository;

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        executor = Executors.newFixedThreadPool(16);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Long hostel(int totalRooms, int availableRooms) {
        Hostel hostel = new Hostel();
        hostel.setName("Reservation Test Hostel");
        hostel.setAddress("Test Address");
        hostel.setCity("Bhopal");
        hostel.setRentPerMonth(5000.0);
        hostel.setGenderPreference(GenderPreference.CO_ED);
        hostel.setContactName("Warden");
        hostel.setContactPhone("9999999999");
        hostel.setTotalRooms(totalRooms);
        hostel.setAvailableRooms(availableRooms);
        hostel.setOwner(userRepository.findByEmail("owner@test.com").orElseThrow());
        return hostelRepository.save(hostel).getId();
    }

    private int available(Long hostelId) {
        return hostelRepository.findById(hostelId).orElseThrow().getAvailableRooms();
    }

    private long reserved(Long hostelId) {
        return reservationRepository.countByHostelIdAndStatus(hostelId, ReservationStatus.RESERVED);
    }

    private long nextBooking() {
        return BOOKING_IDS.incrementAndGet();
    }

    /** Runs all calls at the same moment and returns their results (any exception fails the test). */
    private <T> List<T> runTogether(List<Callable<T>> calls) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (Callable<T> call : calls) {
            futures.add(executor.submit(() -> {
                go.await();
                return call.call();
            }));
        }
        go.countDown();
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get());
        }
        return results;
    }

    private long count(List<ReservationResult> results, ReservationResult wanted) {
        return results.stream().filter(r -> r == wanted).count();
    }

    // ── reserve ───────────────────────────────────────────────────────────────

    @Test
    void reserve_takesOneRoom_andRepeatingTheSameAttemptChangesNothing() {
        Long hostel = hostel(3, 3);
        long booking = nextBooking();

        assertEquals(ReservationResult.RESERVED, service.reserve(hostel, booking, 1));
        assertEquals(2, available(hostel));

        assertEquals(ReservationResult.ALREADY_RESERVED, service.reserve(hostel, booking, 1));
        assertEquals(ReservationResult.ALREADY_RESERVED, service.reserve(hostel, booking, 1));
        assertEquals(2, available(hostel));
        assertEquals(1, reserved(hostel));
    }

    @Test
    void reserve_whenNoRoomIsAvailable_refusesAndWritesNothing() {
        Long hostel = hostel(2, 0);
        long booking = nextBooking();

        assertEquals(ReservationResult.NO_ROOMS, service.reserve(hostel, booking, 1));

        assertEquals(0, available(hostel));
        assertTrue(reservationRepository.findByBookingIdAndAttempt(booking, 1).isEmpty());
    }

    @Test
    void reserve_unknownHostel_isNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.reserve(987_654L, nextBooking(), 1));
    }

    @Test
    void reserve_theSameAttemptForAnotherHostel_isRefused() {
        Long first = hostel(2, 2);
        Long second = hostel(2, 2);
        long booking = nextBooking();
        service.reserve(first, booking, 1);

        assertThrows(BadRequestException.class, () -> service.reserve(second, booking, 1));

        assertEquals(2, available(second));
    }

    // ── release ───────────────────────────────────────────────────────────────

    @Test
    void release_returnsTheRoomExactlyOnce() {
        Long hostel = hostel(3, 3);
        long booking = nextBooking();
        service.reserve(hostel, booking, 1);

        assertEquals(ReservationResult.RELEASED, service.release(hostel, booking, 1));
        assertEquals(3, available(hostel));

        assertEquals(ReservationResult.ALREADY_RELEASED, service.release(hostel, booking, 1));
        assertEquals(ReservationResult.ALREADY_RELEASED, service.release(hostel, booking, 1));
        assertEquals(3, available(hostel));
        assertEquals(0, reserved(hostel));
    }

    @Test
    void reserveAfterRelease_ofTheSameAttempt_isFenced() {
        Long hostel = hostel(3, 3);
        long booking = nextBooking();
        service.reserve(hostel, booking, 1);
        service.release(hostel, booking, 1);

        assertEquals(ReservationResult.FENCED, service.reserve(hostel, booking, 1));

        assertEquals(3, available(hostel));
    }

    @Test
    void releaseBeforeReserve_fencesTheAttempt_andANewAttemptStillWorks() {
        Long hostel = hostel(3, 3);
        long booking = nextBooking();

        assertEquals(ReservationResult.FENCED, service.release(hostel, booking, 1));
        assertEquals(3, available(hostel));

        assertEquals(ReservationResult.FENCED, service.reserve(hostel, booking, 1));
        assertEquals(3, available(hostel));

        assertEquals(ReservationResult.RESERVED, service.reserve(hostel, booking, 2));
        assertEquals(2, available(hostel));
    }

    @Test
    void release_whenTheIncrementCannotApply_rollsBackTheLedgerChange() {
        // Inconsistent on purpose: a RESERVED row exists but every room already shows as available.
        Long hostel = hostel(2, 2);
        long booking = nextBooking();
        reservationRepository.save(new RoomReservation(
                null, booking, 1, hostel, ReservationStatus.RESERVED, LocalDateTime.now(), null));

        assertThrows(RoomStateException.class, () -> service.release(hostel, booking, 1));

        RoomReservation row = reservationRepository.findByBookingIdAndAttempt(booking, 1).orElseThrow();
        assertEquals(ReservationStatus.RESERVED, row.getStatus(), "ledger must not claim a release that did not happen");
        assertEquals(2, available(hostel));
    }

    // ── concurrency ───────────────────────────────────────────────────────────

    @Test
    void theLastRoomGoesToExactlyOneBooking() throws Exception {
        Long hostel = hostel(1, 1);
        List<Callable<ReservationResult>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long booking = nextBooking();
            calls.add(() -> service.reserve(hostel, booking, 1));
        }

        List<ReservationResult> results = runTogether(calls);

        assertEquals(1, count(results, ReservationResult.RESERVED), results.toString());
        assertEquals(7, count(results, ReservationResult.NO_ROOMS), results.toString());
        assertEquals(0, available(hostel));
        assertEquals(1, reserved(hostel));
    }

    @Test
    void neverBooksMoreRoomsThanExist() throws Exception {
        Long hostel = hostel(3, 3);
        List<Callable<ReservationResult>> calls = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            long booking = nextBooking();
            calls.add(() -> service.reserve(hostel, booking, 1));
        }

        List<ReservationResult> results = runTogether(calls);

        assertEquals(3, count(results, ReservationResult.RESERVED), results.toString());
        assertEquals(9, count(results, ReservationResult.NO_ROOMS), results.toString());
        assertEquals(0, available(hostel));
        assertEquals(3, reserved(hostel));
    }

    @Test
    void sameAttemptRequestedManyTimesAtOnce_takesOnlyOneRoom() throws Exception {
        Long hostel = hostel(5, 5);
        long booking = nextBooking();
        List<Callable<ReservationResult>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> service.reserve(hostel, booking, 1));
        }

        List<ReservationResult> results = runTogether(calls);

        assertEquals(1, count(results, ReservationResult.RESERVED), results.toString());
        assertEquals(7, count(results, ReservationResult.ALREADY_RESERVED), results.toString());
        assertEquals(4, available(hostel));
        assertEquals(1, reserved(hostel));
    }

    @Test
    void reserveAndReleaseOfTheSameAttemptAtTheSameTime_endConsistent() throws Exception {
        for (int round = 0; round < 50; round++) {
            Long hostel = hostel(2, 2);
            long booking = nextBooking();

            List<Callable<ReservationResult>> calls = new ArrayList<>();
            calls.add(() -> service.reserve(hostel, booking, 1));
            calls.add(() -> service.release(hostel, booking, 1));
            List<ReservationResult> results = runTogether(calls);

            // Either the reservation landed first and was then released, or the release fenced the
            // attempt first and the reservation was refused. Never a room held for a released attempt.
            boolean reservedThenReleased = results.get(0) == ReservationResult.RESERVED
                    && results.get(1) == ReservationResult.RELEASED;
            boolean fencedFirst = results.get(0) == ReservationResult.FENCED
                    && results.get(1) == ReservationResult.FENCED;
            assertTrue(reservedThenReleased || fencedFirst, "round " + round + ": " + results);

            RoomReservation row = reservationRepository.findByBookingIdAndAttempt(booking, 1).orElseThrow();
            assertEquals(ReservationStatus.RELEASED, row.getStatus(), "round " + round);
            assertEquals(2, available(hostel), "round " + round);
        }
    }

    @Test
    void manyBookingsReservingAndReleasingTogether_keepCountsConsistent() throws Exception {
        Long hostel = hostel(5, 5);
        List<Callable<ReservationResult>> calls = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            long booking = nextBooking();
            boolean alsoRelease = ThreadLocalRandom.current().nextBoolean();
            calls.add(() -> {
                ReservationResult result = service.reserve(hostel, booking, 1);
                if (result == ReservationResult.RESERVED && alsoRelease) {
                    service.release(hostel, booking, 1);
                }
                return result;
            });
        }

        runTogether(calls);

        long held = reserved(hostel);
        assertTrue(held >= 0 && held <= 5, "held=" + held);
        assertEquals(5 - (int) held, available(hostel));
    }
}
