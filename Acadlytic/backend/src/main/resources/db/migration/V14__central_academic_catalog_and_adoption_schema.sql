-- ==============================================================================
-- Acadlytic Phase 05 Refinement — Central Academic Catalog & Adoption Schema
-- Version: V14__central_academic_catalog_and_adoption_schema.sql
-- Description:
--   - Introduces universities, central_courses, central_subjects,
--     central_curricula, central_semesters, central_elective_groups,
--     central_curriculum_subjects, and academic_deviation_authorizations.
--   - Extends colleges, courses, curricula, subjects, and curriculum_subjects
--     with nullable backward-compatible central/official references.
-- ==============================================================================

CREATE TABLE universities (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    short_name VARCHAR(64) NULL,
    location VARCHAR(200) NULL,
    university_type VARCHAR(30) NOT NULL DEFAULT 'STATE',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_universities_code UNIQUE (code),
    CONSTRAINT chk_universities_type CHECK (university_type IN ('STATE', 'CENTRAL', 'DEEMED', 'PRIVATE', 'AUTONOMOUS', 'OTHER')),
    CONSTRAINT chk_universities_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_universities_status ON universities (status);

ALTER TABLE colleges
    ADD COLUMN university_id BIGINT NULL,
    ADD COLUMN affiliation_reconciled_at TIMESTAMP NULL,
    ADD COLUMN affiliation_reconciled_by BIGINT NULL,
    ADD COLUMN affiliation_request_note VARCHAR(255) NULL,
    ADD CONSTRAINT fk_colleges_university_id FOREIGN KEY (university_id) REFERENCES universities (id) ON DELETE RESTRICT;

CREATE INDEX idx_colleges_university_id ON colleges (university_id);

CREATE TABLE central_courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    degree_type VARCHAR(30) NOT NULL,
    course_family VARCHAR(64) NOT NULL,
    variant_name VARCHAR(200) NULL,
    offering_scope VARCHAR(30) NOT NULL DEFAULT 'AFFILIATED_COLLEGE',
    duration_semesters INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cc_university FOREIGN KEY (university_id) REFERENCES universities (id) ON DELETE RESTRICT,
    CONSTRAINT uq_cc_id_university UNIQUE (id, university_id),
    CONSTRAINT uq_cc_university_code UNIQUE (university_id, code),
    CONSTRAINT chk_cc_degree_type CHECK (degree_type IN ('UG', 'PG', 'DIPLOMA', 'CERTIFICATE')),
    CONSTRAINT chk_cc_offering_scope CHECK (offering_scope IN ('AFFILIATED_COLLEGE', 'CAMPUS_ONLY', 'AUTONOMOUS', 'ALL')),
    CONSTRAINT chk_cc_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_cc_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cc_univ_status_scope ON central_courses (university_id, status, offering_scope);

CREATE TABLE central_subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    official_code VARCHAR(32) NOT NULL,
    official_name VARCHAR(200) NOT NULL,
    context_key VARCHAR(64) NOT NULL,
    default_unit_type VARCHAR(20) NOT NULL DEFAULT 'THEORY',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_csubj_university FOREIGN KEY (university_id) REFERENCES universities (id) ON DELETE RESTRICT,
    CONSTRAINT uq_csubj_id_university UNIQUE (id, university_id),
    CONSTRAINT uq_csubj_univ_code_ctx UNIQUE (university_id, official_code, context_key),
    CONSTRAINT chk_csubj_unit_type CHECK (default_unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_csubj_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_csubj_univ_status ON central_subjects (university_id, status);

CREATE TABLE central_curricula (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    central_course_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    version_label VARCHAR(64) NOT NULL,
    scheme_label VARCHAR(64) NOT NULL,
    academic_year_ref VARCHAR(64) NULL,
    duration_semesters INT NOT NULL,
    syllabus_source_title VARCHAR(255) NULL,
    syllabus_source_url VARCHAR(512) NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    published_at TIMESTAMP NULL,
    archived_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ccurr_course_univ FOREIGN KEY (central_course_id, university_id)
        REFERENCES central_courses (id, university_id) ON DELETE RESTRICT,
    CONSTRAINT uq_ccurr_id_univ UNIQUE (id, university_id),
    CONSTRAINT uq_ccurr_course_version UNIQUE (central_course_id, version_number),
    CONSTRAINT chk_ccurr_version_num CHECK (version_number >= 1),
    CONSTRAINT chk_ccurr_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_ccurr_verif_status CHECK (verification_status IN ('UNVERIFIED', 'VERIFIED_OFFICIAL')),
    CONSTRAINT chk_ccurr_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ccurr_course_status ON central_curricula (central_course_id, status, verification_status);

CREATE TABLE central_semesters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    central_curriculum_id BIGINT NOT NULL,
    semester_number INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_csem_curr_univ FOREIGN KEY (central_curriculum_id, university_id)
        REFERENCES central_curricula (id, university_id) ON DELETE RESTRICT,
    CONSTRAINT uq_csem_id_univ_curr UNIQUE (id, university_id, central_curriculum_id),
    CONSTRAINT uq_csem_curr_number UNIQUE (central_curriculum_id, semester_number),
    CONSTRAINT chk_csem_number CHECK (semester_number >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE central_elective_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    central_curriculum_id BIGINT NOT NULL,
    central_semester_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    min_select_count INT NOT NULL DEFAULT 1,
    max_select_count INT NOT NULL DEFAULT 1,
    required_credits DECIMAL(5,2) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ceg_sem_owner FOREIGN KEY (central_semester_id, university_id, central_curriculum_id)
        REFERENCES central_semesters (id, university_id, central_curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT uq_ceg_id_sem_owner UNIQUE (id, university_id, central_curriculum_id, central_semester_id),
    CONSTRAINT uq_ceg_sem_code UNIQUE (central_semester_id, code),
    CONSTRAINT chk_ceg_counts CHECK (min_select_count >= 1 AND max_select_count >= min_select_count),
    CONSTRAINT chk_ceg_required_credits CHECK (required_credits >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE central_curriculum_subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    central_curriculum_id BIGINT NOT NULL,
    central_semester_id BIGINT NOT NULL,
    central_subject_id BIGINT NOT NULL,
    central_elective_group_id BIGINT NULL,
    official_assignment_code VARCHAR(32) NULL,
    official_subject_code VARCHAR(32) NOT NULL,
    official_subject_name VARCHAR(200) NOT NULL,
    effective_code VARCHAR(32) GENERATED ALWAYS AS (COALESCE(official_assignment_code, official_subject_code)) STORED,
    unit_type VARCHAR(20) NOT NULL,
    requirement_type VARCHAR(20) NOT NULL,
    is_mandatory_official BOOLEAN NOT NULL DEFAULT TRUE,
    credits DECIMAL(4,2) NOT NULL,
    max_marks DECIMAL(6,2) NULL,
    passing_marks DECIMAL(6,2) NULL,
    display_order INT NOT NULL DEFAULT 1,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ccs_sem_owner FOREIGN KEY (central_semester_id, university_id, central_curriculum_id)
        REFERENCES central_semesters (id, university_id, central_curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ccs_subj_univ FOREIGN KEY (central_subject_id, university_id)
        REFERENCES central_subjects (id, university_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ccs_eg_owner FOREIGN KEY (central_elective_group_id, university_id, central_curriculum_id, central_semester_id)
        REFERENCES central_elective_groups (id, university_id, central_curriculum_id, central_semester_id) ON DELETE RESTRICT,
    CONSTRAINT uq_ccs_sem_subj UNIQUE (central_semester_id, central_subject_id),
    CONSTRAINT uq_ccs_sem_eff_code UNIQUE (central_semester_id, effective_code),
    CONSTRAINT chk_ccs_unit_type CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_ccs_req_type CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT')),
    CONSTRAINT chk_ccs_credits CHECK (credits >= 0 AND (requirement_type <> 'NON_CREDIT' OR credits = 0)),
    CONSTRAINT chk_ccs_eg_link CHECK (
        (requirement_type = 'ELECTIVE' AND central_elective_group_id IS NOT NULL)
        OR (requirement_type <> 'ELECTIVE' AND central_elective_group_id IS NULL)
    ),
    CONSTRAINT chk_ccs_marks CHECK (
        (max_marks IS NULL AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NOT NULL AND passing_marks >= 0 AND passing_marks <= max_marks)
    ),
    CONSTRAINT chk_ccs_display_order CHECK (display_order >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE courses
    ADD COLUMN central_course_id BIGINT NULL,
    ADD COLUMN source_university_id BIGINT NULL,
    ADD COLUMN adopted_at TIMESTAMP NULL,
    ADD CONSTRAINT fk_courses_central_course FOREIGN KEY (central_course_id) REFERENCES central_courses (id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_courses_source_univ FOREIGN KEY (source_university_id) REFERENCES universities (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_courses_college_central_course UNIQUE (college_id, central_course_id);

ALTER TABLE curricula
    ADD COLUMN source_central_curriculum_id BIGINT NULL,
    ADD COLUMN source_scheme_label VARCHAR(64) NULL,
    ADD COLUMN is_direct_adoption TINYINT(1) GENERATED ALWAYS AS (
        CASE WHEN source_central_curriculum_id IS NOT NULL AND cloned_from_curriculum_id IS NULL THEN 1 ELSE NULL END
    ) STORED,
    ADD CONSTRAINT fk_curricula_source_central FOREIGN KEY (source_central_curriculum_id) REFERENCES central_curricula (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_curricula_direct_template_adoption UNIQUE (course_id, source_central_curriculum_id, is_direct_adoption);

ALTER TABLE subjects
    ADD COLUMN central_subject_id BIGINT NULL,
    ADD COLUMN official_subject_code VARCHAR(32) NULL,
    ADD CONSTRAINT fk_subjects_central_subj FOREIGN KEY (central_subject_id) REFERENCES central_subjects (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_subjects_college_central_subj UNIQUE (college_id, central_subject_id);

ALTER TABLE curriculum_subjects
    ADD COLUMN source_central_cs_id BIGINT NULL,
    ADD COLUMN official_subject_code VARCHAR(32) NULL,
    ADD COLUMN official_subject_name VARCHAR(200) NULL,
    ADD COLUMN official_credits DECIMAL(4,2) NULL,
    ADD COLUMN official_max_marks DECIMAL(6,2) NULL,
    ADD COLUMN official_passing_marks DECIMAL(6,2) NULL,
    ADD COLUMN is_mandatory_official BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN customization_origin VARCHAR(30) NOT NULL DEFAULT 'LOCAL_CUSTOM',
    ADD CONSTRAINT fk_cs_source_central FOREIGN KEY (source_central_cs_id) REFERENCES central_curriculum_subjects (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_cs_custom_origin CHECK (customization_origin IN ('OFFICIAL_ADOPTED', 'DEVIATION_AUTHORIZED', 'LOCAL_CUSTOM'));

CREATE TABLE academic_deviation_authorizations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    curriculum_subject_id BIGINT NULL,
    target_field VARCHAR(40) NOT NULL,
    authorized_value VARCHAR(100) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    provenance_ref VARCHAR(255) NOT NULL,
    authorized_by_user_id BIGINT NOT NULL,
    authorized_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    consumed_at TIMESTAMP NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ada_curr_college FOREIGN KEY (curriculum_id, college_id) REFERENCES curricula (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ada_cs FOREIGN KEY (curriculum_subject_id) REFERENCES curriculum_subjects (id) ON DELETE RESTRICT,
    CONSTRAINT chk_ada_target_field CHECK (target_field IN ('CREDITS', 'MAX_MARKS', 'PASSING_MARKS', 'REQUIREMENT_TYPE', 'MANDATORY_EXCLUSION')),
    CONSTRAINT chk_ada_status CHECK (status IN ('ACTIVE', 'CONSUMED', 'REVOKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ada_curr_status ON academic_deviation_authorizations (college_id, curriculum_id, status);
