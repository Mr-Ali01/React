-- ==============================================================================
-- Acadlytic Phase 05 Academic Structure Schema Foundation
-- Version: V13__academic_structure_schema.sql
-- Description:
--   - courses, curricula (with course identity snapshots & clone lineage),
--     semesters, subjects (reusable college catalog), elective_groups,
--     and curriculum_subjects (with generated effective_code & NULL-safe marks).
--   - Enforces tenant-safe composite FKs and ON DELETE RESTRICT throughout.
-- ==============================================================================

CREATE TABLE courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    degree_type VARCHAR(30) NOT NULL,
    duration_semesters INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_courses_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT uq_courses_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_courses_college_code UNIQUE (college_id, code),
    CONSTRAINT chk_courses_degree_type CHECK (degree_type IN ('UG', 'PG', 'DIPLOMA', 'CERTIFICATE')),
    CONSTRAINT chk_courses_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_courses_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_courses_college_status ON courses (college_id, status);

CREATE TABLE curricula (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    version_label VARCHAR(64) NOT NULL,
    snapshot_course_code VARCHAR(32) NOT NULL,
    snapshot_course_name VARCHAR(200) NOT NULL,
    snapshot_degree_type VARCHAR(30) NOT NULL,
    duration_semesters INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    cloned_from_curriculum_id BIGINT NULL,
    published_at TIMESTAMP NULL,
    archived_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_curricula_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_curricula_course_college FOREIGN KEY (course_id, college_id)
        REFERENCES courses (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_curricula_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_curricula_id_college_course UNIQUE (id, college_id, course_id),
    CONSTRAINT fk_curricula_cloned_from FOREIGN KEY (cloned_from_curriculum_id, college_id, course_id)
        REFERENCES curricula (id, college_id, course_id) ON DELETE RESTRICT,
    CONSTRAINT uq_curricula_course_version UNIQUE (course_id, version_number),
    CONSTRAINT chk_curricula_version_number CHECK (version_number >= 1),
    CONSTRAINT chk_curricula_snapshot_degree_type CHECK (snapshot_degree_type IN ('UG', 'PG', 'DIPLOMA', 'CERTIFICATE')),
    CONSTRAINT chk_curricula_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_curricula_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_curricula_college_course_status ON curricula (college_id, course_id, status);

CREATE TABLE semesters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_number INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_semesters_curriculum_college FOREIGN KEY (curriculum_id, college_id)
        REFERENCES curricula (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_semesters_id_college_curriculum UNIQUE (id, college_id, curriculum_id),
    CONSTRAINT uq_semesters_curriculum_number UNIQUE (curriculum_id, semester_number),
    CONSTRAINT chk_semesters_number CHECK (semester_number >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    default_unit_type VARCHAR(20) NOT NULL DEFAULT 'THEORY',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_subjects_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT uq_subjects_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_subjects_college_code UNIQUE (college_id, code),
    CONSTRAINT chk_subjects_unit_type CHECK (default_unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_subjects_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_subjects_college_status ON subjects (college_id, status);

CREATE TABLE elective_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    min_select_count INT NOT NULL DEFAULT 1,
    max_select_count INT NOT NULL DEFAULT 1,
    required_credits DECIMAL(5,2) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_eg_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT uq_eg_id_semester_owner UNIQUE (id, college_id, curriculum_id, semester_id),
    CONSTRAINT uq_eg_semester_code UNIQUE (semester_id, code),
    CONSTRAINT chk_eg_counts CHECK (min_select_count >= 1 AND max_select_count >= min_select_count),
    CONSTRAINT chk_eg_required_credits CHECK (required_credits >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE curriculum_subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    elective_group_id BIGINT NULL,
    assignment_code VARCHAR(32) NULL,
    snapshot_subject_code VARCHAR(32) NOT NULL,
    snapshot_subject_name VARCHAR(200) NOT NULL,
    effective_code VARCHAR(32) GENERATED ALWAYS AS (COALESCE(assignment_code, snapshot_subject_code)) STORED,
    unit_type VARCHAR(20) NOT NULL,
    requirement_type VARCHAR(20) NOT NULL,
    credits DECIMAL(4,2) NOT NULL,
    max_marks DECIMAL(6,2) NULL,
    passing_marks DECIMAL(6,2) NULL,
    display_order INT NOT NULL DEFAULT 1,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cs_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cs_subject_college FOREIGN KEY (subject_id, college_id)
        REFERENCES subjects (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cs_elective_group_owner FOREIGN KEY (elective_group_id, college_id, curriculum_id, semester_id)
        REFERENCES elective_groups (id, college_id, curriculum_id, semester_id) ON DELETE RESTRICT,
    CONSTRAINT uq_cs_semester_subject UNIQUE (semester_id, subject_id),
    CONSTRAINT uq_cs_semester_effective_code UNIQUE (semester_id, effective_code),
    CONSTRAINT chk_cs_unit_type CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_cs_requirement_type CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT')),
    CONSTRAINT chk_cs_credits CHECK (credits >= 0 AND (requirement_type <> 'NON_CREDIT' OR credits = 0)),
    CONSTRAINT chk_cs_elective_group_link CHECK (
        (requirement_type = 'ELECTIVE' AND elective_group_id IS NOT NULL)
        OR (requirement_type <> 'ELECTIVE' AND elective_group_id IS NULL)
    ),
    CONSTRAINT chk_cs_marks CHECK (
        (max_marks IS NULL AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NOT NULL AND passing_marks >= 0 AND passing_marks <= max_marks)
    ),
    CONSTRAINT chk_cs_display_order CHECK (display_order >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cs_curriculum_effective_code ON curriculum_subjects (curriculum_id, effective_code);
CREATE INDEX idx_cs_subject_id ON curriculum_subjects (subject_id);
