package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.DuplicateBookingException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class BookingService {

    /** Newest first; the id breaks ties between bookings created in the same instant. */
    static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));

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

        Booking booking = Booking.createPending(studentEmail, hostel, trimToNull(request.notes()));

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
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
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

    /**
     * A student cancels their own PENDING booking. The row is locked for the duration of the
     * transaction, so a concurrent owner rejection and this cancellation cannot both win: the
     * second one sees the new status and gets a 409. Another student's booking is a 404.
     */
    @Transactional
    public BookingResponse cancelMyBooking(String studentEmail, Long id) {
        Booking booking = bookingRepository.findByIdAndStudentEmailForUpdate(id, studentEmail)
                .orElseThrow(BookingNotFoundException::new);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new InvalidBookingStateException(
                    "Only PENDING bookings can be cancelled (current status: " + booking.getStatus() + ").");
        }

        booking.cancel();
        return BookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    /**
     * An owner rejects a PENDING booking. The caller has already established, through the Hostel
     * Service, which hostels this owner owns; a booking for any other hostel is a 404 so owners
     * cannot probe each other's bookings. Same locking as {@link #cancelMyBooking}.
     */
    @Transactional
    public OwnerBookingResponse rejectOwnedBooking(Long id, String ownerEmail,
                                                   Set<Long> ownedHostelIds, String reason) {
        if (ownedHostelIds.isEmpty()) {
            throw new BookingNotFoundException();
        }

        Booking booking = bookingRepository.findByIdAndHostelIdInForUpdate(id, ownedHostelIds)
                .orElseThrow(BookingNotFoundException::new);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new InvalidBookingStateException(
                    "Only PENDING bookings can be rejected (current status: " + booking.getStatus() + ").");
        }

        booking.reject(ownerEmail, trimToNull(reason));
        return OwnerBookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
