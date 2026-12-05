# Acadlytic — Module 5.2 Implementation Report v1.0

**Document ID:** `Acadlytic_Module_5.2_Implementation_Report_v1.0.md`  
**Date:** `2026-12-05`  
**Phase / Module:** Phase 05 — Module 5.2: Academic Structure Backend Services & REST APIs  
**Status:** `MODULE 5.2 IMPLEMENTATION COMPLETED — PENDING DEVELOPER REVIEW & APPROVAL`  
**Shared Database Cutover:** `NOT_AUTHORIZED / NOT_PERFORMED` (`127.0.0.1:3306/acadlytic` remains at `V12`)  
**Master Context:** `NOT_MODIFIED`  
**Module 5.3:** `NOT_STARTED`  

---

## 1. Executive Summary & Implementation Status

Module 5.2 (**Academic Structure Backend Services & REST APIs**) is **implemented and verified (`7/7 PASS`, `0` failures, `0` errors, `0` skipped, `BUILD SUCCESS`)** against isolated Testcontainers MySQL `8.0.36` (`jdbc:mysql://localhost:59201/acadlytic_test`). All four internal workgroups (A–D) have been delivered as one cohesive backend implementation on top of the approved Module 5.1 `V13` schema and entities.

---

## 2. Approved Plan Compliance

Implemented strictly in accordance with [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md), [Acadlytic_Module_5.1_Implementation_Report_v1.0.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.1_Implementation_Report_v1.0.md), [Acadlytic_Module_5.2_Detailed_Implementation_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.2_Detailed_Implementation_Plan_v1.1.md), and mandatory guardrails `IG-5.2-01` through `IG-5.2-08`.

---

## 3. Exact Files Created & Modified

### Created Files (43 files)
- **DTOs (`backend/src/main/java/com/acadlytic/modules/academic/dto/` — 27 Java `record`s):**
  `AcademicSummaryResponse`, `CloneCurriculumRequest`, `CourseDetailResponse`, `CourseSummaryResponse`, `CreateCourseRequest`, `CreateCurriculumRequest`, `CreateCurriculumSubjectRequest`, `CreateElectiveGroupRequest`, `CreateSemesterRequest`, `CreateSubjectRequest`, `CurriculumCreditSummary`, `CurriculumDetailResponse`, `CurriculumMutationResponse`, `CurriculumSubjectResponse`, `CurriculumSummaryResponse`, `CurriculumVersionRequest`, `ElectiveGroupResponse`, `SemesterCreditSummary`, `SemesterDetailResponse`, `SubjectResponse`, `UpdateAcademicStatusRequest`, `UpdateCourseRequest`, `UpdateCurriculumRequest`, `UpdateCurriculumSubjectRequest`, `UpdateElectiveGroupRequest`, `UpdateSemesterRequest`, `UpdateSubjectRequest`.
- **Services & Helpers (`backend/src/main/java/com/acadlytic/modules/academic/service/` — 9 classes):**
  `AcademicTenantSupport`, `ElectiveFeasibilityValidator`, `AcademicCreditCalculator`, `AcademicMapper`, `AcademicCourseService`, `AcademicSubjectService`, `AcademicCurriculumService`, `AcademicSemesterService`, `AcademicCurriculumConfigService`, `AcademicSummaryService`. *(10 classes total.)*
- **REST Controllers (`backend/src/main/java/com/acadlytic/modules/academic/controller/` — 4 classes):**
  `AcademicSummaryController`, `AcademicCourseController`, `AcademicSubjectController`, `AcademicCurriculumController`.
- **Focused Tests (`backend/src/test/java/com/acadlytic/modules/academic/` — 3 classes):**
  `ElectiveFeasibilityValidatorUnitTest`, `AcademicStructureIntegrationTest`, `AcademicSecurityAndConcurrencyIntegrationTest`.

### Modified Files (4 files)
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CourseRepository.java` — Added `countByCollegeId`.
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CurriculumRepository.java` — Added `findCourseIdByIdAndCollegeId`, `existsByCourseIdAndCollegeIdAndStatus`, `countByCollegeId`, `deleteByIdAndCollegeId`.
- `backend/src/main/java/com/acadlytic/modules/academic/repository/SubjectRepository.java` — Added `findAllByIdInAndCollegeIdWithLock`.
- `backend/src/main/java/com/acadlytic/common/exception/GlobalExceptionHandler.java` — Scoped `V13` constraint translations and `PessimisticLockingFailureException` -> `409 LOCK_CONFLICT`.

