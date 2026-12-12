# Acadlytic — Academic Catalog Expansion
## Stage 06 Consolidated Correction & Final Readiness Report v1.1

**Date:** 2026-12-12  
**Scope:** Implementation and verification of **BD-ACE-05** (allow `PLATFORM_DEFAULT` for both global and university-associated `CentralCurriculum` templates while preserving `VERIFIED_OFFICIAL` exclusively for university-associated templates).  
**Status:** **READY FOR OWNER MANUAL ACCEPTANCE** (Automated backend, frontend, TypeScript, and Vite production build checks pass; live authenticated Super Admin / College API & UI verification remains pending owner login and runtime restart).

---

## 1. Executive Summary

- **BD-ACE-05 Implemented:** University-associated `CentralCurriculum` templates can now be marked as `PLATFORM_DEFAULT` and published for adoption by Colleges affiliated with that University, without misrepresenting them as `VERIFIED_OFFICIAL`.
- **Zero Schema Migration Required:** `SHOW CREATE TABLE central_curricula` on `127.0.0.1:3306/acadlytic` confirmed `chk_ccurr_verif_status` only constrains `verification_status IN ('UNVERIFIED','PLATFORM_DEFAULT','VERIFIED_OFFICIAL')`, with no database constraint coupling `PLATFORM_DEFAULT` to `university_id IS NULL`.
- **Automated Verification Passed:**
  - Backend integration test `BdAce05PlatformDefaultIntegrationTest`: **1/1 PASS** (`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`) against disposable MySQL 8.4.0 (Flyway V17).
  - Frontend component & workflow tests (`src/test/bd-ace-05-platform-default.test.tsx`): **3/3 PASS**.
  - Frontend TypeScript (`npx tsc -b`) and Vite production build (`npm run build`): **PASS**.
- **Persistent Database Untouched:** Verified read-only counts on `127.0.0.1:3306/acadlytic` remain `1` University, `52` Global Courses, `52` OU associations, `740` Central Subjects, `14` Central Curricula (all `14` in `DRAFT` / `UNVERIFIED`, `0` published), `72` Central Semesters, `94` Central Elective Groups, and `634` Central Curriculum Subject assignments.

---

## 2. Preserved Baseline & Guardrails

- **No New Migrations:** Flyway V1–V17 remain unmodified.
- **No Persistent Catalog Mutations:** Zero Curricula were verified, marked as default, published, or adopted in `127.0.0.1:3306/acadlytic`.
- **No Unrelated Changes:** Existing uncommitted Phase 06 changes, `DBR-06-01–03`, `DV-06-01–10`, `ACE-REF-01`, backups, and authorization receipts remain preserved.
- **No Password Resets / No Full-Suite Reruns:** Only targeted BD-ACE-05 verification and build checks were executed.

---

## 3. Schema Preflight Verification

Inspected `SHOW CREATE TABLE central_curricula` on `127.0.0.1:3306/acadlytic`:
- `chk_ccurr_verif_status` enforces only enum membership `('UNVERIFIED','PLATFORM_DEFAULT','VERIFIED_OFFICIAL')`.
- No database-level check couples `PLATFORM_DEFAULT` to `university_id IS NULL`.

---

## 4. Backend Changes

Updated `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`:
- **`markAsPlatformDefault`:** Removed the restriction rejecting `universityId != null`, allowing both global and university-associated `DRAFT` templates to be marked `PLATFORM_DEFAULT`.
- **`updateCentralCurriculum`:** Removed the restriction blocking `PLATFORM_DEFAULT` on university-associated `DRAFT` updates.
- **`cloneCentralCurriculum`:** Preserves `PLATFORM_DEFAULT` when `req.platformDefault()` is `true` or when cloning within the same `universityId` from a `PLATFORM_DEFAULT` source.
- **`verifyCentralCurriculum`:** Preserved `VERIFIED_OFFICIAL` restriction to university-associated templates only (global templates remain ineligible for `VERIFIED_OFFICIAL`).
- **`CourseAdoptionService`:** Verified existing `isTemplateVisibleToCollege` and `validateEligibleCentralAccess` already permit `PUBLISHED` + `PLATFORM_DEFAULT` for university-associated Curricula while enforcing same-university isolation and excluding `UNVERIFIED` templates.

---

## 5. Frontend Changes

- **`frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`:**
  - `PLATFORM_DEFAULT` badge uses the `'info'` variant.
  - `Verify Official` action is hidden when `curriculum.universityId == null`.
  - Updated `markDefault` confirmation modal copy to state it marks the template as an Acadlytic reference template, not an official university certification.
- **`frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx`:**
  - `PLATFORM_DEFAULT` badge uses the `'info'` variant.
  - `Verify` action is hidden when `cur.universityId == null`.
  - Updated `platformDefault` modal text accordingly.
- **`frontend/src/components/academic/AdoptCourseModal.tsx`:**
  - Updated template count wording from `'verified template(s)'` to `'eligible template(s)'`.
  - `PLATFORM_DEFAULT` preview badge displays `'Platform Default (Reference Template)'` with `variant="info"`.

---

## 6. Automated Verification Evidence

