package com.acadlytic.modules.colleges.repository;

import com.acadlytic.modules.colleges.entity.CollegeCorrectionRequest;
import com.acadlytic.modules.colleges.entity.CorrectionResolutionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CollegeCorrectionRequestRepository extends JpaRepository<CollegeCorrectionRequest, Long> {

    List<CollegeCorrectionRequest> findByCollegeIdAndResolutionStatusInOrderByIdAsc(
            Long collegeId, Collection<CorrectionResolutionStatus> statuses);

    List<CollegeCorrectionRequest> findByCollegeIdOrderByIdAsc(Long collegeId);

    List<CollegeCorrectionRequest> findByCollegeIdAndSourceRegistrationIdOrderByIdAsc(
            Long collegeId, Long sourceRegistrationId);
}
