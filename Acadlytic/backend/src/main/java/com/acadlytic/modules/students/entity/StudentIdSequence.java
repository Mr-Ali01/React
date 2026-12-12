package com.acadlytic.modules.students.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "student_id_sequences")
public class StudentIdSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "admission_academic_year_id", nullable = false)
    private Long admissionAcademicYearId;

    @Column(name = "id_prefix", nullable = false, length = 40)
    private String idPrefix;

    @Column(name = "last_sequence", nullable = false)
    private int lastSequence;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public Long getCollegeId() { return collegeId; }
    public Long getCourseId() { return courseId; }
    public Long getAdmissionAcademicYearId() { return admissionAcademicYearId; }
    public String getIdPrefix() { return idPrefix; }
    public int getLastSequence() { return lastSequence; }
}
