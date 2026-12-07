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
@Table(name = "central_curriculum_subjects")
public class CentralCurriculumSubject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id", nullable = false)
    private Long universityId;

    @Column(name = "central_curriculum_id", nullable = false)
    private Long centralCurriculumId;

    @Column(name = "central_semester_id", nullable = false)
    private Long centralSemesterId;

    @Column(name = "central_subject_id", nullable = false)
    private Long centralSubjectId;

    @Column(name = "central_elective_group_id")
    private Long centralElectiveGroupId;

    @Column(name = "official_assignment_code", length = 32)
    private String officialAssignmentCode;

    @Column(name = "official_subject_code", nullable = false, length = 32)
    private String officialSubjectCode;

    @Column(name = "official_subject_name", nullable = false, length = 200)
    private String officialSubjectName;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "effective_code", nullable = false, length = 32, insertable = false, updatable = false)
    private String effectiveCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 20)
    private AcademicUnitType unitType;

    @Enumerated(EnumType.STRING)
    @Column(name = "requirement_type", nullable = false, length = 20)
    private CurriculumRequirementType requirementType;

    @Column(name = "is_mandatory_official", nullable = false)
    private Boolean isMandatoryOfficial = true;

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
    public Long getCentralCurriculumId() { return centralCurriculumId; }
    public void setCentralCurriculumId(Long centralCurriculumId) { this.centralCurriculumId = centralCurriculumId; }
    public Long getCentralSemesterId() { return centralSemesterId; }
    public void setCentralSemesterId(Long centralSemesterId) { this.centralSemesterId = centralSemesterId; }
    public Long getCentralSubjectId() { return centralSubjectId; }
    public void setCentralSubjectId(Long centralSubjectId) { this.centralSubjectId = centralSubjectId; }
    public Long getCentralElectiveGroupId() { return centralElectiveGroupId; }
    public void setCentralElectiveGroupId(Long centralElectiveGroupId) { this.centralElectiveGroupId = centralElectiveGroupId; }
    public String getOfficialAssignmentCode() { return officialAssignmentCode; }
    public void setOfficialAssignmentCode(String officialAssignmentCode) { this.officialAssignmentCode = officialAssignmentCode; }
    public String getOfficialSubjectCode() { return officialSubjectCode; }
    public void setOfficialSubjectCode(String officialSubjectCode) { this.officialSubjectCode = officialSubjectCode; }
    public String getOfficialSubjectName() { return officialSubjectName; }
    public void setOfficialSubjectName(String officialSubjectName) { this.officialSubjectName = officialSubjectName; }
    public String getEffectiveCode() { return effectiveCode; }
    public AcademicUnitType getUnitType() { return unitType; }
    public void setUnitType(AcademicUnitType unitType) { this.unitType = unitType; }
    public CurriculumRequirementType getRequirementType() { return requirementType; }
    public void setRequirementType(CurriculumRequirementType requirementType) { this.requirementType = requirementType; }
    public Boolean getIsMandatoryOfficial() { return isMandatoryOfficial; }
    public void setIsMandatoryOfficial(Boolean isMandatoryOfficial) { this.isMandatoryOfficial = isMandatoryOfficial; }
    public BigDecimal getCredits() { return credits; }
    public void setCredits(BigDecimal credits) { this.credits = credits; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public void setMaxMarks(BigDecimal maxMarks) { this.maxMarks = maxMarks; }
    public BigDecimal getPassingMarks() { return passingMarks; }
    public void setPassingMarks(BigDecimal passingMarks) { this.passingMarks = passingMarks; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
