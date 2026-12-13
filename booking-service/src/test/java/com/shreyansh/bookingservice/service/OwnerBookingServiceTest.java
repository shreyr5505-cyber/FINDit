package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.client.RoomReservationClient;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.exception.InvalidBookingStateException;
import com.shreyansh.bookingservice.exception.NoRoomsAvailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnerBookingServiceTest {

    private static final String AUTHORIZATION = "Bearer the.owners.token";
    private static final String OWNER = "owner@example.com";

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingTransitions transitions;

    @Mock
    private HostelClient hostelClient;

    @Mock
    private RoomReservationClient roomClient;

    @InjectMocks
    private OwnerBookingService ownerBookingService;

    // ── dashboard ─────────────────────────────────────────────────────────────

    @Test
    void getBookings_ownerWithNoHostels_getsAnEmptyPageAndNoQueryIsRun() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of());

        PagedResponse<OwnerBookingResponse> page = ownerBookingService.getBookings(AUTHORIZATION, null, 0, 10);

        assertEquals(0, page.totalElements());
        assertEquals(0, page.content().size());
        verifyNoInteractions(bookingRepository);
    }

    @Test
    void getBookings_withoutStatus_queriesOnlyTheOwnedHostelsNewestFirst() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of(1L, 2L));
        when(bookingRepository.findByHostelIdIn(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        ownerBookingService.getBookings(AUTHORIZATION, null, 2, 5);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(bookingRepository).findByHostelIdIn(eq(Set.of(1L, 2L)), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(5, pageable.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("createdAt").getDirection());
        assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("id").getDirection());
    }

    @Test
    void getBookings_withStatus_filtersByThatStatus() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of(1L));
        when(bookingRepository.findByHostelIdInAndStatus(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<Booking>(List.of()));

        ownerBookingService.getBookings(AUTHORIZATION, BookingStatus.PENDING, 0, 10);

        verify(bookingRepository).findByHostelIdInAndStatus(
                eq(Set.of(1L)), eq(BookingStatus.PENDING), any(Pageable.class));
    }

    @Test
    void getBookings_hostelServiceUnavailable_failsBeforeAnyDatabaseQuery() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenThrow(new HostelServiceUnavailableException("down"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> ownerBookingService.getBookings(AUTHORIZATION, null, 0, 10));

        verifyNoInteractions(bookingRepository);
    }

    // ── reject ────────────────────────────────────────────────────────────────

    @Test
    void rejectBooking_passesTheCallersTokenToTheHostelServiceAndTheResultToTheTransition() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of(1L));

        ownerBookingService.rejectBooking(AUTHORIZATION, OWNER, 9L, "reason");

        verify(hostelClient).getOwnedHostelIds(AUTHORIZATION);
        verify(transitions).reject(9L, OWNER, Set.of(1L), "reason");
    }

    @Test
    void rejectBooking_hostelServiceUnavailable_neverReachesTheTransition() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenThrow(new HostelServiceUnavailableException("down"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> ownerBookingService.rejectBooking(AUTHORIZATION, OWNER, 9L, null));

        verifyNoInteractions(transitions);
    }

    // ── accept ────────────────────────────────────────────────────────────────

    private OwnerBookingResponse confirmedResponse() {
        return new OwnerBookingResponse(9L, 1L, "Sunrise Hostel", "Bhopal", 6500.0, "student@example.com",
                null, BookingStatus.CONFIRMED, null, null, null, null);
    }

    private void ownerOwns(Long... hostelIds) {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of(hostelIds));
    }

    private void acceptStarts(int attempt) {
        when(transitions.beginAccept(9L, OWNER, Set.of(1L)))
                .thenReturn(new BookingTransitions.AcceptStart(1L, attempt, null));
    }

    @Test
    void acceptBooking_reservesOneRoomAndOnlyThenConfirms() {
        ownerOwns(1L);
        acceptStarts(1);
        when(roomClient.reserve(1L, 9L, 1)).thenReturn(RoomReservationClient.ReserveResult.RESERVED);
        OwnerBookingResponse confirmed = confirmedResponse();
        when(transitions.completeAccept(9L, 1, OWNER)).thenReturn(confirmed);

        OwnerBookingResponse result = ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L);

        assertSame(confirmed, result);
        InOrder order = inOrder(transitions, roomClient);
        order.verify(transitions).beginAccept(9L, OWNER, Set.of(1L));
        order.verify(roomClient).reserve(1L, 9L, 1);
        order.verify(transitions).completeAccept(9L, 1, OWNER);
    }

    @Test
    void acceptBooking_alreadyConfirmed_returnsItWithoutReservingAgain() {
        ownerOwns(1L);
        OwnerBookingResponse confirmed = confirmedResponse();
        when(transitions.beginAccept(9L, OWNER, Set.of(1L)))
                .thenReturn(new BookingTransitions.AcceptStart(1L, 1, confirmed));

        assertSame(confirmed, ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        verifyNoInteractions(roomClient);
        verify(transitions, never()).completeAccept(any(), any(Integer.class), any());
    }

    @Test
    void acceptBooking_noRooms_givesTheAttemptUpAndNeverConfirms() {
        ownerOwns(1L);
        acceptStarts(1);
        when(roomClient.reserve(1L, 9L, 1)).thenReturn(RoomReservationClient.ReserveResult.NO_ROOMS);

        assertThrows(NoRoomsAvailableException.class,
                () -> ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        verify(transitions).abortAccept(9L, 1);
        verify(transitions, never()).completeAccept(any(), any(Integer.class), any());
    }

    @Test
    void acceptBooking_fencedAttempt_givesTheAttemptUpAndNeverConfirms() {
        ownerOwns(1L);
        acceptStarts(2);
        when(roomClient.reserve(1L, 9L, 2)).thenReturn(RoomReservationClient.ReserveResult.FENCED);

        assertThrows(InvalidBookingStateException.class,
                () -> ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        verify(transitions).abortAccept(9L, 2);
        verify(transitions, never()).completeAccept(any(), any(Integer.class), any());
    }

    @Test
    void acceptBooking_hostelGone_givesTheAttemptUpAndReportsNotFound() {
        ownerOwns(1L);
        acceptStarts(1);
        when(roomClient.reserve(1L, 9L, 1)).thenThrow(new HostelNotFoundException(1L));

        assertThrows(HostelNotFoundException.class,
                () -> ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        verify(transitions).abortAccept(9L, 1);
    }

    @Test
    void acceptBooking_hostelServiceUnavailable_keepsTheMarkerForRecovery() {
        ownerOwns(1L);
        acceptStarts(1);
        when(roomClient.reserve(1L, 9L, 1)).thenThrow(new HostelServiceUnavailableException("timeout"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        // It is unknown whether a room was taken: the attempt must stay marked so recovery fences it.
        verify(transitions, never()).abortAccept(any(), any(Integer.class));
        verify(transitions, never()).completeAccept(any(), any(Integer.class), any());
    }

    @Test
    void acceptBooking_ownershipCheckFails_nothingStarts() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenThrow(new HostelServiceUnavailableException("down"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> ownerBookingService.acceptBooking(AUTHORIZATION, OWNER, 9L));

        verifyNoInteractions(transitions);
        verifyNoInteractions(roomClient);
    }
}
