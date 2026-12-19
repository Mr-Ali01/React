-- Module 9.1. Authoritative Result Domain & Persistence Foundation (15 additive tables; V1-V23 immutable).

-- 1. Versioned, immutable-when-sealed processing rules (IG-09-17)
CREATE TABLE result_policy_processing_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    state VARCHAR(10) NOT NULL DEFAULT 'DRAFT',
    attempt_selection_rule VARCHAR(40) NOT NULL,
    discrepancy_disposition_rule VARCHAR(40) NOT NULL,
    tolerance_decimal DECIMAL(24,10) NULL,
    preferred_source VARCHAR(20) NULL,
    evidence_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED',
    source_evidence VARCHAR(500) NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    sealed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, policy_version_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    CHECK (state IN ('DRAFT', 'SEALED')),
    CHECK (attempt_selection_rule IN ('LATEST_ELIGIBLE', 'BEST_ELIGIBLE', 'ORIGINAL_ELIGIBLE', 'EXPLICIT_BLOCKED')),
    CHECK (discrepancy_disposition_rule IN ('ACCEPTABLE_WITHIN_TOLERANCE', 'REVIEW_REQUIRED', 'BLOCKING')),
    CHECK (preferred_source IS NULL OR preferred_source IN ('OFFICIAL', 'CALCULATED', 'NONE')),
    CHECK (evidence_status IN ('VERIFIED', 'UNVERIFIED', 'CONTRADICTORY')),
    CHECK (tolerance_decimal IS NULL OR tolerance_decimal >= 0),
    CHECK (state <> 'SEALED' OR sealed_at IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 2. Durable processing request with claim-token/generation fencing & recovery digests (OBS-09-01, IG-09-18, IG-09-23)
CREATE TABLE result_processing_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    request_scope_json JSON NOT NULL,
    request_payload_digest CHAR(64) NOT NULL,
    preview_digest CHAR(64) NOT NULL,
    dependency_digest CHAR(64) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'IN_PROGRESS',
    claim_token VARCHAR(64) NOT NULL,
    claim_generation BIGINT NOT NULL DEFAULT 1,
    lease_expires_at DATETIME(6) NOT NULL,
    requested_by_user_id BIGINT NOT NULL,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, idempotency_key),
    INDEX idx_rpr_status_lease (college_id, status, lease_expires_at),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (requested_by_user_id) REFERENCES users (id),
    CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'PARTIAL', 'FAILED')),
    CHECK (claim_generation > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 3. Immutable examination sitting ledger (OBS-09-03)
-- effective_revision_id FK added via ALTER TABLE after result_authoritative_revision is created.
CREATE TABLE result_exam_attempt (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    academic_year_id BIGINT NOT NULL,
    exam_context_id BIGINT NOT NULL,
    exam_kind VARCHAR(20) NOT NULL,
    attempt_number INT NOT NULL,
    effective_revision_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (id, college_id, enrollment_id),
    UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, exam_context_id),
    INDEX idx_rea_student_sem (college_id, student_id, semester_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (enrollment_id, college_id, curriculum_id)
        REFERENCES student_enrollments (id, college_id, curriculum_id),
    FOREIGN KEY (student_id, college_id) REFERENCES students (id, college_id),
    FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id),
    FOREIGN KEY (batch_id, college_id) REFERENCES course_batches (id, college_id),
    FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id),
    FOREIGN KEY (academic_year_id, college_id) REFERENCES academic_years (id, college_id),
    FOREIGN KEY (exam_context_id, college_id) REFERENCES result_exam_context (id, college_id),
    CHECK (exam_kind IN ('REGULAR', 'SUPPLEMENTARY', 'BACKLOG', 'IMPROVEMENT')),
    CHECK (attempt_number > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 4. Owner-only historical recalculation run ledger (OBS-09-06, IG-09-21; preserves V20 result_recalculation_intent)
CREATE TABLE result_recalculation_run (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    intent_id BIGINT NULL,
    actor_user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    impact_digest CHAR(64) NOT NULL,
    impact_json JSON NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PREVIEWED',
    reason VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    confirmed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, idempotency_key),
    INDEX idx_rrr_actor (college_id, actor_user_id, created_at),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (intent_id) REFERENCES result_recalculation_intent (id),
    FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CHECK (status IN ('PREVIEWED', 'CONFIRMED', 'FAILED')),
    CHECK (status <> 'CONFIRMED' OR confirmed_at IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 5. Immutable append-only authoritative result revision (OBS-09-02, OBS-09-06)
CREATE TABLE result_authoritative_revision (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    attempt_id BIGINT NOT NULL,
    revision_number INT NOT NULL,
    predecessor_revision_id BIGINT NULL,
    policy_version_id BIGINT NOT NULL,
    processing_mode VARCHAR(24) NOT NULL,
    source_request_id BIGINT NOT NULL,
    recalculation_run_id BIGINT NULL,
    coverage_kind VARCHAR(10) NOT NULL,
    finality_state VARCHAR(20) NOT NULL,
    discrepancy_state VARCHAR(32) NOT NULL,
    reason VARCHAR(500) NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (id, college_id, attempt_id),
    UNIQUE (college_id, attempt_id, revision_number),
    INDEX idx_rar_attempt (college_id, attempt_id, revision_number DESC),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (attempt_id, college_id) REFERENCES result_exam_attempt (id, college_id),
    FOREIGN KEY (predecessor_revision_id, college_id, attempt_id)
        REFERENCES result_authoritative_revision (id, college_id, attempt_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (source_request_id, college_id) REFERENCES result_processing_request (id, college_id),
    FOREIGN KEY (recalculation_run_id, college_id) REFERENCES result_recalculation_run (id, college_id),
    FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    CHECK (revision_number > 0),
    CHECK (processing_mode IN ('IMPORT_OFFICIAL', 'CALCULATE_FROM_DATA', 'IMPORT_AND_VERIFY')),
    CHECK (coverage_kind IN ('PARTIAL', 'FULL')),
    CHECK (finality_state IN ('PROVISIONAL', 'FINAL', 'SUPERSEDED', 'CANCELLED')),
    CHECK (discrepancy_state IN ('NONE', 'ACCEPTABLE', 'REVIEW_REQUIRED', 'BLOCKED', 'RESOLVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

ALTER TABLE result_exam_attempt
    ADD CONSTRAINT fk_rea_effective_revision
        FOREIGN KEY (effective_revision_id, college_id, id)
        REFERENCES result_authoritative_revision (id, college_id, attempt_id);

-- 6. Per-partition processing outcomes & receipts (OBS-09-01, IG-09-23)
CREATE TABLE result_processing_partition_outcome (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    request_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    candidate_revision INT NOT NULL,
    correction_revision INT NOT NULL,
    partition_key VARCHAR(128) NOT NULL,
    dependency_group_key VARCHAR(128) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_id BIGINT NULL,
    result_revision_id BIGINT NULL,
    error_code VARCHAR(64) NULL,
    message VARCHAR(500) NULL,
    updated_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, request_id, candidate_id, partition_key),
    INDEX idx_rppo_group (college_id, request_id, dependency_group_key),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (request_id, college_id) REFERENCES result_processing_request (id, college_id),
    FOREIGN KEY (candidate_id, college_id) REFERENCES result_candidate (id, college_id),
    FOREIGN KEY (attempt_id, college_id) REFERENCES result_exam_attempt (id, college_id),
    FOREIGN KEY (result_revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    CHECK (candidate_revision > 0),
    CHECK (correction_revision >= 0),
    CHECK (outcome IN ('PENDING', 'PROCESSED', 'IDEMPOTENT_REPLAY', 'BLOCKED', 'STALE', 'SKIPPED', 'FAILED', 'DISCREPANCY_REVIEW_REQUIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 7. Exact multi-partition / partial-release provenance per authoritative revision (OBS-09-02)
CREATE TABLE result_revision_source_partition (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    candidate_revision INT NOT NULL,
    correction_revision INT NOT NULL,
    partition_key VARCHAR(128) NOT NULL,
    confirmation_receipt_id BIGINT NOT NULL,
    validation_run_id BIGINT NOT NULL,
    publication_release_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    validation_digest CHAR(64) NOT NULL,
    dependency_digest CHAR(64) NOT NULL,
    contribution_kind VARCHAR(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, revision_id, candidate_id, partition_key),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    FOREIGN KEY (candidate_id, college_id) REFERENCES result_candidate (id, college_id),
    FOREIGN KEY (confirmation_receipt_id, college_id) REFERENCES result_confirmation_receipt (id, college_id),
    FOREIGN KEY (validation_run_id, college_id, candidate_id, partition_key)
        REFERENCES result_validation_run (id, college_id, candidate_id, partition_key),
    FOREIGN KEY (publication_release_id, college_id) REFERENCES result_publication_release (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    CHECK (candidate_revision > 0),
    CHECK (correction_revision >= 0),
    CHECK (contribution_kind IN ('NEW_PARTITION', 'CARRIED_FORWARD_SNAPSHOT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 8. Authoritative Subject outcome with separate official/calculated/effective values (OBS-09-03, OBS-09-04)
CREATE TABLE result_subject_outcome (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    canonical_curriculum_subject_id BIGINT NOT NULL,
    delivered_curriculum_subject_id BIGINT NOT NULL,
    equivalence_id BIGINT NULL,
    source_partition_id BIGINT NOT NULL,
    subject_code VARCHAR(64) NOT NULL,
    unit_type VARCHAR(20) NOT NULL,
    requirement_type VARCHAR(20) NOT NULL,
    official_marks DECIMAL(24,10) NULL,
    calculated_marks DECIMAL(24,10) NULL,
    effective_marks DECIMAL(24,10) NULL,
    max_marks DECIMAL(24,10) NULL,
    official_grade VARCHAR(64) NULL,
    calculated_grade VARCHAR(64) NULL,
    effective_grade VARCHAR(64) NULL,
    official_grade_points DECIMAL(24,10) NULL,
    calculated_grade_points DECIMAL(24,10) NULL,
    effective_grade_points DECIMAL(24,10) NULL,
    official_assigned_credits DECIMAL(24,10) NULL,
    calculated_assigned_credits DECIMAL(24,10) NULL,
    effective_assigned_credits DECIMAL(24,10) NULL,
    official_earned_credits DECIMAL(24,10) NULL,
    calculated_earned_credits DECIMAL(24,10) NULL,
    effective_earned_credits DECIMAL(24,10) NULL,
    official_eligible_credits DECIMAL(24,10) NULL,
    calculated_eligible_credits DECIMAL(24,10) NULL,
    effective_eligible_credits DECIMAL(24,10) NULL,
    official_outcome VARCHAR(24) NULL,
    calculated_outcome VARCHAR(24) NULL,
    effective_outcome VARCHAR(24) NULL,
    exceptional_status_code VARCHAR(64) NULL,
    discrepancy_disposition VARCHAR(32) NULL,
    provenance_json JSON NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, revision_id, canonical_curriculum_subject_id),
    UNIQUE (id, college_id, revision_id, canonical_curriculum_subject_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    FOREIGN KEY (canonical_curriculum_subject_id, college_id) REFERENCES curriculum_subjects (id, college_id),
    FOREIGN KEY (delivered_curriculum_subject_id, college_id) REFERENCES curriculum_subjects (id, college_id),
    FOREIGN KEY (equivalence_id, college_id) REFERENCES result_subject_equivalence (id, college_id),
    FOREIGN KEY (source_partition_id, college_id) REFERENCES result_revision_source_partition (id, college_id),
    CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT')),
    CHECK (official_marks IS NULL OR official_marks >= 0),
    CHECK (calculated_marks IS NULL OR calculated_marks >= 0),
    CHECK (effective_marks IS NULL OR effective_marks >= 0),
    CHECK (max_marks IS NULL OR max_marks > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 9. Authoritative assessment-component outcome (OBS-09-04)
CREATE TABLE result_component_outcome (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    subject_outcome_id BIGINT NOT NULL,
    component_code VARCHAR(64) NOT NULL,
    official_marks DECIMAL(24,10) NULL,
    calculated_marks DECIMAL(24,10) NULL,
    effective_marks DECIMAL(24,10) NULL,
    max_marks DECIMAL(24,10) NULL,
    pass_marks DECIMAL(24,10) NULL,
    official_outcome VARCHAR(24) NULL,
    calculated_outcome VARCHAR(24) NULL,
    effective_outcome VARCHAR(24) NULL,
    exceptional_status_code VARCHAR(64) NULL,
    provenance_json JSON NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, subject_outcome_id, component_code),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (subject_outcome_id, college_id) REFERENCES result_subject_outcome (id, college_id),
    CHECK (official_marks IS NULL OR official_marks >= 0),
    CHECK (calculated_marks IS NULL OR calculated_marks >= 0),
    CHECK (effective_marks IS NULL OR effective_marks >= 0),
    CHECK (max_marks IS NULL OR max_marks > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 10. Canonical effective academic contribution pointer (DV-08-11, OBS-09-03, IG-09-19)
CREATE TABLE result_effective_contribution (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    canonical_curriculum_subject_id BIGINT NOT NULL,
    active_attempt_id BIGINT NOT NULL,
    active_revision_id BIGINT NOT NULL,
    active_subject_outcome_id BIGINT NOT NULL,
    selection_rule VARCHAR(40) NOT NULL,
    selection_evidence_json JSON NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (enrollment_id, college_id, curriculum_id)
        REFERENCES student_enrollments (id, college_id, curriculum_id),
    FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id),
    FOREIGN KEY (canonical_curriculum_subject_id, college_id)
        REFERENCES curriculum_subjects (id, college_id),
    FOREIGN KEY (active_attempt_id, college_id, enrollment_id)
        REFERENCES result_exam_attempt (id, college_id, enrollment_id),
    FOREIGN KEY (active_revision_id, college_id, active_attempt_id)
        REFERENCES result_authoritative_revision (id, college_id, attempt_id),
    FOREIGN KEY (active_subject_outcome_id, college_id, active_revision_id, canonical_curriculum_subject_id)
        REFERENCES result_subject_outcome (id, college_id, revision_id, canonical_curriculum_subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 11. Immutable Semester-level aggregate metrics (OBS-09-05)
CREATE TABLE result_semester_aggregate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    official_value DECIMAL(24,10) NULL,
    calculated_value DECIMAL(24,10) NULL,
    effective_value DECIMAL(24,10) NULL,
    coverage_completeness VARCHAR(16) NOT NULL,
    finality_state VARCHAR(20) NOT NULL,
    discrepancy_disposition VARCHAR(32) NULL,
    input_contribution_digest CHAR(64) NOT NULL,
    calculation_evidence_json JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, revision_id, metric_code),
    UNIQUE (id, college_id, revision_id, enrollment_id, curriculum_id, semester_id, metric_code),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    FOREIGN KEY (enrollment_id, college_id, curriculum_id)
        REFERENCES student_enrollments (id, college_id, curriculum_id),
    FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id),
    CHECK (coverage_completeness IN ('COMPLETE', 'PARTIAL')),
    CHECK (finality_state IN ('PROVISIONAL', 'FINAL', 'SUPERSEDED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 12. Effective Semester aggregate pointer (OBS-09-05, IG-09-20)
CREATE TABLE result_effective_semester_aggregate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    active_revision_id BIGINT NOT NULL,
    semester_aggregate_id BIGINT NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, metric_code),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (semester_aggregate_id, college_id, active_revision_id, enrollment_id, curriculum_id, semester_id, metric_code)
        REFERENCES result_semester_aggregate (id, college_id, revision_id, enrollment_id, curriculum_id, semester_id, metric_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 13. Immutable Cumulative aggregate metrics (OBS-09-05)
CREATE TABLE result_cumulative_aggregate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    up_to_semester_id BIGINT NOT NULL,
    snapshot_seq BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    source_revision_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    official_value DECIMAL(24,10) NULL,
    calculated_value DECIMAL(24,10) NULL,
    effective_value DECIMAL(24,10) NULL,
    coverage_completeness VARCHAR(16) NOT NULL,
    finality_state VARCHAR(20) NOT NULL,
    discrepancy_disposition VARCHAR(32) NULL,
    input_contribution_digest CHAR(64) NOT NULL,
    calculation_evidence_json JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (college_id, enrollment_id, curriculum_id, up_to_semester_id, snapshot_seq, metric_code),
    UNIQUE (id, college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (enrollment_id, college_id, curriculum_id)
        REFERENCES student_enrollments (id, college_id, curriculum_id),
    FOREIGN KEY (up_to_semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (source_revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    CHECK (snapshot_seq > 0),
    CHECK (coverage_completeness IN ('COMPLETE', 'PARTIAL')),
    CHECK (finality_state IN ('PROVISIONAL', 'FINAL', 'SUPERSEDED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 14. Effective Cumulative aggregate pointer (OBS-09-05, IG-09-20)
CREATE TABLE result_effective_cumulative_aggregate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    up_to_semester_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    cumulative_aggregate_id BIGINT NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (cumulative_aggregate_id, college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code)
        REFERENCES result_cumulative_aggregate (id, college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- 15. Immutable Phase 09 discrepancy review ledger (OBS-09-04, IG-09-22; separate from Phase 08 acknowledgments)
CREATE TABLE result_discrepancy_review (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    scope_kind VARCHAR(20) NOT NULL,
    subject_outcome_id BIGINT NULL,
    metric_code VARCHAR(40) NULL,
    official_value_text VARCHAR(128) NULL,
    calculated_value_text VARCHAR(128) NULL,
    delta_text VARCHAR(128) NULL,
    disposition VARCHAR(32) NOT NULL,
    decision VARCHAR(24) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reviewed_by_user_id BIGINT NOT NULL,
    reviewed_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    INDEX idx_rdr_revision (college_id, revision_id, reviewed_at),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (revision_id, college_id) REFERENCES result_authoritative_revision (id, college_id),
    FOREIGN KEY (subject_outcome_id, college_id) REFERENCES result_subject_outcome (id, college_id),
    FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id),
    CHECK (scope_kind IN ('SUBJECT', 'SEMESTER_METRIC', 'CUMULATIVE_METRIC')),
    CHECK (decision IN ('APPROVED_OFFICIAL', 'APPROVED_CALCULATED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
