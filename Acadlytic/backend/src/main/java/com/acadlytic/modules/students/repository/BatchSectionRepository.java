package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BatchSectionRepository extends JpaRepository<BatchSection, Long>, JpaSpecificationExecutor<BatchSection> {

    Optional<BatchSection> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bs FROM BatchSection bs WHERE bs.id = :id AND bs.collegeId = :collegeId")
    Optional<BatchSection> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    List<BatchSection> findByBatchIdAndCollegeIdOrderByCodeAsc(Long batchId, Long collegeId);

    long countByBatchIdAndCollegeIdAndStatus(Long batchId, Long collegeId, BatchSectionStatus status);

    boolean existsByBatchIdAndCodeIgnoreCase(Long batchId, String code);

    boolean existsByBatchIdAndCodeIgnoreCaseAndIdNot(Long batchId, String code, Long id);

    @Query("SELECT COALESCE(SUM(bs.capacity), 0) FROM BatchSection bs WHERE bs.batchId = :batchId AND bs.collegeId = :collegeId AND bs.status = 'ACTIVE'")
    int sumActiveCapacityByBatchId(@Param("collegeId") Long collegeId, @Param("batchId") Long batchId);

    @Query("SELECT COALESCE(SUM(bs.capacity), 0) FROM BatchSection bs WHERE bs.batchId = :batchId AND bs.collegeId = :collegeId AND bs.status = 'ACTIVE' AND bs.id <> :excludeSectionId")
    int sumActiveCapacityByBatchIdExcluding(@Param("collegeId") Long collegeId, @Param("batchId") Long batchId, @Param("excludeSectionId") Long excludeSectionId);

    @Query(value = """
        SELECT COUNT(*) FROM student_enrollments se
        WHERE se.college_id = :collegeId
          AND se.section_id = :sectionId
          AND se.lifecycle_status IN ('ADMITTED', 'ACTIVE', 'ON_HOLD')
        """, nativeQuery = true)
    long countActiveEnrollmentsBySectionId(@Param("collegeId") Long collegeId, @Param("sectionId") Long sectionId);

    @Query(value = """
        SELECT COALESCE(MAX(se.section_roll_number), 0) FROM student_enrollments se
        WHERE se.college_id = :collegeId
          AND se.section_id = :sectionId
          AND se.lifecycle_status IN ('ADMITTED', 'ACTIVE', 'ON_HOLD')
        """, nativeQuery = true)
    int findMaxActiveRollNumberBySectionId(@Param("collegeId") Long collegeId, @Param("sectionId") Long sectionId);

    @Query(value = """
        SELECT CASE WHEN (
            EXISTS (SELECT 1 FROM student_enrollments se WHERE se.college_id = :collegeId AND se.section_id = :sectionId)
            OR EXISTS (SELECT 1 FROM student_semester_enrollments sse WHERE sse.college_id = :collegeId AND sse.section_id = :sectionId)
            OR EXISTS (SELECT 1 FROM section_mentor_allocations sma WHERE sma.college_id = :collegeId AND sma.section_id = :sectionId)
            OR EXISTS (SELECT 1 FROM student_lifecycle_events sle WHERE sle.college_id = :collegeId AND (sle.from_section_id = :sectionId OR sle.to_section_id = :sectionId))
        ) THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int hasOperationalReferencesRaw(@Param("collegeId") Long collegeId, @Param("sectionId") Long sectionId);

    default boolean hasOperationalReferences(Long collegeId, Long sectionId) {
        return hasOperationalReferencesRaw(collegeId, sectionId) > 0;
    }
}
