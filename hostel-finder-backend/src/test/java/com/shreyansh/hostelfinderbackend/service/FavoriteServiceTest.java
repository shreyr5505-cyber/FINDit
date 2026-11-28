package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.FavoriteResponse;
import com.shreyansh.hostelfinderbackend.entity.Favorite;
import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.FavoriteRepository;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private HostelRepository hostelRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FavoriteService favoriteService;

    private User createUser() {
        return new User(
                5L,
                "Test Student",
                "student@test.com",
                "hashedPassword",
                Role.STUDENT
        );
    }

    private Hostel createHostel() {
        Hostel hostel = new Hostel();

        hostel.setId(1L);
        hostel.setName("Test Hostel");
        hostel.setAddress("MP Nagar, Bhopal");
        hostel.setCity("Bhopal");
        hostel.setRentPerMonth(8000.0);
        hostel.setGenderPreference(GenderPreference.CO_ED);
        hostel.setAmenities("WiFi,Food");
        hostel.setContactName("Test Owner");
        hostel.setContactPhone("9876543210");
        hostel.setTotalRooms(10);
        hostel.setAvailableRooms(5);

        // Required because HostelResponse now expects an owner
        hostel.setOwner(createUser());

        return hostel;
    }

    private Favorite createFavorite(User user, Hostel hostel) {
        Favorite favorite = new Favorite();

        favorite.setId(1L);
        favorite.setUser(user);
        favorite.setHostel(hostel);

        return favorite;
    }

    @Test
    void addFavorite_shouldAddSuccessfully() {

        User user = createUser();
        Hostel hostel = createHostel();
        Favorite favorite = createFavorite(user, hostel);

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        when(favoriteRepository.existsByUserIdAndHostelId(5L, 1L))
                .thenReturn(false);

        when(favoriteRepository.save(any(Favorite.class)))
                .thenReturn(favorite);

        FavoriteResponse result =
                favoriteService.addFavorite(
                        1L,
                        "student@test.com"
                );

        assertNotNull(result);

        verify(favoriteRepository).save(any(Favorite.class));
    }

    @Test
    void addFavorite_shouldRejectDuplicateFavorite() {

        User user = createUser();
        Hostel hostel = createHostel();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        when(favoriteRepository.existsByUserIdAndHostelId(5L, 1L))
                .thenReturn(true);

        assertThrows(
                BadRequestException.class,
                () -> favoriteService.addFavorite(
                        1L,
                        "student@test.com"
                )
        );

        verify(favoriteRepository, never())
                .save(any(Favorite.class));
    }

    @Test
    void addFavorite_shouldRejectUnknownUser() {

        when(userRepository.findByEmail("unknown@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> favoriteService.addFavorite(
                        1L,
                        "unknown@test.com"
                )
        );

        verifyNoInteractions(hostelRepository);
        verifyNoInteractions(favoriteRepository);
    }

    @Test
    void addFavorite_shouldRejectUnknownHostel() {

        User user = createUser();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(hostelRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> favoriteService.addFavorite(
                        999L,
                        "student@test.com"
                )
        );

        verify(favoriteRepository, never())
                .save(any(Favorite.class));
    }

    @Test
    void removeFavorite_shouldRemoveSuccessfully() {

        User user = createUser();
        Hostel hostel = createHostel();
        Favorite favorite = createFavorite(user, hostel);

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(favoriteRepository.findByUserIdAndHostelId(5L, 1L))
                .thenReturn(Optional.of(favorite));

        favoriteService.removeFavorite(
                1L,
                "student@test.com"
        );

        verify(favoriteRepository).delete(favorite);
    }

    @Test
    void removeFavorite_shouldRejectWhenFavoriteDoesNotExist() {

        User user = createUser();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(favoriteRepository.findByUserIdAndHostelId(5L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> favoriteService.removeFavorite(
                        1L,
                        "student@test.com"
                )
        );

        verify(favoriteRepository, never())
                .delete(any(Favorite.class));
    }

    @Test
    void getMyFavorites_shouldReturnFavorites() {

        User user = createUser();
        Hostel hostel = createHostel();
        Favorite favorite = createFavorite(user, hostel);

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(favoriteRepository.findByUserId(5L))
                .thenReturn(List.of(favorite));

        List<FavoriteResponse> result =
                favoriteService.getMyFavorites(
                        "student@test.com"
                );

        assertNotNull(result);
        assertEquals(1, result.size());

        verify(favoriteRepository)
                .findByUserId(5L);
    }

    @Test
    void getMyFavorites_shouldReturnEmptyListWhenNoneExist() {

        User user = createUser();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(favoriteRepository.findByUserId(5L))
                .thenReturn(List.of());

        List<FavoriteResponse> result =
                favoriteService.getMyFavorites(
                        "student@test.com"
                );

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
}