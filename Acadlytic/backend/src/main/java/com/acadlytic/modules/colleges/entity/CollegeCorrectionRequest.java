package com.acadlytic.modules.colleges.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "college_correction_requests")
public class CollegeCorrectionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "source_registration_id", nullable = false)
    private Long sourceRegistrationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 40)
    private CorrectionTargetType targetType;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_document_category", length = 60)
    private DocumentCategory targetDocumentCategory;

    @Column(name = "target_document_id")
    private Long targetDocumentId;

    @Column(name = "target_section_or_field", length = 80)
    private String targetSectionOrField;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false, length = 1000)
    private String instructions;

    @Column(name = "clarification_allowed", nullable = false)
    private boolean clarificationAllowed;

    @Column(name = "applicant_explanation", length = 1000)
    private String applicantExplanation;

    @Column(name = "addressed_in_revision_id")
    private Long addressedInRevisionId;

    @Column(name = "resolved_in_revision_id")
    private Long resolvedInRevisionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_status", nullable = false, length = 30)
    private CorrectionResolutionStatus resolutionStatus = CorrectionResolutionStatus.OPEN;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getSourceRegistrationId() { return sourceRegistrationId; }
    public void setSourceRegistrationId(Long sourceRegistrationId) { this.sourceRegistrationId = sourceRegistrationId; }
    public CorrectionTargetType getTargetType() { return targetType; }
    public void setTargetType(CorrectionTargetType targetType) { this.targetType = targetType; }
    public DocumentCategory getTargetDocumentCategory() { return targetDocumentCategory; }
    public void setTargetDocumentCategory(DocumentCategory targetDocumentCategory) { this.targetDocumentCategory = targetDocumentCategory; }
    public Long getTargetDocumentId() { return targetDocumentId; }
    public void setTargetDocumentId(Long targetDocumentId) { this.targetDocumentId = targetDocumentId; }
    public String getTargetSectionOrField() { return targetSectionOrField; }
    public void setTargetSectionOrField(String targetSectionOrField) { this.targetSectionOrField = targetSectionOrField; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public boolean isClarificationAllowed() { return clarificationAllowed; }
    public void setClarificationAllowed(boolean clarificationAllowed) { this.clarificationAllowed = clarificationAllowed; }
    public String getApplicantExplanation() { return applicantExplanation; }
    public void setApplicantExplanation(String applicantExplanation) { this.applicantExplanation = applicantExplanation; }
    public Long getAddressedInRevisionId() { return addressedInRevisionId; }
    public void setAddressedInRevisionId(Long addressedInRevisionId) { this.addressedInRevisionId = addressedInRevisionId; }
    public Long getResolvedInRevisionId() { return resolvedInRevisionId; }
    public void setResolvedInRevisionId(Long resolvedInRevisionId) { this.resolvedInRevisionId = resolvedInRevisionId; }
    public CorrectionResolutionStatus getResolutionStatus() { return resolutionStatus; }
    public void setResolutionStatus(CorrectionResolutionStatus resolutionStatus) { this.resolutionStatus = resolutionStatus; }
    public Long getCreatedByUserId() { return createdByUserId; }
    public void setCreatedByUserId(Long createdByUserId) { this.createdByUserId = createdByUserId; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
