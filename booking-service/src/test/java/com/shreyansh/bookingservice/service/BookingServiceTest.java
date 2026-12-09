package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.client.HostelSummary;
import com.shreyansh.bookingservice.dto.BookingResponse;
import com.shreyansh.bookingservice.dto.CreateBookingRequest;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.BookingNotFoundException;
import com.shreyansh.bookingservice.exception.DuplicateBookingException;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final String STUDENT = "student@example.com";

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private HostelClient hostelClient;

    @Mock
    private BookingTransitions transitions;

    @Mock
    private RoomReservationClient roomClient;

    @InjectMocks
    private BookingService bookingService;

    private HostelSummary hostel(long id) {
        return new HostelSummary(id, "Sunrise Hostel", "Bhopal", 6500.0);
    }

    @Test
    void createBooking_savesPendingActiveBookingWithHostelSnapshot() {
        when(hostelClient.getHostel(5L)).thenReturn(hostel(5));
        when(bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(STUDENT, 5L, Booking.ACTIVE))
                .thenReturn(false);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, "  Near campus  "));

        ArgumentCaptor<Booking> captor = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).saveAndFlush(captor.capture());
        Booking saved = captor.getValue();
        assertEquals(STUDENT, saved.getStudentEmail());
        assertEquals(5L, saved.getHostelId());
        assertEquals("Sunrise Hostel", saved.getHostelName());
        assertEquals("Bhopal", saved.getHostelCity());
        assertEquals(6500.0, saved.getRentPerMonth());
        assertEquals("Near campus", saved.getNotes());
        assertEquals(BookingStatus.PENDING, saved.getStatus());
        assertEquals(Booking.ACTIVE, saved.getActiveFlag());
        assertEquals(0, saved.getAcceptAttempt());
        assertEquals(BookingStatus.PENDING, response.status());
    }

    @Test
    void createBooking_blankNotesBecomeNull() {
        when(hostelClient.getHostel(5L)).thenReturn(hostel(5));
        when(bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(STUDENT, 5L, Booking.ACTIVE))
                .thenReturn(false);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, "   "));

        assertNull(response.notes());
    }

    @Test
    void createBooking_rejectsKnownDuplicateWithoutSaving() {
        when(hostelClient.getHostel(5L)).thenReturn(hostel(5));
        when(bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(STUDENT, 5L, Booking.ACTIVE))
                .thenReturn(true);

        assertThrows(DuplicateBookingException.class,
                () -> bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, null)));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void createBooking_translatesRaceOnUniqueConstraintIntoDuplicate() {
        when(hostelClient.getHostel(5L)).thenReturn(hostel(5));
        // Pre-check sees nothing; by the time the insert fails, the competing booking exists.
        when(bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(STUDENT, 5L, Booking.ACTIVE))
                .thenReturn(false, true);
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("uq_active_booking"));

        assertThrows(DuplicateBookingException.class,
                () -> bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, null)));
    }

    @Test
    void createBooking_doesNotMislabelOtherIntegrityViolationsAsDuplicates() {
        when(hostelClient.getHostel(5L)).thenReturn(hostel(5));
        when(bookingRepository.existsByStudentEmailAndHostelIdAndActiveFlag(STUDENT, 5L, Booking.ACTIVE))
                .thenReturn(false, false);
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("some other constraint"));

        assertThrows(DataIntegrityViolationException.class,
                () -> bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, null)));
    }

    @Test
    void createBooking_hostelNotFound_savesNothing() {
        when(hostelClient.getHostel(5L)).thenThrow(new HostelNotFoundException(5L));

        assertThrows(HostelNotFoundException.class,
                () -> bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, null)));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void createBooking_hostelServiceUnavailable_savesNothing() {
        when(hostelClient.getHostel(5L)).thenThrow(new HostelServiceUnavailableException("down"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> bookingService.createBooking(STUDENT, new CreateBookingRequest(5L, null)));

        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void getMyBookings_queriesOnlyThisStudentNewestFirst() {
        Booking booking = Booking.createPending(STUDENT, hostel(5), null);
        when(bookingRepository.findByStudentEmail(any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(booking)));

        PagedResponse<BookingResponse> page = bookingService.getMyBookings(STUDENT, 1, 5);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(bookingRepository).findByStudentEmail(any(String.class), captor.capture());
        Pageable pageable = captor.getValue();
        assertEquals(1, pageable.getPageNumber());
        assertEquals(5, pageable.getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getSort().getOrderFor("createdAt").getDirection());
        assertEquals(Sort.Direction.DESC, pageable.getSort().getOrderFor("id").getDirection());
        assertEquals(1, page.content().size());
    }

    @Test
    void getMyBooking_unknownOrNotOwned_isNotFound() {
        when(bookingRepository.findByIdAndStudentEmail(9L, STUDENT)).thenReturn(Optional.empty());

        assertThrows(BookingNotFoundException.class, () -> bookingService.getMyBooking(STUDENT, 9L));
    }

    // ── cancelMyBooking (orchestration; the status rules are in BookingTransitionServiceTest) ──

    private BookingTransitions.CancelOutcome cancelled(boolean releaseNeeded) {
        BookingResponse booking = new BookingResponse(
                5L, 7L, "Sunrise Hostel", "Bhopal", 6500.0, null, BookingStatus.CANCELLED, null, null, null, null);
        return new BookingTransitions.CancelOutcome(booking, releaseNeeded, 7L, 2);
    }

    @Test
    void cancelMyBooking_pending_makesNoCallToTheHostelService() {
        when(transitions.cancel(STUDENT, 5L)).thenReturn(cancelled(false));

        BookingResponse response = bookingService.cancelMyBooking(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, response.status());
        org.mockito.Mockito.verifyNoInteractions(roomClient);
        verify(transitions, never()).markRoomReleased(any());
    }

    @Test
    void cancelMyBooking_confirmed_releasesTheRoomOnceAndRecordsIt() {
        when(transitions.cancel(STUDENT, 5L)).thenReturn(cancelled(true));

        BookingResponse response = bookingService.cancelMyBooking(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, response.status());
        verify(roomClient).release(7L, 5L, 2);
        verify(transitions).markRoomReleased(5L);
    }

    @Test
    void cancelMyBooking_whenTheReleaseFails_stillCancelsAndLeavesTheReleaseForRecovery() {
        when(transitions.cancel(STUDENT, 5L)).thenReturn(cancelled(true));
        org.mockito.Mockito.doThrow(new HostelServiceUnavailableException("down"))
                .when(roomClient).release(any(), any(), any(Integer.class));

        BookingResponse response = bookingService.cancelMyBooking(STUDENT, 5L);

        assertEquals(BookingStatus.CANCELLED, response.status());
        verify(transitions, never()).markRoomReleased(any());
    }
}
