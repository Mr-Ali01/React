package com.acadlytic.modules.colleges;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.dto.CollegeReviewDetailResponse;
import com.acadlytic.modules.colleges.dto.DocumentReviewAction;
import com.acadlytic.modules.colleges.dto.DocumentReviewDecisionRequest;
import com.acadlytic.modules.colleges.dto.ReviewDecisionAction;
import com.acadlytic.modules.colleges.dto.ReviewDecisionRequest;
import com.acadlytic.modules.colleges.dto.ReviewQueueItemResponse;
import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import com.acadlytic.modules.colleges.entity.CollegeRegistrationDocument;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.entity.DocumentCategory;
import com.acadlytic.modules.colleges.entity.DocumentVerificationStatus;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationDocumentRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.colleges.service.CollegeReviewService;
import com.acadlytic.modules.colleges.service.SuperAdminDashboardService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * G4: Focused integration tests for B1 Approval Queue metrics, per-row readiness,
 * server-side filters, post-V10 invitation count, and read-only B2 detail (CB-06, BD-R1-03).
 */
class SuperAdminReviewQueueIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeReviewService collegeReviewService;
    @Autowired private SuperAdminDashboardService dashboardService;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRepository registrationRepository;
    @Autowired private CollegeRegistrationDocumentRepository documentRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Long pendingReadyCollegeId;
    private Long actionRequiredCollegeId;
    private Long approvedCollegeId;

    @BeforeEach
    void setupQueueFixtures() {
        SecurityContextHolder.clearContext();
        String uid = String.valueOf(System.nanoTime());

        // Clear tables only if no append-only college_document_reviews exist
        Integer reviewCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM college_document_reviews", Integer.class);
        if (reviewCount == null || reviewCount == 0) {
            jdbcTemplate.execute("DELETE FROM college_correction_explanations");
            jdbcTemplate.execute("DELETE FROM college_correction_requests");
            jdbcTemplate.execute("DELETE FROM college_registration_documents");
            jdbcTemplate.execute("UPDATE colleges SET current_registration_id = NULL");
            jdbcTemplate.execute("DELETE FROM college_registrations");
            jdbcTemplate.execute("DELETE FROM audit_events");
            jdbcTemplate.execute("DELETE FROM outbox_emails");
            jdbcTemplate.execute("DELETE FROM users");
            jdbcTemplate.execute("DELETE FROM colleges");
        }

        User superAdmin = createUser("sa-" + uid + "@acadlytic.test", Role.SUPER_ADMIN, UserStatus.ACTIVE, null);
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                superAdmin.getId(), superAdmin.getEmail(), superAdmin.getRole(), null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        // 1. Pending Initial & Ready for Decision
        pendingReadyCollegeId = seedCollege("Q-READY", "Alpha Ready College", "alpha@edu.test",
                CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION, 0, false,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.ACCEPTED);

        // 2. Pending Resubmitted & Needs Doc Review
        seedCollege("Q-RESUB", "Beta Resubmitted College", "beta@edu.test",
                CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION, 1, false,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.PENDING);

        // 3. Action Required Follow-up
        actionRequiredCollegeId = seedCollege("Q-ACT", "Gamma Action College", "gamma@edu.test",
                CollegeApprovalStatus.ACTION_REQUIRED, CollegeStatus.PENDING_VERIFICATION, 0, false,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.REJECTED);

        // 4. Non-permanent Rejected (eligible)
        seedCollege("Q-REJ", "Delta Rejected College", "delta@edu.test",
                CollegeApprovalStatus.REJECTED, CollegeStatus.PENDING_VERIFICATION, 1, false,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.REJECTED);

        // 5. Permanently Rejected (excluded from queue)
        seedCollege("Q-PERM", "Epsilon Perm Rejected", "epsilon@edu.test",
                CollegeApprovalStatus.REJECTED, CollegeStatus.INACTIVE, 3, true,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.REJECTED);

        // 6. Approved + post-V10 INACTIVE COLLEGE_ADMIN invitation (excluded from queue, counted in invitations)
        approvedCollegeId = seedCollege("Q-APP", "Zeta Approved College", "zeta@edu.test",
                CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE, 0, false,
                DocumentVerificationStatus.ACCEPTED, DocumentVerificationStatus.ACCEPTED);
        createUser("invited-admin@zeta.edu", Role.COLLEGE_ADMIN, UserStatus.INACTIVE, approvedCollegeId);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("G4.1: Global summary metrics reconcile with queue fixtures and post-V10 invitations")
    void globalSummaryMetricsReconcile() {
        SuperAdminDashboardSummaryResponse summary = dashboardService.getSummary();
        assertThat(summary.pendingApprovals()).isEqualTo(2);
        assertThat(summary.readyForDecisionCount()).isEqualTo(1);
        assertThat(summary.needsDocumentReviewCount()).isEqualTo(1);
        assertThat(summary.actionRequiredApplications()).isEqualTo(1);
        assertThat(summary.pendingAdminInvitations()).isEqualTo(1);
    }

    @Test
    @DisplayName("G4.2: Server-side filters, owner email search, per-row readiness, and exclusions work before pagination")
    void serverSideFiltersAndReadOnlyDetail() {
        // Active queue has 4 eligible rows (APPROVED and permanent REJECTED excluded)
        PageResponse<ReviewQueueItemResponse> allActive = collegeReviewService.getReviewQueue(
                null, null, null, null, null, null, 0, 2, "submittedForReviewAt,asc");
        assertThat(allActive.totalElements()).isEqualTo(4);
        assertThat(allActive.content()).hasSize(2);

        // Derived RESUBMITTED filter and revisionStage filter
        PageResponse<ReviewQueueItemResponse> resub = collegeReviewService.getReviewQueue(
                null, "RESUBMITTED", null, null, null, null, 0, 10, null);
        assertThat(resub.totalElements()).isEqualTo(1);
        assertThat(resub.content().get(0).collegeCode()).isEqualTo("Q-RESUB");
        assertThat(resub.content().get(0).acceptedDocCount()).isEqualTo(1);
        assertThat(resub.content().get(0).pendingDocCount()).isEqualTo(1);
        assertThat(resub.content().get(0).readyForApproval()).isFalse();

        PageResponse<ReviewQueueItemResponse> stageResub = collegeReviewService.getReviewQueue(
                null, null, null, "RESUBMISSION", null, null, 0, 10, null);
        assertThat(stageResub.totalElements()).isEqualTo(2);
        assertThat(stageResub.content()).extracting(ReviewQueueItemResponse::collegeCode)
                .containsExactlyInAnyOrder("Q-RESUB", "Q-REJ");

        // Non-permanent REJECTED follow-up remains visible in active queue while permanently REJECTED is excluded
        PageResponse<ReviewQueueItemResponse> rejectedFollowUp = collegeReviewService.getReviewQueue(
                null, "REJECTED", null, null, null, null, 0, 10, null);
        assertThat(rejectedFollowUp.totalElements()).isEqualTo(1);
        assertThat(rejectedFollowUp.content().get(0).collegeCode()).isEqualTo("Q-REJ");

        // READY_FOR_DECISION filter
        PageResponse<ReviewQueueItemResponse> ready = collegeReviewService.getReviewQueue(
                null, null, "READY_FOR_DECISION", null, null, null, 0, 10, null);
        assertThat(ready.totalElements()).isEqualTo(1);
        assertThat(ready.content().get(0).collegeId()).isEqualTo(pendingReadyCollegeId);
        assertThat(ready.content().get(0).readyForApproval()).isTrue();

        // Owner email search
        PageResponse<ReviewQueueItemResponse> byEmail = collegeReviewService.getReviewQueue(
                "gamma@edu.test", null, null, null, null, null, 0, 10, null);
        assertThat(byEmail.totalElements()).isEqualTo(1);
        assertThat(byEmail.content().get(0).collegeId()).isEqualTo(actionRequiredCollegeId);

        // Read-only B2 detail allowed for ACTION_REQUIRED and APPROVED, but both app-level and doc-level mutations return 409
        CollegeReviewDetailResponse actionDetail = collegeReviewService.getReviewDetail(actionRequiredCollegeId);
        assertThat(actionDetail.college().approvalStatus()).isEqualTo(CollegeApprovalStatus.ACTION_REQUIRED);
        Long actionDocId = actionDetail.activeDocuments().get(0).id();
        Long actionDocVer = actionDetail.activeDocuments().get(0).version();
        assertThatThrownBy(() -> collegeReviewService.recordDocumentDecision(
                actionRequiredCollegeId,
                actionDocId,
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, null, null, actionDocVer)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not currently pending");

        CollegeReviewDetailResponse approvedDetail = collegeReviewService.getReviewDetail(approvedCollegeId);
        assertThat(approvedDetail.college().approvalStatus()).isEqualTo(CollegeApprovalStatus.APPROVED);

        assertThatThrownBy(() -> collegeReviewService.recordDecision(
                approvedCollegeId,
                new ReviewDecisionRequest(ReviewDecisionAction.REJECT, approvedDetail.concurrencyVersion(), null, "Cannot reject approved")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not currently pending");
    }

    private Long seedCollege(
            String code,
            String name,
            String ownerEmail,
            CollegeApprovalStatus approvalStatus,
            CollegeStatus status,
            int resubCount,
            boolean permRejected,
            DocumentVerificationStatus doc1Status,
            DocumentVerificationStatus doc2Status
    ) {
        College c = new College();
        c.setCode(code);
        c.setName(name);
        c.setApprovalStatus(approvalStatus);
        c.setStatus(status);
        c.setResubmissionCount(resubCount);
        c.setPermanentlyRejected(permRejected);
        c = collegeRepository.save(c);

        createUser(ownerEmail, Role.COLLEGE_OWNER, UserStatus.ACTIVE, c.getId());

        CollegeRegistration cr = new CollegeRegistration();
        cr.setCollegeId(c.getId());
        cr.setVersionNumber(resubCount + 1);
        cr.setStatus(approvalStatus);
        cr.setPermanentRejection(permRejected);
        cr.setLegalName(name);
        cr.setAddressLine1("100 Campus Rd");
        cr.setCity("Pune");
        cr.setState("MH");
        cr.setCountry("India");
        cr.setPostalCode("411001");
        cr.setContactPhone("+911234567890");
        cr.setAffiliatedUniversityName("Pune Univ");
        cr.setSubmittedForReviewAt(Instant.now());
        cr = registrationRepository.save(cr);

        c.setCurrentRegistrationId(cr.getId());
        collegeRepository.save(c);

        saveDoc(c.getId(), cr.getId(), DocumentCategory.UNIVERSITY_AFFILIATION_CERTIFICATE, doc1Status);
        saveDoc(c.getId(), cr.getId(), DocumentCategory.AUTHORIZED_SIGNATORY_ID, doc2Status);
        return c.getId();
    }

    private User createUser(String email, Role role, UserStatus status, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash("hashed");
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setStatus(status);
        u.setCollegeId(collegeId);
        u.setEmailVerifiedAt(status == UserStatus.ACTIVE ? Instant.now() : null);
        return userRepository.save(u);
    }

    private void saveDoc(Long collegeId, Long regId, DocumentCategory cat, DocumentVerificationStatus status) {
        CollegeRegistrationDocument d = new CollegeRegistrationDocument();
        d.setCollegeId(collegeId);
        d.setRegistrationId(regId);
        d.setDocumentCategory(cat);
        d.setOriginalFilename(cat.name() + ".pdf");
        d.setStorageKey("qkey-" + System.nanoTime());
        d.setMimeType("application/pdf");
        d.setFileSizeBytes(1024L);
        d.setSha256Checksum("b".repeat(64));
        d.setVerificationStatus(status);
        documentRepository.save(d);
    }
}
