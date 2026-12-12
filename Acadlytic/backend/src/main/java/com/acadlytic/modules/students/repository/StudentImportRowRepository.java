package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.ImportRowExecutionStatus;
import com.acadlytic.modules.students.entity.ImportRowValidationStatus;
import com.acadlytic.modules.students.entity.StudentImportRow;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentImportRowRepository extends JpaRepository<StudentImportRow, Long> {

    List<StudentImportRow> findByJobIdAndCollegeIdOrderByImportRowNumberAsc(Long jobId, Long collegeId);

    List<StudentImportRow> findByJobIdAndCollegeIdAndValidationStatusAndExecutionStatusOrderByImportRowNumberAsc(
            Long jobId,
            Long collegeId,
            ImportRowValidationStatus validationStatus,
            ImportRowExecutionStatus executionStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM StudentImportRow r WHERE r.id = :rowId AND r.jobId = :jobId AND r.collegeId = :collegeId")
    Optional<StudentImportRow> findByIdAndJobIdAndCollegeIdWithLock(
            @Param("rowId") Long rowId,
            @Param("jobId") Long jobId,
            @Param("collegeId") Long collegeId);

    long countByJobIdAndCollegeIdAndExecutionStatus(
            Long jobId, Long collegeId, ImportRowExecutionStatus executionStatus);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StudentImportRow r SET r.rawPayloadJson = '{}' WHERE r.jobId IN :jobIds")
    void scrubPayloadsByJobIdIn(@Param("jobIds") List<Long> jobIds);

    @org.springframework.data.jpa.repository.Modifying
    @Query("""
        UPDATE StudentImportRow r
        SET r.executionStatus = 'FAILED',
            r.errorCode = :errorCode,
            r.errorMessage = :errorMessage,
            r.executedAt = :executedAt
        WHERE r.id = :rowId
          AND r.jobId = :jobId
          AND r.collegeId = :collegeId
          AND r.executionStatus = 'PENDING'
        """)
    int markFailedIfPending(
            @Param("rowId") Long rowId,
            @Param("jobId") Long jobId,
            @Param("collegeId") Long collegeId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("executedAt") java.time.Instant executedAt);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM StudentImportRow r WHERE r.jobId IN :jobIds")
    void deleteByJobIdIn(@Param("jobIds") List<Long> jobIds);
}