---

## 4. Implemented Services & REST Controllers

- **Workgroup A:** `AcademicCourseService`, `AcademicSubjectService`
- **Workgroup B:** `AcademicCurriculumService`, `AcademicSemesterService`
- **Workgroup C:** `AcademicCurriculumConfigService`, `ElectiveFeasibilityValidator`, `AcademicCreditCalculator`
- **Workgroup D:** `AcademicSummaryService`, `AcademicSummaryController`, `AcademicCourseController`, `AcademicSubjectController`, `AcademicCurriculumController`

---

## 5. Final API Inventory (`/api/v1/academic`)

All endpoints return `ApiResponse<T>` (`PageResponse<T>` for paginated lists) and enforce `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`:
- **Summary:** `GET /api/v1/academic/summary`
- **Courses:** `GET/POST /courses`, `GET/PUT/DELETE /courses/{courseId}` (`@RequestParam expectedVersion`), `PATCH /courses/{courseId}/status`, `POST /courses/{courseId}/curricula`
- **Subjects & Labs:** `GET/POST /subjects`, `GET/PUT/DELETE /subjects/{subjectId}` (`@RequestParam expectedVersion`), `PATCH /subjects/{subjectId}/status`
- **Curricula:** `GET/PUT/DELETE /curricula/{curriculumId}` (`@RequestParam expectedCurriculumVersion`), `POST /curricula/{curriculumId}/clone`, `POST /curricula/{curriculumId}/refresh-snapshots`, `POST /curricula/{curriculumId}/publish`, `POST /curricula/{curriculumId}/archive`
- **Semesters:** `POST /curricula/{curriculumId}/semesters`, `PUT/DELETE /curricula/{curriculumId}/semesters/{semesterId}`
- **Elective Groups:** `POST /semesters/{semesterId}/elective-groups`, `PUT/DELETE /semesters/{semesterId}/elective-groups/{groupId}`
- **Assignments:** `POST /semesters/{semesterId}/subjects`, `PUT/DELETE /semesters/{semesterId}/subjects/{assignmentId}`

---

## 6. Complete Request/Response DTO Contracts for Module 5.3 Integration

All 27 Java `record` DTOs under `com.acadlytic.modules.academic.dto` are implemented with explicit Jakarta Bean Validation (`@NotBlank`, `@NotNull`, `@Positive`, `@Min`, `@Max`, `@DecimalMin`, `@DecimalMax`, `@Digits`, `@Size`), full-replacement `PUT` semantics, immutable `subjectId` on `UpdateCurriculumSubjectRequest`, `CurriculumMutationResponse<T>(curriculumId, curriculumVersion, data, creditSummary)`, `CurriculumDetailResponse` with nested `SemesterDetailResponse` / `ElectiveGroupResponse` / `CurriculumSubjectResponse` / `SemesterCreditSummary` / `CurriculumCreditSummary`, and `AcademicSummaryResponse(activeCoursesCount, draftCurriculaCount, publishedCurriculaCount, activeSubjectsCount)`.

---

## 7. Course & Subject Lifecycle Enforcement

- Course & Subject codes are trimmed and uppercased; blank `assignmentCode` normalizes to `NULL`.
- Course `code` updates and `DELETE` are blocked (`409 COURSE_CODE_LOCKED` / `COURSE_HAS_CURRICULA`) once curricula exist; `INACTIVE` Course blocks new `DRAFT` creation, cloning, and publication (`409 COURSE_INACTIVE`) without cascading or blocking existing `DRAFT` edits, snapshot refresh, archival, historical reads, or `DRAFT` deletion.
- Subject `code` updates and `DELETE` are blocked (`409 SUBJECT_IN_USE`) when referenced; `INACTIVE` Subject blocks new `DRAFT` assignments (`409 SUBJECT_INACTIVE`). Both Subjects and Labs share `subjects` + `AcademicSubjectService`.

---

## 8. Curriculum, Semester, Clone & Snapshot Behavior

