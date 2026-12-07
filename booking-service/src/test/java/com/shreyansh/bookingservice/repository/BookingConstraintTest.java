package com.shreyansh.bookingservice.repository;

import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Proves the database itself enforces "at most one active booking per student per hostel".
 * Runs on H2 (MySQL mode); the same unique key semantics (many NULLs allowed) hold on MySQL.
 */
@SpringBootTest
@ActiveProfiles("test")
class BookingConstraintTest {

    @Autowired
    private BookingRepository bookingRepository;

    @BeforeEach
    void clean() {
        bookingRepository.deleteAll();
    }

    private Booking booking(String email, long hostelId) {
        return Booking.createPending(email, new HostelSummary(hostelId, "Hostel " + hostelId, "Bhopal", 5000.0), null);
    }

    private Booking inactive(String email, long hostelId, BookingStatus status) {
        Booking b = booking(email, hostelId);
        b.setStatus(status);
        b.setActiveFlag(null);
        return b;
    }

    @Test
    void secondActiveBookingForSameStudentAndHostel_isRejectedByTheDatabase() {
        bookingRepository.saveAndFlush(booking("a@example.com", 1));

        assertThrows(DataIntegrityViolationException.class,
                () -> bookingRepository.saveAndFlush(booking("a@example.com", 1)));

        assertEquals(1, bookingRepository.count());
    }

    @Test
    void manyInactiveBookingsForSameStudentAndHostel_areAllowed() {
        bookingRepository.saveAndFlush(inactive("a@example.com", 1, BookingStatus.CANCELLED));
        bookingRepository.saveAndFlush(inactive("a@example.com", 1, BookingStatus.REJECTED));
        bookingRepository.saveAndFlush(inactive("a@example.com", 1, BookingStatus.CANCELLED));

        assertEquals(3, bookingRepository.count());
    }

    @Test
    void newActiveBookingIsAllowedAfterAnInactiveOne() {
        bookingRepository.saveAndFlush(inactive("a@example.com", 1, BookingStatus.CANCELLED));
        bookingRepository.saveAndFlush(booking("a@example.com", 1));

        assertEquals(2, bookingRepository.count());
    }

    @Test
    void differentStudentsOrHostels_doNotCollide() {
        bookingRepository.saveAndFlush(booking("a@example.com", 1));
        bookingRepository.saveAndFlush(booking("b@example.com", 1));
        bookingRepository.saveAndFlush(booking("a@example.com", 2));

        assertEquals(3, bookingRepository.count());
    }
}
