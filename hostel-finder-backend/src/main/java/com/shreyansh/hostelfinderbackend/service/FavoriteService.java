package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.FavoriteResponse;
import com.shreyansh.hostelfinderbackend.entity.Favorite;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.FavoriteRepository;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final HostelRepository   hostelRepository;
    private final UserRepository     userRepository;

    // @Transactional — FavoriteResponse.from() calls favorite.getHostel()
    // which triggers HostelResponse.from(), navigating the lazy Hostel proxy.
    // The session must be open when the mapper runs after save().
    @Transactional
    public FavoriteResponse addFavorite(Long hostelId, String userEmail) {

        User   user   = findUserOrThrow(userEmail);
        Hostel hostel = findHostelOrThrow(hostelId);

        if (favoriteRepository.existsByUserIdAndHostelId(user.getId(), hostelId)) {
            throw new BadRequestException(
                    "You have already saved this hostel.");
        }

        Favorite favorite = new Favorite();
        favorite.setUser(user);
        favorite.setHostel(hostel);

        return FavoriteResponse.from(favoriteRepository.save(favorite));
    }

    // @Transactional — delete requires an active session; the Favorite entity's
    // lazy User and Hostel proxies may be touched by Hibernate during removal.
    @Transactional
    public void removeFavorite(Long hostelId, String userEmail) {

        User user = findUserOrThrow(userEmail);

        Favorite favorite = favoriteRepository
                .findByUserIdAndHostelId(user.getId(), hostelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Favorite not found — hostel may not be in your saved list."));

        favoriteRepository.delete(favorite);
    }

    // @Transactional — stream().map(FavoriteResponse::from) navigates the lazy
    // Hostel proxy on every Favorite in the list. All navigation must happen
    // before the session closes, which @Transactional guarantees.
    @Transactional
    public List<FavoriteResponse> getMyFavorites(String userEmail) {

        User user = findUserOrThrow(userEmail);

        return favoriteRepository.findByUserId(user.getId())
                .stream()
                .map(FavoriteResponse::from)
                .collect(Collectors.toList());
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private User findUserOrThrow(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found: " + email));
    }

    private Hostel findHostelOrThrow(Long hostelId) {
        return hostelRepository.findById(hostelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Hostel not found with id: " + hostelId));
    }
}