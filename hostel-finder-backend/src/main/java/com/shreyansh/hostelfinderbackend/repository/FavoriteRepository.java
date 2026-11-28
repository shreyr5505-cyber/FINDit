package com.shreyansh.hostelfinderbackend.repository;

import com.shreyansh.hostelfinderbackend.entity.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    // Existing — untouched
    List<Favorite> findByUserId(Long userId);

    // Existing — untouched
    boolean existsByUserIdAndHostelId(Long userId, Long hostelId);

    // Existing — untouched
    Optional<Favorite> findByUserIdAndHostelId(Long userId, Long hostelId);

    // New — deletes all favorites belonging to a given hostel.
    // Used in HostelService.deleteHostel() (Step 3) to purge child records
    // before the parent hostel is deleted, preventing FK constraint violations.
    // @Transactional is required on derived delete methods — Spring Data does
    // not apply it automatically the way it does for save/find operations.
    @Transactional
    void deleteByHostelId(Long hostelId);
}