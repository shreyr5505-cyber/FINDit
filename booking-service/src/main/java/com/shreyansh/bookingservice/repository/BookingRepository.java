package com.shreyansh.bookingservice.repository;

import com.shreyansh.bookingservice.entity.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Page<Booking> findByStudentEmail(String studentEmail, Pageable pageable);

    Optional<Booking> findByIdAndStudentEmail(Long id, String studentEmail);

    boolean existsByStudentEmailAndHostelIdAndActiveFlag(String studentEmail, Long hostelId, Integer activeFlag);
}
