# Acadlytic — Critical V11 Flyway Checksum Mismatch Resolution Report v1.0

**Date:** 2026-12-02  
**Target Database:** `127.0.0.1:3306/acadlytic` (untouched; read-only inspection only)  
**Status:** Source-level resolution prepared and verified in isolated Testcontainers MySQL 8.0.36; shared database awaiting owner backup and `mvn spring-boot:run` cutover authorization.

---

## 1. Exact Root Cause

On `2026-12-01 15:49:12`, an initial version of `V11__structured_correction_requests.sql` (Flyway CRC32 checksum **`934156028`**) was applied to `127.0.0.1:3306/acadlytic`.  
Subsequently, `V11__structured_correction_requests.sql` was modified in-place (before being committed in `b837d94`) to include additional v1.1 schema objects (`college_registrations.version`, `college_document_reviews.review_notes`, `college_correction_requests.version`, `idx_ccr_college_type_status`, and `college_correction_explanations`), changing its resolved Flyway checksum to **`-708278836`**.  
When the latest backend starts against `127.0.0.1:3306/acadlytic`, Flyway validation fails immediately on version `11` (`applied = 934156028` vs `resolved = -708278836`).

---

## 2. Applied Schema vs. Current Migration Differences

Read-only inspection (`SHOW TABLES LIKE 'college_%'` and `SHOW CREATE TABLE ...`) of `127.0.0.1:3306/acadlytic` confirmed:

| Schema Object | Present in `127.0.0.1:3306/acadlytic`? | Required by Latest Backend? |
|---|---|---|
| `college_registration_documents.chk_crd_category` (5 categories) | **Yes** | Yes |
| `college_correction_requests` (17 columns, 6 FKs, 3 CHECKs, `idx_ccr_college_source_reg`, `idx_ccr_college_status`) | **Yes** | Yes |
| `college_registrations.version` (`BIGINT NOT NULL DEFAULT 0`) | **No (Missing)** | Yes (`@Version` on `CollegeRegistration`) |
| `college_document_reviews.review_notes` (`VARCHAR(1000) NULL`) | **No (Missing)** | Yes (`CollegeDocumentReview.reviewNotes`) |
| `college_correction_requests.version` (`BIGINT NOT NULL DEFAULT 0`) | **No (Missing)** | Yes (`@Version` on `CollegeCorrectionRequest`) |
| `idx_ccr_college_type_status` index | **No (Missing)** | Yes |
| `college_correction_explanations` table + `idx_cce_college_revision` index | **No (Missing)** | Yes (`CollegeCorrectionExplanation`) |

---

## 3. Original V11 Recovery Status & Checksum Evidence

- **Recovered Bit-for-Bit:** Restored `V11__structured_correction_requests.sql` to the exact subset matching the applied `127.0.0.1:3306/acadlytic` DDL (`chk_crd_category` 5-category update + `college_correction_requests` table without `version` + 2 indexes).
- **Checksum Proof:**
  - Python Flyway-compatible CRC32 verification of restored `V11__structured_correction_requests.sql`: **`934156028`**.
  - Testcontainers Flyway `target("11")` execution recorded `checksum = 934156028` in `flyway_schema_history`, matching `127.0.0.1:3306/acadlytic` (`934156028`) **100%** without any `flyway repair` or manual `flyway_schema_history` edits.

---

## 4. Required V12 Forward Migration Changes

Created `backend/src/main/resources/db/migration/V12__structured_correction_v1_1_schema.sql` containing ONLY the missing v1.1 schema additions:
1. `ALTER TABLE college_registrations ADD COLUMN version BIGINT NOT NULL DEFAULT 0;`
2. `ALTER TABLE college_document_reviews ADD COLUMN review_notes VARCHAR(1000) NULL;`
3. `ALTER TABLE college_correction_requests ADD COLUMN version BIGINT NOT NULL DEFAULT 0 AFTER created_by_user_id;`
4. `CREATE INDEX idx_ccr_college_type_status ON college_correction_requests (college_id, target_type, resolution_status);`
5. `CREATE TABLE college_correction_explanations (...)` + `CREATE INDEX idx_cce_college_revision ON college_correction_explanations (college_id, revision_id);`

Also added `V12StructuredCorrectionSchemaPreflightCallback.java` (scoped strictly to `TARGET_VERSION = "12"`) verifying `college_correction_requests` exists and none of the V12 columns/tables already exist before non-atomic MySQL DDL executes.

---

## 5. Exact Modified or Created Files

- **Modified:** `backend/src/main/resources/db/migration/V11__structured_correction_requests.sql` (restored to exact checksum `934156028`)
- **Created:** `backend/src/main/resources/db/migration/V12__structured_correction_v1_1_schema.sql`
- **Created:** `backend/src/main/java/com/acadlytic/modules/colleges/migration/V12StructuredCorrectionSchemaPreflightCallback.java`
- **Modified:** `backend/src/test/java/com/acadlytic/modules/colleges/V11StructuredCorrectionMigrationTest.java` (added explicit `V11` checksum `934156028` and `V11 -> V12` rehearsal assertions)
- **Created:** `docs/ui-refinement/internal-application/Acadlytic_V11_Checksum_Mismatch_Resolution_Report_v1.0.md` (this report)

---

## 6. Isolated Migration Verification Results

- **Command:** `cmd /c "cd backend && mvn test -Dtest=V11StructuredCorrectionMigrationTest"` (Testcontainers `mysql:8.0.36`, shared DB untouched)
- **Result:** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`74.53 s`, `BUILD SUCCESS`, exit code `0`)
- **Verified Paths:**
  - Fresh `V1 -> V12` migration (`acadlytic_test`) + Hibernate `ddl-auto: validate` passed.
  - `V10 -> V11 (checksum 934156028) -> V12 (success = 1)` upgrade rehearsal (`acadlytic_v10_rehearsal`) passed, preserving `V1–V10` checksums and legacy `ACTION_REQUIRED` records.
  - Negative `V11` preflight abort (missing `chk_crd_category`) aborted cleanly before DDL.

---

## 7. Safe Database Backup & Cutover Prerequisites

Before applying `V12` to `127.0.0.1:3306/acadlytic`:
1. Stop the outdated backend process on port `8080` (PID `21548`).
2. Take a full logical backup of `127.0.0.1:3306/acadlytic` (e.g., `mysqldump --single-transaction --routines --triggers acadlytic > acadlytic_pre_v12_backup.sql`) and verify the dump is non-empty/readable.
3. Confirm `flyway_schema_history` shows `V11` checksum `934156028` and `college_correction_explanations` does not exist.
4. Obtain explicit owner authorization to start the latest backend (`V12` will auto-apply cleanly on startup).

---

## 8. Exact Next Commands to Restore Backend Startup

```powershell
# 1. Stop the outdated backend on port 8080 (PID 21548)
taskkill /PID 21548 /F

# 2. Backup shared DB before V12 cutover (run via MySQL client or docker exec)
docker exec 4e4c324bd5fc mysqldump -h host.docker.internal -P 3306 -u acadlytic_user -pacadlytic_password --single-transaction acadlytic > acadlytic_pre_v12_backup.sql

# 3. Start the latest backend (validates V1-V11 checksums and applies V12)
cd C:\React\Acadlytic\backend
mvn spring-boot:run
```

---

## 9. Remaining Blockers

- **Shared DB Cutover Pending Owner Authorization:** `127.0.0.1:3306/acadlytic` has **not** been modified; the outdated backend (PID `21548`) is still running on port `8080` until the owner executes or authorizes the backup + restart steps above.
