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
import java.time.LocalDate;

@Entity
@Table(name = "student_enrollments")
public class StudentEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "curriculum_id", nullable = false)
    private Long curriculumId;

    @Column(name = "academic_year_id", nullable = false)
    private Long academicYearId;

    @Column(name = "batch_id", nullable = false)
    private Long batchId;

    @Column(name = "section_id")
    private Long sectionId;

    @Column(name = "hall_ticket_number", length = 64)
    private String hallTicketNumber;

    @Column(name = "section_roll_number")
    private Integer sectionRollNumber;

    @Column(name = "admission_date")
    private LocalDate admissionDate;

    @Column(name = "starting_semester_number", nullable = false)
    private int startingSemesterNumber = 1;

    @Column(name = "current_semester_number", nullable = false)
    private int currentSemesterNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 20)
    private StudentLifecycleStatus lifecycleStatus = StudentLifecycleStatus.DRAFT;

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
        if (this.lifecycleStatus == null) {
            this.lifecycleStatus = StudentLifecycleStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public Long getCurriculumId() { return curriculumId; }
    public void setCurriculumId(Long curriculumId) { this.curriculumId = curriculumId; }
    public Long getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(Long academicYearId) { this.academicYearId = academicYearId; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getHallTicketNumber() { return hallTicketNumber; }
    public void setHallTicketNumber(String hallTicketNumber) { this.hallTicketNumber = hallTicketNumber; }
    public Integer getSectionRollNumber() { return sectionRollNumber; }
    public void setSectionRollNumber(Integer sectionRollNumber) { this.sectionRollNumber = sectionRollNumber; }
    public LocalDate getAdmissionDate() { return admissionDate; }
    public void setAdmissionDate(LocalDate admissionDate) { this.admissionDate = admissionDate; }
    public int getStartingSemesterNumber() { return startingSemesterNumber; }
    public void setStartingSemesterNumber(int startingSemesterNumber) { this.startingSemesterNumber = startingSemesterNumber; }
    public int getCurrentSemesterNumber() { return currentSemesterNumber; }
    public void setCurrentSemesterNumber(int currentSemesterNumber) { this.currentSemesterNumber = currentSemesterNumber; }
    public StudentLifecycleStatus getLifecycleStatus() { return lifecycleStatus; }
    public void setLifecycleStatus(StudentLifecycleStatus lifecycleStatus) { this.lifecycleStatus = lifecycleStatus; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
