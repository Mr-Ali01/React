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
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "curriculum_subjects")
public class CurriculumSubject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "curriculum_id", nullable = false)
    private Long curriculumId;

    @Column(name = "semester_id", nullable = false)
    private Long semesterId;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "elective_group_id")
    private Long electiveGroupId;

    @Column(name = "assignment_code", length = 32)
    private String assignmentCode;

    @Column(name = "snapshot_subject_code", nullable = false, length = 32)
    private String snapshotSubjectCode;

    @Column(name = "snapshot_subject_name", nullable = false, length = 200)
    private String snapshotSubjectName;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "effective_code", nullable = false, length = 32, insertable = false, updatable = false)
    private String effectiveCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 20)
    private AcademicUnitType unitType;

    @Enumerated(EnumType.STRING)
    @Column(name = "requirement_type", nullable = false, length = 20)
    private CurriculumRequirementType requirementType;

    @Column(name = "credits", nullable = false, precision = 4, scale = 2)
    private BigDecimal credits;

    @Column(name = "max_marks", precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "passing_marks", precision = 6, scale = 2)
    private BigDecimal passingMarks;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 1;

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
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCollegeId() {
        return collegeId;
    }

    public void setCollegeId(Long collegeId) {
        this.collegeId = collegeId;
    }

    public Long getCurriculumId() {
        return curriculumId;
    }

    public void setCurriculumId(Long curriculumId) {
        this.curriculumId = curriculumId;
    }

    public Long getSemesterId() {
        return semesterId;
    }

    public void setSemesterId(Long semesterId) {
        this.semesterId = semesterId;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public Long getElectiveGroupId() {
        return electiveGroupId;
    }

    public void setElectiveGroupId(Long electiveGroupId) {
        this.electiveGroupId = electiveGroupId;
    }

    public String getAssignmentCode() {
        return assignmentCode;
    }

    public void setAssignmentCode(String assignmentCode) {
        this.assignmentCode = assignmentCode;
    }

    public String getSnapshotSubjectCode() {
        return snapshotSubjectCode;
    }

    public void setSnapshotSubjectCode(String snapshotSubjectCode) {
        this.snapshotSubjectCode = snapshotSubjectCode;
    }

    public String getSnapshotSubjectName() {
        return snapshotSubjectName;
    }

    public void setSnapshotSubjectName(String snapshotSubjectName) {
        this.snapshotSubjectName = snapshotSubjectName;
    }

    public String getEffectiveCode() {
        return effectiveCode;
    }

    public AcademicUnitType getUnitType() {
        return unitType;
    }

    public void setUnitType(AcademicUnitType unitType) {
        this.unitType = unitType;
    }

    public CurriculumRequirementType getRequirementType() {
        return requirementType;
    }

    public void setRequirementType(CurriculumRequirementType requirementType) {
        this.requirementType = requirementType;
    }

    public BigDecimal getCredits() {
        return credits;
    }

    public void setCredits(BigDecimal credits) {
        this.credits = credits;
    }

    public BigDecimal getMaxMarks() {
        return maxMarks;
    }

    public void setMaxMarks(BigDecimal maxMarks) {
        this.maxMarks = maxMarks;
    }

    public BigDecimal getPassingMarks() {
        return passingMarks;
    }

    public void setPassingMarks(BigDecimal passingMarks) {
        this.passingMarks = passingMarks;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
