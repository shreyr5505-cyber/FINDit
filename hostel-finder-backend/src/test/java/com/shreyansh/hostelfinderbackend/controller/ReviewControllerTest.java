package com.shreyansh.hostelfinderbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyansh.hostelfinderbackend.dto.ReviewRequest;
import com.shreyansh.hostelfinderbackend.dto.ReviewResponse;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.service.ReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReviewController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReviewService reviewService;

    @MockitoBean
    private com.shreyansh.hostelfinderbackend.security.JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ReviewRequest createValidRequest() {
        ReviewRequest request = new ReviewRequest();
        request.setRating(5);
        request.setComment("Excellent hostel.");
        return request;
    }

    private ReviewResponse createResponse() {
        ReviewResponse response = new ReviewResponse();
        response.setId(1L);
        response.setRating(5);
        response.setComment("Excellent hostel.");
        response.setHostelId(1L);
        response.setUserId(2L);
        response.setReviewerName("Test Student");
        return response;
    }

    // ---------------------------------------------------------
    // CREATE REVIEW
    // ---------------------------------------------------------

    @Test
    void createReview_shouldReturn201() throws Exception {

        ReviewRequest request = createValidRequest();
        ReviewResponse response = createResponse();

        when(reviewService.createReview(
                eq(1L),
                any(ReviewRequest.class),
                any()
        )).thenReturn(response);

        mockMvc.perform(
                        post("/hostels/1/reviews")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Excellent hostel."));

        verify(reviewService).createReview(
                eq(1L),
                any(ReviewRequest.class),
                any()
        );
    }

    @Test
    void createReview_shouldReturn400_whenValidationFails() throws Exception {

        ReviewRequest request = new ReviewRequest();
        request.setRating(0);
        request.setComment("");

        mockMvc.perform(
                        post("/hostels/1/reviews")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reviewService);
    }

    @Test
    void createReview_shouldReturn400_whenDuplicateReview() throws Exception {

        ReviewRequest request = createValidRequest();

        when(reviewService.createReview(
                eq(1L),
                any(ReviewRequest.class),
                any()
        )).thenThrow(
                new BadRequestException(
                        "You have already reviewed this hostel. Use PUT to update your review."
                )
        );

        mockMvc.perform(
                        post("/hostels/1/reviews")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("You have already reviewed this hostel. Use PUT to update your review."));
    }

    // ---------------------------------------------------------
    // GET REVIEWS
    // ---------------------------------------------------------

    @Test
    void getReviewsByHostel_shouldReturn200() throws Exception {

        ReviewResponse response = createResponse();

        when(reviewService.getReviewsByHostel(1L))
                .thenReturn(List.of(response));

        mockMvc.perform(
                        get("/hostels/1/reviews")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].rating").value(5))
                .andExpect(jsonPath("$[0].comment").value("Excellent hostel."));

        verify(reviewService).getReviewsByHostel(1L);
    }

    @Test
    void getReviewsByHostel_shouldReturn404_whenHostelNotFound() throws Exception {

        when(reviewService.getReviewsByHostel(99L))
                .thenThrow(new ResourceNotFoundException("Hostel not found: 99"));

        mockMvc.perform(
                        get("/hostels/99/reviews")
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Hostel not found: 99"));
    }

    // ---------------------------------------------------------
    // UPDATE REVIEW
    // ---------------------------------------------------------

    @Test
    void updateReview_shouldReturn200() throws Exception {

        ReviewRequest request = createValidRequest();
        ReviewResponse response = createResponse();

        when(reviewService.updateReview(
                eq(1L),
                any(ReviewRequest.class),
                any()
        )).thenReturn(response);

        mockMvc.perform(
                        put("/reviews/1")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.rating").value(5));

        verify(reviewService).updateReview(
                eq(1L),
                any(ReviewRequest.class),
                any()
        );
    }

    @Test
    void updateReview_shouldReturn400_whenValidationFails() throws Exception {

        ReviewRequest request = new ReviewRequest();
        request.setRating(0);
        request.setComment("");

        mockMvc.perform(
                        put("/reviews/1")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reviewService);
    }

    @Test
    void updateReview_shouldReturn404_whenReviewNotFound() throws Exception {

        ReviewRequest request = createValidRequest();

        when(reviewService.updateReview(
                eq(99L),
                any(ReviewRequest.class),
                any()
        )).thenThrow(
                new ResourceNotFoundException(
                        "Review not found or you do not have permission to edit it."
                )
        );

        mockMvc.perform(
                        put("/reviews/99")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------
    // DELETE REVIEW
    // ---------------------------------------------------------

    @Test
    void deleteReview_shouldReturn204() throws Exception {

        doNothing().when(reviewService)
                .deleteReview(eq(1L), any());

        mockMvc.perform(
                        delete("/reviews/1")
                )
                .andExpect(status().isNoContent());

        verify(reviewService)
                .deleteReview(eq(1L), any());
    }

    @Test
    void deleteReview_shouldReturn404_whenReviewNotFound() throws Exception {

        doThrow(
                new ResourceNotFoundException(
                        "Review not found or you do not have permission to delete it."
                )
        ).when(reviewService)
                .deleteReview(eq(99L), any());

        mockMvc.perform(
                        delete("/reviews/99")
                )
                .andExpect(status().isNotFound());
    }
}