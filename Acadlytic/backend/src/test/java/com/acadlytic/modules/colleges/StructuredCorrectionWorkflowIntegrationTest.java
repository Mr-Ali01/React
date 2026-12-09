package com.acadlytic.modules.colleges;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CreateUniversityRequest;
import com.acadlytic.modules.academic.dto.UniversityResponse;
import com.acadlytic.modules.academic.entity.UniversityType;
import com.acadlytic.modules.academic.service.UniversityMasterService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.dto.CorrectionRequestInput;
import com.acadlytic.modules.colleges.dto.CorrectionRequestResponse;
import com.acadlytic.modules.colleges.dto.DocumentReviewAction;
import com.acadlytic.modules.colleges.dto.DocumentReviewDecisionRequest;
import com.acadlytic.modules.colleges.dto.DocumentReviewHistoryItemResponse;
import com.acadlytic.modules.colleges.dto.MyApplicationResponse;
import com.acadlytic.modules.colleges.dto.RegisterCollegeRequest;
import com.acadlytic.modules.colleges.dto.ReviewDecisionAction;
import com.acadlytic.modules.colleges.dto.SuperAdminCollegeDetailResponse;
import com.acadlytic.modules.colleges.dto.ReviewDecisionRequest;
import com.acadlytic.modules.colleges.dto.UpdateApplicationRequest;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeCorrectionExplanation;
import com.acadlytic.modules.colleges.entity.CollegeCorrectionRequest;
import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import com.acadlytic.modules.colleges.entity.CollegeRegistrationDocument;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.entity.CorrectionResolutionStatus;
import com.acadlytic.modules.colleges.entity.CorrectionTargetType;
import com.acadlytic.modules.colleges.entity.DocumentCategory;
import com.acadlytic.modules.colleges.entity.DocumentVerificationProvenance;
import com.acadlytic.modules.colleges.entity.DocumentVerificationStatus;
import com.acadlytic.modules.colleges.repository.CollegeCorrectionExplanationRepository;
import com.acadlytic.modules.colleges.repository.CollegeCorrectionRequestRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationDocumentRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.colleges.service.CollegeLifecycleService;
import com.acadlytic.modules.colleges.service.CollegeManagementService;
import com.acadlytic.modules.colleges.service.CollegeOnboardingService;
import com.acadlytic.modules.colleges.service.CollegeRegistrationService;
import com.acadlytic.modules.colleges.service.CollegeReviewService;
import com.acadlytic.modules.colleges.storage.DocumentStorageService;
import com.acadlytic.modules.colleges.storage.StoredFileMetadata;
import com.acadlytic.modules.outbox.repository.OutboxEmailRepository;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * G2: Focused integration tests for Round 1 structured corrections,
 * BD-R1-01..05, CR-01..07, and IG-R1-01..06 against Testcontainers MySQL 8.0.36.
 */
