package com.shreyansh.hostelfinderbackend.dto;

import com.shreyansh.hostelfinderbackend.entity.Review;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReviewResponse {

    private Long id;
    private Integer rating;
    private String comment;
    private Long hostelId;
    private Long userId;
    private String reviewerName;    // human-readable, from User.fullName
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ReviewResponse from(Review review) {
        ReviewResponse response = new ReviewResponse();
        response.setId(review.getId());
        response.setRating(review.getRating());
        response.setComment(review.getComment());
        response.setHostelId(review.getHostel().getId());
        response.setUserId(review.getUser().getId());
        response.setReviewerName(review.getUser().getFullName());
        response.setCreatedAt(review.getCreatedAt());
        response.setUpdatedAt(review.getUpdatedAt());
        return response;
    }
}