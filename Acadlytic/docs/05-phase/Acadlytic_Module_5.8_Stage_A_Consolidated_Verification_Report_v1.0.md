# Acadlytic — Module 5.8-A: Consolidated Verification & Deferred Findings Inspection Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-09  
**Parent Phase:** Phase 05 — Academic Structure  
**Execution Stage:** 5.8-A — Focused Verification & Deferred Findings Inspection  
**Final Verdict:** **`READY_FOR_STAGE_B`**  

---

## 1. Executive Summary & Actual Repository Baseline

- **Schema & Migrations:** Flyway `V14` baseline confirmed.
- **Controlled Directory Import (`acadlytic_directory_dry_run.json`):** `1` Osmania University (`OU`) record and `52` Central Courses (`OU-04-INITIAL-DIRECTORY-BATCH`), `0` Central Subjects, `0` Central Curricula.
- **Module 5.7C Importer:** Approved & verified (`3/3 PASS` against Testcontainers MySQL 8.0.36 at V14).
- **Stage A Findings:** All Module 5.5/5.6 Central Academic integration tests (`CentralAcademicAndAdoptionIntegrationTest` 6/6, `CollegeReadContractRemediationTest` 4/4, `SuperAdminDeviationReadContractTest` 3/3, `StructuredCorrectionWorkflowIntegrationTest` 3/3) and Group A/B/C frontend suites (6/7 files, `67/67` tests) **PASSED**. However, **3 material test-suite defects** were confirmed in legacy/shared-context tests (`AcademicSecurityAndConcurrencyIntegrationTest`, `CollegeRegistrationIntegrationTest`, `onboarding-dashboard.test.tsx`), requiring **Stage B** remediation before final Phase 05 closure.

---

## 2. Documentation-to-Implementation Discrepancies

- `AcademicSecurityAndConcurrencyIntegrationTest` (Module 5.3) still calls retired `AcademicCourseService.createCourse(...)` (`Direct blank course creation is retired` in Module 5.5).
- `CollegeRegistrationIntegrationTest.cleanState()` runs `DELETE FROM colleges` without first clearing `courses` (`fk_courses_college_id`), causing FK errors when run in the same Testcontainers MySQL schema after academic tests.
- `onboarding-dashboard.test.tsx` (Module 3.3) has `27` pre-existing fixture drift failures (`/Revision v1/` vs. `Draft — Pending Submission`).

---

## 3. Deferred Findings & Limitations Disposition Matrix

*(Note: Individual `VL-01`–`VL-15` IDs were not present as a numbered `VL-` table in `docs/05-phase/`; all deferred items recorded in Module 5.6C v1.1 Section 7 and Section 2 of this directive are mapped below.)*

| Area / Finding | Disposition | Evidence |
| :--- | :--- | :--- |
| Real MySQL central catalog, adoption & deviation authorization | **`VERIFIED_PASS`** | `CentralAcademicAndAdoptionIntegrationTest` (`6/6 PASS`) |
| College read contracts (CF-B01–CF-B06) | **`VERIFIED_PASS`** | `CollegeReadContractRemediationTest` (`4/4 PASS`) |
| Super Admin deviation & affiliation readback (CF-A01–CF-A02) | **`VERIFIED_PASS`** | `SuperAdminDeviationReadContractTest` (`3/3 PASS`) |
| Structured correction workflow | **`VERIFIED_PASS`** | `StructuredCorrectionWorkflowIntegrationTest` (`3/3 PASS`) |
| Module 5.3 security & concurrency (`createCourse` + suspension race) | **`CONFIRMED_DEFECT`** | `AcademicSecurityAndConcurrencyIntegrationTest` (`0/4` pass: `1` failure, `3` errors) |
| Registration `cleanState` FK isolation | **`CONFIRMED_DEFECT`** | `CollegeRegistrationIntegrationTest` (`0/5` pass: `5` `DataIntegrityViolation` errors) |
| Central Academic Group A/B/C + Registration UI | **`VERIFIED_PASS`** | `6/7` Vitest files (`67/67 PASS`), `tsc -b` (`0` errors), `npm run build` (`PASS`) |
| `onboarding-dashboard.test.tsx` (27 failures) | **`CONFIRMED_DEFECT`** | `12` passed, `27` failed (`39` total) — Module 3.3 fixture drift |
| `testStatusEmailTemplateMapping_ExactKeys` | **`PENDING_MANUAL_VERIFICATION`** | Not in focused academic/registration run |
| Module 5.4 Stage B live acceptance | **`PENDING_MANUAL_VERIFICATION`** | Remains `ON_HOLD` for manual acceptance |

