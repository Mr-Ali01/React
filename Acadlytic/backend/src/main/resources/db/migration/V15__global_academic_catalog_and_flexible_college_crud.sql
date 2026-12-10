-- ==============================================================================
-- Acadlytic Phase 05 Global Academic Catalog & Independent College CRUD
-- Version: V15__global_academic_catalog_and_flexible_college_crud.sql
-- Guardrails: IG-59-02, IG-59-07, IG-59-08, IG-59-12
-- ==============================================================================

DELIMITER $$
CREATE PROCEDURE acadlytic_v15_preflight()
BEGIN
    DECLARE v_total_courses INT DEFAULT 0;
    DECLARE v_distinct_canonical_courses INT DEFAULT 0;
    DECLARE v_total_subjects INT DEFAULT 0;
    DECLARE v_distinct_global_subjects INT DEFAULT 0;
    DECLARE v_orphan_count INT DEFAULT 0;

    -- 1. Global central_courses canonical code collision check
    SELECT COUNT(*),
           COUNT(DISTINCT CASE WHEN code LIKE 'OU-%' THEN SUBSTRING(code, 4) ELSE code END)
      INTO v_total_courses, v_distinct_canonical_courses
      FROM central_courses;

    IF v_total_courses <> v_distinct_canonical_courses THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Canonical central_courses.code collision detected.';
    END IF;

    -- 2. Global central_subjects (official_code, context_key) collision check
    SELECT COUNT(*),
           COUNT(DISTINCT CONCAT(official_code, '::', context_key))
      INTO v_total_subjects, v_distinct_global_subjects
      FROM central_subjects;

    IF v_total_subjects <> v_distinct_global_subjects THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Global central_subjects (official_code, context_key) collision detected.';
    END IF;

    -- 3. Ownership & foreign-key integrity checks before DDL
    SELECT COUNT(*) INTO v_orphan_count
      FROM central_curricula cc
      LEFT JOIN central_courses c ON c.id = cc.central_course_id
     WHERE c.id IS NULL OR cc.university_id <> c.university_id;
    IF v_orphan_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Orphaned or mismatched central_curricula detected.';
    END IF;

    SELECT COUNT(*) INTO v_orphan_count
      FROM courses c
      LEFT JOIN central_courses cc ON cc.id = c.central_course_id
     WHERE c.central_course_id IS NOT NULL AND cc.id IS NULL;
    IF v_orphan_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Orphaned courses.central_course_id detected.';
    END IF;

    SELECT COUNT(*) INTO v_orphan_count
      FROM curricula cur
      LEFT JOIN central_curricula cc ON cc.id = cur.source_central_curriculum_id
     WHERE cur.source_central_curriculum_id IS NOT NULL AND cc.id IS NULL;
    IF v_orphan_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Orphaned curricula.source_central_curriculum_id detected.';
    END IF;

    SELECT COUNT(*) INTO v_orphan_count
      FROM subjects s
      LEFT JOIN central_subjects cs ON cs.id = s.central_subject_id
     WHERE s.central_subject_id IS NOT NULL AND cs.id IS NULL;
    IF v_orphan_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Orphaned subjects.central_subject_id detected.';
    END IF;

    SELECT COUNT(*) INTO v_orphan_count
      FROM curriculum_subjects cs
      LEFT JOIN central_curriculum_subjects ccs ON ccs.id = cs.source_central_cs_id
     WHERE cs.source_central_cs_id IS NOT NULL AND ccs.id IS NULL;
    IF v_orphan_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V15_PREFLIGHT_FAIL: Orphaned curriculum_subjects.source_central_cs_id detected.';
    END IF;
END$$
DELIMITER ;

CALL acadlytic_v15_preflight();
DROP PROCEDURE acadlytic_v15_preflight;

