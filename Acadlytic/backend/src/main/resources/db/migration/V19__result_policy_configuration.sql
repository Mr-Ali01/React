-- Module 7.2. Versioned policy configuration only; no activated defaults or academic data.

CREATE TABLE result_policy (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE (college_id, code),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_policy_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_id BIGINT NOT NULL,
    source_version_id BIGINT NULL,
    source_edit_version BIGINT NULL,
    revision INT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    state VARCHAR(10) NOT NULL DEFAULT 'DRAFT',
    mode VARCHAR(24) NULL,
    authority_id BIGINT NULL,
    regulation_id BIGINT NULL,
    source_evidence VARCHAR(500) NULL,
    point_min DECIMAL(24,10) NULL,
    point_max DECIMAL(24,10) NULL,
    grade_range_max DECIMAL(24,10) NULL,
    grade_basis VARCHAR(40) NULL,
    require_grade_coverage BOOLEAN NOT NULL DEFAULT FALSE,
    aggregate_pass DECIMAL(24,10) NULL,
    credit_rule VARCHAR(24) NULL,
    intermediate_scale INT NULL,
    intermediate_rounding VARCHAR(20) NULL,
    output_scale INT NULL,
    output_rounding VARCHAR(20) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE (college_id, policy_id, revision),
    FOREIGN KEY (policy_id, college_id) REFERENCES result_policy (id, college_id),
    FOREIGN KEY (source_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (authority_id, college_id) REFERENCES result_authority (id, college_id),
    FOREIGN KEY (regulation_id, college_id, authority_id) REFERENCES result_regulation (id, college_id, authority_id),
    CHECK (state IN ('DRAFT', 'SEALED')),
    CHECK (revision > 0),
    CHECK ((source_version_id IS NULL) = (source_edit_version IS NULL)),
    CHECK (grade_basis IS NULL OR grade_basis IN ('MARKS', 'PERCENTAGE')),
    CHECK (regulation_id IS NULL OR authority_id IS NOT NULL),
    CHECK (mode IS NULL OR mode IN ('IMPORT_OFFICIAL', 'CALCULATE_FROM_DATA', 'IMPORT_AND_VERIFY')),
    CHECK (intermediate_scale IS NULL OR intermediate_scale BETWEEN 0 AND 10),
    CHECK (output_scale IS NULL OR output_scale BETWEEN 0 AND 10),
    UNIQUE (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_assessment_component (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    label VARCHAR(200) NOT NULL,
    component_type VARCHAR(64) NOT NULL,
    unit_type VARCHAR(20) NULL,
    requirement_type VARCHAR(20) NULL,
    min_marks DECIMAL(24,10) NULL,
    max_marks DECIMAL(24,10) NULL,
    weight DECIMAL(24,10) NULL,
    pass_marks DECIMAL(24,10) NULL,
    required_component BOOLEAN NOT NULL,
    credit_eligible BOOLEAN NOT NULL,
    UNIQUE (college_id, policy_version_id, code),
    CHECK (min_marks IS NULL OR min_marks>=0),
    CHECK (max_marks IS NULL OR max_marks>0),
    CHECK (min_marks IS NULL OR max_marks IS NULL OR max_marks>=min_marks),
    CHECK (weight IS NULL OR weight BETWEEN 0 AND 1),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_grade_band (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    label VARCHAR(200) NOT NULL,
    points DECIMAL(24,10) NULL,
    lower_bound DECIMAL(24,10) NULL,
    upper_bound DECIMAL(24,10) NULL,
    lower_inclusive BOOLEAN NOT NULL,
    upper_inclusive BOOLEAN NOT NULL,
    outcome VARCHAR(12) NULL,
    UNIQUE (college_id, policy_version_id, code),
    CHECK ((lower_bound IS NULL) = (upper_bound IS NULL)),
    CHECK (lower_bound IS NULL OR upper_bound>=lower_bound),
    CHECK (points IS NULL OR points>=0),
    CHECK (outcome IS NULL OR outcome IN ('PASS', 'FAIL')),
    UNIQUE (id, college_id),
    UNIQUE (id, college_id, policy_version_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_grade_alias (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    grade_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    UNIQUE (college_id, policy_version_id, code),
    FOREIGN KEY (grade_id, college_id, policy_version_id) REFERENCES result_grade_band (id, college_id, policy_version_id),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    code VARCHAR(40) NOT NULL,
    official_reported BOOLEAN NOT NULL,
    derived_intent BOOLEAN NOT NULL,
    UNIQUE (college_id, policy_version_id, code),
    CHECK (official_reported OR derived_intent),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_calculation_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    family VARCHAR(40) NOT NULL,
    evidence_status VARCHAR(20) NOT NULL,
    source_evidence VARCHAR(500) NULL,
    parameters JSON NOT NULL,
    UNIQUE (college_id, policy_version_id, metric_code),
    FOREIGN KEY (college_id, policy_version_id, metric_code) REFERENCES result_metric (college_id, policy_version_id, code),
    CHECK (evidence_status IN ('VERIFIED', 'UNVERIFIED', 'CONTRADICTORY')),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_exceptional_status (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    label VARCHAR(200) NOT NULL,
    category VARCHAR(20) NOT NULL,
    UNIQUE (college_id, policy_version_id, code),
    CHECK (category IN ('ABSENT', 'WITHHELD', 'INCOMPLETE', 'PENDING', 'OTHER')),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE result_display_preference (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    metric_code VARCHAR(40) NOT NULL,
    decimal_places INT NOT NULL,
    UNIQUE (college_id, policy_version_id, metric_code),
    FOREIGN KEY (college_id, policy_version_id, metric_code) REFERENCES result_metric (college_id, policy_version_id, code),
    CHECK (decimal_places BETWEEN 0 AND 10),
    UNIQUE (id, college_id),
    FOREIGN KEY (policy_version_id, college_id) REFERENCES result_policy_version (id, college_id),
    FOREIGN KEY (college_id) REFERENCES colleges (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
