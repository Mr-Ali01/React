package com.acadlytic.modules.students.entity;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "student_subject_allocations")
public class StudentSubjectAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "semester_enrollment_id", nullable = false)
    private Long semesterEnrollmentId;

    @Column(name = "curriculum_subject_id", nullable = false)
    private Long curriculumSubjectId;

    @Column(name = "snapshot_subject_code", nullable = false, length = 32)
    private String snapshotSubjectCode;

    @Column(name = "snapshot_subject_name", nullable = false, length = 200)
    private String snapshotSubjectName;

    @Enumerated(EnumType.STRING)
    @Column(name = "snapshot_unit_type", nullable = false, length = 20)
    private AcademicUnitType snapshotUnitType;

    @Enumerated(EnumType.STRING)
    @Column(name = "snapshot_requirement_type", nullable = false, length = 20)
    private CurriculumRequirementType snapshotRequirementType;

    @Column(name = "snapshot_credits", nullable = false, precision = 4, scale = 2)
    private BigDecimal snapshotCredits;

    @Column(name = "snapshot_max_marks", precision = 6, scale = 2)
    private BigDecimal snapshotMaxMarks;

    @Column(name = "snapshot_passing_marks", precision = 6, scale = 2)
    private BigDecimal snapshotPassingMarks;

    @Enumerated(EnumType.STRING)
    @Column(name = "allocation_source", nullable = false, length = 30)
    private SubjectAllocationSource allocationSource = SubjectAllocationSource.AUTO_MANDATORY;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubjectAllocationStatus status = SubjectAllocationStatus.ALLOCATED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.allocationSource == null) {
            this.allocationSource = SubjectAllocationSource.AUTO_MANDATORY;
        }
        if (this.status == null) {
            this.status = SubjectAllocationStatus.ALLOCATED;
        }
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getSemesterEnrollmentId() { return semesterEnrollmentId; }
    public void setSemesterEnrollmentId(Long semesterEnrollmentId) { this.semesterEnrollmentId = semesterEnrollmentId; }
    public Long getCurriculumSubjectId() { return curriculumSubjectId; }
    public void setCurriculumSubjectId(Long curriculumSubjectId) { this.curriculumSubjectId = curriculumSubjectId; }
    public String getSnapshotSubjectCode() { return snapshotSubjectCode; }
    public void setSnapshotSubjectCode(String snapshotSubjectCode) { this.snapshotSubjectCode = snapshotSubjectCode; }
    public String getSnapshotSubjectName() { return snapshotSubjectName; }
    public void setSnapshotSubjectName(String snapshotSubjectName) { this.snapshotSubjectName = snapshotSubjectName; }
    public AcademicUnitType getSnapshotUnitType() { return snapshotUnitType; }
    public void setSnapshotUnitType(AcademicUnitType snapshotUnitType) { this.snapshotUnitType = snapshotUnitType; }
    public CurriculumRequirementType getSnapshotRequirementType() { return snapshotRequirementType; }
    public void setSnapshotRequirementType(CurriculumRequirementType snapshotRequirementType) {
        this.snapshotRequirementType = snapshotRequirementType;
    }
    public BigDecimal getSnapshotCredits() { return snapshotCredits; }
    public void setSnapshotCredits(BigDecimal snapshotCredits) { this.snapshotCredits = snapshotCredits; }
    public BigDecimal getSnapshotMaxMarks() { return snapshotMaxMarks; }
    public void setSnapshotMaxMarks(BigDecimal snapshotMaxMarks) { this.snapshotMaxMarks = snapshotMaxMarks; }
    public BigDecimal getSnapshotPassingMarks() { return snapshotPassingMarks; }
    public void setSnapshotPassingMarks(BigDecimal snapshotPassingMarks) { this.snapshotPassingMarks = snapshotPassingMarks; }
    public SubjectAllocationSource getAllocationSource() { return allocationSource; }
    public void setAllocationSource(SubjectAllocationSource allocationSource) { this.allocationSource = allocationSource; }
    public SubjectAllocationStatus getStatus() { return status; }
    public void setStatus(SubjectAllocationStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