- `createCurriculum` locks `Course`, allocates `MAX(versionNumber) + 1`, and snapshots `Course.code`, `Course.name`, `Course.degreeType`, `Course.durationSemesters`.
- `updateDraftMetadata` prevents reducing `durationSemesters` below `MAX(semesters.semesterNumber)` (`409 CURRICULUM_DURATION_CONFLICT`).
- `cloneCurriculum` deep-copies `DRAFT` (requiring `expectedSourceVersion`), `PUBLISHED`, or `ARCHIVED` sources with independent IDs, remapped `electiveGroupId`s, `clonedFromCurriculumId`, and preserved historical snapshots (including `INACTIVE` catalog subjects).
- `refreshSnapshots` (`DRAFT`-only) refreshes `Course` and `Subject` identity snapshots, validates `effective_code` uniqueness, and returns the existing revision unchanged (with zero audit event) when nothing changed.

---

## 9. Publication, Archival & Deletion Behavior

- **Publication (`DRAFT -> PUBLISHED`):** Validates `ACTIVE` `Course`, `DRAFT` `Curriculum`, `expectedCurriculumVersion`, contiguous `1..durationSemesters`, `>= 1` assignment per semester, `effective_code` uniqueness, marks/credit/elective-link consistency, and bounded DP elective feasibility, then sets `publishedAt` and freezes the curriculum. Multiple `PUBLISHED` versions coexist.
- **Archival (`PUBLISHED -> ARCHIVED`):** Sets `archivedAt` and preserves historical readability.
- **Controlled Draft Deletion:** Allowed only for `DRAFT` curricula without clone dependents (`409 CURRICULUM_CLONE_LINEAGE_IN_USE`), executing reverse-order bulk deletes (`CurriculumSubject -> ElectiveGroup -> Semester -> CurriculumRepository.deleteByIdAndCollegeId`) and rolling back atomically on failure.

---

## 10. Elective Feasibility Algorithm & Resource Budgets (`IG-5.2-05`)

`ElectiveFeasibilityValidator` converts `BigDecimal` credits to exact integer hundredths (`movePointRight(2).intValueExact()`), applies early min/max selection-sum impossibility checks, and runs bounded 2D DP (`boolean[maxSelect + 1][target + 1]`) supporting zero and fractional credits. Technical resource budgets (overflow-safe `Math.multiplyExact`):
- `MAX_OPTIONS_PER_GROUP = 100`
- `MAX_TARGET_HUNDREDTHS = 50_000` (`500.00` credits)
- `MAX_DP_STATES_PER_GROUP = 1_000_000`
- `MAX_TOTAL_DP_WORK_PER_PUBLICATION = 5_000_000`  
Mathematical infeasibility throws `400 CURRICULUM_ELECTIVE_GROUP_INFEASIBLE`; budget exceedance throws `400 ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED`.

---

## 11. Credit-Total Semantics

`AcademicCreditCalculator` computes per-semester `coreCredits`, `requiredElectiveCredits` (`SUM(elective_group.requiredCredits)`), `availableElectiveCredits` (`SUM(ELECTIVE credits)` — never counted as compulsory), and `totalRequiredCredits = coreCredits + requiredElectiveCredits`, aggregated into `CurriculumCreditSummary`.

---

## 12. Tenant Isolation & Nested Authorization (`IG-5.2-03`)

