# Acadlytic — Module 5.4 Detailed Verification Plan v1.0

**Date:** 2026-12-05  
**Phase:** Phase 05 — Academic Structure  
**Module:** 5.4 — Focused Integrated Verification  
**Status:** `MODULE 5.4 DETAILED VERIFICATION PLAN v1.0 — READY FOR EXECUTION APPROVAL`  
**Module 5.4 Execution:** `NOT_STARTED`  

---

## 1. Executive Summary

Module 5.4 is the final focused integration, defect-discovery, and acceptance verification gate for **Phase 05 (Academic Structure)**. It introduces no new business features and leaves student enrollment, academic years/cohorts, faculty, examinations, grading, regulation limits, and Phase 13 full-project regression out of scope.

This plan consolidates:
- Confirmed **V13 runtime baseline** (`spring.flyway.target: ${FLYWAY_TARGET:13}`, fail-closed V13 safeguards intact).
- **4 deferred backend observations** (`BV-01`–`BV-04`).
- **3 deferred frontend observations** (`FV-01`–`FV-03`, including concrete code-level findings in `useAcademic.ts` and `CloneCurriculumModal.tsx`).
- **7 integrated E2E workflow groups** (`E2E-01`–`E2E-07`) and **7-design visual acceptance** (`P01`–`P04`, `D01`–`D03`).
- **Essential existing regression** and a compact, dependency-ordered execution sequence.

---

## 2. Approved Phase 05 Baseline

- **Module 5.1 (Schema & Entity Foundation):** Approved (`5/5 PASS`, isolated MySQL `8.0.36`).
- **Module 5.2 (Backend Services & REST APIs):** Approved (`8/8 PASS` — `5/5` integration + `3/3` unit).
- **Module 5.3 (Frontend Management UI):** Approved (`10/10 PASS` Vitest, `0` TS errors, clean `vite build`) + 7 visual designs approved.
- **V13 Controlled Cutover:** Approved & Closed (`127.0.0.1:3306/acadlytic` on **MySQL 8.4.0** migrated to `V13`, `checksum = -724201971`, `20` tables, `100%` data preservation).

### Documentation Correction (vs. Module 5.3 Final Verification Report v1.1)
- `Acadlytic_Module_5.3_Final_Verification_Report_v1.1.md` inadvertently referred to a *"PostgreSQL V13 database"*.
- **Authoritative Correction:** The database engine is **MySQL** (`MySQL Community Server 8.4.0` on the shared server; `MySQL 8.0.36` in earlier isolated automated tests), and `V13` is the Flyway schema migration version. *(Historical reports are preserved unmodified.)*

---

## 3. V13 Runtime Configuration Update Evidence (Task A)

- **Exact Change (`backend/src/main/resources/application.yml`):**
  `spring.flyway.target: ${FLYWAY_TARGET:12}` -> `spring.flyway.target: ${FLYWAY_TARGET:13}`
- **Unchanged Fail-Closed Safeguards:** `app.flyway.v13.cutover-authorized: ${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}`, blank `authorized-jdbc-url` / `authorized-schema`, `V13AcademicStructurePreflightCallback`, `ddl-auto: validate`, and `V1`–`V13` SQL files.
- **Verification Results (no `FLYWAY_TARGET` env override set):**
  - Read-only shared DB (`127.0.0.1:3306/acadlytic`): `MySQL 8.4.0`, `V13` (`checksum = -724201971`, `success = 1`), `6` academic tables present.
  - Normal `dev` startup: validated `13` migrations (`00:00.063s`), `Current version of schema acadlytic: 13`, `0` migrations executed, Hibernate `ddl-auto: validate` passed, `Tomcat` started on `8080`, `GET http://127.0.0.1:8080/actuator/health` -> `200 {"status":"UP"}`. Process stopped cleanly after check.

---

## 4. Existing Verification Evidence Inventory (Reused)

| Scope | Existing Evidence | Reused? |
| :--- | :--- | :---: |
| V13 schema, preflight callback, snapshots, basic constraints | `V13AcademicStructureMigrationTest` (`5/5 PASS`, MySQL `8.0.36`) | Partial (close MySQL `8.4.0` gap in `BV-04`) |
| Academic CRUD, lifecycle, locking, fresh-TX versioning | `AcademicStructureIntegrationTest` (`2/2`), `AcademicSecurityAndConcurrencyIntegrationTest` (`3/3`), `ElectiveFeasibilityValidatorUnitTest` (`3/3`) | Yes (extend for `BV-01`–`BV-03`) |
| Frontend access, P01–P04 rendering, 409 recovery, locks | `academic-management.test.tsx` (`5/5`), `curriculum-builder.test.tsx` (`5/5`) | Yes (extend for `FV-01`–`FV-03`) |

