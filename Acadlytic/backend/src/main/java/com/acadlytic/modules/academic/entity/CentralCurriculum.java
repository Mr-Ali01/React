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
@Table(name = "central_curricula")
public class CentralCurriculum {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id")
    private Long universityId;

    @Column(name = "central_course_id", nullable = false)
    private Long centralCourseId;

    @Column(name = "cloned_from_central_curriculum_id")
    private Long clonedFromCentralCurriculumId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "version_label", nullable = false, length = 64)
    private String versionLabel;

    @Column(name = "scheme_label", nullable = false, length = 64)
    private String schemeLabel;

    @Column(name = "academic_year_ref", length = 64)
    private String academicYearRef;

    @Column(name = "duration_semesters", nullable = false)
    private Integer durationSemesters;

    @Column(name = "syllabus_source_title", length = 255)
    private String syllabusSourceTitle;

    @Column(name = "syllabus_source_url", length = 512)
    private String syllabusSourceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private CentralTemplateVerificationStatus verificationStatus = CentralTemplateVerificationStatus.UNVERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CurriculumStatus status = CurriculumStatus.DRAFT;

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
    public Long getClonedFromCentralCurriculumId() { return clonedFromCentralCurriculumId; }
    public void setClonedFromCentralCurriculumId(Long clonedFromCentralCurriculumId) { this.clonedFromCentralCurriculumId = clonedFromCentralCurriculumId; }
    public Integer getVersionNumber() { return versionNumber; }
    public void setVersionNumber(Integer versionNumber) { this.versionNumber = versionNumber; }
    public String getVersionLabel() { return versionLabel; }
    public void setVersionLabel(String versionLabel) { this.versionLabel = versionLabel; }
    public String getSchemeLabel() { return schemeLabel; }
    public void setSchemeLabel(String schemeLabel) { this.schemeLabel = schemeLabel; }
    public String getAcademicYearRef() { return academicYearRef; }
    public void setAcademicYearRef(String academicYearRef) { this.academicYearRef = academicYearRef; }
    public Integer getDurationSemesters() { return durationSemesters; }
    public void setDurationSemesters(Integer durationSemesters) { this.durationSemesters = durationSemesters; }
    public String getSyllabusSourceTitle() { return syllabusSourceTitle; }
    public void setSyllabusSourceTitle(String syllabusSourceTitle) { this.syllabusSourceTitle = syllabusSourceTitle; }
    public String getSyllabusSourceUrl() { return syllabusSourceUrl; }
    public void setSyllabusSourceUrl(String syllabusSourceUrl) { this.syllabusSourceUrl = syllabusSourceUrl; }
    public CentralTemplateVerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(CentralTemplateVerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public CurriculumStatus getStatus() { return status; }
    public void setStatus(CurriculumStatus status) { this.status = status; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
