package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.HostelRequest;
import com.shreyansh.hostelfinderbackend.dto.HostelResponse;
import com.shreyansh.hostelfinderbackend.dto.PagedResponse;
import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.ReservationStatus;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.FavoriteRepository;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.ReviewRepository;
import com.shreyansh.hostelfinderbackend.repository.RoomReservationRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HostelServiceTest {

    @Mock
    private HostelRepository hostelRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoomReservationRepository reservationRepository;

    @InjectMocks
    private HostelService hostelService;

    private User createOwner() {
        return new User(
                6L,
                "Test Owner",
                "owner@test.com",
                "hashedPassword",
                Role.OWNER
        );
    }

    private HostelRequest createRequest() {
        HostelRequest request = new HostelRequest();

        request.setName("Test Hostel");
        request.setDescription("Test description");
        request.setAddress("MP Nagar, Bhopal");
        request.setCity("Bhopal");
        request.setRentPerMonth(8000.0);
        request.setGenderPreference(GenderPreference.CO_ED);
        request.setAmenities(List.of("WiFi", "Food"));
        request.setContactName("Test Owner");
        request.setContactPhone("9876543210");
        request.setContactEmail("owner@test.com");
        request.setTotalRooms(10);

        return request;
    }

    private Hostel createHostel(User owner) {
        Hostel hostel = new Hostel();

        hostel.setId(1L);
        hostel.setName("Test Hostel");
        hostel.setDescription("Test description");
        hostel.setAddress("MP Nagar, Bhopal");
        hostel.setCity("Bhopal");
        hostel.setRentPerMonth(8000.0);
        hostel.setGenderPreference(GenderPreference.CO_ED);
        hostel.setAmenities("WiFi,Food");
        hostel.setContactName("Test Owner");
        hostel.setContactPhone("9876543210");
        hostel.setContactEmail("owner@test.com");
        hostel.setTotalRooms(10);
        hostel.setAvailableRooms(5);
        hostel.setOwner(owner);

        return hostel;
    }

    @Test
    void createHostel_shouldCreateSuccessfully() {

        User owner = createOwner();
        HostelRequest request = createRequest();
        Hostel savedHostel = createHostel(owner);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        when(hostelRepository.save(any(Hostel.class)))
                .thenReturn(savedHostel);

        HostelResponse result =
                hostelService.createHostel(request, "owner@test.com");

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Test Hostel", result.getName());
        assertEquals(6L, result.getOwnerId());
        assertEquals("Test Owner", result.getOwnerName());

        verify(userRepository).findByEmail("owner@test.com");
        verify(hostelRepository).save(any(Hostel.class));
    }

    @Test
    void createHostel_shouldStartWithAllRoomsAvailable() {

        User owner = createOwner();
        HostelRequest request = createRequest();
        request.setTotalRooms(12);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        when(hostelRepository.save(any(Hostel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HostelResponse result =
                hostelService.createHostel(request, "owner@test.com");

        assertEquals(12, result.getTotalRooms());
        assertEquals(12, result.getAvailableRooms());
    }

    @Test
    void getHostelById_shouldReturnHostel() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        HostelResponse result =
                hostelService.getHostelById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Test Hostel", result.getName());
        assertEquals(6L, result.getOwnerId());
        assertEquals("Test Owner", result.getOwnerName());
    }

    @Test
    void getHostelById_shouldThrowWhenHostelDoesNotExist() {

        when(hostelRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> hostelService.getHostelById(999L)
        );
    }

    @Test
    void getMyHostels_shouldReturnOwnersHostels() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);

        when(hostelRepository.findByOwner_Email("owner@test.com"))
                .thenReturn(List.of(hostel));

        List<HostelResponse> result =
                hostelService.getMyHostels("owner@test.com");

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals(6L, result.get(0).getOwnerId());

        verify(hostelRepository)
                .findByOwner_Email("owner@test.com");
    }

    @Test
    void updateHostel_shouldRejectNonOwner() {

        User actualOwner = createOwner();
        Hostel hostel = createHostel(actualOwner);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));

        HostelRequest request = createRequest();

        assertThrows(
                BadRequestException.class,
                () -> hostelService.updateHostel(
                        1L,
                        request,
                        "someoneelse@test.com"
                )
        );

        verify(hostelRepository, never()).save(any(Hostel.class));
    }

    @Test
    void updateHostel_shouldUpdateWhenOwnerMatches() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);
        HostelRequest request = createRequest();

        request.setName("Updated Hostel");
        request.setRentPerMonth(9000.0);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));

        when(hostelRepository.save(any(Hostel.class)))
                .thenReturn(hostel);

        HostelResponse result =
                hostelService.updateHostel(
                        1L,
                        request,
                        "owner@test.com"
                );

        assertNotNull(result);
        assertEquals("Updated Hostel", result.getName());
        assertEquals(9000.0, result.getRentPerMonth());

        verify(hostelRepository).save(hostel);
    }

    @Test
    void updateHostel_shouldRejectTotalRoomsBelowReservedRooms() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);
        HostelRequest request = createRequest();
        request.setTotalRooms(3);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));
        when(reservationRepository.countByHostelIdAndStatus(1L, ReservationStatus.RESERVED))
                .thenReturn(4L);

        assertThrows(
                BadRequestException.class,
                () -> hostelService.updateHostel(1L, request, "owner@test.com")
        );

        verify(hostelRepository, never()).save(any(Hostel.class));
    }

    @Test
    void updateHostel_shouldDeriveAvailableRoomsFromTotalAndReserved() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);
        HostelRequest request = createRequest();
        request.setTotalRooms(20);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));
        when(reservationRepository.countByHostelIdAndStatus(1L, ReservationStatus.RESERVED))
                .thenReturn(4L);
        when(hostelRepository.save(any(Hostel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HostelResponse result =
                hostelService.updateHostel(1L, request, "owner@test.com");

        assertEquals(20, result.getTotalRooms());
        assertEquals(16, result.getAvailableRooms());
    }

    @Test
    void updateHostel_shouldAllowTotalRoomsEqualToReservedRooms() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);
        HostelRequest request = createRequest();
        request.setTotalRooms(4);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));
        when(reservationRepository.countByHostelIdAndStatus(1L, ReservationStatus.RESERVED))
                .thenReturn(4L);
        when(hostelRepository.save(any(Hostel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HostelResponse result =
                hostelService.updateHostel(1L, request, "owner@test.com");

        assertEquals(4, result.getTotalRooms());
        assertEquals(0, result.getAvailableRooms());
    }

    @Test
    void updateHostel_shouldThrowWhenHostelDoesNotExist() {

        when(hostelRepository.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> hostelService.updateHostel(99L, createRequest(), "owner@test.com")
        );
    }

    @Test
    void deleteHostel_shouldDeleteHostelAndChildren() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);

        when(hostelRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(hostel));

        hostelService.deleteHostel(1L, "owner@test.com");

        verify(reviewRepository).deleteByHostelId(1L);
        verify(favoriteRepository).deleteByHostelId(1L);
        verify(hostelRepository).delete(hostel);
    }

    @Test
    void searchHostels_shouldReturnPagedResults() {

        User owner = createOwner();
        Hostel hostel = createHostel(owner);

        Page<Hostel> page = new PageImpl<>(
                List.of(hostel),
                PageRequest.of(
                        0,
                        10,
                        Sort.by(Sort.Direction.ASC, "id")
                ),
                1
        );

        when(hostelRepository.searchHostels(
                eq("Bhopal"),
                isNull(),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(page);

        PagedResponse<HostelResponse> result =
                hostelService.searchHostels(
                        "Bhopal",
                        null,
                        null,
                        null,
                        0,
                        10,
                        "id",
                        "asc"
                );

        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals("Test Hostel",
                result.getContent().get(0).getName());
    }

    @Test
    void searchHostels_shouldRejectInvalidSortField() {

        assertThrows(
                BadRequestException.class,
                () -> hostelService.searchHostels(
                        null,
                        null,
                        null,
                        null,
                        0,
                        10,
                        "password",
                        "asc"
                )
        );

        verifyNoInteractions(hostelRepository);
    }
}