-- ==============================================================================
-- Acadlytic Phase 06 Student Records & Enrollment Schema Foundation
-- Version: V17__student_records_and_enrollment_schema.sql
-- Description:
--   - Establishes the complete 14-table Phase 06 schema:
--       academic_years, course_batches, batch_sections, mentors,
--       section_mentor_allocations, student_id_sequences, students,
--       student_documents, student_enrollments, student_semester_enrollments,
--       student_subject_allocations, student_lifecycle_events,
--       student_import_jobs, student_import_rows.
--   - Enforces tenant-safe composite foreign keys, ON DELETE RESTRICT,
--     single-current-academic-year uniqueness, College-wide Hall Ticket
--     uniqueness, immutable Student ID prefix uniqueness, and historical
--     Section/Roll/Subject snapshot preservation.
-- ==============================================================================

CREATE TABLE academic_years (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    current_year_college_id BIGINT GENERATED ALWAYS AS (CASE WHEN is_current = 1 THEN college_id ELSE NULL END) STORED,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    closed_at TIMESTAMP NULL,
    closed_by_user_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ay_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ay_closed_by FOREIGN KEY (closed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_ay_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_ay_college_code UNIQUE (college_id, code),
    CONSTRAINT uq_ay_current_college UNIQUE (current_year_college_id),
    CONSTRAINT chk_ay_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_ay_status CHECK (status IN ('ACTIVE', 'CLOSED')),
    CONSTRAINT chk_ay_closed_not_current CHECK (status <> 'CLOSED' OR is_current = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ay_college_status ON academic_years (college_id, status);

CREATE TABLE course_batches (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    academic_year_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    intake_capacity INT NOT NULL,
    section_required BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    closed_at TIMESTAMP NULL,
    closed_by_user_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cb_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cb_curriculum_owner FOREIGN KEY (curriculum_id, college_id, course_id)
        REFERENCES curricula (id, college_id, course_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cb_academic_year FOREIGN KEY (academic_year_id, college_id)
        REFERENCES academic_years (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cb_closed_by FOREIGN KEY (closed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_cb_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_cb_id_owner_scope UNIQUE (id, college_id, course_id, curriculum_id, academic_year_id),
    CONSTRAINT uq_cb_college_code UNIQUE (college_id, code),
    CONSTRAINT chk_cb_capacity CHECK (intake_capacity >= 1),
    CONSTRAINT chk_cb_status CHECK (status IN ('ACTIVE', 'CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cb_college_course_status ON course_batches (college_id, course_id, status);
CREATE INDEX idx_cb_college_curriculum ON course_batches (college_id, curriculum_id);
CREATE INDEX idx_cb_college_ay ON course_batches (college_id, academic_year_id);

CREATE TABLE batch_sections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    capacity INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_bs_batch_college FOREIGN KEY (batch_id, college_id)
        REFERENCES course_batches (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_bs_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_bs_id_college_batch UNIQUE (id, college_id, batch_id),
    CONSTRAINT uq_bs_batch_code UNIQUE (batch_id, code),
    CONSTRAINT chk_bs_capacity CHECK (capacity >= 1),
    CONSTRAINT chk_bs_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_bs_college_batch_status ON batch_sections (college_id, batch_id, status);

CREATE TABLE mentors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    staff_code VARCHAR(32) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NULL,
    phone VARCHAR(30) NULL,
    department VARCHAR(120) NULL,
    linked_user_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_mentors_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_mentors_linked_user FOREIGN KEY (linked_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_mentors_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_mentors_college_staff_code UNIQUE (college_id, staff_code),
    CONSTRAINT chk_mentors_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_mentors_college_status ON mentors (college_id, status);

CREATE TABLE section_mentor_allocations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    mentor_id BIGINT NOT NULL,
    roll_start INT NOT NULL,
    roll_end INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP NULL,
    assigned_by_user_id BIGINT NULL,
    closed_by_user_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sma_section_college FOREIGN KEY (section_id, college_id)
        REFERENCES batch_sections (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sma_mentor_college FOREIGN KEY (mentor_id, college_id)
        REFERENCES mentors (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sma_assigned_by FOREIGN KEY (assigned_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sma_closed_by FOREIGN KEY (closed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_sma_roll_range CHECK (roll_start >= 1 AND roll_end >= roll_start),
    CONSTRAINT chk_sma_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sma_section_status_range ON section_mentor_allocations (section_id, status, roll_start, roll_end);

CREATE TABLE student_id_sequences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    admission_academic_year_id BIGINT NOT NULL,
    id_prefix VARCHAR(40) NOT NULL,
    last_sequence INT UNSIGNED NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sis_course_college FOREIGN KEY (course_id, college_id)
        REFERENCES courses (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sis_ay_college FOREIGN KEY (admission_academic_year_id, college_id)
        REFERENCES academic_years (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_sis_scope UNIQUE (college_id, course_id, admission_academic_year_id),
    CONSTRAINT uq_sis_college_prefix UNIQUE (college_id, id_prefix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE students (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    student_code VARCHAR(64) NULL,
    full_name VARCHAR(200) NOT NULL,
    date_of_birth DATE NULL,
    gender VARCHAR(20) NULL,
    email VARCHAR(255) NULL,
    phone VARCHAR(30) NULL,
    guardian_name VARCHAR(150) NULL,
    guardian_phone VARCHAR(30) NULL,
    address_line VARCHAR(500) NULL,
    university_registration_number VARCHAR(64) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_students_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT uq_students_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_students_college_code UNIQUE (college_id, student_code),
    CONSTRAINT chk_students_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE')),
    CONSTRAINT chk_students_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE', 'OTHER', 'PREFER_NOT_TO_SAY')),
    CONSTRAINT chk_students_active_code CHECK (status = 'DRAFT' OR student_code IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_students_college_status_name ON students (college_id, status, full_name);

CREATE TABLE student_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    document_type VARCHAR(50) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    mime_type VARCHAR(120) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    sha256_checksum VARCHAR(64) NOT NULL,
    uploaded_by_user_id BIGINT NULL,
    deleted_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sdoc_student_college FOREIGN KEY (student_id, college_id)
        REFERENCES students (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sdoc_uploaded_by FOREIGN KEY (uploaded_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_sdoc_size CHECK (file_size_bytes > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sdoc_student_active ON student_documents (college_id, student_id, deleted_at);

CREATE TABLE student_enrollments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    academic_year_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    section_id BIGINT NULL,
    hall_ticket_number VARCHAR(64) NULL,
    section_roll_number INT NULL,
    admission_date DATE NULL,
    starting_semester_number INT NOT NULL DEFAULT 1,
    current_semester_number INT NOT NULL DEFAULT 1,
    lifecycle_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_se_student_college FOREIGN KEY (student_id, college_id)
        REFERENCES students (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_se_batch_owner FOREIGN KEY (batch_id, college_id, course_id, curriculum_id, academic_year_id)
        REFERENCES course_batches (id, college_id, course_id, curriculum_id, academic_year_id) ON DELETE RESTRICT,
    CONSTRAINT fk_se_section_batch FOREIGN KEY (section_id, college_id, batch_id)
        REFERENCES batch_sections (id, college_id, batch_id) ON DELETE RESTRICT,
    CONSTRAINT uq_se_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_se_id_college_curriculum UNIQUE (id, college_id, curriculum_id),
    CONSTRAINT uq_se_college_hall_ticket UNIQUE (college_id, hall_ticket_number),
    CONSTRAINT uq_se_section_roll UNIQUE (section_id, section_roll_number),
    CONSTRAINT chk_se_semesters CHECK (starting_semester_number >= 1 AND current_semester_number >= starting_semester_number),
    CONSTRAINT chk_se_roll CHECK (section_roll_number IS NULL OR section_roll_number >= 1),
    CONSTRAINT chk_se_lifecycle CHECK (lifecycle_status IN ('DRAFT', 'ADMITTED', 'ACTIVE', 'ON_HOLD', 'DISCONTINUED', 'TRANSFERRED', 'COMPLETED')),
    CONSTRAINT chk_se_final_hall_ticket CHECK (lifecycle_status = 'DRAFT' OR hall_ticket_number IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_se_college_batch_status ON student_enrollments (college_id, batch_id, lifecycle_status);
CREATE INDEX idx_se_college_curriculum ON student_enrollments (college_id, curriculum_id);
CREATE INDEX idx_se_student ON student_enrollments (college_id, student_id);

CREATE TABLE student_semester_enrollments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    academic_year_id BIGINT NOT NULL,
    semester_number INT NOT NULL,
    section_id BIGINT NULL,
    section_code_snapshot VARCHAR(32) NULL,
    section_name_snapshot VARCHAR(150) NULL,
    section_roll_number INT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    elective_selection_status VARCHAR(30) NOT NULL DEFAULT 'NOT_REQUIRED',
    promoted_at TIMESTAMP NULL,
    promoted_by_user_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sse_enrollment_curriculum FOREIGN KEY (enrollment_id, college_id, curriculum_id)
        REFERENCES student_enrollments (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sse_semester_curriculum FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sse_ay_college FOREIGN KEY (academic_year_id, college_id)
        REFERENCES academic_years (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sse_section_college FOREIGN KEY (section_id, college_id)
        REFERENCES batch_sections (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sse_promoted_by FOREIGN KEY (promoted_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_sse_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_sse_enrollment_semester UNIQUE (enrollment_id, semester_number),
    CONSTRAINT chk_sse_semester_number CHECK (semester_number >= 1),
    CONSTRAINT chk_sse_status CHECK (status IN ('ACTIVE', 'PROMOTED', 'COMPLETED', 'WITHDRAWN')),
    CONSTRAINT chk_sse_elective_status CHECK (elective_selection_status IN ('NOT_REQUIRED', 'PENDING_SELECTION', 'COMPLETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sse_college_ay_status ON student_semester_enrollments (college_id, academic_year_id, status);

CREATE TABLE student_subject_allocations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    semester_enrollment_id BIGINT NOT NULL,
    curriculum_subject_id BIGINT NOT NULL,
    snapshot_subject_code VARCHAR(32) NOT NULL,
    snapshot_subject_name VARCHAR(200) NOT NULL,
    snapshot_unit_type VARCHAR(20) NOT NULL,
    snapshot_requirement_type VARCHAR(20) NOT NULL,
    snapshot_credits DECIMAL(4,2) NOT NULL,
    snapshot_max_marks DECIMAL(6,2) NULL,
    snapshot_passing_marks DECIMAL(6,2) NULL,
    allocation_source VARCHAR(30) NOT NULL DEFAULT 'AUTO_MANDATORY',
    status VARCHAR(20) NOT NULL DEFAULT 'ALLOCATED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ssa_sse_college FOREIGN KEY (semester_enrollment_id, college_id)
        REFERENCES student_semester_enrollments (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ssa_curriculum_subject FOREIGN KEY (curriculum_subject_id)
        REFERENCES curriculum_subjects (id) ON DELETE RESTRICT,
    CONSTRAINT uq_ssa_sse_cs UNIQUE (semester_enrollment_id, curriculum_subject_id),
    CONSTRAINT chk_ssa_source CHECK (allocation_source IN ('AUTO_MANDATORY', 'ELECTIVE_SELECTION', 'LATERAL_ADJUSTMENT')),
    CONSTRAINT chk_ssa_status CHECK (status IN ('ALLOCATED', 'DROPPED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE student_lifecycle_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    enrollment_id BIGINT NULL,
    event_type VARCHAR(50) NOT NULL,
    from_value VARCHAR(255) NULL,
    to_value VARCHAR(255) NULL,
    from_section_id BIGINT NULL,
    to_section_id BIGINT NULL,
    from_roll_number INT NULL,
    to_roll_number INT NULL,
    reason VARCHAR(500) NULL,
    actor_user_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sle_student_college FOREIGN KEY (student_id, college_id)
        REFERENCES students (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sle_enrollment_college FOREIGN KEY (enrollment_id, college_id)
        REFERENCES student_enrollments (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sle_from_section FOREIGN KEY (from_section_id, college_id)
        REFERENCES batch_sections (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sle_to_section FOREIGN KEY (to_section_id, college_id)
        REFERENCES batch_sections (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sle_actor_user FOREIGN KEY (actor_user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sle_student_created ON student_lifecycle_events (college_id, student_id, created_at);

CREATE TABLE student_import_jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    uploaded_by_user_id BIGINT NOT NULL,
    source_filename VARCHAR(255) NOT NULL,
    file_format VARCHAR(10) NOT NULL,
    file_sha256 VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PREVIEWED',
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    invalid_rows INT NOT NULL DEFAULT 0,
    succeeded_rows INT NOT NULL DEFAULT 0,
    failed_rows INT NOT NULL DEFAULT 0,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    expires_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sij_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sij_uploaded_by FOREIGN KEY (uploaded_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_sij_id_college UNIQUE (id, college_id),
    CONSTRAINT chk_sij_format CHECK (file_format IN ('XLSX', 'CSV')),
    CONSTRAINT chk_sij_status CHECK (status IN ('PREVIEWED', 'EXECUTING', 'COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED', 'EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sij_college_status_expires ON student_import_jobs (college_id, status, expires_at);

CREATE TABLE student_import_rows (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    import_row_number INT NOT NULL,
    raw_payload_json JSON NOT NULL,
    normalized_hall_ticket VARCHAR(64) NULL,
    validation_status VARCHAR(20) NOT NULL,
    execution_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_student_id BIGINT NULL,
    created_enrollment_id BIGINT NULL,
    error_code VARCHAR(64) NULL,
    error_message VARCHAR(500) NULL,
    executed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sir_job_college FOREIGN KEY (job_id, college_id)
        REFERENCES student_import_jobs (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sir_student_college FOREIGN KEY (created_student_id, college_id)
        REFERENCES students (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sir_enrollment_college FOREIGN KEY (created_enrollment_id, college_id)
        REFERENCES student_enrollments (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_sir_job_row UNIQUE (job_id, import_row_number),
    CONSTRAINT chk_sir_validation CHECK (validation_status IN ('VALID', 'INVALID')),
    CONSTRAINT chk_sir_execution CHECK (execution_status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'SKIPPED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sir_job_exec ON student_import_rows (job_id, validation_status, execution_status);
