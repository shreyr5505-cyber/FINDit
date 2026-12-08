package com.shreyansh.bookingservice.service;

import com.shreyansh.bookingservice.client.HostelClient;
import com.shreyansh.bookingservice.dto.OwnerBookingResponse;
import com.shreyansh.bookingservice.dto.PagedResponse;
import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnerBookingServiceTest {

    private static final String AUTHORIZATION = "Bearer the.owners.token";

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingService bookingService;

    @Mock
    private HostelClient hostelClient;

    @InjectMocks
    private OwnerBookingService ownerBookingService;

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

    @Test
    void rejectBooking_passesTheCallersTokenToTheHostelServiceAndTheResultToTheTransition() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenReturn(Set.of(1L));

        ownerBookingService.rejectBooking(AUTHORIZATION, "owner@example.com", 9L, "reason");

        verify(hostelClient).getOwnedHostelIds(AUTHORIZATION);
        verify(bookingService).rejectOwnedBooking(9L, "owner@example.com", Set.of(1L), "reason");
    }

    @Test
    void rejectBooking_hostelServiceUnavailable_neverReachesTheTransition() {
        when(hostelClient.getOwnedHostelIds(AUTHORIZATION)).thenThrow(new HostelServiceUnavailableException("down"));

        assertThrows(HostelServiceUnavailableException.class,
                () -> ownerBookingService.rejectBooking(AUTHORIZATION, "owner@example.com", 9L, null));

        verifyNoInteractions(bookingService);
    }
}
