package com.acadlytic.modules.academic.service;

/**
 * Boundary port for checking whether a PUBLISHED college curriculum has
 * downstream operational usage (e.g., student enrollments or exam results).
 *
 * <p>Future Student Enrollment and Result Processing modules MUST implement
 * or wire this port to return {@code true} before creating dependent records
 * referencing a published {@code curriculum_id}, preventing in-use reopening.
 */
public interface CurriculumUsageCheckPort {

    boolean hasOperationalUsage(Long collegeId, Long curriculumId);
}