---

## 5. Deferred Backend Verification Scenarios (`BV-01`–`BV-04`)

| ID | Objective | Environment | Preconditions & Steps | Expected Result & Evidence | Priority |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **BV-01** | **Actual `CollegeManagementService` Suspension Race** | Isolated Testcontainers MySQL (`8.4.0` or `8.0.36`) | Replace simulated `collegeRepository.findByIdWithLock` with real `CollegeManagementService` suspension + concurrent `AcademicCourseService.createCourse` using 2-thread `CountDownLatch`. | Consistent College-first lock ordering; post-lock fresh status check rejects academic mutation (`COLLEGE_SUSPENDED`); 0 committed academic rows or false audit events. Gap in `AcademicSecurityAndConcurrencyIntegrationTest`. | **P0** |
| **BV-02** | **Genuine Mid-Deletion Transactional & Audit Rollback** | Isolated Testcontainers MySQL | Inject failure (e.g., proxy/spy or DB exception) *after* child `curriculum_subjects`/`semesters` deletion and audit write inside `deleteDraftCurriculum`. Compare state in fresh `REQUIRES_NEW` TX. | Full rollback: `Curriculum`, `Semester`s, `ElectiveGroup`s, `CurriculumSubject`s, versions, and audit events preserved identically. Gap in `AcademicStructureIntegrationTest`. | **P0** |
| **BV-03** | **Non-Academic Pessimistic Lock Exception Regression** | Isolated Testcontainers MySQL | Trigger `PessimisticLockingFailureException` in an existing non-academic module (e.g., College registration/review lock) and inspect HTTP response + TX rollback. | `409 LOCK_CONFLICT` contract preserved, TX rolls back cleanly, no academic error semantics leaked. Code inspected in `GlobalExceptionHandler.java` (lines 153–159); runtime test gap. | **P1** |
| **BV-04** | **Actual V13 Constraint Enforcement on MySQL `8.4.0`** | Disposable `mysql:8.4.0` container (`lower_case_table_names=1`) | Reuse `V13AcademicStructureMigrationTest` baseline; add targeted negative SQL/JPA probes on `8.4.0` for composite tenant FKs, cross-curriculum/semester rejection, `effective_code` (`COALESCE`), `uq_cs_semester_effective_code`, `NON_CREDIT` 0-credit, NULL-safe marks `CHECK`, and elective group link `CHECK`. | All invalid inserts/updates fail with expected MySQL `8.4.0` constraint errors; valid edge cases succeed. Closes `8.0.36`-vs-`8.4.0` gap. | **P0** |

---

## 6. Deferred Frontend Verification Scenarios (`FV-01`–`FV-03`)

| ID | Objective & Code Inspection Finding | Environment | Steps | Expected Result & Evidence | Priority |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **FV-01** | **Same-College Auth Context Isolation** *(Finding: `useAcademic.ts` `useAcademicAccess` & cache syncs only check `collegeId`, not `user.id` / `user.role`)* | Vitest / RTL (mocked API) | Start delayed query/mutation as `COLLEGE_OWNER` (`collegeId=101`), switch to `COLLEGE_ADMIN` (`collegeId=101`) or logout/re-login before response resolves. | Delayed response from prior auth identity/session generation must NOT repopulate current account cache or update UI. Narrow remediation proposal: include `user?.id` / session generation in `queryKeys.academic` and async sync guards. | **P0** |
| **FV-02** | **Failed Authoritative Refetch After Successful Mutation** | Vitest / RTL | Mock structural mutation (`createSemester` / `assignSubject`) returning success (advancing backend version), followed by `getCurriculumDetail` failing (`500`/network error). | Outdated Curriculum tree is NOT presented as current; unsafe subsequent mutations blocked; UI clearly distinguishes committed mutation from failed refresh and offers explicit recovery without duplicating the mutation. | **P0** |
| **FV-03** | **DRAFT Clone Source-Version Conflict** *(Finding: `CloneCurriculumModal.tsx` lines 59–65 read stale closure `source.version` without `pendingReconcile` + `useEffect`)* | Vitest / RTL | Open `CloneCurriculumModal` on `DRAFT` source (`v3`), advance source on server (`v4`), submit clone -> `409`, click `Use Latest Revision`. | Initial submit sends `expectedSourceVersion: 3`; no auto-retry; `Use Latest Revision` updates captured source version to `v4` and reconciles label for deliberate review; retry creates independent `DRAFT` without altering source. | **P0** |

---

## 7. Integrated Academic Workflow Checklist (`E2E-01`–`E2E-07`)

