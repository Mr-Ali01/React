package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.ImportJobStatus;
import com.acadlytic.modules.students.entity.StudentImportJob;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface StudentImportJobRepository extends JpaRepository<StudentImportJob, Long> {

    Optional<StudentImportJob> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM StudentImportJob j WHERE j.id = :id AND j.collegeId = :collegeId")
    Optional<StudentImportJob> findByIdAndCollegeIdWithLock(
            @Param("id") Long id,
            @Param("collegeId") Long collegeId);

    List<StudentImportJob> findTop20ByCollegeIdOrderByCreatedAtDescIdDesc(Long collegeId);

    List<StudentImportJob> findByCollegeIdAndStatusAndExpiresAtBefore(
            Long collegeId, ImportJobStatus status, Instant cutoff);

    List<StudentImportJob> findByCollegeIdAndStatusNotAndExpiresAtBefore(
            Long collegeId, ImportJobStatus excludedStatus, Instant cutoff);
}
