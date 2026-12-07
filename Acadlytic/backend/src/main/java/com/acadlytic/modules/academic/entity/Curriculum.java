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
@Table(name = "curricula")
public class Curriculum {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "version_label", nullable = false, length = 64)
    private String versionLabel;

    @Column(name = "snapshot_course_code", nullable = false, length = 32)
    private String snapshotCourseCode;

    @Column(name = "snapshot_course_name", nullable = false, length = 200)
    private String snapshotCourseName;

    @Enumerated(EnumType.STRING)
    @Column(name = "snapshot_degree_type", nullable = false, length = 30)
    private CourseDegreeType snapshotDegreeType;

    @Column(name = "duration_semesters", nullable = false)
    private Integer durationSemesters;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CurriculumStatus status = CurriculumStatus.DRAFT;

    @Column(name = "cloned_from_curriculum_id")
    private Long clonedFromCurriculumId;

    @Column(name = "source_central_curriculum_id")
    private Long sourceCentralCurriculumId;

    @Column(name = "source_scheme_label", length = 64)
    private String sourceSchemeLabel;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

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

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public Integer getVersionNumber() {
        return versionNumber;
    }

    public void setVersionNumber(Integer versionNumber) {
        this.versionNumber = versionNumber;
    }

    public String getVersionLabel() {
        return versionLabel;
    }

    public void setVersionLabel(String versionLabel) {
        this.versionLabel = versionLabel;
    }

    public String getSnapshotCourseCode() {
        return snapshotCourseCode;
    }

    public void setSnapshotCourseCode(String snapshotCourseCode) {
        this.snapshotCourseCode = snapshotCourseCode;
    }

    public String getSnapshotCourseName() {
        return snapshotCourseName;
    }

    public void setSnapshotCourseName(String snapshotCourseName) {
        this.snapshotCourseName = snapshotCourseName;
    }

    public CourseDegreeType getSnapshotDegreeType() {
        return snapshotDegreeType;
    }

    public void setSnapshotDegreeType(CourseDegreeType snapshotDegreeType) {
        this.snapshotDegreeType = snapshotDegreeType;
    }

    public Integer getDurationSemesters() {
        return durationSemesters;
    }

    public void setDurationSemesters(Integer durationSemesters) {
        this.durationSemesters = durationSemesters;
    }

    public CurriculumStatus getStatus() {
        return status;
    }

    public void setStatus(CurriculumStatus status) {
        this.status = status;
    }

    public Long getClonedFromCurriculumId() {
        return clonedFromCurriculumId;
    }

    public void setClonedFromCurriculumId(Long clonedFromCurriculumId) {
        this.clonedFromCurriculumId = clonedFromCurriculumId;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(Instant archivedAt) {
        this.archivedAt = archivedAt;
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

    public Long getSourceCentralCurriculumId() { return sourceCentralCurriculumId; }
    public void setSourceCentralCurriculumId(Long sourceCentralCurriculumId) { this.sourceCentralCurriculumId = sourceCentralCurriculumId; }
    public String getSourceSchemeLabel() { return sourceSchemeLabel; }
    public void setSourceSchemeLabel(String sourceSchemeLabel) { this.sourceSchemeLabel = sourceSchemeLabel; }
}
