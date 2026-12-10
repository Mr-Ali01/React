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
@Table(name = "university_central_courses")
public class UniversityCentralCourse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id", nullable = false)
    private Long universityId;

    @Column(name = "central_course_id", nullable = false)
    private Long centralCourseId;

    @Column(name = "source_course_code", length = 32)
    private String sourceCourseCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AcademicRecordStatus status = AcademicRecordStatus.ACTIVE;

    @Column(name = "default_central_curriculum_id")
    private Long defaultCentralCurriculumId;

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
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUniversityId() { return universityId; }
    public void setUniversityId(Long universityId) { this.universityId = universityId; }
    public Long getCentralCourseId() { return centralCourseId; }
    public void setCentralCourseId(Long centralCourseId) { this.centralCourseId = centralCourseId; }
    public String getSourceCourseCode() { return sourceCourseCode; }
    public void setSourceCourseCode(String sourceCourseCode) { this.sourceCourseCode = sourceCourseCode; }
    public AcademicRecordStatus getStatus() { return status; }
    public void setStatus(AcademicRecordStatus status) { this.status = status; }
    public Long getDefaultCentralCurriculumId() { return defaultCentralCurriculumId; }
    public void setDefaultCentralCurriculumId(Long defaultCentralCurriculumId) { this.defaultCentralCurriculumId = defaultCentralCurriculumId; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
