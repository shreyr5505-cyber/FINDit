package com.shreyansh.hostelfinderbackend.repository;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HostelRepository extends JpaRepository<Hostel, Long> {

    // ── Changed ───────────────────────────────────────────────────────────────
    // Was: List<Hostel> findByOwnerEmail(String ownerEmail);
    // Now: Spring Data traverses the @ManyToOne owner relationship to reach
    // the email field on User. The double underscore is NOT needed here —
    // Spring Data resolves owner_Email unambiguously because Hostel has a
    // field named "owner" and User has a field named "email".
    // Generated SQL: SELECT * FROM hostels WHERE owner_id = (SELECT id FROM users WHERE email = ?)
    List<Hostel> findByOwner_Email(String ownerEmail);

    // Unchanged — JPQL body references only Hostel fields (city, rentPerMonth,
    // genderPreference) which have not been renamed. Pageable signature
    // unchanged. No modification required.
    @Query("""
            SELECT h FROM Hostel h
            WHERE (:city             IS NULL OR LOWER(h.city) = LOWER(:city))
              AND (:minRent          IS NULL OR h.rentPerMonth >= :minRent)
              AND (:maxRent          IS NULL OR h.rentPerMonth <= :maxRent)
              AND (:genderPreference IS NULL OR h.genderPreference = :genderPreference)
            """)
    Page<Hostel> searchHostels(
            @Param("city")             String city,
            @Param("minRent")          Double minRent,
            @Param("maxRent")          Double maxRent,
            @Param("genderPreference") GenderPreference genderPreference,
            Pageable                   pageable
    );

    // ── Room reservations ─────────────────────────────────────────────────────

    // Locks the hostel row until the surrounding transaction ends. Every operation that changes
    // room counts takes this lock first, so they run one after another.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Hostel h WHERE h.id = :id")
    Optional<Hostel> findByIdForUpdate(@Param("id") Long id);

    // Conditional decrement: never takes availableRooms below zero. Returns rows changed (0 or 1).
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Hostel h SET h.availableRooms = h.availableRooms - 1 " +
            "WHERE h.id = :id AND h.availableRooms > 0")
    int decrementAvailableRooms(@Param("id") Long id);

    // Conditional increment: never takes availableRooms above totalRooms. Returns rows changed.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Hostel h SET h.availableRooms = h.availableRooms + 1 " +
            "WHERE h.id = :id AND h.availableRooms < h.totalRooms")
    int incrementAvailableRooms(@Param("id") Long id);
}
