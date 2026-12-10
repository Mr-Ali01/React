package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubjectRequest;
import com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CentralSubjectRequestRepository extends JpaRepository<CentralSubjectRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM CentralSubjectRequest r WHERE r.id = :id")
    Optional<CentralSubjectRequest> findByIdWithLock(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM CentralSubjectRequest r
        WHERE r.status = com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus.PENDING
          AND r.normalizedCode = :normalizedCode
          AND r.normalizedName = :normalizedName
          AND r.contextKey = :contextKey
          AND r.unitType = :unitType
    """)
    Optional<CentralSubjectRequest> findPendingForConsolidationWithLock(
            @Param("normalizedCode") String normalizedCode,
            @Param("normalizedName") String normalizedName,
            @Param("contextKey") String contextKey,
            @Param("unitType") AcademicUnitType unitType);

    long countByStatus(CentralSubjectRequestStatus status);

    @Query("""
        SELECT r FROM CentralSubjectRequest r
        WHERE (:status IS NULL OR r.status = :status)
          AND (:unitType IS NULL OR r.unitType = :unitType)
          AND (:search IS NULL OR LOWER(r.requestedCode) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(r.requestedName) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<CentralSubjectRequest> search(
            @Param("status") CentralSubjectRequestStatus status,
            @Param("unitType") AcademicUnitType unitType,
            @Param("search") String search,
            Pageable pageable);
}