Execute in order using a **dedicated disposable verification College** and clearly prefixed records (e.g., `VERIF-BCA`, `VERIF-CS101`):
- **E2E-01 (Navigation & Access):** `COLLEGE_OWNER` & `COLLEGE_ADMIN` access; `SUPER_ADMIN` & suspended/unapproved College rejected; sidebar `Courses` / `Subjects & Labs`; dashboard `Active Courses` KPI.
- **E2E-02 (Course Management):** Create active Course, search/filter, edit metadata, duplicate code `409`, create Curriculum, verify Course code lock post-dependency, dependency-aware delete, deactivate/reactivate, inactive Course `DRAFT`-only rule.
- **E2E-03 (Subjects & Labs Catalog):** Create Theory & Lab, edit, search/filter, activate/deactivate, duplicate code `409`, inactive Subject excluded from new assignments, dependency-aware code/delete restrictions.
- **E2E-04 (Curriculum Configuration):** Create `DRAFT`, add Semesters, add `CORE`, `LAB`, `NON_CREDIT` (`0.00`), fractional credits, nullable marks vs invalid passing>max, optional `assignmentCode` (`effective_code`), edit/remove, historical snapshot & explicit refresh.
- **E2E-05 (Elective Groups):** Create Elective Group (`min/max`, `required_credits`), assign options, verify available vs required credits (not summing alternatives), infeasible group rejected on Publish, feasible group publishes.
- **E2E-06 (Publication & Lifecycle):** Reject incomplete Publish, publish valid `DRAFT`, verify structural immutability, clone into independent `DRAFT`, verify snapshots preserved, coexist multiple published versions, archive published version, verify archived read-only, clone-source delete restriction.
- **E2E-07 (Security & Concurrency):** Cross-tenant `403`/`404`, nested `courseId`/`curriculumId` mismatch, stale entity & aggregate `409` conflicts, same-curriculum mutation lock, session/CSRF behavior (use isolated integration tests for timing-sensitive concurrency).

---

## 8. Seven-Design Visual Acceptance Checklist

Compare actual rendered browser screenshots (Light & Dark themes, desktop + responsive, keyboard focus, loading/empty/error/read-only states) against the 7 approved reference images (owner must provide/confirm reference images during visual review):

| ID | Screen / Modal | Key Visual & Functional Adaptations Preserved |
| :---: | :--- | :--- |
| **P01** | Revised Courses Management | Shell, KPIs, filters, table; approved column removals preserved |
| **P02** | Course Details & Curriculum Versions | Header metadata, version table, lifecycle actions; no unsupported Recent Activity |
| **P03** | Curriculum Builder | Semester sidebar, assignment/elective tables, readiness panel; **no global Save Draft button**, no fabricated Snapshot Status, no regulation limits |
| **P04** | Revised Subjects & Labs Catalog | Catalog KPIs, filters, table; approved column removals & no unsupported Catalog usage metrics |
| **D01** | Subject/Lab Selection & Assignment | Searchable catalog, optional marks, positive `displayOrder`, `NON_CREDIT` -> `0.00` |
| **D02** | Add/Edit Elective Group | Selection counts, required credits, explanatory rules; no student selection controls |
| **D03** | Curriculum Publication Review | Advisory checklist, version confirmation, server-side feasibility error handling |

---

## 9. Essential Existing Regression Scope

Targeted checks only (no 59 legacy tests or Phase 13 full suite):
- Auth login/logout & session cookie handling (`ACADLYTIC_SID`).
- `COLLEGE_OWNER` / `COLLEGE_ADMIN` role guard & `CollegeApprovalGuard`.
- College operational profile & `SUPER_ADMIN` College governance/suspension.
- Dashboard & sidebar navigation (`Regulations` `Soon` badge).

---

## 10. Exact Proposed Verification Commands

*(Do not execute during planning.)*
1. **Backend Integration & Unit (`BV-01`–`BV-03` + existing Module 5.2):**
   `mvn -f backend/pom.xml test "-Dtest=ElectiveFeasibilityValidatorUnitTest,AcademicStructureIntegrationTest,AcademicSecurityAndConcurrencyIntegrationTest,<BV03_RegressionTest>"`
2. **Backend MySQL 8.4.0 Constraint Probes (`BV-04`):**
   Run `V13AcademicStructureMigrationTest` (and `BV-04` negative probes) against disposable `mysql:8.4.0` (`--lower-case-table-names=1`).
3. **Frontend Focused Vitest (`FV-01`–`FV-03` + existing Module 5.3):**
   `node frontend/node_modules/vitest/vitest.mjs run --root frontend src/test/academic-management.test.tsx src/test/curriculum-builder.test.tsx`
