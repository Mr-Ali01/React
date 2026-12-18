-- Module 7.1. References only. No seed data or authoritative result records.

-- Enables tenant-qualified FKs without changing historical assignment rows.
ALTER TABLE curriculum_subjects ADD CONSTRAINT uq_cs_id_college UNIQUE (id, college_id);

CREATE TABLE result_authority (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    kind VARCHAR(20) NOT NULL,
    UNIQUE (college_id, code),
    CHECK (kind IN ('AFFILIATED', 'AUTONOMOUS', 'INDEPENDENT')),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_regulation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    authority_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    revision INT NOT NULL,
    name VARCHAR(200) NOT NULL,
    UNIQUE (college_id, authority_id, code, revision),
    UNIQUE (id, college_id, authority_id),
    FOREIGN KEY (authority_id, college_id) REFERENCES result_authority (id, college_id),
    CHECK (revision > 0),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_authority_scope (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    regulation_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    curriculum_id BIGINT NULL,
    batch_id BIGINT NULL,
    academic_year_id BIGINT NULL,
    valid_from DATE NOT NULL,
    valid_to DATE NULL,
    supersedes_id BIGINT NULL,
    FOREIGN KEY (regulation_id, college_id) REFERENCES result_regulation (id, college_id),
    FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id),
    FOREIGN KEY (curriculum_id, college_id, course_id) REFERENCES curricula (id, college_id, course_id),
    FOREIGN KEY (batch_id, college_id) REFERENCES course_batches (id, college_id),
    FOREIGN KEY (academic_year_id, college_id) REFERENCES academic_years (id, college_id),
    FOREIGN KEY (supersedes_id, college_id) REFERENCES result_authority_scope (id, college_id),
    UNIQUE (supersedes_id),
    INDEX idx_res_scope_lookup (college_id, course_id, valid_from, valid_to),
    CHECK (valid_to IS NULL OR valid_to >= valid_from),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_exam_context (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    authority_scope_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    academic_year_id BIGINT NOT NULL,
    session_code VARCHAR(64) NOT NULL,
    kind VARCHAR(20) NOT NULL,
    exam_date DATE NOT NULL,
    FOREIGN KEY (authority_scope_id, college_id) REFERENCES result_authority_scope (id, college_id),
    FOREIGN KEY (batch_id, college_id) REFERENCES course_batches (id, college_id),
    FOREIGN KEY (semester_id, college_id, curriculum_id) REFERENCES semesters (id, college_id, curriculum_id),
    FOREIGN KEY (academic_year_id, college_id) REFERENCES academic_years (id, college_id),
    UNIQUE (college_id, batch_id, semester_id, academic_year_id, session_code, kind, exam_date),
    CHECK (kind IN ('REGULAR', 'SUPPLEMENTARY', 'BACKLOG', 'IMPROVEMENT')),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_external_identifier (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    authority_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    exam_context_id BIGINT NULL,
    namespace VARCHAR(64) NOT NULL,
    original_value VARCHAR(128) NOT NULL,
    normalized_value VARCHAR(128) COLLATE utf8mb4_0900_bin NOT NULL,
    historical_alias BOOLEAN NOT NULL,
    valid_from DATE NOT NULL,
    valid_to DATE NULL,
    supersedes_id BIGINT NULL,
    FOREIGN KEY (authority_id, college_id) REFERENCES result_authority (id, college_id),
    FOREIGN KEY (enrollment_id, college_id) REFERENCES student_enrollments (id, college_id),
    FOREIGN KEY (exam_context_id, college_id) REFERENCES result_exam_context (id, college_id),
    FOREIGN KEY (supersedes_id, college_id) REFERENCES result_external_identifier (id, college_id),
    UNIQUE (supersedes_id),
    INDEX idx_res_identifier_lookup (college_id, authority_id, namespace, normalized_value, valid_from, valid_to),
    CHECK (valid_to IS NULL OR valid_to >= valid_from),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_subject_equivalence (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    authority_scope_id BIGINT NOT NULL,
    source_assignment_id BIGINT NOT NULL,
    target_assignment_id BIGINT NOT NULL,
    valid_from DATE NOT NULL,
    valid_to DATE NULL,
    FOREIGN KEY (authority_scope_id, college_id) REFERENCES result_authority_scope (id, college_id),
    FOREIGN KEY (source_assignment_id, college_id) REFERENCES curriculum_subjects (id, college_id),
    FOREIGN KEY (target_assignment_id, college_id) REFERENCES curriculum_subjects (id, college_id),
    INDEX idx_res_equivalence_lookup (college_id, authority_scope_id, source_assignment_id, valid_from, valid_to),
    CHECK (source_assignment_id <> target_assignment_id),
    CHECK (valid_to IS NULL OR valid_to >= valid_from),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE result_publication_release (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    evidence VARCHAR(500) NOT NULL,
    exam_context_id BIGINT NOT NULL,
    previous_release_id BIGINT NULL,
    release_code VARCHAR(64) NOT NULL,
    published_on DATE NOT NULL,
    coverage_kind VARCHAR(10) NOT NULL,
    declared_coverage VARCHAR(1000) NOT NULL,
    UNIQUE (college_id, exam_context_id, release_code),
    UNIQUE (id, college_id, exam_context_id),
    FOREIGN KEY (exam_context_id, college_id) REFERENCES result_exam_context (id, college_id),
    FOREIGN KEY (previous_release_id, college_id, exam_context_id)
        REFERENCES result_publication_release (id, college_id, exam_context_id),
    CHECK (coverage_kind IN ('PARTIAL', 'FULL')),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