| Check | Command | Result |
|---|---|---|
| Backend Integration (`BD-ACE-05`) | `mvn -f backend/pom.xml test "-Dtest=BdAce05PlatformDefaultIntegrationTest"` | **PASS** (`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, MySQL 8.4.0 Testcontainers, Flyway V17) |
| Frontend Component Tests (`BD-ACE-05`) | `npx vitest run src/test/bd-ace-05-platform-default.test.tsx` | **PASS** (`1` file, `3/3` tests passed) |
| Frontend TypeScript Check | `npx tsc -b` | **PASS** (exit code `0`) |
| Frontend Production Build | `npm run build` (`tsc && vite build`) | **PASS** (exit code `0`, `dist/` built) |

### Backend Test Coverage (`BdAce05PlatformDefaultIntegrationTest`)
- Rejects `ROLE_COLLEGE_OWNER` calling `SuperAdminCentralCatalogController.markAsPlatformDefault` (`AccessDeniedException` / 403).
- Rejects stale optimistic version (`AppException`).
- Marks university-associated `DRAFT` as `PLATFORM_DEFAULT` while preserving `universityId`.
- Allows global `DRAFT` -> `PLATFORM_DEFAULT` and rejects `VERIFIED_OFFICIAL` on global `DRAFT`.
- Rejects publishing `UNVERIFIED` `DRAFT` and rejects adopting `UNVERIFIED` templates.
- Publishes university-associated `PLATFORM_DEFAULT` and verifies `VERIFIED_OFFICIAL` cannot be applied post-publish.
- Verifies affiliated College (OU) discovers and adopts the published university-associated `PLATFORM_DEFAULT` template while cross-university College (JNTU) is rejected.

### Frontend Test Coverage (`bd-ace-05-platform-default.test.tsx`)
- Renders distinct `Mark Platform Default` and `Verify Official` actions for university-associated `DRAFT`, sends `{ expectedCurriculumVersion }`, and refreshes to `Platform Default` badge.
- Hides `Verify Official` for global templates and surfaces `409` conflict errors cleanly.
- Renders `1 eligible template` and `Platform Default (Reference Template)` badge (without `Verified Official Template`) in `AdoptCourseModal` preview for a published university-associated `PLATFORM_DEFAULT` template.

---

## 7. Persistent Database Preservation Check

Read-only query executed against `127.0.0.1:3306/acadlytic` after all code and test runs:

| Entity | Observed Count | Expected Baseline | Status |
|---|---:|---:|---|
| `universities` | 1 | 1 | Preserved |
| `central_courses` | 52 | 52 | Preserved |
| `university_central_courses` | 52 | 52 | Preserved |
| `central_subjects` | 740 | 740 | Preserved |
| `central_curricula` | 14 | 14 | Preserved |
| `central_curricula` (`DRAFT` + `UNVERIFIED`) | 14 | 14 | Preserved |
| `central_semesters` | 72 | 72 | Preserved |
| `central_elective_groups` | 94 | 94 | Preserved |
| `central_curriculum_subjects` | 634 | 634 | Preserved |

---

## 8. Unexecuted Live Verification & Runtime Note

- **Live Authenticated API/UI Not Executed:** `.env` has an empty `SUPER_ADMIN_PASSWORD`, so authenticated live `SUPER_ADMIN` / College API and browser checks were not executed.
- **Runtime Restart Required:** The currently running backend (`mvn spring-boot:run`) and frontend (`npm run dev`) background processes were started before the `BD-ACE-05` source edits and should be restarted before manual acceptance.

---

## 9. Manual Acceptance Checklist (Owner)

1. Restart the backend (`mvn -f backend/pom.xml spring-boot:run`) and frontend (`npm run dev`) so the `BD-ACE-05` changes are active.
2. Log in as `SUPER_ADMIN` and open `/admin/central-catalog/curricula/:curriculumId` (or a Course's Curricula list) for one of the 14 Osmania University `DRAFT` / `UNVERIFIED` templates.
3. Confirm both **Mark Platform Default** and **Verify Official** actions are visible for university-associated drafts, and **Verify Official** is hidden for global drafts.
4. Confirm the `Mark Platform Default` modal clearly states it marks an Acadlytic-provided reference template (not official university certification).
5. *(When ready to publish)* Mark a university-associated draft as `PLATFORM_DEFAULT`, publish it, then log in as an OU-affiliated College (`AVCAS-TEST-001`) and confirm `AdoptCourseModal` displays `eligible template(s)` and `Platform Default (Reference Template)` in the preview.

---

## 10. Modified & Created Files

- **Modified:**
  - `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
  - `frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`
  - `frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx`
  - `frontend/src/components/academic/AdoptCourseModal.tsx`
- **Created:**
  - `backend/src/test/java/com/acadlytic/modules/academic/BdAce05PlatformDefaultIntegrationTest.java`
  - `frontend/src/test/bd-ace-05-platform-default.test.tsx`
  - `docs/academic-catalog-expansion/Acadlytic_Academic_Catalog_Expansion_Stage_06_Consolidated_Correction_and_Final_Readiness_Report_v1.1.md`
