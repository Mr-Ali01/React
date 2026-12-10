# Acadlytic — Controlled V15 Database Cutover Preparation Report v1.1 — Isolated Rehearsal Evidence

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Predecessor:** `Acadlytic_Phase_05_Controlled_V15_Database_Cutover_Preparation_Report_v1.0.md`  
**Shared Cutover Status:** NOT EXECUTED (Requires separate explicit project-owner authorization)

---

## 1. Backup Integrity Verification

- **Original Backup Path:** `C:\Users\91846\Documents\dumps\Dump20261210 (1).sql`
- **Verified File Size:** `185032` bytes (exact match)
- **Verified SHA-256:** `b81f51c57a75afae9afdbd38f952b389d3248a7ca697fb7e9d0585214da60bdb` (`B81F51C57A75AFAE9AFDBD38F952B389D3248A7CA697FB7E9D0585214DA60BDB`, exact match)
- **Integrity Status:** **PASS** (original backup file untouched and unmodified)

---

## 2. Isolated MySQL 8.4.0 Restoration Evidence

- **Disposable Container:** `acadlytic-v15-rehearsal` (`mysql:8.4.0`), bound strictly to `127.0.0.1:3315:3306` (`utf8mb4` / `utf8mb4_unicode_ci`, `+00:00` UTC, `--log-bin-trust-function-creators=1`).
- **Schema & Server UUID:** `acadlytic` @ `jdbc:mysql://127.0.0.1:3315/acadlytic` (`server_uuid = 3105659d-f441-11f1-9380-ae4484f271dd`).
- **Restoration Result:** `RESTORE_OK` with zero SQL errors.
- **Trigger Restoration Verified (`SHOW TRIGGERS`):**
  - `trg_cdr_prevent_update` (`BEFORE UPDATE ON college_document_reviews`) — PRESENT
  - `trg_cdr_prevent_delete` (`BEFORE DELETE ON college_document_reviews`) — PRESENT

---

## 3. Pre-Migration Restored Baseline

| Check | Observed Value | Expected | Status |
|---|---|---|---|
| MySQL Version / Schema | `8.4.0` / `acadlytic` | `8.4.0` / `acadlytic` | PASS |
| Flyway Baseline | `V14` (`14` successful migrations) | `V14` (`14` migrations) | PASS |
| Total Tables | `28` | `28` | PASS |
| Universities | `1` (`OU` — Osmania University, `ACTIVE`) | `1` | PASS |
| Central Courses | `52` (`29 UG`, `23 PG`, IDs `1..52`, `OU-*` prefixed, `ACTIVE`) | `52` (`29 UG`, `23 PG`) | PASS |
| Central Curricula / Subjects | `0` / `0` | `0` / `0` | PASS |
| Colleges / Users / Registrations | `10` / `12` / `16` | `10` / `12` / `16` | PASS |
| College Courses / Curricula | `1` (`id=1`, `NISM-TEST-2026-01`, `bca`, `UG`, `6`, `ACTIVE`) / `1` (`id=1`, `course_id=1`, `v1`, `2026`, `DRAFT`, `source_central_curriculum_id=NULL`) | `1` / `1` | PASS |
| FK Orphans | `orphan_ccurr=0`, `orphan_courses=0`, `orphan_curricula=0` | `0` | PASS |

---

## 4. V15 Authorization and Migration Results

- **Target Isolation:** Explicitly bound to `jdbc:mysql://127.0.0.1:3315/acadlytic` and schema `acadlytic` (never `localhost:3306/acadlytic`).
- **Authorization Settings Used:** `FLYWAY_TARGET=15`, `ACADLYTIC_V15_CUTOVER_AUTHORIZED=true`, `ACADLYTIC_V15_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3315/acadlytic`, `ACADLYTIC_V15_AUTHORIZED_SCHEMA=acadlytic`.
- **Execution Evidence:**
  - `V15GlobalAcademicCatalogPreflightCallback`: `V15 Global Academic Catalog preflight validation passed for schema 'acadlytic'.`
  - `DbMigrate`: `Successfully applied 1 migration to schema 'acadlytic', now at version v15 (execution time 00:01.225s)`
  - Hibernate Schema Validation (`spring.jpa.hibernate.ddl-auto=validate`): `Initialized JPA EntityManagerFactory for persistence unit 'default'` — **PASS** (`Started AcadlyticApplication in 11.392 seconds`).

---

## 5. Post-Migration Data-Preservation Matrix

