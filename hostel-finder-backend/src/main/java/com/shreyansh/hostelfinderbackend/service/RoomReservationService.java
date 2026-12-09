package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.ReservationStatus;
import com.shreyansh.hostelfinderbackend.entity.RoomReservation;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.exception.RoomStateException;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.RoomReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Reserves and releases rooms on behalf of the Booking Service.
 *
 * Every call is idempotent: the (bookingId, attempt) pair is the key of a row in the
 * room_reservations ledger, so repeating a call never changes availableRooms a second time.
 *
 * Lock order is always the same, hostel row first and then the ledger row, so concurrent
 * reserve, release and owner edits wait for each other instead of deadlocking. The ledger change
 * and the availableRooms change are committed together or not at all. Transactions run at
 * READ_COMMITTED so reads see the latest committed rows and no gap locks are taken.
 *
 * If the database still reports a deadlock or lock failure, the whole transaction is retried a
 * few times; each retry starts from scratch and re-reads the ledger, so a retry can never apply
 * a change twice.
 */
@Service
@RequiredArgsConstructor
public class RoomReservationService {

    private static final int MAX_TRIES = 3;

    private final HostelRepository hostelRepository;
    private final RoomReservationRepository reservationRepository;
    private final PlatformTransactionManager transactionManager;

    public ReservationResult reserve(Long hostelId, Long bookingId, int attempt) {
        return withRetry(() -> inTransaction(() -> doReserve(hostelId, bookingId, attempt)));
    }

    public ReservationResult release(Long hostelId, Long bookingId, int attempt) {
        return withRetry(() -> inTransaction(() -> doRelease(hostelId, bookingId, attempt)));
    }

    // ── Reserve ───────────────────────────────────────────────────────────────

    private ReservationResult doReserve(Long hostelId, Long bookingId, int attempt) {

        // 1. Read the ledger row without a lock, only to catch a wrong hostel early.

        // 2. Lock the hostel row.
        Hostel hostel = hostelRepository.findByIdForUpdate(hostelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hostel not found with id: " + hostelId));

        reservationRepository.findByBookingIdAndAttempt(bookingId, attempt)
                .ifPresent(existing -> requireSameHostel(existing, hostelId));


        // 3. Re-read the ledger row now that the hostel is locked; nobody else can change it.
        RoomReservation row = reservationRepository.findForUpdate(bookingId, attempt).orElse(null);
        if (row != null) {
            requireSameHostel(row, hostelId);
            return row.getStatus() == ReservationStatus.RESERVED
                    ? ReservationResult.ALREADY_RESERVED
                    : ReservationResult.FENCED;
        }

        // 4. Take one room, record it, same transaction.
        if (hostel.getAvailableRooms() <= 0) {
            return ReservationResult.NO_ROOMS;
        }
        if (hostelRepository.decrementAvailableRooms(hostelId) != 1) {
            throw new RoomStateException("Room decrement did not apply to hostel " + hostelId);
        }
        reservationRepository.save(new RoomReservation(
                null, bookingId, attempt, hostelId, ReservationStatus.RESERVED, LocalDateTime.now(), null));

        return ReservationResult.RESERVED;
    }

    // ── Release ───────────────────────────────────────────────────────────────

    private ReservationResult doRelease(Long hostelId, Long bookingId, int attempt) {



        // Hostel row first, always, even when only a tombstone is written.
        hostelRepository.findByIdForUpdate(hostelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hostel not found with id: " + hostelId));

        reservationRepository.findByBookingIdAndAttempt(bookingId, attempt)
                .ifPresent(existing -> requireSameHostel(existing, hostelId));

        RoomReservation row = reservationRepository.findForUpdate(bookingId, attempt).orElse(null);

        if (row == null) {
            // Nothing was reserved yet. Record the attempt as released so a late reserve for it
            // is refused instead of taking a room nobody will ever return.
            LocalDateTime now = LocalDateTime.now();
            reservationRepository.save(new RoomReservation(
                    null, bookingId, attempt, hostelId, ReservationStatus.RELEASED, now, now));
            return ReservationResult.FENCED;
        }

        requireSameHostel(row, hostelId);

        if (row.getStatus() == ReservationStatus.RELEASED) {
            return ReservationResult.ALREADY_RELEASED;
        }

        // The ledger flip and the increment must both apply, or the whole transaction rolls back.
        if (reservationRepository.markReleased(row.getId(), LocalDateTime.now()) != 1) {
            throw new RoomStateException("Ledger row " + row.getId() + " could not be marked released");
        }
        if (hostelRepository.incrementAvailableRooms(hostelId) != 1) {
            throw new RoomStateException("Room increment did not apply to hostel " + hostelId);
        }

        return ReservationResult.RELEASED;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void requireSameHostel(RoomReservation row, Long hostelId) {
        if (!row.getHostelId().equals(hostelId)) {
            throw new BadRequestException("This booking attempt belongs to a different hostel.");
        }
    }

    private <T> T inTransaction(Supplier<T> work) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return template.execute(status -> work.get());
    }

    private <T> T withRetry(Supplier<T> operation) {
        for (int tries = 1; ; tries++) {
            try {
                return operation.get();
            } catch (ConcurrencyFailureException | DataIntegrityViolationException e) {
                if (tries >= MAX_TRIES) {
                    throw new RoomStateException("Room operation failed after " + tries + " tries", e);
                }
                pauseBeforeRetry();
            }
        }
    }

    private void pauseBeforeRetry() {
        try {
            Thread.sleep(20 + ThreadLocalRandom.current().nextInt(40));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RoomStateException("Interrupted while retrying a room operation", e);
        }
    }
}
