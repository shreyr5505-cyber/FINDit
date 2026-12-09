package com.shreyansh.hostelfinderbackend.repository;

import com.shreyansh.hostelfinderbackend.entity.ReservationStatus;
import com.shreyansh.hostelfinderbackend.entity.RoomReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RoomReservationRepository extends JpaRepository<RoomReservation, Long> {

    Optional<RoomReservation> findByBookingIdAndAttempt(Long bookingId, Integer attempt);

    long countByHostelIdAndStatus(Long hostelId, ReservationStatus status);

    // Only called after the hostel row is locked, so lock order is always hostel, then ledger.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RoomReservation r WHERE r.bookingId = :bookingId AND r.attempt = :attempt")
    Optional<RoomReservation> findForUpdate(@Param("bookingId") Long bookingId,
                                            @Param("attempt") Integer attempt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE RoomReservation r
               SET r.status = com.shreyansh.hostelfinderbackend.entity.ReservationStatus.RELEASED,
                   r.releasedAt = :now
             WHERE r.id = :id
               AND r.status = com.shreyansh.hostelfinderbackend.entity.ReservationStatus.RESERVED
            """)
    int markReleased(@Param("id") Long id, @Param("now") LocalDateTime now);
}
