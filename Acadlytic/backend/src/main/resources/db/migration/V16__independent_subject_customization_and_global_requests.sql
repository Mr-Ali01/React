-- ==============================================================================
-- Acadlytic Phase 05 Independent Subject Customization & Global Catalog Requests
-- Version: V16__independent_subject_customization_and_global_requests.sql
-- Business Decisions: BD-59-06 through BD-59-12
-- ==============================================================================

-- 1. Assignment-level subject name customization on curriculum_subjects
ALTER TABLE curriculum_subjects
    ADD COLUMN assignment_name VARCHAR(200) NULL AFTER assignment_code,
    ADD COLUMN effective_name VARCHAR(200) GENERATED ALWAYS AS (COALESCE(assignment_name, snapshot_subject_name)) STORED AFTER snapshot_subject_name;

-- 2. Persistent Global Catalog Subject Requests (consolidated & deduplicated for PENDING)
CREATE TABLE central_subject_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    originating_college_id BIGINT NOT NULL,
    originating_subject_id BIGINT NULL,
    requested_by_user_id BIGINT NULL,
    normalized_code VARCHAR(32) NOT NULL,
    requested_code VARCHAR(32) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    requested_name VARCHAR(200) NOT NULL,
    context_key VARCHAR(64) NOT NULL DEFAULT 'COMMON',
    unit_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    request_count INT NOT NULL DEFAULT 1,
    last_requested_by_college_id BIGINT NULL,
    last_requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_central_subject_id BIGINT NULL,
    reviewed_by_user_id BIGINT NULL,
    reviewed_at TIMESTAMP NULL,
    decision_note VARCHAR(500) NULL,
    rejection_reason VARCHAR(500) NULL,
    pending_dedup_key VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'PENDING'
             THEN SHA2(CONCAT(normalized_code, '::', normalized_name, '::', context_key, '::', unit_type), 256)
             ELSE NULL END
    ) STORED,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_csr_college FOREIGN KEY (originating_college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_csr_subject FOREIGN KEY (originating_subject_id) REFERENCES subjects (id) ON DELETE SET NULL,
    CONSTRAINT fk_csr_requester FOREIGN KEY (requested_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_csr_last_college FOREIGN KEY (last_requested_by_college_id) REFERENCES colleges (id) ON DELETE SET NULL,
    CONSTRAINT fk_csr_resolved_central FOREIGN KEY (resolved_central_subject_id) REFERENCES central_subjects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_csr_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uq_csr_pending_dedup UNIQUE (pending_dedup_key),
    CONSTRAINT chk_csr_unit_type CHECK (unit_type IN ('THEORY', 'LAB', 'PRACTICAL', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_csr_status CHECK (status IN ('PENDING', 'APPROVED', 'MATCHED', 'REJECTED')),
    CONSTRAINT chk_csr_request_count CHECK (request_count >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_csr_status_created ON central_subject_requests (status, created_at DESC);
CREATE INDEX idx_csr_college_status ON central_subject_requests (originating_college_id, status);
