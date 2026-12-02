package com.acadlytic.modules.colleges.repository;

import com.acadlytic.modules.colleges.entity.CollegeCorrectionExplanation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CollegeCorrectionExplanationRepository extends JpaRepository<CollegeCorrectionExplanation, Long> {

    List<CollegeCorrectionExplanation> findByCollegeIdAndRevisionIdOrderByIdAsc(Long collegeId, Long revisionId);

    List<CollegeCorrectionExplanation> findByCollegeIdOrderByIdAsc(Long collegeId);

    List<CollegeCorrectionExplanation> findByCollegeIdAndRevisionIdInOrderByIdAsc(Long collegeId, Collection<Long> revisionIds);

    Optional<CollegeCorrectionExplanation> findByCorrectionRequestIdAndRevisionId(Long correctionRequestId, Long revisionId);
}