| Check | Observed Result | Status |
|---|---|---|
| `flyway_schema_history` | `V14` (`success=1`), `V15` (`success=1`, `global academic catalog and flexible college crud`) | PASS |
| Original Course IDs Preserved | `cc_count=52`, `MIN(id)=1`, `MAX(id)=52` | PASS |
| Canonical Global Course Codes | `cc_univ_null=52`, `cc_ou_prefixed=0` (all `OU-` prefixes normalized) | PASS |
| University–Course Associations | `ucc_count=52`, `ucc_univ_1=52`, `ucc_ou_source=52`, `mapping_mismatches=0` (`source_course_code = CONCAT('OU-', cc.code)`) | PASS |
| Lifecycle Statuses Preserved | `cc_active=52`, `ucc_active=52`, `cc_ug=29`, `cc_pg=23` | PASS |
| Existing College Course & Curriculum | `courses`: `1` (`id=1`, `NISM-TEST-2026-01`, `bca`, `UG`, `6`, `ACTIVE`); `curricula`: `1` (`id=1`, `course_id=1`, `v1`, `2026`, `DRAFT`, `source_central_curriculum_id=NULL`) | PASS |
| Existing Colleges / Users / Registrations | `colleges=10`, `users=12`, `college_registrations=16` | PASS |
| Foreign-Key Integrity | `orphan_ucc=0`, `orphan_courses=0` | PASS |

---

## 6. Actual Importer `DRY_RUN` Output

Executed against `datasets/canonical-releases/osmania-university/04-initial-directory-batch-v1` in read-only `DRY_RUN` mode targeting `jdbc:mysql://127.0.0.1:3315/acadlytic`:

- **Dataset:** `OU-04-INITIAL-DIRECTORY-BATCH` (`datasetFingerprint = d78c2095b2d099658169b7f48fec54f4e73ee595ccb3518b1ef55f796e4713bd`, `academicCertificationRef = ACADLYTIC-OU-DIRECTORY-20261209-01+ACADLYTIC-OU-DIRECTORY-20261209-02`)
- **Verified Target:** `acadlytic @ jdbc:mysql://127.0.0.1:3315/acadlytic [server=3105659d-f441-11f1-9380-ae4484f271dd, MySQL=8.4.0, Flyway=15, historySha256=345004fe8f95762cb616ebc4f31a9103159f22bad26fdba577620240479d8e05]`
- **`valid`:** `true` (`validationErrors = []`)
- **`operationsByEntity`:**
  - `University`: `CREATE: 0`, `SKIP_IDENTICAL: 1`, `REJECT_CONFLICT: 0`
  - `CentralCourse`: `CREATE: 0`, `SKIP_IDENTICAL: 52`, `REJECT_CONFLICT: 0`
  - All other entities (`CentralSubject`, `CentralCurriculum`, `CentralSemester`, `CentralElectiveGroup`, `CentralCurriculumSubject`): `0`
  - **Total:** **`53 SKIP_IDENTICAL`**, **`0 CREATE`**, **`0 CONFLICT`**
- **`actualOperations`:** `[]`
- **`planSha256`:** `97d714517b6266ad09360dbd264ab452a95d809f3ae14fa3e571a43eeaed9609`
- **Before vs. After `DRY_RUN` Table Checksums (`CHECKSUM TABLE`):**
  - `universities`: `1211255312` → `1211255312`
  - `central_courses`: `3907930327` → `3907930327`
  - `university_central_courses`: `3045369183` → `3045369183`
  - `central_subjects`: `0` → `0`
  - `central_curricula`: `0` → `0`
  - `flyway_schema_history`: `3218879539` → `3218879539`
  - `colleges`: `3111811681` → `3111811681`
  - `courses`: `966473993` → `966473993`
  - `curricula`: `497470106` → `497470106`
  - **Database Mutations:** **`0`**

---

## 7. Original Database Preservation

Post-rehearsal read-only verification against `localhost:3306/acadlytic` confirmed:
- `MYSQL_VERSION=8.4.0`, `DATABASE=acadlytic`, `TOTAL_TABLES=28`.
- `flyway_schema_history` remains at **`V14`** (`2026-12-06 14:36:18`).
- `universities=1`, `central_courses=52` (`29 UG`, `23 PG`, all `OU-*` prefixed), `central_curricula=0`, `central_subjects=0`, `colleges=10`, `courses=1`, `curricula=1`, `orphan_central_curricula=0`, `orphan_college_courses=0`.
- `backend/src/main/resources/application.yml` remains at `spring.flyway.target: ${FLYWAY_TARGET:14}` and `app.flyway.v15.cutover-authorized: ${ACADLYTIC_V15_CUTOVER_AUTHORIZED:false}`.

---

## 8. Cleanup Status

- Disposable rehearsal container `acadlytic-v15-rehearsal` stopped and removed (`docker rm -f acadlytic-v15-rehearsal`).
- Task-owned Spring Boot process terminated; `manage_task(list)` confirmed zero background tasks remain running.
- Original backup file `C:\Users\91846\Documents\dumps\Dump20261210 (1).sql` preserved unmodified.

---

## 9. Remaining Blockers

- **None for technical cutover readiness.** Only explicit project-owner authorization and a scheduled maintenance window (stopping backend/client connections to `acadlytic` before executing the authorized V15 cutover) remain.

---

## 10. Final Shared-Cutover Readiness Verdict

**READY_FOR_AUTHORIZED_SHARED_V15_CUTOVER** (contingent on explicit project-owner authorization and maintenance-window execution against `localhost:3306/acadlytic`).
