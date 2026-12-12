package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CourseBatchRepository extends JpaRepository<CourseBatch, Long>, JpaSpecificationExecutor<CourseBatch> {

    Optional<CourseBatch> findByIdAndCollegeId(Long id, Long collegeId);

    Optional<CourseBatch> findByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cb FROM CourseBatch cb WHERE cb.id = :id AND cb.collegeId = :collegeId")
    Optional<CourseBatch> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    boolean existsByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);

    boolean existsByCollegeIdAndCodeIgnoreCaseAndIdNot(Long collegeId, String code, Long id);

    long countByCollegeId(Long collegeId);

    long countByCollegeIdAndStatus(Long collegeId, CourseBatchStatus status);

    @Query("SELECT COUNT(DISTINCT cb.courseId) FROM CourseBatch cb WHERE cb.collegeId = :collegeId")
    long countDistinctCoursesByCollegeId(@Param("collegeId") Long collegeId);

    @Query(value = """
        SELECT COUNT(*) FROM student_enrollments se
        WHERE se.college_id = :collegeId
          AND se.batch_id = :batchId
          AND se.lifecycle_status IN ('ADMITTED', 'ACTIVE', 'ON_HOLD')
        """, nativeQuery = true)
    long countActiveEnrollmentsByBatchId(@Param("collegeId") Long collegeId, @Param("batchId") Long batchId);

    @Query(value = """
        SELECT COUNT(*) FROM student_enrollments se
        WHERE se.college_id = :collegeId
          AND se.lifecycle_status IN ('ADMITTED', 'ACTIVE', 'ON_HOLD')
        """, nativeQuery = true)
    long countActiveEnrollmentsByCollegeId(@Param("collegeId") Long collegeId);

    @Query(value = """
        SELECT CASE WHEN (
            EXISTS (SELECT 1 FROM course_batches cb WHERE cb.college_id = :collegeId AND cb.curriculum_id = :curriculumId)
            OR EXISTS (SELECT 1 FROM student_enrollments se WHERE se.college_id = :collegeId AND se.curriculum_id = :curriculumId)
        ) THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int hasCurriculumOperationalUsageRaw(@Param("collegeId") Long collegeId, @Param("curriculumId") Long curriculumId);

    default boolean hasCurriculumOperationalUsage(Long collegeId, Long curriculumId) {
        return hasCurriculumOperationalUsageRaw(collegeId, curriculumId) > 0;
    }

    @Query(value = """
        SELECT CASE WHEN (
            EXISTS (SELECT 1 FROM batch_sections bs WHERE bs.college_id = :collegeId AND bs.batch_id = :batchId)
            OR EXISTS (SELECT 1 FROM student_enrollments se WHERE se.college_id = :collegeId AND se.batch_id = :batchId)
        ) THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int hasBatchOperationalReferencesRaw(@Param("collegeId") Long collegeId, @Param("batchId") Long batchId);

    default boolean hasBatchOperationalReferences(Long collegeId, Long batchId) {
        return hasBatchOperationalReferencesRaw(collegeId, batchId) > 0;
    }
}
