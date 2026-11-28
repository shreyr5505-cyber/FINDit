package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.dto.FavoriteResponse;
import com.shreyansh.hostelfinderbackend.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    // POST /hostels/{hostelId}/favorite — save a hostel
    @PostMapping("/hostels/{hostelId}/favorite")
    public ResponseEntity<FavoriteResponse> addFavorite(
            @PathVariable Long hostelId,
            @AuthenticationPrincipal String userEmail) {

        FavoriteResponse response = favoriteService.addFavorite(hostelId, userEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // DELETE /hostels/{hostelId}/favorite — remove a saved hostel
    @DeleteMapping("/hostels/{hostelId}/favorite")
    public ResponseEntity<Void> removeFavorite(
            @PathVariable Long hostelId,
            @AuthenticationPrincipal String userEmail) {

        favoriteService.removeFavorite(hostelId, userEmail);
        return ResponseEntity.noContent().build();
    }

    // GET /users/me/favorites — list authenticated user's saved hostels
    @GetMapping("/users/me/favorites")
    public ResponseEntity<List<FavoriteResponse>> getMyFavorites(
            @AuthenticationPrincipal String userEmail) {

        return ResponseEntity.ok(favoriteService.getMyFavorites(userEmail));
    }
}