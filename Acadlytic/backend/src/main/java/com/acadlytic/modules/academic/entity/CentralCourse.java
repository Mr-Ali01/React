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
@Table(name = "central_courses")
public class CentralCourse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id", nullable = false)
    private Long universityId;

    @Column(name = "code", nullable = false, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "degree_type", nullable = false, length = 30)
    private CourseDegreeType degreeType;

    @Column(name = "course_family", nullable = false, length = 64)
    private String courseFamily;

    @Column(name = "variant_name", length = 200)
    private String variantName;

    @Enumerated(EnumType.STRING)
    @Column(name = "offering_scope", nullable = false, length = 30)
    private CentralCourseOfferingScope offeringScope = CentralCourseOfferingScope.AFFILIATED_COLLEGE;

    @Column(name = "duration_semesters", nullable = false)
    private Integer durationSemesters;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AcademicRecordStatus status = AcademicRecordStatus.ACTIVE;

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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CourseDegreeType getDegreeType() { return degreeType; }
    public void setDegreeType(CourseDegreeType degreeType) { this.degreeType = degreeType; }
    public String getCourseFamily() { return courseFamily; }
    public void setCourseFamily(String courseFamily) { this.courseFamily = courseFamily; }
    public String getVariantName() { return variantName; }
    public void setVariantName(String variantName) { this.variantName = variantName; }
    public CentralCourseOfferingScope getOfferingScope() { return offeringScope; }
    public void setOfferingScope(CentralCourseOfferingScope offeringScope) { this.offeringScope = offeringScope; }
    public Integer getDurationSemesters() { return durationSemesters; }
    public void setDurationSemesters(Integer durationSemesters) { this.durationSemesters = durationSemesters; }
    public AcademicRecordStatus getStatus() { return status; }
    public void setStatus(AcademicRecordStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
