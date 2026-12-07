package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CurriculumSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CurriculumSubjectRepository extends JpaRepository<CurriculumSubject, Long> {

    Optional<CurriculumSubject> findByIdAndCollegeId(Long id, Long collegeId);

    List<CurriculumSubject> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(
            Long curriculumId, Long collegeId);

    List<CurriculumSubject> findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(
            Long semesterId, Long collegeId);

    List<CurriculumSubject> findByElectiveGroupIdAndCollegeIdOrderByDisplayOrderAscIdAsc(
            Long electiveGroupId, Long collegeId);

    boolean existsBySubjectIdAndCollegeId(Long subjectId, Long collegeId);

    boolean existsBySemesterIdAndCollegeId(Long semesterId, Long collegeId);

    boolean existsByElectiveGroupIdAndCollegeId(Long electiveGroupId, Long collegeId);

    boolean existsBySemesterIdAndSubjectIdAndCollegeId(Long semesterId, Long subjectId, Long collegeId);

    boolean existsBySemesterIdAndSubjectIdAndCollegeIdAndIdNot(
            Long semesterId, Long subjectId, Long collegeId, Long id);

    boolean existsBySemesterIdAndEffectiveCodeAndCollegeId(Long semesterId, String effectiveCode, Long collegeId);

    boolean existsBySemesterIdAndEffectiveCodeAndCollegeIdAndIdNot(
            Long semesterId, String effectiveCode, Long collegeId, Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM CurriculumSubject cs WHERE cs.curriculumId = :curriculumId AND cs.collegeId = :collegeId")
    void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);

    boolean existsBySemesterIdAndCollegeIdAndIsMandatoryOfficialTrue(Long semesterId, Long collegeId);

    List<CurriculumSubject> findByCurriculumIdAndCollegeIdAndIsMandatoryOfficialTrue(Long curriculumId, Long collegeId);
}
