package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long>, JpaSpecificationExecutor<AcademicYear> {

    Optional<AcademicYear> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ay FROM AcademicYear ay WHERE ay.id = :id AND ay.collegeId = :collegeId")
    Optional<AcademicYear> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    Optional<AcademicYear> findByCollegeIdAndCurrentTrue(Long collegeId);

    boolean existsByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);

    boolean existsByCollegeIdAndCodeIgnoreCaseAndIdNot(Long collegeId, String code, Long id);

    long countByCollegeId(Long collegeId);

    long countByCollegeIdAndStatus(Long collegeId, AcademicYearStatus status);

    @Query(value = """
        SELECT CASE WHEN (
            EXISTS (SELECT 1 FROM course_batches cb WHERE cb.college_id = :collegeId AND cb.academic_year_id = :academicYearId)
            OR EXISTS (SELECT 1 FROM student_enrollments se WHERE se.college_id = :collegeId AND se.academic_year_id = :academicYearId)
            OR EXISTS (SELECT 1 FROM student_semester_enrollments sse WHERE sse.college_id = :collegeId AND sse.academic_year_id = :academicYearId)
            OR EXISTS (SELECT 1 FROM student_id_sequences sis WHERE sis.college_id = :collegeId AND sis.admission_academic_year_id = :academicYearId)
        ) THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int hasOperationalReferencesRaw(@Param("collegeId") Long collegeId, @Param("academicYearId") Long academicYearId);

    default boolean hasOperationalReferences(Long collegeId, Long academicYearId) {
        return hasOperationalReferencesRaw(collegeId, academicYearId) > 0;
    }
}
