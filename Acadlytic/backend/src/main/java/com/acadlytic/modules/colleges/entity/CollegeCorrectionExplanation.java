package com.acadlytic.modules.colleges.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Revision-bound applicant clarification explanation for a structured correction request (IG-R1-03).
 * Preserves historical explanations per (correction_request_id, revision_id) across repeated cycles.
 */
@Entity
@Table(
    name = "college_correction_explanations",
    uniqueConstraints = @UniqueConstraint(name = "uk_cce_req_rev", columnNames = {"correction_request_id", "revision_id"})
)
public class CollegeCorrectionExplanation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "correction_request_id", nullable = false)
    private Long correctionRequestId;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "revision_id", nullable = false)
    private Long revisionId;

    @Column(nullable = false, length = 1000)
    private String explanation;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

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
    public Long getCorrectionRequestId() { return correctionRequestId; }
    public void setCorrectionRequestId(Long correctionRequestId) { this.correctionRequestId = correctionRequestId; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getRevisionId() { return revisionId; }
    public void setRevisionId(Long revisionId) { this.revisionId = revisionId; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public Long getCreatedByUserId() { return createdByUserId; }
    public void setCreatedByUserId(Long createdByUserId) { this.createdByUserId = createdByUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
