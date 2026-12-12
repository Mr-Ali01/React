package com.acadlytic.modules.students.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "student_lifecycle_events")
public class StudentLifecycleEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "enrollment_id")
    private Long enrollmentId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "from_value", length = 255)
    private String fromValue;

    @Column(name = "to_value", length = 255)
    private String toValue;

    @Column(name = "from_section_id")
    private Long fromSectionId;

    @Column(name = "to_section_id")
    private Long toSectionId;

    @Column(name = "from_roll_number")
    private Integer fromRollNumber;

    @Column(name = "to_roll_number")
    private Integer toRollNumber;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Long getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getFromValue() { return fromValue; }
    public void setFromValue(String fromValue) { this.fromValue = fromValue; }
    public String getToValue() { return toValue; }
    public void setToValue(String toValue) { this.toValue = toValue; }
    public Long getFromSectionId() { return fromSectionId; }
    public void setFromSectionId(Long fromSectionId) { this.fromSectionId = fromSectionId; }
    public Long getToSectionId() { return toSectionId; }
    public void setToSectionId(Long toSectionId) { this.toSectionId = toSectionId; }
    public Integer getFromRollNumber() { return fromRollNumber; }
    public void setFromRollNumber(Integer fromRollNumber) { this.fromRollNumber = fromRollNumber; }
    public Integer getToRollNumber() { return toRollNumber; }
    public void setToRollNumber(Integer toRollNumber) { this.toRollNumber = toRollNumber; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }
    public Instant getCreatedAt() { return createdAt; }
}
