package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.Semester;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    Optional<Semester> findByIdAndCollegeId(Long id, Long collegeId);

    List<Semester> findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(Long curriculumId, Long collegeId);

    boolean existsByCurriculumIdAndSemesterNumberAndCollegeId(Long curriculumId, Integer semesterNumber, Long collegeId);

    boolean existsByCurriculumIdAndSemesterNumberAndCollegeIdAndIdNot(
            Long curriculumId, Integer semesterNumber, Long collegeId, Long id);

    long countByCurriculumIdAndCollegeId(Long curriculumId, Long collegeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Semester s WHERE s.curriculumId = :curriculumId AND s.collegeId = :collegeId")
    void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);
}
