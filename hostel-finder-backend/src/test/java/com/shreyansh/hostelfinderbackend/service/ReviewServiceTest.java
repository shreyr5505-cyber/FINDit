package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.ReviewRequest;
import com.shreyansh.hostelfinderbackend.dto.ReviewResponse;
import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.Review;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.ReviewRepository;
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
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private HostelRepository hostelRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReviewService reviewService;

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
        hostel.setContactName("Test Owner");
        hostel.setContactPhone("9876543210");
        hostel.setTotalRooms(10);
        hostel.setAvailableRooms(5);

        return hostel;
    }

    private ReviewRequest createRequest() {
        ReviewRequest request = new ReviewRequest();
        request.setRating(5);
        request.setComment("Excellent hostel.");
        return request;
    }

    private Review createReview(User user, Hostel hostel) {
        Review review = new Review();

        review.setId(1L);
        review.setUser(user);
        review.setHostel(hostel);
        review.setRating(5);
        review.setComment("Excellent hostel.");

        return review;
    }

    @Test
    void createReview_shouldCreateSuccessfully() {

        User user = createUser();
        Hostel hostel = createHostel();
        ReviewRequest request = createRequest();
        Review review = createReview(user, hostel);

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        when(reviewRepository.existsByUserIdAndHostelId(5L, 1L))
                .thenReturn(false);

        when(reviewRepository.save(any(Review.class)))
                .thenReturn(review);

        ReviewResponse result =
                reviewService.createReview(
                        1L,
                        request,
                        "student@test.com"
                );

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals(5, result.getRating());
        assertEquals("Excellent hostel.", result.getComment());
        assertEquals(1L, result.getHostelId());
        assertEquals(5L, result.getUserId());
        assertEquals("Test Student", result.getReviewerName());

        verify(reviewRepository).save(any(Review.class));
    }

    @Test
    void createReview_shouldRejectDuplicateReview() {

        User user = createUser();
        Hostel hostel = createHostel();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        when(reviewRepository.existsByUserIdAndHostelId(5L, 1L))
                .thenReturn(true);

        assertThrows(
                BadRequestException.class,
                () -> reviewService.createReview(
                        1L,
                        createRequest(),
                        "student@test.com"
                )
        );

        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void createReview_shouldRejectUnknownUser() {

        when(userRepository.findByEmail("unknown@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> reviewService.createReview(
                        1L,
                        createRequest(),
                        "unknown@test.com"
                )
        );

        verifyNoInteractions(hostelRepository);
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void getReviewsByHostel_shouldReturnReviews() {

        User user = createUser();
        Hostel hostel = createHostel();
        Review review = createReview(user, hostel);

        when(hostelRepository.findById(1L))
                .thenReturn(Optional.of(hostel));

        when(reviewRepository.findByHostelId(1L))
                .thenReturn(List.of(review));

        List<ReviewResponse> result =
                reviewService.getReviewsByHostel(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals(5, result.get(0).getRating());
        assertEquals("Test Student",
                result.get(0).getReviewerName());
    }

    @Test
    void getReviewsByHostel_shouldThrowWhenHostelDoesNotExist() {

        when(hostelRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> reviewService.getReviewsByHostel(999L)
        );

        verify(reviewRepository, never())
                .findByHostelId(anyLong());
    }

    @Test
    void updateReview_shouldUpdateSuccessfully() {

        User user = createUser();
        Hostel hostel = createHostel();
        Review review = createReview(user, hostel);

        ReviewRequest request = createRequest();
        request.setRating(4);
        request.setComment("Good hostel.");

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(reviewRepository.findByIdAndUserId(1L, 5L))
                .thenReturn(Optional.of(review));

        when(reviewRepository.save(any(Review.class)))
                .thenReturn(review);

        ReviewResponse result =
                reviewService.updateReview(
                        1L,
                        request,
                        "student@test.com"
                );

        assertEquals(4, result.getRating());
        assertEquals("Good hostel.", result.getComment());

        verify(reviewRepository).save(review);
    }

    @Test
    void updateReview_shouldRejectUnauthorizedUser() {

        User user = createUser();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(reviewRepository.findByIdAndUserId(1L, 5L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> reviewService.updateReview(
                        1L,
                        createRequest(),
                        "student@test.com"
                )
        );

        verify(reviewRepository, never())
                .save(any(Review.class));
    }

    @Test
    void deleteReview_shouldDeleteSuccessfully() {

        User user = createUser();
        Hostel hostel = createHostel();
        Review review = createReview(user, hostel);

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(reviewRepository.findByIdAndUserId(1L, 5L))
                .thenReturn(Optional.of(review));

        reviewService.deleteReview(
                1L,
                "student@test.com"
        );

        verify(reviewRepository).delete(review);
    }

    @Test
    void deleteReview_shouldRejectUnauthorizedUser() {

        User user = createUser();

        when(userRepository.findByEmail("student@test.com"))
                .thenReturn(Optional.of(user));

        when(reviewRepository.findByIdAndUserId(1L, 5L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> reviewService.deleteReview(
                        1L,
                        "student@test.com"
                )
        );

        verify(reviewRepository, never())
                .delete(any(Review.class));
    }
}