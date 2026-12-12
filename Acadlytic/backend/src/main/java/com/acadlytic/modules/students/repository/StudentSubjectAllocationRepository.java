package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentSubjectAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentSubjectAllocationRepository extends JpaRepository<StudentSubjectAllocation, Long> {

    List<StudentSubjectAllocation> findByCollegeIdAndSemesterEnrollmentIdOrderByIdAsc(
            Long collegeId, Long semesterEnrollmentId);

    boolean existsBySemesterEnrollmentIdAndCurriculumSubjectId(
            Long semesterEnrollmentId, Long curriculumSubjectId);
}
