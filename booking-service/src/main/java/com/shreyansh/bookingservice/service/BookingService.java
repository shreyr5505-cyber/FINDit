package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.DuplicateBookingException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Student-side booking operations. Not transactional on purpose: the calls to the Hostel Service
 * must not hold a database connection, and each database step is its own short transaction.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    /** Newest first; the id breaks ties between bookings created in the same instant. */
    static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));

    private final BookingRepository bookingRepository;
    private final HostelClient hostelClient;
    private final BookingTransitions transitions;
    private final RoomReservationClient roomClient;

    public BookingService(BookingRepository bookingRepository,
                          HostelClient hostelClient,
                          BookingTransitions transitions,
                          RoomReservationClient roomClient) {
        this.bookingRepository = bookingRepository;
        this.hostelClient = hostelClient;
        this.transitions = transitions;
        this.roomClient = roomClient;
    }

    /**
     * Creates a PENDING booking for the given student. The hostel snapshot always comes from the
     * Hostel Service response; if that call fails, nothing is saved.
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
     * Cancels the student's own PENDING or CONFIRMED booking. For a CONFIRMED booking the booking
     * is cancelled first and the room is then given back; if the Hostel Service cannot be reached
     * the cancellation still stands and the release is retried by recovery (the Hostel Service
     * returns a room at most once per booking attempt, however often this is retried).
     */
    public BookingResponse cancelMyBooking(String studentEmail, Long id) {
        BookingTransitions.CancelOutcome outcome = transitions.cancel(studentEmail, id);

        if (outcome.releaseNeeded()) {
            Long bookingId = outcome.booking().id();
            try {
                roomClient.release(outcome.hostelId(), bookingId, outcome.attempt());
                transitions.markRoomReleased(bookingId);
            } catch (RuntimeException e) {
                log.warn("Room release for cancelled booking {} is still pending and will be retried: {}",
                        bookingId, e.getClass().getSimpleName());
            }
        }
        return outcome.booking();
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
