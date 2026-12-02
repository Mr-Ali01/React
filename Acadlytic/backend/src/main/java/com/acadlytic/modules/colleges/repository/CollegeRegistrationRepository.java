package com.acadlytic.modules.colleges.repository;

import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CollegeRegistrationRepository extends JpaRepository<CollegeRegistration, Long> {

    List<CollegeRegistration> findByCollegeIdOrderByVersionNumberAsc(Long collegeId);

    Optional<CollegeRegistration> findByCollegeIdAndVersionNumber(Long collegeId, int versionNumber);

    Optional<CollegeRegistration> findFirstByCollegeIdOrderByVersionNumberDesc(Long collegeId);

    @Query(value = "SELECT cr FROM CollegeRegistration cr, College c " +
            "WHERE cr.id = c.currentRegistrationId " +
            "AND c.permanentlyRejected = false " +
            "AND c.archivedAt IS NULL " +
            "AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING " +
            "AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING " +
            "AND cr.submittedForReviewAt IS NOT NULL " +
            "AND (:search IS NULL OR LOWER(cr.legalName) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(c.code) LIKE LOWER(CONCAT('%', :search, '%'))) " +
            "AND (:fromInstant IS NULL OR cr.submittedForReviewAt >= :fromInstant) " +
            "AND (:toInstant IS NULL OR cr.submittedForReviewAt <= :toInstant)",
            countQuery = "SELECT COUNT(cr) FROM CollegeRegistration cr, College c " +
                    "WHERE cr.id = c.currentRegistrationId " +
                    "AND c.permanentlyRejected = false " +
                    "AND c.archivedAt IS NULL " +
                    "AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING " +
                    "AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING " +
                    "AND cr.submittedForReviewAt IS NOT NULL " +
                    "AND (:search IS NULL OR LOWER(cr.legalName) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(c.code) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                    "AND (:fromInstant IS NULL OR cr.submittedForReviewAt >= :fromInstant) " +
                    "AND (:toInstant IS NULL OR cr.submittedForReviewAt <= :toInstant)")
    Page<CollegeRegistration> findPendingReviewQueue(
            @Param("search") String search,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable);

    @Query("""
        SELECT cr FROM CollegeRegistration cr, College c
        WHERE cr.id = c.currentRegistrationId
          AND c.permanentlyRejected = false
          AND c.archivedAt IS NULL
          AND (
              (c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING
               AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING
               AND cr.submittedForReviewAt IS NOT NULL)
              OR (c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.ACTION_REQUIRED
               AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.ACTION_REQUIRED)
              OR (c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.REJECTED
               AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.REJECTED
               AND cr.permanentRejection = false)
          )
          AND (:search IS NULL OR LOWER(cr.legalName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.code) LIKE LOWER(CONCAT('%', :search, '%'))
               OR EXISTS (
                   SELECT 1 FROM com.acadlytic.modules.auth.entity.User u
                   WHERE u.collegeId = c.id
                     AND u.role = com.acadlytic.modules.auth.entity.Role.COLLEGE_OWNER
                     AND u.status = com.acadlytic.modules.auth.entity.UserStatus.ACTIVE
                     AND LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
               ))
          AND (:fromInstant IS NULL OR COALESCE(cr.submittedForReviewAt, cr.updatedAt) >= :fromInstant)
          AND (:toInstant IS NULL OR COALESCE(cr.submittedForReviewAt, cr.updatedAt) <= :toInstant)
          AND (:queueStatus IS NULL
               OR (:queueStatus = 'PENDING_REVIEW' AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING AND c.resubmissionCount = 0)
               OR (:queueStatus = 'RESUBMITTED' AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING AND c.resubmissionCount > 0)
               OR (:queueStatus = 'ACTION_REQUIRED' AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.ACTION_REQUIRED)
               OR (:queueStatus = 'REJECTED' AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.REJECTED))
          AND (:revisionStage IS NULL
               OR (:revisionStage = 'INITIAL' AND cr.versionNumber = 1)
               OR (:revisionStage = 'RESUBMISSION' AND cr.versionNumber > 1))
    """)
    List<CollegeRegistration> findEligibleApprovalQueue(
            @Param("search") String search,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            @Param("queueStatus") String queueStatus,
            @Param("revisionStage") String revisionStage);

    @Query("""
        SELECT COUNT(cr) FROM CollegeRegistration cr, College c
        WHERE cr.id = c.currentRegistrationId
          AND c.permanentlyRejected = false
          AND c.archivedAt IS NULL
          AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING
          AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.PENDING
          AND cr.submittedForReviewAt IS NOT NULL
    """)
    long countPendingApprovals();

    @Query("""
        SELECT COUNT(cr) FROM CollegeRegistration cr, College c
        WHERE cr.id = c.currentRegistrationId
          AND c.permanentlyRejected = false
          AND c.archivedAt IS NULL
          AND c.approvalStatus = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.ACTION_REQUIRED
          AND cr.status = com.acadlytic.modules.colleges.entity.CollegeApprovalStatus.ACTION_REQUIRED
    """)
    long countActionRequiredApplications();
}
