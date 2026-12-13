package com.shreyansh.bookingservice.repository;

import com.shreyansh.bookingservice.entity.Booking;
import com.shreyansh.bookingservice.entity.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Page<Booking> findByStudentEmail(String studentEmail, Pageable pageable);

    Optional<Booking> findByIdAndStudentEmail(Long id, String studentEmail);

    boolean existsByStudentEmailAndHostelIdAndActiveFlag(String studentEmail, Long hostelId, Integer activeFlag);

    // Owner dashboard. Callers must not pass an empty collection (IN () is not valid SQL on MySQL).
    Page<Booking> findByHostelIdIn(Collection<Long> hostelIds, Pageable pageable);

    Page<Booking> findByHostelIdInAndStatus(Collection<Long> hostelIds, BookingStatus status, Pageable pageable);

    // Row-locking lookups for status transitions: the lock is held until the surrounding
    // transaction ends, so two concurrent transitions on one booking run one after the other
    // and the second one sees the first one's result.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.studentEmail = :studentEmail")
    Optional<Booking> findByIdAndStudentEmailForUpdate(@Param("id") Long id,
                                                       @Param("studentEmail") String studentEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.hostelId in :hostelIds")
    Optional<Booking> findByIdAndHostelIdInForUpdate(@Param("id") Long id,
                                                     @Param("hostelIds") Collection<Long> hostelIds);

    // Recovery: acceptances that started long ago and never finished, and cancellations whose
    // room release still has to be confirmed.
    @Query("select b.id from Booking b where b.status = com.shreyansh.bookingservice.entity.BookingStatus.PENDING "
            + "and b.acceptStartedAt is not null and b.acceptStartedAt < :before")
    List<Long> findStaleAcceptIds(@Param("before") LocalDateTime before);

    @Query("select b.id from Booking b where b.releasePending = true")
    List<Long> findPendingReleaseIds();
}
