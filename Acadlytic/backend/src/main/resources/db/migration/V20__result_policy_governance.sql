-- Module 7.3. Policy governance and deferred intent only.
ALTER TABLE result_authority_scope ADD CONSTRAINT uq_ras_course_owner UNIQUE (id, college_id, course_id);

CREATE TABLE result_policy_impact (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    target_version_id BIGINT NOT NULL,
    command_json JSON NOT NULL,
    review_json JSON NOT NULL,
    dependencies_digest CHAR(64) NOT NULL,
    confirmation_digest CHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (id, college_id, target_version_id),
    INDEX idx_rpi_expiry (college_id, expires_at),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (target_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    CHECK (expires_at > created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_policy_activation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    impact_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_digest CHAR(64) NOT NULL,
    operation VARCHAR(24) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    effective_at DATETIME(6) NOT NULL,
    reviewed_inventory JSON NOT NULL,
    UNIQUE (id, college_id),
    UNIQUE (id, college_id, policy_version_id),
    UNIQUE (college_id, impact_id),
    UNIQUE (college_id, idempotency_key),
    INDEX idx_rpa_global_history (college_id, operation, effective_at, id),
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (impact_id, college_id, policy_version_id)
        REFERENCES result_policy_impact (id, college_id, target_version_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CHECK (operation IN ('GLOBAL', 'CUSTOM', 'RESTORE_INHERITANCE', 'HISTORICAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_global_default (
    college_id BIGINT PRIMARY KEY,
    policy_version_id BIGINT NOT NULL,
    activation_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (college_id) REFERENCES colleges (id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (activation_id, college_id, policy_version_id)
        REFERENCES result_policy_activation (id, college_id, policy_version_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_policy_assignment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    authority_scope_id BIGINT NULL,
    policy_version_id BIGINT NOT NULL,
    activation_id BIGINT NOT NULL,
    kind VARCHAR(12) NOT NULL,
    effective_from DATETIME(6) NOT NULL,
    effective_to DATETIME(6) NULL,
    academic_from DATE NULL,
    academic_to DATE NULL,
    scope_key BIGINT GENERATED ALWAYS AS (COALESCE(authority_scope_id,0)) STORED,
    current_course_id BIGINT GENERATED ALWAYS AS
        (IF(effective_to IS NULL AND academic_from IS NULL, course_id, NULL)) STORED,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (id, college_id),
    UNIQUE (college_id, current_course_id, scope_key),
    UNIQUE (college_id, course_id, scope_key, effective_from),
    UNIQUE (college_id, course_id, scope_key, academic_from),
    INDEX idx_rpas_history (college_id, course_id, scope_key, effective_from, effective_to),
    FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id),
    FOREIGN KEY (authority_scope_id, college_id, course_id)
        REFERENCES result_authority_scope (id, college_id, course_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (activation_id, college_id) REFERENCES result_policy_activation (id, college_id),
    CHECK (kind IN ('INHERITED', 'CUSTOM', 'RETAINED')),
    CHECK ((academic_from IS NULL AND academic_to IS NULL)
        OR (academic_from IS NOT NULL AND academic_to IS NOT NULL AND authority_scope_id IS NOT NULL
            AND kind='CUSTOM' AND effective_to IS NULL AND academic_to >= academic_from)),
    CHECK (effective_to IS NULL OR effective_to > effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_recalculation_intent (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    activation_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    authority_scope_id BIGINT NULL,
    scope_key BIGINT GENERATED ALWAYS AS (COALESCE(authority_scope_id,0)) STORED,
    prior_policy_version_id BIGINT NOT NULL,
    next_policy_version_id BIGINT NOT NULL,
    state VARCHAR(20) NOT NULL DEFAULT 'DEFERRED',
    UNIQUE (college_id, activation_id, course_id, scope_key),
    FOREIGN KEY (activation_id, college_id) REFERENCES result_policy_activation (id, college_id),
    FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id),
    FOREIGN KEY (authority_scope_id, college_id, course_id)
        REFERENCES result_authority_scope (id, college_id, course_id),
    FOREIGN KEY (prior_policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (next_policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    CHECK (prior_policy_version_id <> next_policy_version_id),
    CHECK (state = 'DEFERRED')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_course_display_preference (
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    preferences JSON NOT NULL,
    PRIMARY KEY (college_id, course_id),
    FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
