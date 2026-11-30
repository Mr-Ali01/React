-- ==============================================================================
-- Acadlytic Tenant Ownership Architecture Amendment (TO-01)
-- Version: V10__tenant_ownership_role.sql
-- Description:
--   1. Extend chk_users_role to allow COLLEGE_OWNER and add users.revoked_at
--   2. Deterministically promote unambiguous original institutional accounts to COLLEGE_OWNER
--   3. Retire legacy SUPER_ADMIN-generated INVITATION tokens & outbox items (BD-12)
--   4. Invalidate SPRING_SESSION rows for migrated COLLEGE_OWNER principals
--   5. Enforce status-independent uk_users_single_college_owner & ACTIVE/SUSPENDED
--      delegated COLLEGE_ADMIN slot uniqueness
-- ==============================================================================

-- Step 1: Extend role CHECK constraint and add revoked_at lifecycle metadata
ALTER TABLE users
    DROP CHECK chk_users_role,
    ADD CONSTRAINT chk_users_role CHECK (
        role IN ('SUPER_ADMIN', 'COLLEGE_OWNER', 'COLLEGE_ADMIN', 'ACADEMIC_STAFF', 'STUDENT')
    ),
    ADD COLUMN revoked_at TIMESTAMP NULL AFTER locked_until;

-- Step 2: Deterministic ownership promotion (preflight guarantees zero ambiguity)
-- 2a. Non-archived, non-permanently-rejected colleges: promote single ACTIVE COLLEGE_ADMIN
UPDATE users u
JOIN colleges c ON u.college_id = c.id
SET u.role = 'COLLEGE_OWNER'
WHERE c.permanently_rejected = FALSE
  AND c.archived_at IS NULL
  AND u.role = 'COLLEGE_ADMIN'
  AND u.status = 'ACTIVE';

-- 2b. Archived or permanently rejected colleges: promote original registrant from audit_events
--     without reactivating INACTIVE accounts or mutating email_released
UPDATE users u
JOIN colleges c ON u.college_id = c.id
JOIN (
    SELECT college_id, MIN(actor_user_id) AS original_actor_id
    FROM audit_events
    WHERE event_type = 'COLLEGE_REGISTRATION_CREATED'
      AND college_id IS NOT NULL
      AND actor_user_id IS NOT NULL
    GROUP BY college_id
) ae ON ae.college_id = c.id AND ae.original_actor_id = u.id
SET u.role = 'COLLEGE_OWNER'
WHERE (c.permanently_rejected = TRUE OR c.archived_at IS NOT NULL)
  AND u.role = 'COLLEGE_ADMIN';

-- Step 3: Legacy invitation retirement (BD-12)
-- 3a. Revoke all unused legacy INVITATION tokens
UPDATE auth_tokens
SET revoked_at = CURRENT_TIMESTAMP
WHERE token_type = 'INVITATION'
  AND used_at IS NULL
  AND revoked_at IS NULL;

-- 3b. Release email for never-verified INACTIVE pending invitees so owners can re-invite cleanly
UPDATE users u
JOIN colleges c ON c.pending_admin_user_id = u.id
SET u.email_released = TRUE
WHERE u.status = 'INACTIVE'
  AND u.email_verified_at IS NULL
  AND u.email_released = FALSE;

-- 3c. Clear legacy pending_admin_user_id pointers
UPDATE colleges
SET pending_admin_user_id = NULL
WHERE pending_admin_user_id IS NOT NULL;

-- 3d. Retire pending/processing legacy invitation outbox emails and scrub sensitive payload
UPDATE outbox_emails
SET status = 'FAILED_PERMANENT',
    locked_at = NULL,
    last_error = 'Retired during BD-12 ownership cutover',
    payload_json = '{"scrubbed":true}'
WHERE event_type = 'COLLEGE_ADMIN_INVITATION'
  AND status IN ('PENDING', 'PROCESSING');

-- Step 4: Invalidate Spring Session JDBC sessions for migrated COLLEGE_OWNER principals
--         (preserves unrelated SUPER_ADMIN sessions)
DELETE s
FROM SPRING_SESSION s
JOIN users u ON s.PRINCIPAL_NAME = CONCAT('user:', u.id)
WHERE u.role = 'COLLEGE_OWNER';

-- Step 5: Enforce status-independent COLLEGE_OWNER uniqueness & ACTIVE/SUSPENDED COLLEGE_ADMIN slot
ALTER TABLE users
    ADD CONSTRAINT chk_users_college_owner_tenant CHECK (
        role <> 'COLLEGE_OWNER' OR college_id IS NOT NULL
    ),
    ADD COLUMN college_owner_college_id BIGINT GENERATED ALWAYS AS (
        CASE
            WHEN role = 'COLLEGE_OWNER' THEN college_id
            ELSE NULL
        END
    ) VIRTUAL,
    ADD CONSTRAINT uk_users_single_college_owner UNIQUE (college_owner_college_id),
    DROP INDEX uk_users_single_active_college_admin,
    DROP COLUMN active_college_admin_college_id,
    ADD COLUMN active_college_admin_college_id BIGINT GENERATED ALWAYS AS (
        CASE
            WHEN role = 'COLLEGE_ADMIN' AND status IN ('ACTIVE', 'SUSPENDED') THEN college_id
            ELSE NULL
        END
    ) VIRTUAL,
    ADD CONSTRAINT uk_users_single_active_college_admin UNIQUE (active_college_admin_college_id);
