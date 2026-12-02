ALTER TABLE college_registration_documents
    DROP CHECK chk_crd_category;

ALTER TABLE college_registration_documents
    ADD CONSTRAINT chk_crd_category CHECK (
        document_category IN (
            'UNIVERSITY_AFFILIATION_CERTIFICATE',
            'AUTHORIZED_SIGNATORY_ID',
            'INSTITUTION_REGISTRATION_PROOF',
            'INSTITUTIONAL_AUTHORIZATION_LETTER',
            'ADDITIONAL_SUPPORTING_DOCUMENT'
        )
    );

ALTER TABLE college_registrations
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE college_document_reviews
    ADD COLUMN review_notes VARCHAR(1000) NULL;

CREATE TABLE college_correction_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    source_registration_id BIGINT NOT NULL,
    target_type VARCHAR(40) NOT NULL,
    target_document_category VARCHAR(60) NULL,
    target_document_id BIGINT NULL,
    target_section_or_field VARCHAR(80) NULL,
    reason VARCHAR(500) NOT NULL,
    instructions VARCHAR(1000) NOT NULL,
    clarification_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    applicant_explanation VARCHAR(1000) NULL,
    addressed_in_revision_id BIGINT NULL,
    resolved_in_revision_id BIGINT NULL,
    resolution_status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    created_by_user_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ccr_college FOREIGN KEY (college_id) REFERENCES colleges (id),
    CONSTRAINT fk_ccr_source_reg FOREIGN KEY (source_registration_id) REFERENCES college_registrations (id),
    CONSTRAINT fk_ccr_target_doc FOREIGN KEY (target_document_id) REFERENCES college_registration_documents (id),
    CONSTRAINT fk_ccr_addressed_reg FOREIGN KEY (addressed_in_revision_id) REFERENCES college_registrations (id),
    CONSTRAINT fk_ccr_resolved_reg FOREIGN KEY (resolved_in_revision_id) REFERENCES college_registrations (id),
    CONSTRAINT fk_ccr_created_by FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    CONSTRAINT chk_ccr_target_type CHECK (
        target_type IN ('DOCUMENT_ISSUE', 'INFO_ISSUE', 'ADDITIONAL_DOCUMENT')
    ),
    CONSTRAINT chk_ccr_resolution_status CHECK (
        resolution_status IN ('OPEN', 'PENDING_REVIEW', 'ACCEPTED', 'REJECTED', 'CARRIED_FORWARD')
    ),
    CONSTRAINT chk_ccr_target_doc_cat CHECK (
        target_document_category IS NULL OR target_document_category IN (
            'UNIVERSITY_AFFILIATION_CERTIFICATE',
            'AUTHORIZED_SIGNATORY_ID',
            'INSTITUTION_REGISTRATION_PROOF',
            'INSTITUTIONAL_AUTHORIZATION_LETTER',
            'ADDITIONAL_SUPPORTING_DOCUMENT'
        )
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_ccr_college_source_reg ON college_correction_requests (college_id, source_registration_id);
CREATE INDEX idx_ccr_college_status ON college_correction_requests (college_id, resolution_status);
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
