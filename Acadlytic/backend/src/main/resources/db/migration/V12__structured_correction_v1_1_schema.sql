ALTER TABLE college_registrations
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE college_document_reviews
    ADD COLUMN review_notes VARCHAR(1000) NULL;

ALTER TABLE college_correction_requests
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0 AFTER created_by_user_id;

CREATE INDEX idx_ccr_college_type_status ON college_correction_requests (college_id, target_type, resolution_status);

CREATE TABLE college_correction_explanations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    correction_request_id BIGINT NOT NULL,
    college_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    explanation VARCHAR(1000) NOT NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_cce_req_rev UNIQUE (correction_request_id, revision_id),
    CONSTRAINT fk_cce_request FOREIGN KEY (correction_request_id) REFERENCES college_correction_requests (id),
    CONSTRAINT fk_cce_college FOREIGN KEY (college_id) REFERENCES colleges (id),
    CONSTRAINT fk_cce_revision FOREIGN KEY (revision_id) REFERENCES college_registrations (id),
    CONSTRAINT fk_cce_created_by FOREIGN KEY (created_by_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cce_college_revision ON college_correction_explanations (college_id, revision_id);