---

## 4. Exact Test Commands Executed & Actual Counts

### Backend (Testcontainers MySQL 8.0.36 at Flyway `v14`)
- **Command:** `mvn -f backend/pom.xml test "-Dtest=CentralAcademicAndAdoptionIntegrationTest,CollegeReadContractRemediationTest,SuperAdminDeviationReadContractTest,AcademicSecurityAndConcurrencyIntegrationTest,CollegeRegistrationIntegrationTest,StructuredCorrectionWorkflowIntegrationTest"`
- **Total:** `Tests run: 25, Failures: 1, Errors: 8, Skipped: 0` (exit code `1`)
  - `CentralAcademicAndAdoptionIntegrationTest`: `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` (**PASS**)
  - `CollegeReadContractRemediationTest`: `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0` (**PASS**)
  - `SuperAdminDeviationReadContractTest`: `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (**PASS**)
  - `StructuredCorrectionWorkflowIntegrationTest`: `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (**PASS**)
  - `AcademicSecurityAndConcurrencyIntegrationTest`: `Tests run: 4, Failures: 1, Errors: 3, Skipped: 0` (**FAIL**)
  - `CollegeRegistrationIntegrationTest`: `Tests run: 5, Failures: 0, Errors: 5, Skipped: 0` (**ERROR**)

### Frontend (Vitest + TypeScript + Production Build)
- **Vitest Command:** `cmd /c "cd frontend && npx vitest run src/test/central-academic-group-a.test.tsx src/test/central-academic-group-b.test.tsx src/test/central-academic-group-c.test.tsx src/test/academic-management.test.tsx src/test/curriculum-builder.test.tsx src/test/register-college.test.tsx src/test/onboarding-dashboard.test.tsx"`
  - **Result:** `6 passed | 1 failed (7 files)`, `67 passed | 27 failed (94 tests)`
  - `onboarding-dashboard.test.tsx`: `12 passed | 27 failed (39)`
  - All 6 Phase 05 / registration suites: `67/67 PASS`
- **Build Command:** `cmd /c "cd frontend && npx tsc -b && npm run build"`
  - **Result:** Exit code `0`, `0` TypeScript errors, `✓ 2471 modules transformed`, `✓ built in 15.84s`.

---

## 5. Confirmed Defects & Stage B Recommendations

1. **HIGH — `AcademicSecurityAndConcurrencyIntegrationTest` (`backend/src/test/java/com/acadlytic/modules/academic/AcademicSecurityAndConcurrencyIntegrationTest.java`):** Update 3 tests from retired `createCourse` to central catalog adoption (or repository setup) and investigate the line 482 suspension race assertion.
2. **HIGH — `CollegeRegistrationIntegrationTest` (`backend/src/test/java/com/acadlytic/modules/colleges/CollegeRegistrationIntegrationTest.java`):** Update `cleanState()` (line 80) to delete child `courses` / `curricula` before `DELETE FROM colleges`.
3. **MEDIUM — `onboarding-dashboard.test.tsx` (`frontend/src/test/onboarding-dashboard.test.tsx`):** Refresh outdated `/Revision v1/` fixtures and XHR mocks.

---

## 6. Final Verdict

**`READY_FOR_STAGE_B`** (No production source code, migrations, or shared database state were modified during Stage A).
