package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentIdSequence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentIdSequenceRepository extends JpaRepository<StudentIdSequence, Long> {

    Optional<StudentIdSequence> findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
            Long collegeId, Long courseId, Long admissionAcademicYearId);

    boolean existsByCollegeIdAndIdPrefix(Long collegeId, String idPrefix);
}