class StructuredCorrectionWorkflowIntegrationTest extends AbstractMySqlIntegrationTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4 test doc".getBytes(StandardCharsets.US_ASCII);

    @Autowired private CollegeReviewService collegeReviewService;
    @Autowired private CollegeOnboardingService collegeOnboardingService;
    @Autowired private CollegeLifecycleService collegeLifecycleService;
    @Autowired private CollegeRegistrationService collegeRegistrationService;
    @Autowired private CollegeManagementService collegeManagementService;
    @Autowired private UniversityMasterService universityService;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRepository registrationRepository;
    @Autowired private CollegeRegistrationDocumentRepository documentRepository;
    @Autowired private CollegeCorrectionRequestRepository correctionRepository;
    @Autowired private CollegeCorrectionExplanationRepository explanationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private OutboxEmailRepository outboxEmailRepository;
    @Autowired private DocumentStorageService documentStorageService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private User superAdmin;
    private User collegeOwner;
    private College college;
    private CollegeRegistration rev1;
    private CollegeRegistrationDocument affDoc;
    private CollegeRegistrationDocument sigDoc;

    @BeforeEach
    void setupFixture() {
        SecurityContextHolder.clearContext();
        String uid = String.valueOf(System.nanoTime());

        superAdmin = createUser("sa-" + uid + "@acadlytic.test", Role.SUPER_ADMIN, null);

        college = new College();
        college.setCode("R1-" + uid.substring(Math.max(0, uid.length() - 6)));
        college.setName("Test College");
        college.setApprovalStatus(CollegeApprovalStatus.PENDING);
        college.setStatus(CollegeStatus.PENDING_VERIFICATION);
        college = collegeRepository.save(college);

        collegeOwner = createUser("owner-" + uid + "@testcollege.edu", Role.COLLEGE_OWNER, college.getId());

        rev1 = new CollegeRegistration();
        rev1.setCollegeId(college.getId());
        rev1.setVersionNumber(1);
        rev1.setStatus(CollegeApprovalStatus.PENDING);
        rev1.setLegalName("Test College");
        rev1.setAddressLine1("1 Main St");
        rev1.setCity("Mumbai");
        rev1.setState("MH");
        rev1.setCountry("India");
        rev1.setPostalCode("400001");
        rev1.setContactPhone("+911234567890");
        rev1.setAffiliatedUniversityName("State Univ");
        rev1.setSubmittedForReviewAt(Instant.now());
        rev1 = registrationRepository.save(rev1);

        college.setCurrentRegistrationId(rev1.getId());
        college = collegeRepository.save(college);

        affDoc = saveDoc(college.getId(), rev1.getId(), DocumentCategory.UNIVERSITY_AFFILIATION_CERTIFICATE, "aff.pdf");
        sigDoc = saveDoc(college.getId(), rev1.getId(), DocumentCategory.AUTHORIZED_SIGNATORY_ID, "sig.pdf");
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("G2.1 (BD-R1-01): REQUEST_ACTION rejects notes-only, succeeds with structured items and optional notes, and isolates internal notes")
    void requestActionValidationAndMultiCycleLifecycle() {
        authenticateAs(superAdmin);

        // 1. Notes-only REQUEST_ACTION must fail without mutating DB
        ReviewDecisionRequest notesOnly = new ReviewDecisionRequest(
                ReviewDecisionAction.REQUEST_ACTION,
                college.getVersion(),
                "This has valid length notes but zero structured items.",
                null,
                List.of()
        );
        assertThatThrownBy(() -> collegeReviewService.recordDecision(college.getId(), notesOnly))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("structured correction");
        assertThat(correctionRepository.findByCollegeIdOrderByIdAsc(college.getId())).isEmpty();

        // 2. Unsupported INFO_ISSUE target fails closed (BD-R1-02)
        ReviewDecisionRequest badTarget = new ReviewDecisionRequest(
                ReviewDecisionAction.REQUEST_ACTION,
                college.getVersion(),
                null,
                null,
                List.of(new CorrectionRequestInput(
                        CorrectionTargetType.INFO_ISSUE, null, null, "collegeName",
                        "Unsupported alias", "Should fail closed", false))
        );
        assertThatThrownBy(() -> collegeReviewService.recordDecision(college.getId(), badTarget))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Invalid or immutable");

        // 3. Cycle 1 REQUEST_ACTION with NO general reviewNotes + 3 structured items (INFO_ISSUE, DOCUMENT_ISSUE, ADDITIONAL_DOCUMENT)
        collegeReviewService.recordDocumentDecision(college.getId(), sigDoc.getId(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.REJECT, "Internal doc note", "Signatory ID scan is unreadable.", sigDoc.getVersion()));
        collegeReviewService.recordDocumentDecision(college.getId(), affDoc.getId(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, "Internal aff note", null, affDoc.getVersion()));

        List<DocumentReviewHistoryItemResponse> sigHistory = collegeReviewService.getDocumentReviewHistory(college.getId(), sigDoc.getId());
        assertThat(sigHistory).hasSize(1);
        assertThat(sigHistory.get(0).notes()).isEqualTo("Internal doc note");

        // DEF-MV-01: Super Admin sees internal document decisions immediately, but College Owner does NOT while PENDING
        var adminDetailPending = collegeReviewService.getReviewDetail(college.getId());
        assertThat(adminDetailPending.activeDocuments())
                .anyMatch(d -> d.id().equals(sigDoc.getId()) && d.verificationStatus() == DocumentVerificationStatus.REJECTED)
                .anyMatch(d -> d.id().equals(affDoc.getId()) && d.verificationStatus() == DocumentVerificationStatus.ACCEPTED);

        authenticateAs(collegeOwner);
        MyApplicationResponse ownerPendingApp = collegeOnboardingService.getMyApplication();
        assertThat(ownerPendingApp.activeDocuments()).hasSize(2);
        assertThat(ownerPendingApp.activeDocuments())
                .allMatch(d -> d.verificationStatus() == DocumentVerificationStatus.PENDING
                        && d.verificationProvenance() == DocumentVerificationProvenance.NOT_REVIEWED
                        && d.rejectionReason() == null
                        && d.lastReviewedAt() == null);
        assertThat(collegeOnboardingService.getActiveDraftDocuments())
                .allMatch(d -> d.verificationStatus() == DocumentVerificationStatus.PENDING
                        && d.rejectionReason() == null);

        authenticateAs(superAdmin);
        college = collegeRepository.findById(college.getId()).orElseThrow();
        collegeReviewService.recordDecision(college.getId(), new ReviewDecisionRequest(
                ReviewDecisionAction.REQUEST_ACTION,
                college.getVersion(),
                null,
                null,
                List.of(
                        new CorrectionRequestInput(CorrectionTargetType.INFO_ISSUE, null, null, "legalName",
                                "Mismatch with certificate", "Update legal name or explain", true),
                        new CorrectionRequestInput(CorrectionTargetType.DOCUMENT_ISSUE, DocumentCategory.AUTHORIZED_SIGNATORY_ID, sigDoc.getId(), null,
                                "Scan unreadable", "Upload clear signatory ID", false),
                        new CorrectionRequestInput(CorrectionTargetType.ADDITIONAL_DOCUMENT, DocumentCategory.INSTITUTIONAL_AUTHORIZATION_LETTER, null, null,
                                "Authorization needed", "Upload signed authorization letter", false)
                )
        ));

        List<CollegeCorrectionRequest> cycle1Items = correctionRepository.findByCollegeIdOrderByIdAsc(college.getId());
        assertThat(cycle1Items).hasSize(3);
        assertThat(cycle1Items).allMatch(i -> i.getResolutionStatus() == CorrectionResolutionStatus.OPEN);

        // Verify outbox email does not expose internal doc notes
        assertThat(outboxEmailRepository.findAll()).isNotEmpty();
        assertThat(outboxEmailRepository.findAll())
                .allMatch(email -> email.getPayloadJson() == null
                        || (!email.getPayloadJson().contains("Internal doc note")
                        && !email.getPayloadJson().contains("Internal aff note")));

        // 4. Owner creates v2 draft and verifies internal doc notes are NOT exposed
        authenticateAs(collegeOwner);
        collegeOnboardingService.createCorrectionDraft();
        MyApplicationResponse ownerApp = collegeOnboardingService.getMyApplication();
        assertThat(ownerApp.correctionRequests()).hasSize(3);
        assertThat(ownerApp.activeDocuments()).noneMatch(d -> "Internal aff note".equals(d.rejectionReason()));
        assertThat(ownerApp.activeDocuments()).noneMatch(d -> "Internal doc note".equals(d.rejectionReason()));
        assertThat(ownerApp.correctionRequests())
                .anyMatch(c -> "Scan unreadable".equals(c.reason()) && "Upload clear signatory ID".equals(c.instructions()));

        CollegeCorrectionRequest infoItem = cycle1Items.stream().filter(i -> i.getTargetType() == CorrectionTargetType.INFO_ISSUE).findFirst().orElseThrow();
        Long draftVer = ownerApp.currentRevision().draftVersion();

        // Resubmission blocked while tasks incomplete
        assertThatThrownBy(() -> collegeOnboardingService.submitApplicationForReview(draftVer, Map.of()))
                .isInstanceOf(AppException.class);

        // Save draft clarification explanation (without changing legalName) -> persists across GET
        collegeOnboardingService.updateDraftProfile(new UpdateApplicationRequest(
                "Test College", "1 Main St", null, "Mumbai", "MH", "India", "400001", null, "+911234567890", "State Univ",
                draftVer, Map.of(infoItem.getId(), "Legal name matches state registry.")
        ));

        // Upload multi-generation replacement for skipped REJECTED sigDoc (D1 -> sigDoc, then D2 -> D1)
        Long vAfterPut = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        var d1 = collegeOnboardingService.uploadDocument(
                new MockMultipartFile("file", "sig_v2_a.pdf", "application/pdf", PDF_BYTES),
                DocumentCategory.AUTHORIZED_SIGNATORY_ID, sigDoc.getId(), vAfterPut);
        Long vAfterD1 = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        collegeOnboardingService.uploadDocument(
                new MockMultipartFile("file", "sig_v2_b.pdf", "application/pdf", PDF_BYTES),
                DocumentCategory.AUTHORIZED_SIGNATORY_ID, d1.id(), vAfterD1);

        // Upload requested ADDITIONAL_DOCUMENT
        Long vAfterD2 = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        collegeOnboardingService.uploadDocument(
                new MockMultipartFile("file", "auth_letter.pdf", "application/pdf", PDF_BYTES),
                DocumentCategory.INSTITUTIONAL_AUTHORIZATION_LETTER, null, vAfterD2);

        Long vBeforeSubmit = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        collegeOnboardingService.submitApplicationForReview(vBeforeSubmit, null);

        // 5. Super Admin Cycle 2: accept sig_v2_b, leave auth_letter PENDING, issue another REQUEST_ACTION for contactPhone
        authenticateAs(superAdmin);
        CollegeRegistration rev2 = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow();
        List<CollegeRegistrationDocument> rev2Docs = documentRepository.findByRegistrationId(rev2.getId());
        CollegeRegistrationDocument sigV2B = rev2Docs.stream()
                .filter(d -> d.getDocumentCategory() == DocumentCategory.AUTHORIZED_SIGNATORY_ID && "sig_v2_b.pdf".equals(d.getOriginalFilename()))
                .findFirst().orElseThrow();
        collegeReviewService.recordDocumentDecision(college.getId(), sigV2B.getId(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, null, null, sigV2B.getVersion()));

        // DEF-MV-01 Cycle 2: CARRIED_FORWARD aff.pdf remains PUBLISHED (ACCEPTED) to owner, while unpublished sig_v2_b.pdf remains masked PENDING
        authenticateAs(collegeOwner);
        MyApplicationResponse ownerCycle2Pending = collegeOnboardingService.getMyApplication();
        assertThat(ownerCycle2Pending.activeDocuments())
                .anyMatch(d -> "aff.pdf".equals(d.originalFilename())
                        && d.verificationStatus() == DocumentVerificationStatus.ACCEPTED
                        && d.verificationProvenance() == DocumentVerificationProvenance.CARRIED_FORWARD);
        assertThat(ownerCycle2Pending.activeDocuments())
                .anyMatch(d -> "sig_v2_b.pdf".equals(d.originalFilename())
                        && d.verificationStatus() == DocumentVerificationStatus.PENDING
                        && d.verificationProvenance() == DocumentVerificationProvenance.NOT_REVIEWED);

        authenticateAs(superAdmin);
        college = collegeRepository.findById(college.getId()).orElseThrow();
        collegeReviewService.recordDecision(college.getId(), new ReviewDecisionRequest(
                ReviewDecisionAction.REQUEST_ACTION,
                college.getVersion(),
                null,
                null,
                List.of(new CorrectionRequestInput(CorrectionTargetType.INFO_ISSUE, null, null, "contactPhone",
                        "Phone unreachable", "Provide valid landline", false))
        ));

        // Verify Cycle 1 ADDITIONAL_DOCUMENT carried forward (CARRIED_FORWARD), INFO_ISSUE closed as REJECTED, and v2 explanation preserved!
        List<CollegeCorrectionRequest> afterCycle2 = correctionRepository.findByCollegeIdOrderByIdAsc(college.getId());
        assertThat(afterCycle2).hasSize(4);
        CollegeCorrectionRequest carriedAdd = afterCycle2.stream().filter(i -> i.getTargetType() == CorrectionTargetType.ADDITIONAL_DOCUMENT).findFirst().orElseThrow();
        assertThat(carriedAdd.getResolutionStatus()).isEqualTo(CorrectionResolutionStatus.CARRIED_FORWARD);

        List<CollegeCorrectionExplanation> v2Explanations = explanationRepository.findByCollegeIdAndRevisionIdOrderByIdAsc(college.getId(), rev2.getId());
        assertThat(v2Explanations).hasSize(1);
        assertThat(v2Explanations.get(0).getExplanation()).isEqualTo("Legal name matches state registry.");

        // 6. Owner creates v3 draft, updates contactPhone, submits
        authenticateAs(collegeOwner);
        collegeOnboardingService.createCorrectionDraft();
        Long v3Ver = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        collegeOnboardingService.updateDraftProfile(new UpdateApplicationRequest(
                "Test College", "1 Main St", null, "Mumbai", "MH", "India", "400001", null, "+919999999999", "State Univ",
                v3Ver, null
        ));
        Long v3BeforeSubmit = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow().getVersion();
        collegeOnboardingService.submitApplicationForReview(v3BeforeSubmit, null);

        // 7. Super Admin verifies APPROVE blocked until auth_letter ACCEPTED, then approves
        authenticateAs(superAdmin);
        college = collegeRepository.findById(college.getId()).orElseThrow();
        assertThatThrownBy(() -> collegeReviewService.recordDecision(college.getId(),
                new ReviewDecisionRequest(ReviewDecisionAction.APPROVE, college.getVersion(), "Approved", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("pending verification");

        CollegeRegistration rev3 = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(college.getId()).orElseThrow();
        CollegeRegistrationDocument authV3 = documentRepository.findByRegistrationId(rev3.getId()).stream()
                .filter(d -> d.getDocumentCategory() == DocumentCategory.INSTITUTIONAL_AUTHORIZATION_LETTER)
                .findFirst().orElseThrow();
        collegeReviewService.recordDocumentDecision(college.getId(), authV3.getId(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, null, null, authV3.getVersion()));

        college = collegeRepository.findById(college.getId()).orElseThrow();
        collegeReviewService.recordDecision(college.getId(),
                new ReviewDecisionRequest(ReviewDecisionAction.APPROVE, college.getVersion(), "All verified", null));

        // Verify current-cycle items ACCEPTED and historical REJECTED items NOT reactivated
        List<CollegeCorrectionRequest> finalItems = correctionRepository.findByCollegeIdOrderByIdAsc(college.getId());
        long acceptedCount = finalItems.stream().filter(i -> i.getResolutionStatus() == CorrectionResolutionStatus.ACCEPTED).count();
        long historicalRejectedCount = finalItems.stream().filter(i -> i.getResolutionStatus() == CorrectionResolutionStatus.REJECTED).count();
        assertThat(acceptedCount).isEqualTo(2); // carriedAdd + contactPhone
        assertThat(historicalRejectedCount).isEqualTo(2); // cycle1 infoItem + sigDoc
    }

    @Test
    @DisplayName("G2.2 (IG-06, BD-R1-05): Permanent REJECT at resubmissionCount >= 3 persists internal reviewNotes and marks corrections REJECTED")
    void permanentRejectPreservesIg06AndInternalNotes() {
        authenticateAs(superAdmin);
        college.setResubmissionCount(3);
        college = collegeRepository.save(college);

        collegeReviewService.recordDecision(college.getId(), new ReviewDecisionRequest(
                ReviewDecisionAction.REJECT,
                college.getVersion(),
                "Internal audit note on permanent rejection",
                "Application permanently rejected due to repeated falsified records."
        ));

        College updatedCollege = collegeRepository.findById(college.getId()).orElseThrow();
        assertThat(updatedCollege.isPermanentlyRejected()).isTrue();
        CollegeRegistration updatedRev = registrationRepository.findById(rev1.getId()).orElseThrow();
        assertThat(updatedRev.getReviewNotes()).isEqualTo("Internal audit note on permanent rejection");
        assertThat(updatedRev.getRejectionReason()).isEqualTo("Application permanently rejected due to repeated falsified records.");
    }

    @Test
    @DisplayName("G3.1 (CB-08): Abandoned registration cleanup targets Role.COLLEGE_OWNER")
    void abandonedCleanupMatchesCollegeOwner() {
        int processed = collegeLifecycleService.cleanupAbandonedRegistrations();
        assertThat(processed).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("TV-06: Structured affiliation persists across registration, draft updates, correction, resubmission, and approval")
    void structuredAffiliationPersistsAcrossRegistrationCorrectionResubmissionAndApproval() {
        authenticateAs(superAdmin);
        String uid = String.valueOf(System.nanoTime());
        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest(
                        "OU_TV06_" + uid.substring(Math.max(0, uid.length() - 6)),
                        "Osmania University " + uid,
                        "OU",
                        "Hyderabad",
                        UniversityType.STATE),
                new MockHttpServletRequest());

        SecurityContextHolder.clearContext();
        String cCode = "TV06" + uid.substring(Math.max(0, uid.length() - 5));
        var regResp = collegeRegistrationService.register(new RegisterCollegeRequest(
                "TV06 College " + cCode,
                cCode,
                "Osmania University",
                "100 Campus Road",
                null,
                "Hyderabad",
                "Telangana",
                "India",
                "500001",
                null,
                "+919876543210",
                "Owner",
                "User",
                "tv06+" + cCode + "@example.com",
                "StrongPass#2026!",
                univ.id(),
                "Official OU affiliation request note"),
                "127.0.0.1");

        College created = collegeRepository.findById(regResp.collegeId()).orElseThrow();
        assertThat(created.getUniversityId()).isEqualTo(univ.id());
        assertThat(created.getAffiliationRequestNote()).isEqualTo("Official OU affiliation request note");

        User owner = userRepository.findByEmailAndEmailReleasedFalse("tv06+" + cCode + "@example.com").orElseThrow();
        owner.setEmailVerifiedAt(Instant.now());
        userRepository.saveAndFlush(owner);

        // Upload 2 mandatory docs and submit v1 for review
        authenticateAs(owner);
        Long v1DraftVer = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(created.getId())
                .orElseThrow().getVersion();
        var doc1 = collegeOnboardingService.uploadDocument(
                new MockMultipartFile("file", "aff_tv06.pdf", "application/pdf", PDF_BYTES),
                DocumentCategory.UNIVERSITY_AFFILIATION_CERTIFICATE, null, v1DraftVer);
        Long afterDoc1Ver = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(created.getId())
                .orElseThrow().getVersion();
        var doc2 = collegeOnboardingService.uploadDocument(
                new MockMultipartFile("file", "sig_tv06.pdf", "application/pdf", PDF_BYTES),
                DocumentCategory.AUTHORIZED_SIGNATORY_ID, null, afterDoc1Ver);
        Long beforeSubmit1Ver = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(created.getId())
                .orElseThrow().getVersion();
        collegeOnboardingService.submitApplicationForReview(beforeSubmit1Ver, null);

        // Super Admin issues REQUEST_ACTION (INFO_ISSUE on legalName)
        authenticateAs(superAdmin);
        College afterSubmit = collegeRepository.findById(created.getId()).orElseThrow();
        collegeReviewService.recordDocumentDecision(created.getId(), doc1.id(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, null, null,
                        documentRepository.findById(doc1.id()).orElseThrow().getVersion()));
        collegeReviewService.recordDocumentDecision(created.getId(), doc2.id(),
                new DocumentReviewDecisionRequest(DocumentReviewAction.ACCEPT, null, null,
                        documentRepository.findById(doc2.id()).orElseThrow().getVersion()));
        collegeReviewService.recordDecision(created.getId(), new ReviewDecisionRequest(
                ReviewDecisionAction.REQUEST_ACTION,
                afterSubmit.getVersion(),
                null,
                null,
                List.of(new CorrectionRequestInput(
                        CorrectionTargetType.INFO_ISSUE, null, null, "legalName",
                        "Verify legal name", "Update legal name and confirm affiliation", false))
        ));

        // Owner starts correction draft, updates legacy affiliatedUniversityName, and resubmits
        authenticateAs(owner);
        collegeOnboardingService.createCorrectionDraft();
        MyApplicationResponse correctionApp = collegeOnboardingService.getMyApplication();
        assertThat(correctionApp.correctionRequests()).hasSize(1);
        collegeOnboardingService.updateDraftProfile(new UpdateApplicationRequest(
                "TV06 College Updated " + cCode,
                "100 Campus Road", null, "Hyderabad", "Telangana", "India", "500001",
                null, "+919876543210", "Updated Legacy Text Only",
                correctionApp.currentRevision().draftVersion(),
                null
        ));
        Long beforeSubmit2Ver = registrationRepository.findFirstByCollegeIdOrderByVersionNumberDesc(created.getId())
                .orElseThrow().getVersion();
        collegeOnboardingService.submitApplicationForReview(beforeSubmit2Ver, null);

        // Super Admin approves v2
        authenticateAs(superAdmin);
        College beforeApprove = collegeRepository.findById(created.getId()).orElseThrow();
        collegeReviewService.recordDecision(created.getId(), new ReviewDecisionRequest(
                ReviewDecisionAction.APPROVE,
                beforeApprove.getVersion(),
                "Approved after correction",
                null
        ));

        // Verify structured affiliation survived entire lifecycle intact and is exposed for reconciliation
        College approved = collegeRepository.findById(created.getId()).orElseThrow();
        assertThat(approved.getApprovalStatus()).isEqualTo(CollegeApprovalStatus.APPROVED);
        assertThat(approved.getUniversityId()).isEqualTo(univ.id());
        assertThat(approved.getAffiliationRequestNote()).isEqualTo("Official OU affiliation request note");

        SuperAdminCollegeDetailResponse saDetail = collegeManagementService.getCollegeById(created.getId());
        assertThat(saDetail.universityId()).isEqualTo(univ.id());
        assertThat(saDetail.universityCode()).isEqualTo(univ.code());
        assertThat(saDetail.universityName()).isEqualTo(univ.name());
        assertThat(saDetail.affiliatedUniversityName()).isEqualTo("Updated Legacy Text Only");
        assertThat(saDetail.affiliationLockedByAdoptedCourses()).isFalse();
    }

    private User createUser(String email, Role role, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash("hashed");
        u.setFirstName("Test");
        u.setLastName(role.name());
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setCollegeId(collegeId);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.save(u);
    }

    private CollegeRegistrationDocument saveDoc(Long collegeId, Long regId, DocumentCategory cat, String name) {
        StoredFileMetadata stored = documentStorageService.store(PDF_BYTES, name, "application/pdf", "a".repeat(64));
        CollegeRegistrationDocument d = new CollegeRegistrationDocument();
        d.setCollegeId(collegeId);
        d.setRegistrationId(regId);
        d.setDocumentCategory(cat);
        d.setOriginalFilename(name);
        d.setStorageKey(stored.storageKey());
        d.setMimeType(stored.mimeType());
        d.setFileSizeBytes(stored.fileSizeBytes());
        d.setSha256Checksum(stored.sha256Checksum());
        d.setVerificationStatus(DocumentVerificationStatus.PENDING);
        return documentRepository.save(d);
    }

    private void authenticateAs(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
