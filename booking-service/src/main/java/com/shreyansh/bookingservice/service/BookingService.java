package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.DuplicateBookingException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final HostelClient hostelClient;

    public BookingService(BookingRepository bookingRepository, HostelClient hostelClient) {
        this.bookingRepository = bookingRepository;
        this.hostelClient = hostelClient;
    }

    /**
     * Creates a PENDING booking for the given student.
     *
     * <p>Not transactional on purpose: the HTTP call to the Hostel Service must not hold a database
     * connection, and the single save below is its own transaction. The hostel snapshot always comes
     * from the Hostel Service response; if that call fails, nothing is saved.
     *
     * <p>Duplicates are rejected twice: a friendly pre-check, and the database's unique constraint,
     * which is what actually makes two simultaneous requests safe.
     */
    public BookingResponse createBooking(String studentEmail, CreateBookingRequest request) {

        HostelSummary hostel = hostelClient.getHostel(request.hostelId());

        if (bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(
                studentEmail, hostel.id(), Booking.ACTIVE)) {
            throw new DuplicateBookingException();
        }

        Booking booking = Booking.createPending(studentEmail, hostel, normalizeNotes(request.notes()));

        try {
            return BookingResponse.from(bookingRepository.saveAndFlush(booking));
        } catch (DataIntegrityViolationException e) {
            // Only report a duplicate if one really exists; any other violation is unexpected.
            if (bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(
                    studentEmail, hostel.id(), Booking.ACTIVE)) {
                throw new DuplicateBookingException();
            }
            throw e;
        }
    }

    public PagedResponse<BookingResponse> getMyBookings(String studentEmail, int page, int size) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<BookingResponse> result = bookingRepository
                .findByStudentEmail(studentEmail, pageable)
                .map(BookingResponse::from);
        return PagedResponse.from(result);
    }

    /** 404 for both "no such booking" and "someone else's booking", so ids cannot be probed. */
    public BookingResponse getMyBooking(String studentEmail, Long id) {
        return bookingRepository.findByIdAndStudentEmail(id, studentEmail)
                .map(BookingResponse::from)
                .orElseThrow(BookingNotFoundException::new);
    }

    private static String normalizeNotes(String notes) {
        if (notes == null) {
            return null;
        }
        String trimmed = notes.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