-- 1. Create M:N university_central_courses association table
CREATE TABLE university_central_courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    university_id BIGINT NOT NULL,
    central_course_id BIGINT NOT NULL,
    source_course_code VARCHAR(32) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    default_central_curriculum_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ucc_university FOREIGN KEY (university_id) REFERENCES universities (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ucc_central_course FOREIGN KEY (central_course_id) REFERENCES central_courses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ucc_default_curr FOREIGN KEY (default_central_curriculum_id) REFERENCES central_curricula (id) ON DELETE RESTRICT,
    CONSTRAINT uq_ucc_univ_course UNIQUE (university_id, central_course_id),
    CONSTRAINT uq_ucc_univ_source_code UNIQUE (university_id, source_course_code),
    CONSTRAINT chk_ucc_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ucc_univ_status ON university_central_courses (university_id, status);

-- IG-59-07: Preserve existing central_courses.status rather than hardcoding ACTIVE
INSERT INTO university_central_courses (university_id, central_course_id, source_course_code, status)
SELECT university_id, id, code, status
  FROM central_courses
 WHERE university_id IS NOT NULL;

-- 2. Drop University-scoped composite foreign keys in child-to-parent order
ALTER TABLE central_curriculum_subjects
    DROP FOREIGN KEY fk_ccs_sem_owner,
    DROP FOREIGN KEY fk_ccs_subj_univ,
    DROP FOREIGN KEY fk_ccs_eg_owner;

ALTER TABLE central_elective_groups
    DROP FOREIGN KEY fk_ceg_sem_owner;

ALTER TABLE central_semesters
    DROP FOREIGN KEY fk_csem_curr_univ;

ALTER TABLE central_curricula
    DROP FOREIGN KEY fk_ccurr_course_univ,
    DROP CHECK chk_ccurr_verif_status;

-- 3. Drop University-scoped unique keys & indexes
ALTER TABLE central_elective_groups
    DROP INDEX uq_ceg_id_sem_owner;

ALTER TABLE central_semesters
    DROP INDEX uq_csem_id_univ_curr;

ALTER TABLE central_curricula
    DROP INDEX uq_ccurr_id_univ;

ALTER TABLE central_courses
    DROP FOREIGN KEY fk_cc_university,
    DROP INDEX uq_cc_id_university,
    DROP INDEX uq_cc_university_code,
    DROP INDEX idx_cc_univ_status_scope;

ALTER TABLE central_subjects
    DROP FOREIGN KEY fk_csubj_university,
    DROP INDEX uq_csubj_id_university,
    DROP INDEX uq_csubj_univ_code_ctx,
    DROP INDEX idx_csubj_univ_status;

-- 4. Globalize central_courses (preserving original IDs & mapping OU-* to canonical codes)
ALTER TABLE central_courses
    MODIFY COLUMN university_id BIGINT NULL;

UPDATE central_courses
   SET code = SUBSTRING(code, 4)
 WHERE code LIKE 'OU-%';

UPDATE central_courses
   SET university_id = NULL;

ALTER TABLE central_courses
    ADD CONSTRAINT uq_cc_global_code UNIQUE (code);

CREATE INDEX idx_cc_status_scope ON central_courses (status, offering_scope);

-- 5. Globalize central_subjects (preserving context_key disambiguation)
ALTER TABLE central_subjects
    MODIFY COLUMN university_id BIGINT NULL,
    ADD CONSTRAINT uq_csubj_global_code_ctx UNIQUE (official_code, context_key);

UPDATE central_subjects
   SET university_id = NULL;

CREATE INDEX idx_csubj_status ON central_subjects (status);

-- 6. Update central_curricula & children with curriculum-scoped replacement FKs
ALTER TABLE central_curricula
    DROP INDEX uq_ccurr_course_version,
    MODIFY COLUMN university_id BIGINT NULL,
    ADD COLUMN cloned_from_central_curriculum_id BIGINT NULL,
    ADD COLUMN university_scope_key BIGINT GENERATED ALWAYS AS (COALESCE(university_id, 0)) STORED,
    ADD CONSTRAINT uq_ccurr_course_scope_version UNIQUE (central_course_id, university_scope_key, version_number),
    ADD CONSTRAINT fk_ccurr_course FOREIGN KEY (central_course_id) REFERENCES central_courses (id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_ccurr_univ FOREIGN KEY (university_id) REFERENCES universities (id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_ccurr_cloned_from FOREIGN KEY (cloned_from_central_curriculum_id) REFERENCES central_curricula (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_ccurr_verif_status CHECK (verification_status IN ('UNVERIFIED', 'PLATFORM_DEFAULT', 'VERIFIED_OFFICIAL'));

ALTER TABLE central_semesters
    MODIFY COLUMN university_id BIGINT NULL,
    ADD CONSTRAINT fk_csem_curr FOREIGN KEY (central_curriculum_id) REFERENCES central_curricula (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_csem_id_curr UNIQUE (id, central_curriculum_id);

ALTER TABLE central_elective_groups
    MODIFY COLUMN university_id BIGINT NULL,
    ADD CONSTRAINT fk_ceg_sem_curr FOREIGN KEY (central_semester_id, central_curriculum_id)
        REFERENCES central_semesters (id, central_curriculum_id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_ceg_id_sem_curr UNIQUE (id, central_curriculum_id, central_semester_id);

ALTER TABLE central_curriculum_subjects
    MODIFY COLUMN university_id BIGINT NULL,
    ADD CONSTRAINT fk_ccs_sem_curr FOREIGN KEY (central_semester_id, central_curriculum_id)
        REFERENCES central_semesters (id, central_curriculum_id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_ccs_subj FOREIGN KEY (central_subject_id)
        REFERENCES central_subjects (id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_ccs_eg_curr FOREIGN KEY (central_elective_group_id, central_curriculum_id, central_semester_id)
        REFERENCES central_elective_groups (id, central_curriculum_id, central_semester_id) ON DELETE RESTRICT;
