package com.acadlytic.modules.students.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "student_import_rows")
public class StudentImportRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "import_row_number", nullable = false)
    private int importRowNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload_json", nullable = false, columnDefinition = "json")
    private String rawPayloadJson;

    @Column(name = "normalized_hall_ticket", length = 64)
    private String normalizedHallTicket;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 20)
    private ImportRowValidationStatus validationStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 20)
    private ImportRowExecutionStatus executionStatus = ImportRowExecutionStatus.PENDING;

    @Column(name = "created_student_id")
    private Long createdStudentId;

    @Column(name = "created_enrollment_id")
    private Long createdEnrollmentId;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.executionStatus == null) {
            this.executionStatus = ImportRowExecutionStatus.PENDING;
        }
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public int getImportRowNumber() { return importRowNumber; }
    public void setImportRowNumber(int importRowNumber) { this.importRowNumber = importRowNumber; }
    public String getRawPayloadJson() { return rawPayloadJson; }
    public void setRawPayloadJson(String rawPayloadJson) { this.rawPayloadJson = rawPayloadJson; }
    public String getNormalizedHallTicket() { return normalizedHallTicket; }
    public void setNormalizedHallTicket(String normalizedHallTicket) {
        this.normalizedHallTicket = normalizedHallTicket;
    }
    public ImportRowValidationStatus getValidationStatus() { return validationStatus; }
    public void setValidationStatus(ImportRowValidationStatus validationStatus) {
        this.validationStatus = validationStatus;
    }
    public ImportRowExecutionStatus getExecutionStatus() { return executionStatus; }
    public void setExecutionStatus(ImportRowExecutionStatus executionStatus) {
        this.executionStatus = executionStatus;
    }
    public Long getCreatedStudentId() { return createdStudentId; }
    public void setCreatedStudentId(Long createdStudentId) { this.createdStudentId = createdStudentId; }
    public Long getCreatedEnrollmentId() { return createdEnrollmentId; }
    public void setCreatedEnrollmentId(Long createdEnrollmentId) { this.createdEnrollmentId = createdEnrollmentId; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
