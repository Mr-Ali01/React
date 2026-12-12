package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentIdSequence;
import com.acadlytic.modules.students.repository.StudentIdSequenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

/**
 * Atomic, collision-safe Student ID generator (BD-06-07, IG-06-09).
 * Uses stable (college_id, course_id, admission_academic_year_id) sequence keys
 * with an immutable collision-safe prefix and two-step MySQL LAST_INSERT_ID() increment.
 */
@Service
public class StudentIdGeneratorService {

    private static final int MAX_PREFIX_LENGTH = 40;

    private final StudentIdSequenceRepository sequenceRepository;
    private final JdbcTemplate jdbcTemplate;

    public StudentIdGeneratorService(
            StudentIdSequenceRepository sequenceRepository,
            JdbcTemplate jdbcTemplate) {
        this.sequenceRepository = sequenceRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Preserves an existing Student ID on subsequent Course enrollments,
     * or generates a new atomic ID on first final registration.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String ensureStudentCodeForFinalRegistration(
            Student student,
            Course course,
            AcademicYear admissionAcademicYear) {
        if (student.getStudentCode() != null && !student.getStudentCode().isBlank()) {
            return student.getStudentCode();
        }
        String generated = generateNextStudentCode(student.getCollegeId(), course, admissionAcademicYear);
        student.setStudentCode(generated);
        return generated;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String generateNextStudentCode(
            Long collegeId,
            Course course,
            AcademicYear admissionAcademicYear) {
        if (collegeId == null || course == null || admissionAcademicYear == null) {
            throw new AppException(
                    "STUDENT_ID_GENERATION_INVALID",
                    "College, course, and admission academic year are required for Student ID generation.",
                    HttpStatus.BAD_REQUEST);
        }

        Optional<StudentIdSequence> existing = sequenceRepository
                .findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                        collegeId, course.getId(), admissionAcademicYear.getId());

        String candidatePrefix = existing
                .map(StudentIdSequence::getIdPrefix)
                .orElseGet(() -> computeCollisionSafePrefix(collegeId, course, admissionAcademicYear));

        // Step 1: Concurrency-safe first-use initialization (no-op if row already exists)
        jdbcTemplate.update("""
                INSERT IGNORE INTO student_id_sequences
                    (college_id, course_id, admission_academic_year_id, id_prefix, last_sequence)
                VALUES (?, ?, ?, ?, 0)
                """,
                collegeId, course.getId(), admissionAcademicYear.getId(), candidatePrefix);

        // Step 2: Locking read (FOR UPDATE) to see latest committed row even under REPEATABLE_READ
        String authoritativePrefix = jdbcTemplate.queryForObject("""
                SELECT id_prefix FROM student_id_sequences
                WHERE college_id = ? AND course_id = ? AND admission_academic_year_id = ?
                FOR UPDATE
                """,
                String.class,
                collegeId, course.getId(), admissionAcademicYear.getId());

        if (authoritativePrefix == null || authoritativePrefix.isBlank()) {
            throw new AppException(
                    "STUDENT_ID_SEQUENCE_ERROR",
                    "Failed to initialize Student ID sequence.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        // Step 3: Atomic increment with InnoDB row lock and LAST_INSERT_ID capture
        int updated = jdbcTemplate.update("""
                UPDATE student_id_sequences
                SET last_sequence = LAST_INSERT_ID(last_sequence + 1),
                    updated_at = CURRENT_TIMESTAMP
                WHERE college_id = ? AND course_id = ? AND admission_academic_year_id = ?
                """,
                collegeId, course.getId(), admissionAcademicYear.getId());

        if (updated != 1) {
            throw new AppException(
                    "STUDENT_ID_SEQUENCE_ERROR",
                    "Failed to increment Student ID sequence.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        Long nextSeq = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (nextSeq == null || nextSeq < 1) {
            throw new AppException(
                    "STUDENT_ID_SEQUENCE_ERROR",
                    "Invalid sequence value returned during Student ID generation.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        return String.format("%s-%04d", authoritativePrefix, nextSeq);
    }

    private String computeCollisionSafePrefix(Long collegeId, Course course, AcademicYear academicYear) {
        String sanitizedCode = course.getCode() == null ? "COURSE"
                : course.getCode().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9-]+", "-");
        sanitizedCode = sanitizedCode.replaceAll("^-+|-+$", "");
        if (sanitizedCode.isEmpty()) {
            sanitizedCode = "COURSE";
        }
        String yearPart = String.valueOf(academicYear.getStartDate().getYear());
        String basePrefix = truncatePrefix(sanitizedCode, "-" + yearPart);

        if (!sequenceRepository.existsByCollegeIdAndIdPrefix(collegeId, basePrefix)) {
            return basePrefix;
        }

        String disambiguator = "-" + yearPart + "-C" + course.getId() + "Y" + academicYear.getId();
        String candidate = truncatePrefix(sanitizedCode, disambiguator);
        int attempt = 2;
        while (sequenceRepository.existsByCollegeIdAndIdPrefix(collegeId, candidate)) {
            disambiguator = "-" + yearPart + "-C" + course.getId() + "Y" + academicYear.getId() + "-" + attempt++;
            candidate = truncatePrefix(sanitizedCode, disambiguator);
        }
        return candidate;
    }

    private static String truncatePrefix(String codePart, String suffix) {
        int maxCodeLen = Math.max(1, MAX_PREFIX_LENGTH - suffix.length());
        String trimmedCode = codePart.length() > maxCodeLen ? codePart.substring(0, maxCodeLen) : codePart;
        return trimmedCode + suffix;
    }
}
