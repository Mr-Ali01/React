package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicDeviationAuthorization;
import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.DeviationTargetField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AcademicDeviationAuthorizationRepository extends JpaRepository<AcademicDeviationAuthorization, Long> {

    List<AcademicDeviationAuthorization> findAllByCollegeIdAndCurriculumIdOrderByIdDesc(Long collegeId, Long curriculumId);

    List<AcademicDeviationAuthorization> findAllByCollegeIdAndCurriculumIdAndStatusOrderByIdDesc(
            Long collegeId, Long curriculumId, DeviationAuthorizationStatus status);

    Optional<AcademicDeviationAuthorization> findFirstByCollegeIdAndCurriculumIdAndCurriculumSubjectIdAndTargetFieldAndStatus(
            Long collegeId,
            Long curriculumId,
            Long curriculumSubjectId,
            DeviationTargetField targetField,
            DeviationAuthorizationStatus status);

    boolean existsByCollegeIdAndCurriculumIdAndCurriculumSubjectIdAndStatus(
            Long collegeId,
            Long curriculumId,
            Long curriculumSubjectId,
            DeviationAuthorizationStatus status);
}
