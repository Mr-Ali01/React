package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.ElectiveGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ElectiveGroupRepository extends JpaRepository<ElectiveGroup, Long> {

    Optional<ElectiveGroup> findByIdAndCollegeId(Long id, Long collegeId);

    List<ElectiveGroup> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(Long curriculumId, Long collegeId);

    List<ElectiveGroup> findBySemesterIdAndCollegeIdOrderByCodeAsc(Long semesterId, Long collegeId);

    boolean existsBySemesterIdAndCodeAndCollegeId(Long semesterId, String code, Long collegeId);

    boolean existsBySemesterIdAndCodeAndCollegeIdAndIdNot(
            Long semesterId, String code, Long collegeId, Long id);

    boolean existsBySemesterIdAndCollegeId(Long semesterId, Long collegeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ElectiveGroup eg WHERE eg.curriculumId = :curriculumId AND eg.collegeId = :collegeId")
    void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);
}
