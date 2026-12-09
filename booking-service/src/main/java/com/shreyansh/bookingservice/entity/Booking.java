package com.shreyansh.bookingservice.entity;

import com.shreyansh.bookingservice.client.HostelSummary;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * A student's request to book a place in a hostel.
 *
 * <p>There is deliberately no foreign key to the Hostel Service's database: hostel_id is a
 * logical reference, and the hostel_* columns are a snapshot taken at request time.
 *
 * <p>One active booking per student per hostel is enforced by the database: active_flag is 1
 * while the booking is PENDING or CONFIRMED and NULL once it is REJECTED or CANCELLED. MySQL
 * (and H2) allow many NULLs in a unique key, so inactive rows never collide.
 */
@Entity
@Table(
        name = "bookings",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_active_booking",
                columnNames = {"student_email", "hostel_id", "active_flag"}),
        indexes = {
                @Index(name = "idx_booking_student", columnList = "student_email"),
                @Index(name = "idx_booking_hostel_status", columnList = "hostel_id, status")
        }
)
public class Booking {

    /** Value of activeFlag while a booking is PENDING or CONFIRMED. */
    public static final int ACTIVE = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_email", nullable = false)
    private String studentEmail;

    @Column(name = "hostel_id", nullable = false)
    private Long hostelId;

    @Column(name = "hostel_name", nullable = false)
    private String hostelName;

    @Column(name = "hostel_city", nullable = false)
    private String hostelCity;

    @Column(name = "rent_per_month", nullable = false)
    private Double rentPerMonth;

    @Column(name = "notes", length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;

    /** 1 while active (PENDING/CONFIRMED), NULL once REJECTED/CANCELLED. */
    @Column(name = "active_flag")
    private Integer activeFlag;

    @Column(name = "decided_by_email")
    private String decidedByEmail;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "reject_reason", length = 255)
    private String rejectReason;

    @Column(name = "accept_started_at")
    private LocalDateTime acceptStartedAt;

    @Column(name = "accept_attempt", nullable = false)
    private int acceptAttempt;

    @Column(name = "release_pending", nullable = false)
    private boolean releasePending;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Booking() {
        // for JPA
    }

    /** New request: PENDING and active. */
    public static Booking createPending(String studentEmail, HostelSummary hostel, String notes) {
        Booking booking = new Booking();
        booking.studentEmail = studentEmail;
        booking.hostelId = hostel.id();
        booking.hostelName = hostel.name();
        booking.hostelCity = hostel.city();
        booking.rentPerMonth = hostel.rentPerMonth();
        booking.notes = notes;
        booking.status = BookingStatus.PENDING;
        booking.activeFlag = ACTIVE;
        booking.acceptAttempt = 0;
        booking.releasePending = false;
        return booking;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getStudentEmail() { return studentEmail; }
    public Long getHostelId() { return hostelId; }
    public String getHostelName() { return hostelName; }
    public String getHostelCity() { return hostelCity; }
    public Double getRentPerMonth() { return rentPerMonth; }
    public String getNotes() { return notes; }
    public BookingStatus getStatus() { return status; }
    public Integer getActiveFlag() { return activeFlag; }
    public String getDecidedByEmail() { return decidedByEmail; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public String getRejectReason() { return rejectReason; }
    public LocalDateTime getAcceptStartedAt() { return acceptStartedAt; }
    public int getAcceptAttempt() { return acceptAttempt; }
    public boolean isReleasePending() { return releasePending; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    /** Owner rejects a PENDING booking: no longer active, so the student may request again. */
    public void reject(String decidedByEmail, String reason) {
        this.status = BookingStatus.REJECTED;
        this.activeFlag = null;
        this.decidedByEmail = decidedByEmail;
        this.decidedAt = LocalDateTime.now();
        this.rejectReason = reason;
    }

    /**
     * Student cancels the booking. If it was CONFIRMED a room is held for it, so the release is
     * recorded as still to do until the Hostel Service has confirmed it.
     */
    public void cancel() {
        boolean holdsRoom = (this.status == BookingStatus.CONFIRMED);
        this.status = BookingStatus.CANCELLED;
        this.activeFlag = null;
        this.releasePending = holdsRoom;
    }

    /** True while an owner's acceptance is waiting for the Hostel Service's answer. */
    public boolean isAcceptInProgress() {
        return acceptStartedAt != null;
    }

    /** Starts a new acceptance attempt; the attempt number identifies it to the Hostel Service. */
    public void beginAccept() {
        this.acceptAttempt = this.acceptAttempt + 1;
        this.acceptStartedAt = LocalDateTime.now();
    }

    /** The Hostel Service reserved a room: the booking is confirmed (and stays active). */
    public void confirm(String decidedByEmail) {
        this.status = BookingStatus.CONFIRMED;
        this.decidedByEmail = decidedByEmail;
        this.decidedAt = LocalDateTime.now();
        this.acceptStartedAt = null;
    }

    /** Gives up the current acceptance attempt; the booking stays PENDING. */
    public void clearAcceptMarker() {
        this.acceptStartedAt = null;
    }

    /** The Hostel Service confirmed the room of a cancelled booking is back. */
    public void markRoomReleased() {
        this.releasePending = false;
    }

    // These setters exist so tests can set up bookings in a given state directly.
    public void setStatus(BookingStatus status) { this.status = status; }
    public void setAcceptStartedAt(LocalDateTime acceptStartedAt) { this.acceptStartedAt = acceptStartedAt; }
    public void setAcceptAttempt(int acceptAttempt) { this.acceptAttempt = acceptAttempt; }
    public void setReleasePending(boolean releasePending) { this.releasePending = releasePending; }
    public void setActiveFlag(Integer activeFlag) { this.activeFlag = activeFlag; }
}
