# Acadlytic — Module 6.7 Stage A: Consolidated Manual Verification Environment Preparation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Stage:** Module 6.7 Stage A — Non-Destructive Inspection & Manual Verification Environment Preparation  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Module 6.1 `APPROVED & CLOSED` (`337e5ed`); Modules 6.2–6.6 technically `APPROVED` (uncommitted); MySQL `8.4.0`, Flyway `V17` (`44` tables).

---

## 1. Documentation Inspected

- [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md) (Project identity, boundaries, Phase 05 closure, Phase 06 Module 6.1 closure & `DBR-06-01`).
- [api-architecture.md](file:///C:/React/Acadlytic/docs/05-architecture/api-architecture.md) and [data-ownership.md](file:///C:/React/Acadlytic/docs/05-architecture/data-ownership.md).
- [Acadlytic_Phase_06_Consolidated_Implementation_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/06-phase/Acadlytic_Phase_06_Consolidated_Implementation_Plan_v1.1.md) (`BD-06-01`–`18`, `IG-06-01`–`18`).
- [Acadlytic_V17_Controlled_Database_Cutover_and_Runtime_Baseline_Update_Report_v1.0.md](file:///C:/React/Acadlytic/docs/06-phase/Acadlytic_V17_Controlled_Database_Cutover_and_Runtime_Baseline_Update_Report_v1.0.md).
- [Acadlytic_Module_6.5_Final_Atomicity_Correction_Report_v1.3.md](file:///C:/React/Acadlytic/docs/06-phase/Acadlytic_Module_6.5_Final_Atomicity_Correction_Report_v1.3.md).
- [Acadlytic_Module_6.6_Implementation_and_Focused_Verification_Report_v1.0.md](file:///C:/React/Acadlytic/docs/06-phase/Acadlytic_Module_6.6_Implementation_and_Focused_Verification_Report_v1.0.md).
- Runtime configs: [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml), [application-dev.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application-dev.yml), [vite.config.ts](file:///C:/React/Acadlytic/frontend/vite.config.ts), [package.json](file:///C:/React/Acadlytic/frontend/package.json).

---

## 2. Git & Save-Conflict Inspection Findings

- **Git Repository & `HEAD`:** Parent repository at `C:\React`, branch `main`, `HEAD` at `337e5ed` (`docs(phase-06): formally close Module 6.1 and record V17 runtime baseline`).
- **Save-Conflict Files Inspected (Preserved Untouched):**
  1. [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java): Modified vs `HEAD` (`488` diff lines in `git diff --stat`). Token-level comparison ignoring whitespace and `//` line comments shows **zero functional changes** (only IDE formatter line-wrapping, indentation, and 3 Javadoc `*` characters on wrapped `/**` comments).
  2. [V6DocumentLevelReviewMigrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/colleges/V6DocumentLevelReviewMigrationTest.java): Modified vs `HEAD` (`2,175` diff lines in `git diff --stat`). Token-level comparison ignoring whitespace shows **100% code identity** (`41,346` non-whitespace/non-comment characters in both `HEAD` and disk) — formatting/indentation changes only.
- **Preserved Phase 06 Working-Tree Changes:**
  - Tracked modified files: `backend/pom.xml`, `CourseRepository.java`, `AuditEventType.java`, `AuditEventRepository.java`, `navigation.ts`, `routes/index.tsx`, `queryKeys.ts`.
  - Untracked Module 6.2–6.6 controllers, DTOs, entities, repositories, services, integration tests, frontend pages/hooks/services/tests, and `docs/06-phase/` reports.
- **Unrelated Parent-Repo Entries:** Untracked sibling items under `C:\React` (`../.github/`, `../01basicreact/`, `../resultPoint/`, `../Acadlytic.zip`, etc.) remain untouched and excluded from `Acadlytic` verification.

---

## 3. Actual Runtime & Database Baseline

### 3.1 Application Runtime & Configuration
- **Backend URL:** `http://localhost:8080` (`spring.profiles.active: dev`, `FLYWAY_TARGET: 17`, `app.flyway.v17.cutover-authorized: false`).
- **Backend Health:** `GET http://localhost:8080/api/v1/health` → `200 OK` (`environment: "dev"`, `database: "CONNECTED"`, `status: "UP"`).
- **CRITICAL RUNTIME FINDING (Stale JVM):** The currently running backend process (`task-6683`, started `2026-12-11T06:46:45Z` during Module 6.1 cutover) is serving **Module 6.1 only**, confirmed via `GET http://localhost:8080/api-docs`:
  - `/api/v1/college/academic-years` → `true`
  - `/api/v1/college/batches` → `false`
  - `/api/v1/college/students` → `false`
  - `/api/v1/college/students/registrations` → `false`
  - `/api/v1/college/student-imports` → `false`
  - `/api/v1/college/promotions/preview` → `false`
  - `/api/v1/college/lifecycle/summary` → `false`
- **Frontend URL:** `http://localhost:5173` (`200 OK`), Vite dev server proxying `/api` to `http://localhost:8080`.

### 3.2 Database Baseline (`127.0.0.1:3306/acadlytic`, Read-Only Verified)
- **MySQL Version:** `8.4.0`
- **Active Schema:** `acadlytic` (`44` tables)
- **Flyway History:** `17` total migrations, `17` succeeded, `0` failed, latest rank `17` (`17 | student records and enrollment schema | 1`).
- **Cutover Guard:** `app.flyway.v17.cutover-authorized` defaults to `false` (fail-closed).
- **Existing Catalog & Phase 06 Counts:**
  - `universities`: `1` (`OU` — `Osmania University`, `ACTIVE`)
  - `central_courses`: `52` `ACTIVE`
  - `academic_years`: `2` (both under College `1`)
  - `course_batches`, `batch_sections`, `mentors`, `section_mentor_allocations`, `student_id_sequences`, `students`, `student_documents`, `student_enrollments`, `student_semester_enrollments`, `student_subject_allocations`, `student_lifecycle_events`, `student_import_jobs`, `student_import_rows`: all `0` rows.

---

## 4. Available Verification Accounts & Academic Data

*(Passwords/secrets intentionally omitted.)*

| Entity / Role | Identifier / Email | College | Status | Existing Academic Data |
|---|---|---|---|---|
| `SUPER_ADMIN` | `owner@acadlytic.com` (`id=1`) | `NULL` | `ACTIVE` | Platform governance / negative `403` verification |
| `COLLEGE_OWNER` | `qa.acadlytic@example.com` (`id=2`) | `1` — `Aster Valley College of Arts & Science` (`AVCAS-TEST-001`) | `ACTIVE` | `2` Academic Years (`2026-2027` current `ACTIVE`, `2028` `ACTIVE`); `0` Courses; `0` Curricula |
| `COLLEGE_OWNER` | `admin.ahit@example.com` (`id=3`) | `2` — `Apex Horizon Institute of Technology` (`AHIT-VERIF-001`) | `ACTIVE` | `0` Academic Years; `0` Courses; `0` Curricula |
| `COLLEGE_ADMIN` | `aam@gmail.com` (`id=10`) | `2` — `Apex Horizon Institute of Technology` (`AHIT-VERIF-001`) | `ACTIVE` | Shared College `2` admin account |
| `COLLEGE_OWNER` | `verif-owner-20261205@acadlytic.local` (`id=12`) | `10` — `Acadlytic Phase 05 Verification College` (`VERIF-P05-20261205`) | `ACTIVE` | `0` Academic Years; `1` Course (`id=1`, `NISM-TEST-2026-01`, `bca`, `6` sem, `ACTIVE`); `1` `DRAFT` Curriculum (`id=1`, `v1`, `1` sem, `0` subjects) |
| Other `ACTIVE` Colleges | Colleges `3, 4, 5, 6, 9` | `NISM-*`, `DEF01-*` | `ACTIVE` | `0` Academic Years; `0` Courses; `0` Curricula |
| Ineligible Colleges | Colleges `7` (`DEF01-TEST-003`), `8` (`SIDDHARTH-0758`) | — | `PENDING_VERIFICATION` | Excluded from operational testing |

---

## 5. Missing Prerequisites

1. **Mandatory Backend Restart:** Stop the stale Module 6.1 backend (`task-6683`) and start the backend from the current workspace so Modules 6.2–6.6 APIs and `poi-ooxml` / `opencsv` dependencies are active on `http://localhost:8080`.
2. **Published Multi-Semester Curriculum & Target Academic Year in One Verification College:**
   - Currently **no College** has a `PUBLISHED` Curriculum with `>= 2` Semesters, `CORE`/`NON_CREDIT` Subjects/Labs, and `ELECTIVE` groups.
   - College `1` (`AVCAS-TEST-001`) already has `2` `ACTIVE` Academic Years (`2026-2027` current, `2028` upcoming), making it the fastest candidate if a multi-semester Course/Curriculum is adopted/created and published there; alternatively, College `10` (`VERIF-P05-20261205`) already has a 6-semester `bca` Course (`id=1`) with a `DRAFT` Curriculum (`id=1`) that only needs Semesters 1–2 subjects/electives, publishing, and 2 Academic Years.
3. **Owner Login Credentials:** Project owner must authenticate via `http://localhost:5173/login` with known credentials for the selected verification account.

---

## 6. Recommended Safe Manual Testing Environment

- **Primary Verification College:** **College `1` (`AVCAS-TEST-001`, `qa.acadlytic@example.com`)** (already has `2` `ACTIVE` Academic Years for DBR-06-01 and Semester Promotion) **or** **College `10` (`VERIF-P05-20261205`, `verif-owner-20261205@acadlytic.local`)** (already has `bca` Course `id=1`). Use **College `2` (`AHIT-VERIF-001`, `admin.ahit@example.com` + `aam@gmail.com`)** if verifying `COLLEGE_OWNER` + `COLLEGE_ADMIN` shared access or cross-tenant isolation against College `1`/`10`.
- **Safe Isolated Test-Data Plan (Executed Only After Backend Restart / Owner Authorization):**
  1. **Academic Years (6.1 + `DBR-06-01`):** Verify existing `2026-2027` (`is_current=1`) & `2028` on College `1` (or create `2026-2027` current + `2027-2028` target on College `10`), edit, set-current, and closure guard.
  2. **Course & Published Curriculum Prerequisite:** Adopt/create Course 1 (e.g., `BCA`, `6` Semesters) with `PUBLISHED` Curriculum `v1` containing Semester 1 & Semester 2 (`CORE` Theory + `LAB`, `NON_CREDIT`, and an `ELECTIVE` group with `>= 2` options) + optional Course 2 (`MCA`, `4` Semesters, `PUBLISHED`) for subsequent-enrollment ID reuse.
  3. **Batches, Sections & Mentors (6.2):** Create `Batch` (`section_required=true`, `intake_capacity=60`), Sections (`A`, `B`), Mentors, and non-overlapping Roll Number Mentor allocations; verify curriculum `reopenToDraft` is blocked (`409`) once used by a Batch.
  4. **Individual Registration, Profile & Subject/Elective Allocation (6.3–6.4):** Test `SAVE_DRAFT` (verify `student_code` stays `NULL`), `REGISTER`, `REGISTER_AND_ENROLL` (verify Student ID generation, auto-allocated `CORE`/`NON_CREDIT` snapshots, elective selection, lateral Sem 3 entry, subsequent Course enrollment Student ID reuse, and enrollment-specific Hall Ticket correction).
  5. **Bulk Import (6.5):** Download XLSX & CSV templates, test mixed valid/invalid rows (including numeric/leading-zero Hall Ticket rejection), preview, confirm import (`REGISTER_AND_ENROLL` vs `REGISTER`), and verify Student Directory / Profile reuse.
  6. **Semester Promotion & Lifecycle/Section Transfers (6.6):** Preview & execute Sem 1 → Sem 2 promotion into target Academic Year, verify `ADMITTED → ACTIVE`, `ACTIVE ↔ ON_HOLD`, Section transfer capacity/roll checks, and terminal `COMPLETED`/`DISCONTINUED` capacity release.

---

## 7. Deferred Tracker (Preserved)

| ID | Description | Status |
|---|---|---|
| `DBR-06-01` | Academic Years functional behavior and data handling/presentation concerns (exact details pending) | Deferred to Module 6.7 |
| `DV-06-01`–`04` | Deferred manual acceptance for Modules 6.2–6.5 | Deferred to Module 6.7 Stage B |
| `DV-06-05` | Dependency vulnerability scan and XLSX aggregate resource-limit verification | Deferred to Module 6.7 |
| `DV-06-06` | Promotion and lifecycle manual acceptance | Deferred to Module 6.7 Stage B |
| `DV-06-07` | Historical academic placement | Deferred to Module 6.7 / post-6.6 review |
| `DV-06-08` | Multiple Enrollment status consistency | Deferred to Module 6.7 |
| `DV-06-09` | Terminal lifecycle and capacity integrity | Deferred to Module 6.7 |
| `DV-06-10` | IDE save conflicts (`GenericAcademicDatasetImporter.java`, `V6DocumentLevelReviewMigrationTest.java`) and unrelated Git changes | Inspected (formatting-only); resolution deferred to owner review |

---

## 8. Stage B Readiness Verdict

**CONDITIONALLY READY — PREREQUISITES IDENTIFIED.**  
Database (`127.0.0.1:3306/acadlytic` at **Flyway V17**, `44` tables, fail-closed `cutover-authorized: false`) and frontend (`http://localhost:5173`) are healthy, and the two IDE save-conflict files contain zero functional regressions. **Before Stage B manual acceptance begins**, the running backend JVM (`task-6683`) must be restarted to load Modules 6.2–6.6, and a verification College must have `>= 2` `ACTIVE` Academic Years plus a `PUBLISHED` multi-semester Curriculum with Subjects/Labs and Electives.
