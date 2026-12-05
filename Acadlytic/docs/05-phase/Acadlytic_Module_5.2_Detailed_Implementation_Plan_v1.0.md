# Acadlytic — Module 5.2 Detailed Implementation Plan v1.0

**Document ID:** `Acadlytic_Module_5.2_Detailed_Implementation_Plan_v1.0.md`  
**Date:** `2026-12-05`  
**Phase / Module:** Phase 05 — Module 5.2: Academic Structure Backend Services & REST APIs  
**Implementation Status:** `NOT_STARTED`  
**Dependency:** Module 5.1 — `APPROVED` (`2026-12-05`, `5/5 PASS` in isolated Testcontainers MySQL `8.0.36`)  
**Shared Database Cutover:** `NOT_AUTHORIZED` (`127.0.0.1:3306/acadlytic` remains at `V12`)  
**Classification:** Consolidated detailed implementation planning only (no code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This plan provides the implementation-ready backend architecture for **Module 5.2 — Academic Structure Backend Services & REST APIs**, delivering the complete Phase 05 REST API surface under `/api/v1/academic` on top of the approved Module 5.1 `V13` schema, entities, and repositories.

All four internal workgroups (**A:** Courses & Subject Catalog, **B:** Curriculum & Semester Management, **C:** Academic Configuration & Curriculum Lifecycle, **D:** Security, Concurrency, Audit & APIs) are consolidated into one unified approval and delivery round.

---

## 2. Approved Baseline & Dependency Status

- **Authoritative Baselines:** [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md), [Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.1.md), and [Acadlytic_Module_5.1_Implementation_Report_v1.0.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.1_Implementation_Report_v1.0.md).
- **Module 5.1 Status:** Formally approved (`2026-12-05`) with `AcadlyticApplicationTests` (`1/1 PASS`) and `V13AcademicStructureMigrationTest` (`4/4 PASS`) verified on Testcontainers MySQL `8.0.36`.
- **Preserved Decisions:** `BD-05-01` through `BD-05-08` (`Course` terminology, reusable `subjects` catalog + `curriculum_subjects`, curriculum-only `semesters`, existing `colleges.affiliated_university`, `DECIMAL(4,2)` credits + `unit_type`/`requirement_type` separation, `DRAFT`/`PUBLISHED`/`ARCHIVED` versioning, dependency-aware lifecycle, `COLLEGE_OWNER` + `COLLEGE_ADMIN` tenant-only access).

---

## 3. Service Architecture & Internal Workgroups

To keep the module cohesive without generic CRUD bloat or duplicated services:
- **Workgroup A:** `AcademicCourseService` (Course CRUD, status, curriculum summaries) & `AcademicSubjectService` (shared Subject/Lab catalog CRUD, status).
- **Workgroup B:** `AcademicCurriculumService` (Curriculum creation, metadata, cloning, snapshot refresh, lifecycle) & `AcademicSemesterService` (Semester CRUD within `DRAFT`).
- **Workgroup C:** `AcademicCurriculumConfigService` (ElectiveGroup CRUD, CurriculumSubject/Lab assignment CRUD, credit/marks validation, `AcademicCreditCalculator` & `ElectiveFeasibilityValidator` with bounded DP).
- **Workgroup D:** `AcademicSummaryService`, `AcademicCourseController`, `AcademicCurriculumController`, `AcademicSubjectController`, `AcademicSummaryController`, plus `GlobalExceptionHandler` mappings.

---

## 4. Course & Subject Catalog Business Rules (Workgroup A)

### 4.1 Courses (`AcademicCourseService`)
- **Normalization & Validation:** Trim and uppercase `code` (`1..32` chars); trim `name` (`1..200` chars); `degreeType` in `{UG, PG, DIPLOMA, CERTIFICATE}`; `durationSemesters` in `1..20`.
- **Uniqueness:** `(collegeId, code)` unique (`409 COURSE_CODE_ALREADY_EXISTS`).
- **Update & Code Immutability:** Updating `code` is blocked when any `Curriculum` exists for the course (`409 COURSE_CODE_LOCKED`). Editing `durationSemesters`, `name`, or `degreeType` is allowed at any time and **never** retroactively alters existing `curricula` rows or their snapshots.
- **Status (`ACTIVE <-> INACTIVE`):** Redundant status transitions (e.g., `ACTIVE -> ACTIVE`) are rejected with `400 SAME_STATUS_NOOP` (matching Phase 04 `CollegeManagementService` convention). Deactivating a Course blocks new curriculum `DRAFT` creation, cloning, publication, and future Phase 06 enrollment, without cascading status changes to existing curricula. Reactivation requires valid course metadata and `expectedVersion`.
- **Deletion:** Allowed only when `0` curricula exist (`409 COURSE_HAS_CURRICULA` otherwise).

### 4.2 Subject & Lab Catalog (`AcademicSubjectService`)
- **Unified Infrastructure:** Both **Add Subject** and **Add Lab** use `subjects` + `AcademicSubjectService` (`defaultUnitType` defaults to `THEORY` or `LAB`). No separate Lab table/service/repository.
- **Normalization & Uniqueness:** Trim and uppercase `code` (`1..32` chars); `(collegeId, code)` unique (`409 SUBJECT_CODE_ALREADY_EXISTS`). Identical names with distinct codes remain separate catalog entries.
- **Dependency Restrictions:** Changing `code` or deleting a `Subject` is blocked when any `curriculum_subjects` row references it (`409 SUBJECT_IN_USE`). Editing `name` or `defaultUnitType` never mutates existing `PUBLISHED`/`ARCHIVED` (or unrefreshed `DRAFT`) snapshots.
- **Status (`ACTIVE <-> INACTIVE`):** Redundant transitions return `400 SAME_STATUS_NOOP`. `INACTIVE` subjects cannot be used for **new** `DRAFT` assignments (`409 SUBJECT_INACTIVE`), while existing assignments remain intact.

---

## 5. Curriculum & Semester Management (Workgroup B)

### 5.1 Curriculum Creation & Draft Metadata
- **Create `DRAFT`:** Requires `Course.status == ACTIVE` (`409 COURSE_INACTIVE`). Acquires `Course` `PESSIMISTIC_WRITE` lock, allocates `versionNumber = findMaxVersionNumberByCourseIdAndCollegeId(...) + 1`, captures `snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, and `durationSemesters` from `Course`.
- **Update `DRAFT` Metadata (`PUT /api/v1/academic/curricula/{curriculumId}`):** Updates `versionLabel` and/or `durationSemesters` (`1..20`) on `DRAFT` only. **Duration Reduction Rule:** If `newDurationSemesters < MAX(existing semesters.semesterNumber)`, reject with `409 CURRICULUM_DURATION_CONFLICT` rather than silently deleting configured semesters or assignments.

### 5.2 Semester Configuration (`AcademicSemesterService`)
- Create/update/delete `Semester` only within a `DRAFT` curriculum.
- Validate `1 <= semesterNumber <= curriculum.durationSemesters` and uniqueness `(curriculumId, semesterNumber)` (`409 SEMESTER_NUMBER_ALREADY_EXISTS`).
- Incomplete semester sequences are allowed in `DRAFT`; `publish` requires exact contiguous `1..durationSemesters`.
- Deleting a `Semester` is blocked if any `curriculum_subjects` or `elective_groups` exist (`409 SEMESTER_IN_USE`), except via controlled `DRAFT` aggregate deletion (`§9.3`).

---

## 6. Clone & Snapshot Lifecycle Contracts (Workgroup B)

### 6.1 Deep Cloning (`POST /api/v1/academic/curricula/{curriculumId}/clone`)
- Allowed from `DRAFT`, `PUBLISHED`, or `ARCHIVED` source curriculum when parent `Course.status == ACTIVE`.
- If cloning a `DRAFT` source, the request requires `expectedSourceVersion` (verified under source `Curriculum` `PESSIMISTIC_WRITE` lock) to prevent cloning a stale/concurrently modified draft.
- Locks `Course` -> source `Curriculum` -> allocates `versionNumber = max + 1`, sets `clonedFromCurriculumId = source.id`, copies `snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, `durationSemesters`, `semesters`, `elective_groups` (remapped via `Map<Long, Long> oldGroupIdToNewGroupId`), and `curriculum_subjects` (preserving source `snapshotSubjectCode`, `snapshotSubjectName`, `assignmentCode`, `credits`, `maxMarks`, `passingMarks`, `unitType`, `requirementType`, `displayOrder` verbatim).
- **Inactive Catalog Subjects:** Cloning preserves historical `curriculum_subjects` even if the linked catalog `Subject` is `INACTIVE`, and such preserved assignments remain eligible for publication.

### 6.2 Explicit Snapshot Refresh (`POST /api/v1/academic/curricula/{curriculumId}/refresh-snapshots`)
- Restricted to `DRAFT` curricula (`409 CURRICULUM_IMMUTABLE` otherwise).
- Locks `Course` -> `Curriculum` -> all referenced `Subject`s in ascending `subject.id` order.
- Refreshes `Curriculum` course identity snapshots (`snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, preserving `curriculum.durationSemesters`) and `CurriculumSubject` identity snapshots (`snapshotSubjectCode`, `snapshotSubjectName` from linked `subjects`, preserving `credits`, `marks`, `unitType`, `requirementType`, `assignmentCode`).
- Validates `effective_code` uniqueness per semester after refresh (`409 EFFECTIVE_SUBJECT_CODE_CONFLICT`).
- **Idempotency / No-Op:** If no snapshot field actually changed, returns the existing curriculum DTO without advancing `curriculum.version` or writing an audit event; if any snapshot field changed, advances `curriculum.version`, records `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`, and returns the updated `curriculumVersion`.

---

## 7. Credits, Marks & Assignment Validation (Workgroup C)

- **Credits:** `BigDecimal` validated for `scale <= 2`, `0.00 <= credits <= 99.99`. `NON_CREDIT` requires `credits.compareTo(BigDecimal.ZERO) == 0` (`400 INVALID_NON_CREDIT_VALUE`). `CORE` and `ELECTIVE` allow `>= 0.00`.
- **Marks:** Optional `maxMarks` and `passingMarks` (`scale <= 2`, `<= 9999.99`). If `passingMarks != null`, `maxMarks` is required (`400 MAX_MARKS_REQUIRED`); `maxMarks > 0`; `0 <= passingMarks <= maxMarks` (`400 INVALID_MARKS_RANGE`).
- **Assignments (`curriculum_subjects`):** Require `Subject.status == ACTIVE` on new assignment (`409 SUBJECT_INACTIVE`), normalize blank `assignmentCode` to `NULL`, validate `(semesterId, subjectId)` and `(semesterId, effectiveCode)` uniqueness (`409`).
- **Elective Link Consistency:** `requirementType == ELECTIVE` requires same-semester `electiveGroupId` (`400 ELECTIVE_GROUP_REQUIRED`); `CORE`/`NON_CREDIT` require `electiveGroupId == null` (`400 ELECTIVE_GROUP_NOT_ALLOWED`). Switching an existing assignment from `ELECTIVE` to `CORE`/`NON_CREDIT` clears `electiveGroupId`; switching to `ELECTIVE` requires supplying a valid same-semester `electiveGroupId`.

---

## 8. Bounded Elective Feasibility Algorithm & Totals (`IG-05-05`)

### 8.1 Bounded DP Feasibility (`ElectiveFeasibilityValidator`)
At `publish`, every `ElectiveGroup` in the curriculum must satisfy:
1. **Bounds & Resource Guard:** `1 <= minSelectCount <= maxSelectCount <= N` (where `N` = count of assigned options; `N <= 100` max options per group, `requiredCredits <= 100.00` / `10000` hundredths to bound DP memory/CPU cleanly).
2. **Fast Bound Check:** Sort option credits ascending; reject immediately if `sum(smallest minSelectCount) > target` or `sum(largest maxSelectCount) < target`.
3. **Exact Bounded Subset-Sum DP:** Convert `credits` and `requiredCredits` to exact integer hundredths (`credit.movePointRight(2).intValueExact()`). Maintain `boolean[][] dp = new boolean[maxSelectCount + 1][target + 1]` with `dp[0][0] = true`. For each option weight `w` (`0 <= w <= target`), iterate `k = maxSelectCount..1` and `s = target..w`: `dp[k][s] |= dp[k - 1][s - w]`.
4. **Result:** Valid iff there exists `k` in `[minSelectCount, maxSelectCount]` with `dp[k][target] == true`. Zero-credit options (`w = 0`) are handled naturally. Time complexity $O(N \cdot M \cdot T)$, space $O(M \cdot T)$. Failure returns `400 CURRICULUM_ELECTIVE_GROUP_INFEASIBLE` with group code and reason.

### 8.2 Credit Totals (`AcademicCreditCalculator`)
- `semester.coreCredits` = `SUM(CORE credits)`
- `semester.requiredElectiveCredits` = `SUM(elective_group.required_credits)`
- `semester.availableElectiveCredits` = `SUM(ELECTIVE credits)` (never counted as compulsory)
- `semester.totalRequiredCredits` = `coreCredits + requiredElectiveCredits`
- `curriculum.totalRequiredCredits` = sum of `semester.totalRequiredCredits` across all semesters.

---

## 9. Publication, Archival & Draft Deletion

### 9.1 Publication (`DRAFT -> PUBLISHED`)
Single `@Transactional` execution: lock `Course` (verify `ACTIVE`) -> lock `Curriculum` (verify `DRAFT` + `expectedCurriculumVersion`) -> verify `semesters` form contiguous `1..durationSemesters`, each semester has `>= 1` assignment, all elective groups pass bounded DP feasibility, and `effective_code` uniqueness holds -> set `status = PUBLISHED`, `publishedAt = Instant.now()`, flush & advance `curriculum.version`, record `ACADEMIC_CURRICULUM_PUBLISHED`. Multiple `PUBLISHED` curricula may coexist; older versions are not auto-archived.

### 9.2 Archival (`PUBLISHED -> ARCHIVED`)
Lock `Curriculum` (verify `PUBLISHED` + `expectedCurriculumVersion`) -> set `status = ARCHIVED`, `archivedAt = Instant.now()`, flush & advance `curriculum.version`, record `ACADEMIC_CURRICULUM_ARCHIVED`. No reverse transition to `DRAFT`.

### 9.3 Controlled Draft Deletion (`DELETE /api/v1/academic/curricula/{curriculumId}`)
Lock `Curriculum` -> verify `status == DRAFT` (`409 CURRICULUM_DELETE_FORBIDDEN` otherwise) and `expectedCurriculumVersion` -> verify `!curriculumRepository.existsByClonedFromCurriculumIdAndCollegeId(id, collegeId)` (`409 CURRICULUM_CLONE_LINEAGE_IN_USE`) -> execute bulk deletes in reverse dependency order (`curriculumSubjectRepository.deleteAllByCurriculumIdAndCollegeId` -> `electiveGroupRepository.deleteAllByCurriculumIdAndCollegeId` -> `semesterRepository.deleteAllByCurriculumIdAndCollegeId` -> `curriculumRepository.deleteById` + `flush()`) -> record `ACADEMIC_CURRICULUM_DELETED`. Do not advance or return `curriculumVersion` for the deleted aggregate.

---

## 10. Operation-by-Operation Lifecycle Matrix

| Entity | Create | Edit | Code Change | Delete | Status / Transition |
|---|---|---|---|---|---|
| **Course** | `ACTIVE` | Metadata anytime | Only if `0` curricula | Only if `0` curricula | `ACTIVE <-> INACTIVE` |
| **Subject** | `ACTIVE` | `name`/`defaultUnitType` anytime | Only if `0` assignments | Only if `0` assignments | `ACTIVE <-> INACTIVE` |
| **Curriculum** | `DRAFT` (`Course` `ACTIVE`) | `DRAFT` metadata only | `versionNumber` immutable | `DRAFT` only (no clone dependents) | `DRAFT -> PUBLISHED -> ARCHIVED` |
| **Semester** | `DRAFT` only | `DRAFT` only | `semesterNumber` `DRAFT` only | `DRAFT` only (`0` groups/subjects) | Parent `Curriculum` |
| **Elective Group** | `DRAFT` only | `DRAFT` only | `DRAFT` only | `DRAFT` only (`0` linked subjects) | Parent `Curriculum` |
| **Curriculum Subject** | `DRAFT` (`Subject` `ACTIVE`) | `DRAFT` only | `assignmentCode` `DRAFT` only | `DRAFT` only | Parent `Curriculum` |

---

## 11. Tenant & Role Security Strategy

- Controller class-level `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on all `/api/v1/academic/**` controllers; `SUPER_ADMIN` receives `403 ACCESS_DENIED`.
- Every service method resolves tenant via `College college = collegeAccessGuard.requireApprovedAndActiveCurrentCollege();` (server-derived `collegeId`, enforcing `APPROVED` + `ACTIVE` + `!permanentlyRejected` + `archivedAt == null`).
- Cross-tenant resource IDs fail `findByIdAndCollegeId` with `404 RESOURCE_NOT_FOUND` (without leaking existence across tenants).
- Preserves existing `SecurityConfig` JDBC sessions, `SessionValidationFilter`, and SPA `X-XSRF-TOKEN` CSRF.

---

## 12. Transaction & Concurrency Matrix

All mutating service methods use `@Transactional(rollbackFor = Exception.class)` and execute reads **after** acquiring `PESSIMISTIC_WRITE` locks (avoiding `REPEATABLE_READ` stale snapshots in MySQL):
- **Lock Order:** `College` (only if `CollegeRepository.findByIdWithLock` is needed, e.g., optional guard against concurrent suspension during `publish`) -> `Course` (`findByIdAndCollegeIdWithLock`) -> `Curriculum` (`findByIdAndCollegeIdWithLock`, ascending `id` on clone) -> `Subject` (`findByIdAndCollegeIdWithLock` or ascending `id` batch lock on `refresh-snapshots`).
- **Key Races Covered:** Course deactivation vs. create/clone/publish (`Course` lock first); concurrent `version_number` allocation (`Course` lock); publish vs. structural edit (`Curriculum` lock + `expectedCurriculumVersion`); clone vs. draft edit (`Curriculum` lock + `expectedSourceVersion`); subject deactivation/code change vs. assignment (`Subject` lock); draft deletion vs. child edit (`Curriculum` lock).

---

## 13. Aggregate Versioning Implementation Strategy

1. Acquire `PESSIMISTIC_WRITE` on `Curriculum`.
2. Verify `collegeId`, required `status`, and `curriculum.getVersion().equals(expectedCurriculumVersion)` (`409 STALE_CURRICULUM_VERSION`).
3. Verify child `expectedVersion` (for Semester/ElectiveGroup/CurriculumSubject updates/deletes).
4. Execute mutation and `flush()`.
5. Advance `Curriculum.version`: if `Curriculum` itself was not already dirtied, call `entityManager.lock(curriculum, LockModeType.OPTIMISTIC_FORCE_INCREMENT)` followed immediately by `entityManager.flush()` so Hibernate increments `curricula.version` in MySQL and updates `curriculum.getVersion()` in memory.
6. Return the updated `curriculum.getVersion()` as `curriculumVersion` in the response DTO.

---

## 14. Complete REST API Inventory & DTO Contracts

All endpoints return `ApiResponse<T>` (`PageResponse<T>` for lists), require `COLLEGE_OWNER`/`COLLEGE_ADMIN` + approved/active college, and use `@RequestParam("expectedVersion")` / `@RequestParam("expectedCurriculumVersion")` on `DELETE` requests:

| Method & Path | Request / Params | Response DTO (`200`/`201`) | Locks & Version | Audit Event |
|---|---|---|---|---|
| `GET /api/v1/academic/summary` | — | `AcademicSummaryResponse` (`activeCoursesCount`, `draftCurriculaCount`, `publishedCurriculaCount`, `activeSubjectsCount`) | Read-only | — |
| `GET /api/v1/academic/courses` | `search`, `status`, `degreeType`, `page`, `size` | `PageResponse<CourseSummaryResponse>` | Read-only | — |
| `POST /api/v1/academic/courses` | `CreateCourseRequest` | `CourseDetailResponse` (`201`) | `(collegeId, code)` | `ACADEMIC_COURSE_CREATED` |
| `GET /api/v1/academic/courses/{courseId}` | — | `CourseDetailResponse` (includes curriculum summaries) | Read-only | — |
| `PUT /api/v1/academic/courses/{courseId}` | `UpdateCourseRequest` (`expectedVersion`) | `CourseDetailResponse` | `Course` lock + `expectedVersion` | `ACADEMIC_COURSE_UPDATED` |
| `PATCH /api/v1/academic/courses/{courseId}/status` | `UpdateAcademicStatusRequest` (`status`, `expectedVersion`) | `CourseDetailResponse` | `Course` lock + `expectedVersion` | `ACADEMIC_COURSE_STATUS_CHANGED` |
| `DELETE /api/v1/academic/courses/{courseId}` | `@RequestParam expectedVersion` | `Void` (`200`) | `Course` lock + `expectedVersion` | `ACADEMIC_COURSE_DELETED` |
| `POST /api/v1/academic/courses/{courseId}/curricula` | `CreateCurriculumRequest` | `CurriculumDetailResponse` (`201`) | `Course` lock (`ACTIVE`) | `ACADEMIC_CURRICULUM_CREATED` |
| `GET /api/v1/academic/curricula/{curriculumId}` | — | `CurriculumDetailResponse` (semesters, groups, subjects, credit totals) | Read-only | — |
| `PUT /api/v1/academic/curricula/{curriculumId}` | `UpdateCurriculumRequest` (`versionLabel`, `durationSemesters`, `expectedCurriculumVersion`) | `CurriculumDetailResponse` | `Curriculum` lock + `expectedCurriculumVersion` | `ACADEMIC_CURRICULUM_UPDATED` |
| `POST /api/v1/academic/curricula/{curriculumId}/refresh-snapshots` | `CurriculumVersionRequest` (`expectedCurriculumVersion`) | `CurriculumDetailResponse` | `Course -> Curriculum -> Subjects` locks | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` (if changed) |
| `POST /api/v1/academic/curricula/{curriculumId}/clone` | `CloneCurriculumRequest` (`versionLabel`, optional `expectedSourceVersion`) | `CurriculumDetailResponse` (`201`) | `Course -> Curriculum` locks | `ACADEMIC_CURRICULUM_CLONED` |
| `POST /api/v1/academic/curricula/{curriculumId}/publish` | `CurriculumVersionRequest` (`expectedCurriculumVersion`) | `CurriculumDetailResponse` | `Course -> Curriculum` locks | `ACADEMIC_CURRICULUM_PUBLISHED` |
| `POST /api/v1/academic/curricula/{curriculumId}/archive` | `CurriculumVersionRequest` (`expectedCurriculumVersion`) | `CurriculumDetailResponse` | `Curriculum` lock | `ACADEMIC_CURRICULUM_ARCHIVED` |
| `DELETE /api/v1/academic/curricula/{curriculumId}` | `@RequestParam expectedCurriculumVersion` | `Void` (`200`) | `Curriculum` lock + reverse-order delete | `ACADEMIC_CURRICULUM_DELETED` |
| `POST /api/v1/academic/curricula/{curriculumId}/semesters` | `CreateSemesterRequest` (`expectedCurriculumVersion`) | `CurriculumMutationResponse<SemesterResponse>` (`201`) | `Curriculum` lock + bump | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` |
| `PUT /api/v1/academic/curricula/{curriculumId}/semesters/{semesterId}` | `UpdateSemesterRequest` (`expectedCurriculumVersion`, `expectedVersion`) | `CurriculumMutationResponse<SemesterResponse>` | `Curriculum` lock + bump | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` |
| `DELETE /api/v1/academic/curricula/{curriculumId}/semesters/{semesterId}` | `@RequestParam expectedCurriculumVersion`, `expectedVersion` | `CurriculumMutationResponse<Void>` | `Curriculum` lock + bump | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/elective-groups[/{groupId}]` | `Create/UpdateElectiveGroupRequest` / `@RequestParam` versions | `CurriculumMutationResponse<ElectiveGroupResponse>` | `Curriculum` lock + bump | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/subjects[/{assignmentId}]` | `Create/UpdateCurriculumSubjectRequest` / `@RequestParam` versions | `CurriculumMutationResponse<CurriculumSubjectResponse>` | `Curriculum -> Subject` locks + bump | `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED` |
| `GET/POST /api/v1/academic/subjects` | Filter (`search`, `unitType`, `status`, `page`, `size`) / `CreateSubjectRequest` | `PageResponse<SubjectResponse>` / `SubjectResponse` (`201`) | `(collegeId, code)` | `ACADEMIC_SUBJECT_CREATED` |
| `GET/PUT/PATCH/DELETE /api/v1/academic/subjects/{subjectId}[/status]` | `UpdateSubjectRequest` / `UpdateAcademicStatusRequest` / `@RequestParam expectedVersion` | `SubjectResponse` / `Void` | `Subject` lock + `expectedVersion` | `ACADEMIC_SUBJECT_UPDATED` / `_STATUS_CHANGED` / `_DELETED` |

---

## 15. Error-Code Matrix

| HTTP | Error Code | Trigger |
|---|---|---|
| `400` | `VALIDATION_ERROR`, `SAME_STATUS_NOOP`, `MAX_MARKS_REQUIRED`, `INVALID_MARKS_RANGE`, `INVALID_NON_CREDIT_VALUE`, `ELECTIVE_GROUP_REQUIRED`, `ELECTIVE_GROUP_NOT_ALLOWED`, `CURRICULUM_INCOMPLETE`, `CURRICULUM_ELECTIVE_GROUP_INFEASIBLE` | Bean validation, redundant status toggle, marks/credit rules, publication completeness, or DP feasibility failure |
| `403` | `ACCESS_DENIED`, `COLLEGE_NOT_APPROVED`, `COLLEGE_SUSPENDED`, `COLLEGE_INACTIVE`, `REGISTRATION_PERMANENTLY_REJECTED` | `SUPER_ADMIN` or unapproved/suspended/inactive college |
| `404` | `RESOURCE_NOT_FOUND` | Missing or cross-tenant academic entity |
| `409` | `COURSE_CODE_ALREADY_EXISTS`, `COURSE_CODE_LOCKED`, `COURSE_HAS_CURRICULA`, `COURSE_INACTIVE`, `SUBJECT_CODE_ALREADY_EXISTS`, `SUBJECT_IN_USE`, `SUBJECT_INACTIVE`, `SEMESTER_NUMBER_ALREADY_EXISTS`, `SEMESTER_IN_USE`, `ELECTIVE_GROUP_CODE_ALREADY_EXISTS`, `ELECTIVE_GROUP_IN_USE`, `SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER`, `EFFECTIVE_SUBJECT_CODE_CONFLICT`, `CURRICULUM_IMMUTABLE`, `CURRICULUM_DURATION_CONFLICT`, `CURRICULUM_CLONE_LINEAGE_IN_USE`, `CURRICULUM_DELETE_FORBIDDEN`, `STALE_ACADEMIC_VERSION`, `STALE_CURRICULUM_VERSION`, `LOCK_CONFLICT` | Uniqueness, lifecycle, dependency, optimistic/pessimistic concurrency conflicts (also mapped from `DataIntegrityViolationException` / `PessimisticLockingFailureException` in `GlobalExceptionHandler`) |

---

## 16. Audit Event Mapping

Uses `AuditEventService.record(eventType, actorUserId, actorRole, null, collegeId, AuditOutcome.SUCCESS, clientIp, metadata)` inside the mutating transaction (auto-rolled back on failure):
- Courses: `ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_COURSE_DELETED`
- Curricula: `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_UPDATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_CURRICULUM_DELETED`
- Structure (Semesters, Elective Groups, Subject Assignments, Snapshot Refresh): `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`
- Subject Catalog: `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_SUBJECT_DELETED`

---

## 17. Exact Proposed File Inventory

- **Repository Additions (no schema/entity changes):** Add `findAllByIdInAndCollegeIdWithLock` to `SubjectRepository`; `existsByCourseIdAndCollegeIdAndStatus`, `countByCollegeId` to `CurriculumRepository`; `countByCollegeId` to `CourseRepository`.
- **Exception Handler:** Extend `GlobalExceptionHandler` for `PessimisticLockingFailureException` (`409 LOCK_CONFLICT`) and `V13` constraint names (`uq_courses_college_code`, `uq_subjects_college_code`, `uq_cs_semester_effective_code`, `uq_cs_semester_subject`, etc.).
- **Services (`com.acadlytic.modules.academic.service`):** `AcademicCourseService`, `AcademicSubjectService`, `AcademicCurriculumService`, `AcademicSemesterService`, `AcademicCurriculumConfigService`, `AcademicSummaryService`, `ElectiveFeasibilityValidator`, `AcademicCreditCalculator`.
- **DTOs (`com.acadlytic.modules.academic.dto`):** Java `record` request/response DTOs for Course, Subject, Curriculum, Semester, ElectiveGroup, CurriculumSubject, CurriculumMutationResponse, and AcademicSummaryResponse.
- **Controllers (`com.acadlytic.modules.academic.controller`):** `AcademicSummaryController`, `AcademicCourseController`, `AcademicCurriculumController`, `AcademicSubjectController`.
- **Focused Tests (`backend/src/test/java/com/acadlytic/modules/academic`):** `ElectiveFeasibilityValidatorUnitTest`, `AcademicStructureIntegrationTest`, `AcademicSecurityAndConcurrencyIntegrationTest`.

---

## 18. Implementation Sequence

1. Add minimal repository query helpers & `GlobalExceptionHandler` mappings.
2. Implement `ElectiveFeasibilityValidator` and `AcademicCreditCalculator`.
3. Implement Workgroup A (`AcademicCourseService`, `AcademicSubjectService`) & Workgroup B/C (`AcademicCurriculumService`, `AcademicSemesterService`, `AcademicCurriculumConfigService`, `AcademicSummaryService`).
4. Implement DTOs and Workgroup D REST controllers under `/api/v1/academic`.
5. Implement and run focused unit and Testcontainers MySQL `8.0.36` integration tests.

---

## 19. Minimal Focused Verification Plan

**Proposed Focused Maven Command (not executed during planning):**  
`mvn -f backend/pom.xml test "-Dtest=ElectiveFeasibilityValidatorUnitTest,AcademicStructureIntegrationTest,AcademicSecurityAndConcurrencyIntegrationTest"`

- **Unit (`ElectiveFeasibilityValidatorUnitTest`):** Exact bounded DP feasibility (fractional, zero-credit, impossible target `3+3+3` for `4` credits with `max=1`, `N < maxSelect`, resource bounds).
- **Testcontainers Integration (`AcademicStructureIntegrationTest` & `AcademicSecurityAndConcurrencyIntegrationTest`):** Course/Subject CRUD & code immutability; Curriculum creation, cloning fidelity (including `INACTIVE` catalog subjects), snapshot refresh & `PUBLISHED` immutability; `publish` completeness & `archive`; controlled `DRAFT` delete & clone-lineage block; `COLLEGE_OWNER` & `COLLEGE_ADMIN` access vs `SUPER_ADMIN`/cross-tenant/inactive `403`; concurrent `publish` vs `DRAFT` edit `409` & `Course` deactivation race; transactional audit event verification.
- *Full-project regression and 59 legacy frontend tests remain deferred to Phase 13.*

---

## 20. Original `IG-05-01` – `IG-05-08` Guardrail Traceability

| Guardrail | Module 5.2 Enforcement |
|---|---|
| `IG-05-01` | Code normalization, `(semesterId, effectiveCode)` conflict handling, marks/credit DTO validation |
| `IG-05-02` | Preserves `FLYWAY_TARGET:12` & isolated Testcontainers MySQL `8.0.36` verification |
| `IG-05-03` | Captures & freezes `Course` and `Subject` snapshots on `Curriculum` / `CurriculumSubject` |
| `IG-05-04` | Clone lineage dependency block, `INACTIVE` subject assignment block vs. clone preservation |
| `IG-05-05` | Bounded integer-hundredths DP feasibility validator & required/available credit totals |
| `IG-05-06` | `Course -> Curriculum -> Subject` lock order + `OPTIMISTIC_FORCE_INCREMENT` flush & version return |
| `IG-05-07` | Controlled reverse-order `DRAFT` delete, `@RequestParam` version contract, `409` error matrix |
| `IG-05-08` | Focused 3-class unit + Testcontainers verification plan |

---

## 21. Module Acceptance Criteria

- All 20+ `/api/v1/academic/**` endpoints, DTOs, services, DP feasibility validator, 5-step aggregate protocol, and audit mappings are completely specified without schema or Module 5.1 redesign.
- No genuine architectural blocker remains.

---

## 22. Material Blockers or Deviations

- **None.**

MODULE 5.2 DETAILED IMPLEMENTATION PLAN v1.0 — READY FOR OWNER APPROVAL