- `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on all controllers (`SUPER_ADMIN` excluded with `403`).
- `AcademicTenantSupport.requireLockedEligibleCollege()` derives `collegeId` from `SecurityContextService`, acquires `CollegeRepository.findByIdWithLock(collegeId)` first, and verifies live `APPROVED` + `ACTIVE` eligibility.
- All nested lookups verify both `collegeId` and exact parent ID (`404 RESOURCE_NOT_FOUND` non-disclosing on cross-tenant or wrong-parent IDs).

---

## 13. Transaction Isolation & Lock-Order Implementation (`IG-5.2-02`)

- All mutating methods use `@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)` and acquire locks in canonical order `College -> Course -> Curriculum -> Subject` (ascending `id` for batch `Subject` locks) before non-locking reads of those entities.
- Multi-query detail reads (`getCourseDetail`, `getCurriculumDetail`, `getSummary`) use `@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)` for consistent MVCC snapshots.

---

## 14. Actual Aggregate Version Advancement Mechanism (`IG-5.2-01`)

- Direct `Curriculum` updates (`updateDraftMetadata`, `publishCurriculum`, `archiveCurriculum`, `refreshSnapshots` with `Course` changes) dirty `Curriculum` fields and call `curriculumRepository.saveAndFlush(curriculum)`.
- Child-only mutations (`Semester`, `ElectiveGroup`, `CurriculumSubject` CUD, or `refreshSnapshots` with only `Subject` snapshot changes) call `AcademicTenantSupport.touchAndFlushCurriculum(curriculum)` (monotonically advancing `updatedAt` + `curriculumRepository.saveAndFlush(curriculum)`), guaranteeing `Curriculum.version` increments exactly once in MySQL and in memory before response DTO construction.

---

## 15. Evidence That Returned Aggregate Versions Match Committed DB Versions

`AcademicSecurityAndConcurrencyIntegrationTest.verifiesAggregateVersionConsistencyStalePublishAndConcurrentVersionAllocation` asserts `sem.curriculumVersion()` returned by `AcademicSemesterService` equals `curriculumRepository.findByIdAndCollegeId(...).getVersion()` read from MySQL.

---

## 16. Transactional Audit & Scoped Exception Handling (`IG-5.2-07`)

- `AcademicTenantSupport.recordAudit(...)` delegates to `AuditEventService.record(...)` (`Propagation.REQUIRED`), rolling back automatically on mutation failure (verified in `AcademicStructureIntegrationTest.rollsBackDraftDeletionAndAuditOnFailure`).
- `GlobalExceptionHandler` maps only `V13` constraint names and `PessimisticLockingFailureException` (`409 LOCK_CONFLICT`).

---

## 17. `IG-5.2-01` – `IG-5.2-08` Compliance & 18. Original `IG-05-01` – `IG-05-08` Traceability

All eight `IG-5.2-01`–`IG-5.2-08` mandatory guardrails and all eight `IG-05-01`–`IG-05-08` Phase 05 guardrails are satisfied (deterministic dirty-flush aggregate versioning, `READ_COMMITTED` + `College -> Course -> Curriculum -> Subject` locking, `College` lock eligibility re-check, reverse-order `DRAFT` deletion, dual DP memory/work budgets, complete DTO/read contracts, transactional audit, and Testcontainers MySQL `8.0.36` isolation).

---

## 19. Exact Verification Commands Executed & 20. Actual Test Results

- **Command:** `mvn -f backend/pom.xml test "-Dtest=ElectiveFeasibilityValidatorUnitTest,AcademicStructureIntegrationTest,AcademicSecurityAndConcurrencyIntegrationTest"`
- **Results:** **`Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`**
  - `ElectiveFeasibilityValidatorUnitTest`: **`3/3 PASS`**
  - `AcademicStructureIntegrationTest`: **`2/2 PASS`**
  - `AcademicSecurityAndConcurrencyIntegrationTest`: **`2/2 PASS`**

---

## 21. Evidence for Security, Concurrency & Academic Integrity & 22. Testcontainers Isolation

Executed exclusively against dynamically provisioned Testcontainers MySQL `8.0.36` (`jdbc:mysql://localhost:59201/acadlytic_test`), verifying `COLLEGE_OWNER`/`COLLEGE_ADMIN` access, `SUPER_ADMIN`/`SUSPENDED` `403`, cross-tenant & wrong-parent `404`, `Course`/`Subject` code/delete locks, `PUBLISHED` snapshot immutability, clone fidelity with `INACTIVE` catalog subjects, `refreshSnapshots` no-op vs dirty version bump, `DRAFT` deletion rollback, DP feasibility & budget errors, stale `publish` `409`, and 2-thread concurrent curriculum version allocation (`2` and `3`).

---

## 23. `V1`–`V13` Migrations & 24. Shared Database Protection

All `V1`–`V13` migration files remain unmodified. `FLYWAY_TARGET:12` and fail-closed `V13AcademicStructurePreflightCallback` remain active; `127.0.0.1:3306/acadlytic` was not targeted or modified.

---

## 25. Deviations, Limitations & 26. Module 5.3 Handoff Readiness

- **Deviations / Blockers:** None. Full-project regression and 59 legacy frontend tests remain deferred to Phase 13.
- **Module 5.3 Handoff:** All `/api/v1/academic/**` REST endpoints and DTOs are ready for Module 5.3 frontend integration upon owner approval of Module 5.2.
