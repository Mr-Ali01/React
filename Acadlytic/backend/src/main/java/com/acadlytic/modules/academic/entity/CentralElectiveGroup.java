package com.acadlytic.modules.academic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "central_elective_groups")
public class CentralElectiveGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id", nullable = false)
    private Long universityId;

    @Column(name = "central_curriculum_id", nullable = false)
    private Long centralCurriculumId;

    @Column(name = "central_semester_id", nullable = false)
    private Long centralSemesterId;

    @Column(name = "code", nullable = false, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "min_select_count", nullable = false)
    private Integer minSelectCount = 1;

    @Column(name = "max_select_count", nullable = false)
    private Integer maxSelectCount = 1;

    @Column(name = "required_credits", nullable = false, precision = 5, scale = 2)
    private BigDecimal requiredCredits;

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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getMinSelectCount() { return minSelectCount; }
    public void setMinSelectCount(Integer minSelectCount) { this.minSelectCount = minSelectCount; }
    public Integer getMaxSelectCount() { return maxSelectCount; }
    public void setMaxSelectCount(Integer maxSelectCount) { this.maxSelectCount = maxSelectCount; }
    public BigDecimal getRequiredCredits() { return requiredCredits; }
    public void setRequiredCredits(BigDecimal requiredCredits) { this.requiredCredits = requiredCredits; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
