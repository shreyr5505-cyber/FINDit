package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.ReviewRequest;
import com.shreyansh.hostelfinderbackend.dto.ReviewResponse;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.Review;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.ReviewRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final HostelRepository hostelRepository;
    private final UserRepository   userRepository;

    // No @Transactional — does not navigate any lazy association
    public ReviewResponse createReview(Long hostelId,
                                       ReviewRequest request,
                                       String reviewerEmail) {

        User   user   = findUserOrThrow(reviewerEmail);
        Hostel hostel = findHostelOrThrow(hostelId);

        if (reviewRepository.existsByUserIdAndHostelId(user.getId(), hostelId)) {
            throw new BadRequestException(
                    "You have already reviewed this hostel. Use PUT to update your review.");
        }

        Review review = new Review();
        review.setHostel(hostel);
        review.setUser(user);
        review.setRating(request.getRating());
        review.setComment(request.getComment());

        return ReviewResponse.from(reviewRepository.save(review));
    }

    // @Transactional — ReviewResponse.from() calls review.getHostel().getId()
    // and review.getUser().getFullName(), both lazy. Session must stay open
    // through the stream().map(ReviewResponse::from) call.
    @Transactional
    public List<ReviewResponse> getReviewsByHostel(Long hostelId) {
        findHostelOrThrow(hostelId);
        return reviewRepository.findByHostelId(hostelId)
                .stream()
                .map(ReviewResponse::from)
                .collect(Collectors.toList());
    }

    // @Transactional — reviewRepository.findByIdAndUserId returns a Review
    // with lazy User and Hostel. ReviewResponse.from() navigates both before
    // the method returns, so the session must remain open.
    @Transactional
    public ReviewResponse updateReview(Long reviewId,
                                       ReviewRequest request,
                                       String reviewerEmail) {

        User user = findUserOrThrow(reviewerEmail);

        Review review = reviewRepository.findByIdAndUserId(reviewId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Review not found or you do not have permission to edit it."));

        review.setRating(request.getRating());
        review.setComment(request.getComment());

        return ReviewResponse.from(reviewRepository.save(review));
    }

    // @Transactional — delete must happen within a transaction; Hibernate
    // requires an active session to issue the DELETE and to resolve the
    // lazy Hostel/User proxies if touched during the operation.
    @Transactional
    public void deleteReview(Long reviewId, String reviewerEmail) {

        User user = findUserOrThrow(reviewerEmail);

        Review review = reviewRepository.findByIdAndUserId(reviewId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Review not found or you do not have permission to delete it."));

        reviewRepository.delete(review);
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