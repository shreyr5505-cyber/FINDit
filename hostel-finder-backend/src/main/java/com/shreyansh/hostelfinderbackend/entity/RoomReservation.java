package com.shreyansh.hostelfinderbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Ledger of room reservations made by the Booking Service. One row per (booking, attempt).
 *
 * booking_id is a logical reference to the Booking Service's database (no foreign key). A
 * RELEASED row that was never RESERVED is a "tombstone": it blocks a late reserve of the same
 * attempt, so a room can never be taken for an attempt that was already given up.
 */
@Entity
@Table(
        name = "room_reservations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_reservation_booking_attempt", columnNames = {"booking_id", "attempt"})
        },
        indexes = {
                @Index(name = "idx_reservation_hostel_status", columnList = "hostel_id, status")
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(nullable = false)
    private Integer attempt;

    @Column(name = "hostel_id", nullable = false)
    private Long hostelId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReservationStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime releasedAt;
}
