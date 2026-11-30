# Acadlytic — V10 Controlled Database Cutover Report v1.0

**Milestone:** Tenant Ownership, Administration & Access Control Architecture Amendment  
**Date:** 2026-11-30  
**Status:** `V10 CONTROLLED DATABASE CUTOVER_COMPLETE — READY FOR MANUAL BROWSER VERIFICATION`

---

## 1. Cutover Authorization
Explicit project-owner authorization granted for controlled local database cutover after formal approval of TO-01 through TO-05 isolated consolidated verification, full database backup verification, and fresh read-only ownership preflight.

## 2. Actual Target Database
- **Host / Port / Schema:** `127.0.0.1:3306/acadlytic` (MySQL 8.x, `dev` profile)

## 3. Application and Outbox Shutdown Confirmation
- Prior backend process listening on port `8080` (PID `28136`) and outbox worker were terminated (`taskkill /PID 28136 /F /T`) before backup and migration.
- Prior frontend process listening on port `5173` (PID `8284`) was terminated (`taskkill /PID 8284 /F /T`).

## 4. Backup Filename, Size and SHA-256 Checksum
- **Backup File:** `backups/pre-tenant-ownership-v10/acadlytic_pre_v10_20261130_220300.sql`
- **Size:** `200,532` bytes
- **SHA-256:** `b7b9f1a4b0684aaab4c56b9ba78ebfd9be5ec3e625629d65465d1e82400969b7`
- **Dump Command:** `mysqldump.exe --no-tablespaces --routines --triggers --events --single-transaction --hex-blob --set-gtid-purged=OFF` (exit code `0`)

## 5. Backup Restore-Rehearsal Result
- Restored into an isolated disposable Docker `mysql:8.0.36` container (`acadlytic_rehearsal`), exit code `0`.
- Verified `flyway_schema_history` V1–V9 (`success = 1` for all 9 entries) and baseline row counts (`colleges = 8`, `users = 9`, `college_registrations = 11`, `outbox_emails = 23`, `audit_events = 190`).

## 6. Fresh Read-Only Preflight Results
- Flyway schema version: `9` (`add user contact phone`), `success = 1`, no failed migrations.
- No active legacy invitation tokens (`0`).
- `V10TenantOwnershipMigrationPreflightCallback` executed prior to V10 DDL/DML and passed all ownership invariants.

## 7. Actual Pre-Migration Row Counts and Role Distribution
- `colleges`: `8` (`ACTIVE / APPROVED`: `5`, `PENDING_VERIFICATION / PENDING`: `3`)
- `users`: `9`
  - `SUPER_ADMIN` (`ACTIVE`): `1`
  - `COLLEGE_ADMIN` (`ACTIVE`): `8`
- `college_registrations`: `11`
- `college_registration_documents`: `38`
- `outbox_emails`: `23`
- `audit_events`: `190`
- `SPRING_SESSION`: `1`

## 8. Go/No-Go Decision
- **GO** — All pre-cutover conditions satisfied.

## 9. V10 Migration Execution Result
- Executed via Spring Boot `dev` profile startup (`mvn spring-boot:run -Dspring-boot.run.profiles=dev`).
- `V10TenantOwnershipMigrationPreflightCallback` and `V10__tenant_ownership_role.sql` completed with zero errors.

## 10. Flyway Schema-History Verification
- Version `10` (`tenant ownership role`): `success = 1`.
- Versions `1`–`9`: untouched, `success = 1`.

## 11. Actual Post-Migration Row Counts and Role Distribution
- `colleges`: `8`
- `users`: `9`
  - `SUPER_ADMIN` (`ACTIVE`): `1`
  - `COLLEGE_OWNER` (`ACTIVE`): `8`
  - `COLLEGE_ADMIN`: `0`
- `college_registrations`: `11`
- `college_registration_documents`: `38`
- `outbox_emails`: `23`
- `audit_events`: `190`
- `SPRING_SESSION`: `1`

## 12. Ownership and Delegated Administrator Invariant Results
- `owners_with_null_college`: `0`
- `duplicate_owner_colleges`: `0`
- `colleges_without_owner`: `0`
- `pending_admin_pointers`: `0`

## 13. Legacy Invitation, Outbox and Session Cleanup Results
- `active_legacy_invitation_tokens`: `0`

## 14. Data Preservation Verification
- All `colleges` (`8`), `users` (`9`), `college_registrations` (`11`), `college_registration_documents` (`38`), `outbox_emails` (`23`), and `audit_events` (`190`) rows preserved with zero unexpected data loss.

## 15. Backend Startup Result
- `Started AcadlyticApplication in 17.585 seconds` on port `8080`.
- `GET http://localhost:8080/actuator/health` returned `{"status":"UP"}`.

## 16. Frontend Startup Result
- Vite dev server started (`VITE v5.4.21 ready in 877 ms`) on port `5173`.

## 17. Actual Application URLs
- **Backend API:** `http://localhost:8080` (`http://localhost:8080/actuator/health`)
- **Frontend UI:** `http://localhost:5173/`

## 18. Remaining Limitations or Blockers
- None.

## 19. Manual Browser Verification Readiness
- Ready for manual browser verification.
