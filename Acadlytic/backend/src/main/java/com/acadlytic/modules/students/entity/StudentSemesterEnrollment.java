package com.acadlytic.modules.students.entity;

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
@Table(name = "student_semester_enrollments")
public class StudentSemesterEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "curriculum_id", nullable = false)
    private Long curriculumId;

    @Column(name = "semester_id", nullable = false)
    private Long semesterId;

    @Column(name = "academic_year_id", nullable = false)
    private Long academicYearId;

    @Column(name = "semester_number", nullable = false)
    private int semesterNumber;

    @Column(name = "section_id")
    private Long sectionId;

    @Column(name = "section_code_snapshot", length = 32)
    private String sectionCodeSnapshot;

    @Column(name = "section_name_snapshot", length = 150)
    private String sectionNameSnapshot;

    @Column(name = "section_roll_number")
    private Integer sectionRollNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SemesterEnrollmentStatus status = SemesterEnrollmentStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "elective_selection_status", nullable = false, length = 30)
    private ElectiveSelectionStatus electiveSelectionStatus = ElectiveSelectionStatus.NOT_REQUIRED;

    @Column(name = "promoted_at")
    private Instant promotedAt;

    @Column(name = "promoted_by_user_id")
    private Long promotedByUserId;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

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
        if (this.status == null) {
            this.status = SemesterEnrollmentStatus.ACTIVE;
        }
        if (this.electiveSelectionStatus == null) {
            this.electiveSelectionStatus = ElectiveSelectionStatus.NOT_REQUIRED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }
    public Long getCurriculumId() { return curriculumId; }
    public void setCurriculumId(Long curriculumId) { this.curriculumId = curriculumId; }
    public Long getSemesterId() { return semesterId; }
    public void setSemesterId(Long semesterId) { this.semesterId = semesterId; }
    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }
    public int getSemesterNumber() { return semesterNumber; }
    public void setSemesterNumber(int semesterNumber) { this.semesterNumber = semesterNumber; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getSectionCodeSnapshot() { return sectionCodeSnapshot; }
    public void setSectionCodeSnapshot(String sectionCodeSnapshot) { this.sectionCodeSnapshot = sectionCodeSnapshot; }
    public String getSectionNameSnapshot() { return sectionNameSnapshot; }
    public void setSectionNameSnapshot(String sectionNameSnapshot) { this.sectionNameSnapshot = sectionNameSnapshot; }
    public Integer getSectionRollNumber() { return sectionRollNumber; }
    public void setSectionRollNumber(Integer sectionRollNumber) { this.sectionRollNumber = sectionRollNumber; }
    public SemesterEnrollmentStatus getStatus() { return status; }
    public void setStatus(SemesterEnrollmentStatus status) { this.status = status; }
    public ElectiveSelectionStatus getElectiveSelectionStatus() { return electiveSelectionStatus; }
    public void setElectiveSelectionStatus(ElectiveSelectionStatus electiveSelectionStatus) {
        this.electiveSelectionStatus = electiveSelectionStatus;
    }
    public Instant getPromotedAt() { return promotedAt; }
    public void setPromotedAt(Instant promotedAt) { this.promotedAt = promotedAt; }
    public Long getPromotedByUserId() { return promotedByUserId; }
    public void setPromotedByUserId(Long promotedByUserId) { this.promotedByUserId = promotedByUserId; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
