package com.shreyansh.hostelfinderbackend.repository;

import com.shreyansh.hostelfinderbackend.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // Existing — untouched
    List<Review> findByHostelId(Long hostelId);

    // Existing — untouched
    boolean existsByUserIdAndHostelId(Long userId, Long hostelId);

    // Existing — untouched
    Optional<Review> findByIdAndUserId(Long reviewId, Long userId);

    // New — deletes all reviews belonging to a given hostel.
    // Used in HostelService.deleteHostel() (Step 3) to purge child records
    // before the parent hostel is deleted, preventing FK constraint violations.
    // @Transactional is required on derived delete methods — Spring Data does
    // not apply it automatically the way it does for save/find operations.
    @Transactional
    void deleteByHostelId(Long hostelId);
}