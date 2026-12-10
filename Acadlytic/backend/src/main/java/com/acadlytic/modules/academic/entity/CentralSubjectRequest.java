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
@Table(name = "central_subject_requests")
public class CentralSubjectRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "originating_college_id", nullable = false)
    private Long originatingCollegeId;

    @Column(name = "originating_subject_id")
    private Long originatingSubjectId;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "normalized_code", nullable = false, length = 32)
    private String normalizedCode;

    @Column(name = "requested_code", nullable = false, length = 32)
    private String requestedCode;

    @Column(name = "normalized_name", nullable = false, length = 200)
    private String normalizedName;

    @Column(name = "requested_name", nullable = false, length = 200)
    private String requestedName;

    @Column(name = "context_key", nullable = false, length = 64)
    private String contextKey = "COMMON";

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 20)
    private AcademicUnitType unitType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CentralSubjectRequestStatus status = CentralSubjectRequestStatus.PENDING;

    @Column(name = "request_count", nullable = false)
    private Integer requestCount = 1;

    @Column(name = "last_requested_by_college_id")
    private Long lastRequestedByCollegeId;

    @Column(name = "last_requested_at", nullable = false)
    private Instant lastRequestedAt;

    @Column(name = "resolved_central_subject_id")
    private Long resolvedCentralSubjectId;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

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
        if (this.lastRequestedAt == null) this.lastRequestedAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOriginatingCollegeId() { return originatingCollegeId; }
    public void setOriginatingCollegeId(Long originatingCollegeId) { this.originatingCollegeId = originatingCollegeId; }
    public Long getOriginatingSubjectId() { return originatingSubjectId; }
    public void setOriginatingSubjectId(Long originatingSubjectId) { this.originatingSubjectId = originatingSubjectId; }
    public Long getRequestedByUserId() { return requestedByUserId; }
    public void setRequestedByUserId(Long requestedByUserId) { this.requestedByUserId = requestedByUserId; }
    public String getNormalizedCode() { return normalizedCode; }
    public void setNormalizedCode(String normalizedCode) { this.normalizedCode = normalizedCode; }
    public String getRequestedCode() { return requestedCode; }
    public void setRequestedCode(String requestedCode) { this.requestedCode = requestedCode; }
    public String getNormalizedName() { return normalizedName; }
    public void setNormalizedName(String normalizedName) { this.normalizedName = normalizedName; }
    public String getRequestedName() { return requestedName; }
    public void setRequestedName(String requestedName) { this.requestedName = requestedName; }
    public String getContextKey() { return contextKey; }
    public void setContextKey(String contextKey) { this.contextKey = contextKey; }
    public AcademicUnitType getUnitType() { return unitType; }
    public void setUnitType(AcademicUnitType unitType) { this.unitType = unitType; }
    public CentralSubjectRequestStatus getStatus() { return status; }
    public void setStatus(CentralSubjectRequestStatus status) { this.status = status; }
    public Integer getRequestCount() { return requestCount; }
    public void setRequestCount(Integer requestCount) { this.requestCount = requestCount; }
    public Long getLastRequestedByCollegeId() { return lastRequestedByCollegeId; }
    public void setLastRequestedByCollegeId(Long lastRequestedByCollegeId) { this.lastRequestedByCollegeId = lastRequestedByCollegeId; }
    public Instant getLastRequestedAt() { return lastRequestedAt; }
    public void setLastRequestedAt(Instant lastRequestedAt) { this.lastRequestedAt = lastRequestedAt; }
    public Long getResolvedCentralSubjectId() { return resolvedCentralSubjectId; }
    public void setResolvedCentralSubjectId(Long resolvedCentralSubjectId) { this.resolvedCentralSubjectId = resolvedCentralSubjectId; }
    public Long getReviewedByUserId() { return reviewedByUserId; }
    public void setReviewedByUserId(Long reviewedByUserId) { this.reviewedByUserId = reviewedByUserId; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
