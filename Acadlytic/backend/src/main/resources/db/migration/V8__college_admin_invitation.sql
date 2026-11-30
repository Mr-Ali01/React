-- ==============================================================================
-- Acadlytic Phase 04 Module 4.4 Schema Migration
-- Version: V8__college_admin_invitation.sql
-- Description:
--   - Extend auth_tokens.token_type CHECK constraint to support 'INVITATION'
--   - Add pending_admin_user_id pointer on colleges for unambiguous pending
--     College Admin assignment tracking
-- ==============================================================================

ALTER TABLE auth_tokens
    DROP CHECK chk_auth_tokens_type,
    ADD CONSTRAINT chk_auth_tokens_type CHECK (
        token_type IN ('PASSWORD_RESET', 'EMAIL_CHANGE', 'EMAIL_VERIFICATION', 'INVITATION')
    );

ALTER TABLE colleges
    ADD COLUMN pending_admin_user_id BIGINT NULL,
    ADD CONSTRAINT fk_colleges_pending_admin_user
        FOREIGN KEY (pending_admin_user_id) REFERENCES users (id),
    ADD CONSTRAINT uq_colleges_pending_admin_user
        UNIQUE (pending_admin_user_id);
