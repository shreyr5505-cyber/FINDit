package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.dto.ReviewRequest;
import com.shreyansh.hostelfinderbackend.dto.ReviewResponse;
import com.shreyansh.hostelfinderbackend.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    // POST /hostels/{hostelId}/reviews — authenticated users only
    @PostMapping("/hostels/{hostelId}/reviews")
    public ResponseEntity<ReviewResponse> createReview(
            @PathVariable Long hostelId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal String reviewerEmail) {

        ReviewResponse response = reviewService.createReview(hostelId, request, reviewerEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET /hostels/{hostelId}/reviews — public
    @GetMapping("/hostels/{hostelId}/reviews")
    public ResponseEntity<List<ReviewResponse>> getReviewsByHostel(
            @PathVariable Long hostelId) {

        return ResponseEntity.ok(reviewService.getReviewsByHostel(hostelId));
    }

    // PUT /reviews/{reviewId} — authenticated, own review only
    @PutMapping("/reviews/{reviewId}")
    public ResponseEntity<ReviewResponse> updateReview(
            @PathVariable Long reviewId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal String reviewerEmail) {

        return ResponseEntity.ok(reviewService.updateReview(reviewId, request, reviewerEmail));
    }

    // DELETE /reviews/{reviewId} — authenticated, own review only
    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(
            @PathVariable Long reviewId,
            @AuthenticationPrincipal String reviewerEmail) {

        reviewService.deleteReview(reviewId, reviewerEmail);
        return ResponseEntity.noContent().build();
    }
}