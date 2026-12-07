package com.acadlytic.modules.academic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "academic_deviation_authorizations")
public class AcademicDeviationAuthorization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "curriculum_id", nullable = false)
    private Long curriculumId;

    @Column(name = "curriculum_subject_id")
    private Long curriculumSubjectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_field", nullable = false, length = 40)
    private DeviationTargetField targetField;

    @Column(name = "authorized_value", nullable = false, length = 100)
    private String authorizedValue;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "provenance_ref", nullable = false, length = 255)
    private String provenanceRef;

    @Column(name = "authorized_by_user_id", nullable = false)
    private Long authorizedByUserId;

    @Column(name = "authorized_at", nullable = false)
    private Instant authorizedAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DeviationAuthorizationStatus status = DeviationAuthorizationStatus.ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.authorizedAt == null) this.authorizedAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getCurriculumId() { return curriculumId; }
    public void setCurriculumId(Long curriculumId) { this.curriculumId = curriculumId; }
    public Long getCurriculumSubjectId() { return curriculumSubjectId; }
    public void setCurriculumSubjectId(Long curriculumSubjectId) { this.curriculumSubjectId = curriculumSubjectId; }
    public DeviationTargetField getTargetField() { return targetField; }
    public void setTargetField(DeviationTargetField targetField) { this.targetField = targetField; }
    public String getAuthorizedValue() { return authorizedValue; }
    public void setAuthorizedValue(String authorizedValue) { this.authorizedValue = authorizedValue; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getProvenanceRef() { return provenanceRef; }
    public void setProvenanceRef(String provenanceRef) { this.provenanceRef = provenanceRef; }
    public Long getAuthorizedByUserId() { return authorizedByUserId; }
    public void setAuthorizedByUserId(Long authorizedByUserId) { this.authorizedByUserId = authorizedByUserId; }
    public Instant getAuthorizedAt() { return authorizedAt; }
    public void setAuthorizedAt(Instant authorizedAt) { this.authorizedAt = authorizedAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
    public DeviationAuthorizationStatus getStatus() { return status; }
    public void setStatus(DeviationAuthorizationStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