4. **TypeScript & Production Build (if any defect fixes are applied):**
   `node frontend/node_modules/typescript/bin/tsc -b frontend` and `node frontend/node_modules/vite/bin/vite.js build frontend`

---

## 11. Test-Environment Safety & Data Strategy

- **Automated Backend:** Disposable Testcontainers/Docker MySQL (`mysql:8.4.0` with `--lower-case-table-names=1` for 8.4.0 parity; `8.0.36` default Testcontainers), positive target verification, `cutover-authorized=true` scoped strictly to the container JDBC URL.
- **Automated Frontend:** Vitest + RTL with mocked `academicService`.
- **Live Browser Verification:** Local V13 `dev` backend (`FLYWAY_TARGET=13`, `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false`) + Vite frontend (`npm run dev`), using a **dedicated disposable verification College** (`VERIF-*` records) and an explicit post-verification cleanup/retention decision authorized by the owner.

---

## 12. Agent vs. Owner Responsibilities

- **Coding Agent:** Implement & run `BV-01`–`BV-04` and `FV-01`–`FV-03` tests, apply narrowly scoped authorized defect fixes (e.g., `FV-01`, `FV-02`, `FV-03`), run essential regression checks, drive browser/API E2E checks (`E2E-01`–`E2E-07`), capture Light/Dark screenshots, and compile Module 5.4 Verification Report.
- **Project Owner:** Authorize Module 5.4 execution & any defect-fix scope, provide/confirm the 7 visual reference images for side-by-side judgment, approve disposable verification record cleanup/retention, and grant final Phase 05 closure.

---

## 13. Dependency-Ordered Execution Sequence

1. Confirm V13 runtime baseline & isolated test-environment isolation.
2. Execute `BV-01`–`BV-04` in isolated MySQL (`8.4.0` / Testcontainers).
3. Execute `FV-01`–`FV-03` in Vitest/RTL.
4. Apply narrowly scoped authorized remediations for confirmed defects (e.g., `FV-01` auth identity guard, `FV-02` failed-refetch UI state, `FV-03` `CloneCurriculumModal` reconciliation) + re-run affected tests/build.
5. Run essential existing regression checks.
6. Start authorized live `dev` backend + frontend against disposable verification College.
7. Execute `E2E-01`–`E2E-07` workflows.
8. Capture screenshots & complete 7-design visual acceptance (`P01`–`P04`, `D01`–`D03`).
9. Execute owner-approved test-data cleanup/retention.
10. Deliver consolidated Module 5.4 Verification Report.
11. Submit Phase 05 for final owner approval & Master Context closure.

---

## 14. Minimal Defect-Remediation Strategy

- Fix only confirmed material defects discovered in `BV-01`–`BV-04`, `FV-01`–`FV-03`, or `E2E-01`–`E2E-07`.
- Keep changes strictly local to affected files (e.g., `useAcademic.ts`, `queryKeys.ts`, `CloneCurriculumModal.tsx`, `CurriculumBuilderPage.tsx`), followed by targeted affected tests + `tsc -b` / `vite build` / `mvn test-compile`.

---

## 15. Evidence & Final Acceptance Criteria

Phase 05 closure may be proposed only when:
- Modules 5.1–5.3 remain approved and V13 runtime baseline is verified.
- `BV-01`–`BV-04` and `FV-01`–`FV-03` pass with no unresolved material defects.
- `E2E-01`–`E2E-07` and 7-design visual acceptance pass.
- Essential regression passes and all statuses accurately distinguish `PASS`, `FAIL`, `BLOCKED`, and `NOT_EXECUTED`.

---

## 16. Known Warnings, Deviations & Blockers

- **Non-Blocking Warnings (Retained):**
  - Flyway MySQL 8.4 tested-version warning (`Flyway upgrade recommended: MySQL 8.4 is newer than this version of Flyway...`).
  - Hibernate explicit dialect deprecation warning (`HHH90000025: MySQLDialect does not need to be specified explicitly...`).
- **Pre-Identified Code Risks for Module 5.4 Execution:** `FV-01` same-college `userId`/`role` cache isolation and `FV-03` `CloneCurriculumModal` stale-closure `handleRefreshRevision`.
- **Current Blockers:** None.

---

## 17. Authorization Boundary Compliance

- `application.yml` updated **only** for `spring.flyway.target: ${FLYWAY_TARGET:13}`.
- `ACADLYTIC_V13_CUTOVER_AUTHORIZED` default remains `false`.
- `V1`–`V13` migration files: **UNMODIFIED**.
- Module 5.4 execution: **NOT_STARTED**.
- Master Context / ADR / roadmap / tasks: **NOT_MODIFIED**.
