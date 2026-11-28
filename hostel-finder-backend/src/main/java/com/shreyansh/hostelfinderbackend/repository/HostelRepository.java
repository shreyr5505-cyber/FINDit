package com.shreyansh.hostelfinderbackend.repository;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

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
}