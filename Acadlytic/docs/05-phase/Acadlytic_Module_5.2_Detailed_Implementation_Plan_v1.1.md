# Acadlytic — Module 5.2 Detailed Implementation Plan v1.1

**Document ID:** `Acadlytic_Module_5.2_Detailed_Implementation_Plan_v1.1.md`  
**Date:** `2026-12-05`  
**Supersedes:** `Acadlytic_Module_5.2_Detailed_Implementation_Plan_v1.0.md`  
**Phase / Module:** Phase 05 — Module 5.2: Academic Structure Backend Services & REST APIs  
**Implementation Status:** `NOT_STARTED`  
**Dependency:** Module 5.1 — `APPROVED` (`2026-12-05`, `5/5 PASS` in isolated Testcontainers MySQL `8.0.36`)  
**Shared Database Cutover:** `NOT_AUTHORIZED` (`127.0.0.1:3306/acadlytic` remains at `V12`)  
**Classification:** Consolidated technical planning correction only (no code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This consolidated `v1.1` plan resolves all six technical review findings (`COR-5.2-01` through `COR-5.2-06`) for **Module 5.2 — Academic Structure Backend Services & REST APIs**, while preserving all eight approved business decisions (`BD-05-01`–`BD-05-08`), the six-table `V13` schema, the four internal workgroups (A–D), and all Module 5.1 deliverables.

### Correction Traceability Table (`COR-5.2-01` – `COR-5.2-06`)

| Correction ID | Finding Resolved | Key `v1.1` Resolution | Target Sections |
|---|---|---|---|
| **`COR-5.2-01`** | Unverified `OPTIMISTIC_FORCE_INCREMENT` in-memory version visibility | Defined dual-path Hibernate 6.5 strategy: `saveAndFlush` for direct `Curriculum` dirty edits vs. `OPTIMISTIC_FORCE_INCREMENT` + `flush()` + `refresh(curriculum)` for child-only mutations; zero double-increment; verified in fresh TX | §13 |
| **`COR-5.2-02`** | `REPEATABLE_READ` stale snapshots & L1 cache hazards | Mandated `Isolation.READ_COMMITTED` on all academic mutations, `WithLock` queries executed *before* any L1-cached read, and a complete operation-by-operation lock/transaction matrix | §12 |
| **`COR-5.2-03`** | Unspecified college lifecycle race & nested ownership rules | Coordinated with `CollegeManagementService` via `CollegeRepository.findByIdWithLock(collegeId)` + `isManagementUnlocked()` re-check in `College -> Course -> Curriculum -> Subject` order; strict same-tenant parent-child checks (`404` non-disclosing) | §11, §12 |
| **`COR-5.2-04`** | Detached-entity risk in bulk `DRAFT` delete & `subjectId` replacement loophole | Added tenant-safe `CurriculumRepository.deleteByIdAndCollegeId` after reverse-order `@Modifying` child deletes; disallowed `subjectId` replacement on `PUT` assignments; clarified `versionNumber` reuse after unused `DRAFT` deletion | §7, §9.3 |
| **`COR-5.2-05`** | Arbitrary `100`/`100.00` limits framed as business rules | Replaced with justified computational resource bounds (`500.00` credits / `50,000` hundredths, `100` options/group, `5,000,000` DP cells/publication) and distinct `400 ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED` error | §8 |
| **`COR-5.2-06`** | Incomplete DTO fields, JSON examples, summary & constraint scoping | Specified exact request/response DTO fields, 9 representative JSON examples, `GET /summary` counting rules, actionable publication errors, and `V13`-scoped `GlobalExceptionHandler` translations | §14, §15 |

---

## 2. Approved Baseline & Dependency Status

Preserves `BD-05-01`–`BD-05-08`, `IG-05-01`–`IG-05-08`, and Module 5.1 (`V13` schema, 6 entities, 5 enums, 6 repositories, 15 `AuditEventType` constants, fail-closed `V13` migration safeguard).

---

## 3. Service Architecture & Internal Workgroups

One cohesive Module 5.2 delivery organized internally into four workgroups:
- **Workgroup A:** `AcademicCourseService`, `AcademicSubjectService`
- **Workgroup B:** `AcademicCurriculumService`, `AcademicSemesterService`
- **Workgroup C:** `AcademicCurriculumConfigService`, `ElectiveFeasibilityValidator`, `AcademicCreditCalculator`
- **Workgroup D:** `AcademicSummaryService`, `AcademicCourseController`, `AcademicCurriculumController`, `AcademicSubjectController`, `AcademicSummaryController`, `GlobalExceptionHandler` `V13` constraint mappings

---

## 4. Course & Subject Catalog Business Rules (Workgroup A)

- **Courses:** Trim/uppercase `code` (`1..32`), trim `name` (`1..200`), `degreeType` in `{UG, PG, DIPLOMA, CERTIFICATE}`, `durationSemesters` (`1..20`). `(collegeId, code)` unique. `code` update and `DELETE` blocked when `>= 1` `Curriculum` exists (`409 COURSE_CODE_LOCKED` / `COURSE_HAS_CURRICULA`). Editing `durationSemesters`/`name`/`degreeType` never alters existing curricula. Redundant status toggles return `400 SAME_STATUS_NOOP`. `INACTIVE` Course blocks new `DRAFT` creation, cloning, publication, and future Phase 06 enrollment without cascading child status changes.
- **Subject & Lab Catalog:** Shared `subjects` table and `AcademicSubjectService` for both **Add Subject** and **Add Lab** (`defaultUnitType` defaults to `THEORY` or `LAB`). `(collegeId, code)` unique; identical names with distinct codes stay separate. `code` change and `DELETE` blocked when referenced in `curriculum_subjects` (`409 SUBJECT_IN_USE`). `INACTIVE` subjects cannot be used for new `DRAFT` assignments (`409 SUBJECT_INACTIVE`).

---

## 5. Curriculum & Semester Management (Workgroup B)

- **Create `DRAFT`:** Requires `Course.status == ACTIVE` (`409 COURSE_INACTIVE`). Allocates `versionNumber = findMaxVersionNumberByCourseIdAndCollegeId(...) + 1` under `Course` lock; snapshots `Course.code`, `Course.name`, `Course.degreeType`, `Course.durationSemesters`.
- **Update `DRAFT` Metadata (`PUT /api/v1/academic/curricula/{curriculumId}`):** Updates `versionLabel` and `durationSemesters` (`1..20`). Rejects duration reduction below `MAX(semesters.semesterNumber)` with `409 CURRICULUM_DURATION_CONFLICT`.
- **Semesters:** `DRAFT`-only CRUD; `1 <= semesterNumber <= curriculum.durationSemesters`; unique `(curriculumId, semesterNumber)`. Individual semester deletion blocked if `curriculum_subjects` or `elective_groups` exist (`409 SEMESTER_IN_USE`).

---

## 6. Clone & Snapshot Lifecycle Contracts (Workgroup B)

- **Clone (`POST /api/v1/academic/curricula/{curriculumId}/clone`):** Allowed from `DRAFT` (requires `expectedSourceVersion`), `PUBLISHED`, or `ARCHIVED` when `Course.status == ACTIVE`. Preserves source course/subject snapshots, duration, semesters, elective groups (remapped IDs), and assignments verbatim—including historical `INACTIVE` catalog subjects (which remain eligible for publication). Sets `clonedFromCurriculumId = source.id`.
- **Explicit Snapshot Refresh (`POST /api/v1/academic/curricula/{curriculumId}/refresh-snapshots`):** `DRAFT`-only. Locks `College -> Course -> Curriculum -> Subjects` (ascending IDs), refreshes `snapshotCourse*` (preserving `durationSemesters`) and `snapshotSubject*` from catalog, and validates `effective_code` uniqueness. **No-Op Rule:** If zero snapshot fields changed, returns existing DTO without advancing `curriculum.version` or recording an audit event.

---

## 7. Credits, Marks & Assignment Validation (Workgroup C)

- **Credits (`BigDecimal`):** `scale <= 2`, `0.00 <= credits <= 99.99`. `NON_CREDIT` requires `0.00` (`400 INVALID_NON_CREDIT_VALUE`).
- **Marks (`BigDecimal`):** Optional `maxMarks` and `passingMarks` (`scale <= 2`, `<= 9999.99`). `passingMarks != null` requires `maxMarks != null`; `maxMarks > 0`; `0 <= passingMarks <= maxMarks`.
- **Assignment Creation & Update (`COR-5.2-04`):** New assignment requires `Subject.status == ACTIVE` (`409 SUBJECT_INACTIVE`). Blank `assignmentCode` normalized to `NULL`. **Replacing `subjectId` on `PUT /semesters/{semesterId}/subjects/{assignmentId}` is disallowed** (`UpdateCurriculumSubjectRequest` omits `subjectId`; changing catalog subject requires removing and re-adding in `DRAFT`), eliminating any inactive-subject replacement loophole. Switching `requirementType` between `ELECTIVE` and `CORE`/`NON_CREDIT` enforces `electiveGroupId` presence/absence atomically.

---

## 8. Bounded Elective Feasibility Algorithm & Totals (`COR-5.2-05`, `IG-05-05`)

- **Decimal Conversion:** Exact integer hundredths (`credit.movePointRight(2).intValueExact()`), zero rounding.
- **Computational Resource Limits (Technical Protection, Not Academic Rules):**
  - Per-group limits: `MAX_OPTIONS_PER_GROUP = 100`, `MAX_TARGET_HUNDREDTHS = 50_000` (`500.00` credits, well within `DECIMAL(5,2)`), and `MAX_DP_CELLS_PER_PUBLICATION = 5_000_000` across all groups in a curriculum. Exceeding these throws `400 ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED` (distinct from mathematical infeasibility `400 CURRICULUM_ELECTIVE_GROUP_INFEASIBLE`).
- **Feasibility Algorithm:**
  1. Verify `1 <= minSelectCount <= maxSelectCount <= N` (`N` = assigned options).
  2. Early reject if `sum(smallest minSelectCount) > target` or `sum(largest maxSelectCount) < target`.
  3. Bounded DP `boolean[][] dp = new boolean[maxSelectCount + 1][target + 1]` (`dp[0][0] = true`), handling `0.00` credits naturally. Valid iff `any k in [minSelectCount, maxSelectCount]` has `dp[k][target] == true`.
- **Totals:** `semester.coreCredits = SUM(CORE)`, `semester.requiredElectiveCredits = SUM(elective_group.requiredCredits)`, `semester.availableElectiveCredits = SUM(ELECTIVE)`, `semester.totalRequiredCredits = coreCredits + requiredElectiveCredits`.

---

## 9. Publication, Archival & Controlled Draft Deletion

### 9.1 Publication (`DRAFT -> PUBLISHED`) & Archival (`PUBLISHED -> ARCHIVED`)
- Publication validates `College` eligible, `Course` `ACTIVE`, `Curriculum` `DRAFT` + `expectedCurriculumVersion`, contiguous `1..durationSemesters`, `>= 1` assignment per semester, `effective_code` uniqueness, marks/credit/elective-link integrity, and bounded DP feasibility—returning actionable field/item-level error details on failure (`400 CURRICULUM_PUBLICATION_INVALID`). Multiple `PUBLISHED` versions may coexist.
- Archival transitions `PUBLISHED -> ARCHIVED`, sets `archivedAt`, freezes history, and blocks future Phase 06 enrollments.

### 9.2 Controlled Draft Deletion (`COR-5.2-04`)
- Allowed **only** when `Curriculum.status == DRAFT` (`409 CURRICULUM_DELETE_FORBIDDEN`) and `!existsByClonedFromCurriculumIdAndCollegeId(id, collegeId)` (`409 CURRICULUM_CLONE_LINEAGE_IN_USE`).
- Executes inside `Isolation.READ_COMMITTED` under `College -> Course -> Curriculum` locks in strict reverse order:
  1. `curriculumSubjectRepository.deleteAllByCurriculumIdAndCollegeId(id, collegeId)`
  2. `electiveGroupRepository.deleteAllByCurriculumIdAndCollegeId(id, collegeId)`
  3. `semesterRepository.deleteAllByCurriculumIdAndCollegeId(id, collegeId)`
  4. `curriculumRepository.deleteByIdAndCollegeId(id, collegeId)` *(new `@Modifying(clearAutomatically = true, flushAutomatically = true)` JPQL delete so detached entity reuse cannot occur after child bulk clears!)*
  5. Record `ACADEMIC_CURRICULUM_DELETED` (rolls back atomically on any failure).
- **Version Allocation After Deleting Highest Draft:** `findMaxVersionNumberByCourseIdAndCollegeId` returns `MAX(existing) + 1`; since an unused `DRAFT` has zero enrollments/lineage, reusing that vacated `versionNumber` creates no ambiguity.

---

## 10. Operation-by-Operation Lifecycle Matrix

*(Preserved from v1.0: `Course` `ACTIVE<->INACTIVE`, `Subject` `ACTIVE<->INACTIVE`, `Curriculum` `DRAFT->PUBLISHED->ARCHIVED`, child edits/deletes `DRAFT`-only, `subjectId` immutable on existing `CurriculumSubject`.)*

---

## 11. Tenant & Role Security Strategy (`COR-5.2-03`)

- `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on all `/api/v1/academic/**` controllers (`SUPER_ADMIN` -> `403`).
- `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` resolves server-derived `collegeId`; mutating operations then acquire `collegeRepository.findByIdWithLock(collegeId)` and re-verify `college.isManagementUnlocked()` (`APPROVED`, `ACTIVE`, `!permanentlyRejected`, `archivedAt == null`), serializing deterministically against `CollegeManagementService` status transitions.
- **Nested Ownership:** Every path-nested lookup (`courseId -> curriculumId -> semesterId -> groupId/assignmentId`) verifies both `collegeId` and exact parent ID match, returning `404 RESOURCE_NOT_FOUND` on wrong-parent or cross-tenant IDs (non-disclosing). Body-referenced `electiveGroupId` belonging to another semester returns `400 ELECTIVE_GROUP_SEMESTER_MISMATCH`.

---

## 12. Transaction & Concurrency Matrix (`COR-5.2-02`, `COR-5.2-03`)

All mutating academic methods use `@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)` (eliminating `REPEATABLE_READ` stale snapshots). Locking queries (`WithLock`) are executed **before** any L1-cached read of the same entity in canonical order **`College -> Course -> Curriculum -> Subject`** (ascending IDs for multiple `Curriculum` or `Subject` rows):

| Operation | Isolation | Lock Sequence | Version / State Check |
|---|---|---|---|
| Create Course / Subject | `READ_COMMITTED` | `College` | `college.isManagementUnlocked()`, code unique |
| Update / Status / Delete Course | `READ_COMMITTED` | `College -> Course` | `expectedVersion`, `0` curricula for code/delete |
| Update / Status / Delete Subject | `READ_COMMITTED` | `College -> Subject` | `expectedVersion`, `0` assignments for code/delete |
| Create `DRAFT` Curriculum | `READ_COMMITTED` | `College -> Course` | `Course.ACTIVE`, `MAX(versionNumber)+1` |
| Update `DRAFT` / Publish | `READ_COMMITTED` | `College -> Course -> Curriculum` | `Course.ACTIVE`, `DRAFT`, `expectedCurriculumVersion` |
| Archive / Delete `DRAFT` | `READ_COMMITTED` | `College -> Course -> Curriculum` | `PUBLISHED` (archive) / `DRAFT` + no lineage (delete), `expectedCurriculumVersion` |
| Clone Curriculum | `READ_COMMITTED` | `College -> Course -> Curriculum(src)` | `Course.ACTIVE`, `expectedSourceVersion` if `DRAFT` |
| Refresh Snapshots | `READ_COMMITTED` | `College -> Course -> Curriculum -> Subjects(asc)` | `DRAFT`, `expectedCurriculumVersion` |
| Semester / Group CRUD | `READ_COMMITTED` | `College -> Curriculum` | `DRAFT`, `expectedCurriculumVersion` (+ child `expectedVersion` on PUT/DELETE) |
| Assignment Create | `READ_COMMITTED` | `College -> Curriculum -> Subject` | `DRAFT`, `Subject.ACTIVE`, `expectedCurriculumVersion` |
| Assignment Update / Delete | `READ_COMMITTED` | `College -> Curriculum` | `DRAFT`, `expectedCurriculumVersion` + `expectedVersion` |

---

## 13. Aggregate Versioning Implementation Strategy (`COR-5.2-01`)

1. Acquire `PESSIMISTIC_WRITE` on `Curriculum` (`READ_COMMITTED`, before any L1-cached `Curriculum` load).
2. Verify `collegeId`, lifecycle, and `curriculum.getVersion().equals(expectedCurriculumVersion)` (`409 STALE_CURRICULUM_VERSION`).
3. **Version Advancement:**
   - **Direct `Curriculum` dirtying (`PUT /curricula/{id}`, `publish`, `archive`, `refresh-snapshots` with changes):** Call `curriculumRepository.saveAndFlush(curriculum)` — Hibernate increments `version` once and updates `curriculum.getVersion()` in memory.
   - **Child-only mutation (`Semester`, `ElectiveGroup`, `CurriculumSubject` CUD):** Execute child mutation + `flush()`, then call `entityManager.lock(curriculum, LockModeType.OPTIMISTIC_FORCE_INCREMENT); entityManager.flush(); entityManager.refresh(curriculum);` — guarantees `curricula.version` increments by `+1` in MySQL and `curriculum.getVersion()` matches DB before DTO construction.
   - **No-op `refresh-snapshots`:** No force-increment; returns existing `curriculum.getVersion()`.
   - **`DELETE /curricula/{id}`:** No version advance or return.

---

## 14. Complete REST API Inventory & DTO Contracts (`COR-5.2-06`)

All responses wrapped in `ApiResponse<T>` (`PageResponse<T>` for lists). `PUT` performs full replacement of editable fields; `DELETE` accepts `@RequestParam` version parameters.

### 14.1 Request & Response DTO Specifications
- **`CreateCourseRequest`:** `code` (`@NotBlank @Size(max=32)`), `name` (`@NotBlank @Size(max=200)`), `degreeType` (`@NotNull CourseDegreeType`), `durationSemesters` (`@NotNull @Min(1) @Max(20)`).
- **`UpdateCourseRequest`:** Same fields + `expectedVersion` (`@NotNull @Min(0)`).
- **`UpdateAcademicStatusRequest`:** `status` (`@NotNull AcademicRecordStatus`), `expectedVersion` (`@NotNull @Min(0)`).
- **`CourseSummaryResponse` / `CourseDetailResponse`:** `id`, `code`, `name`, `degreeType`, `durationSemesters`, `status`, `version`, `createdAt`, `updatedAt` (+ `List<CurriculumSummaryResponse> curricula` in detail).
- **`CreateSubjectRequest`:** `code` (`@NotBlank @Size(max=32)`), `name` (`@NotBlank @Size(max=200)`), `defaultUnitType` (`@NotNull AcademicUnitType`).
- **`UpdateSubjectRequest`:** Same fields + `expectedVersion` (`@NotNull @Min(0)`).
- **`CreateCurriculumRequest`:** `versionLabel` (`@NotBlank @Size(max=64)`).
- **`UpdateCurriculumRequest`:** `versionLabel` (`@NotBlank @Size(max=64)`), `durationSemesters` (`@NotNull @Min(1) @Max(20)`), `expectedCurriculumVersion` (`@NotNull @Min(0)`).
- **`CloneCurriculumRequest`:** `versionLabel` (`@NotBlank @Size(max=64)`), `expectedSourceVersion` (`Long`, required when source is `DRAFT`).
- **`CurriculumVersionRequest`:** `expectedCurriculumVersion` (`@NotNull @Min(0)`).
- **`CreateSemesterRequest` / `UpdateSemesterRequest`:** `semesterNumber` (`@NotNull @Min(1)`), `name` (`@NotBlank @Size(max=100)`), `expectedCurriculumVersion` (`@NotNull`) (+ `expectedVersion` on update).
- **`CreateElectiveGroupRequest` / `UpdateElectiveGroupRequest`:** `code` (`@NotBlank @Size(max=32)`), `name` (`@NotBlank @Size(max=120)`), `minSelectCount` (`@NotNull @Min(1)`), `maxSelectCount` (`@NotNull @Min(1)`), `requiredCredits` (`@NotNull @DecimalMin("0.00") @Digits(integer=3, fraction=2)`), `expectedCurriculumVersion` (+ `expectedVersion` on update).
- **`CreateCurriculumSubjectRequest`:** `subjectId` (`@NotNull`), `assignmentCode` (`@Size(max=32)`), `unitType` (`@NotNull AcademicUnitType`), `requirementType` (`@NotNull CurriculumRequirementType`), `electiveGroupId` (`Long`), `credits` (`@NotNull @DecimalMin("0.00") @DecimalMax("99.99") @Digits(integer=2, fraction=2)`), `maxMarks` (`@Digits(integer=4, fraction=2)`), `passingMarks` (`@Digits(integer=4, fraction=2)`), `displayOrder` (`@NotNull @Min(1)`), `expectedCurriculumVersion` (`@NotNull`).
- **`UpdateCurriculumSubjectRequest`:** Same fields **excluding `subjectId`** + `expectedVersion` (`@NotNull`).
- **`CurriculumMutationResponse<T>`:** `curriculumId`, `curriculumVersion`, `data` (`T`), `creditSummary` (`CurriculumCreditSummary`).
- **`AcademicSummaryResponse` (`GET /api/v1/academic/summary`):** `activeCoursesCount` (`courses.status = ACTIVE`), `draftCurriculaCount` (`curricula.status = DRAFT`), `publishedCurriculaCount` (`curricula.status = PUBLISHED`, including historical published curricula under inactive courses), `activeSubjectsCount` (`subjects.status = ACTIVE`).

### 14.2 Representative JSON Examples
1. **Course Creation (`POST /api/v1/academic/courses` -> `201`):**
   - Req: `{"code":"BCA","name":"Bachelor of Computer Applications","degreeType":"UG","durationSemesters":6}`
   - Res: `{"success":true,"message":"Course created successfully.","data":{"id":10,"code":"BCA","name":"Bachelor of Computer Applications","degreeType":"UG","durationSemesters":6,"status":"ACTIVE","version":0,"curricula":[]}}`
2. **Curriculum Creation (`POST /api/v1/academic/courses/10/curricula` -> `201`):**
   - Req: `{"versionLabel":"2026-27 NEP"}`
   - Res: `{"success":true,"message":"Draft curriculum created.","data":{"id":25,"courseId":10,"versionNumber":1,"versionLabel":"2026-27 NEP","snapshotCourseCode":"BCA","snapshotCourseName":"Bachelor of Computer Applications","snapshotDegreeType":"UG","durationSemesters":6,"status":"DRAFT","version":0,"semesters":[],"creditSummary":{"totalRequiredCredits":0.00}}}`
3. **Semester Creation (`POST /api/v1/academic/curricula/25/semesters` -> `201`):**
   - Req: `{"semesterNumber":1,"name":"Semester I","expectedCurriculumVersion":0}`
   - Res: `{"success":true,"message":"Semester created.","data":{"curriculumId":25,"curriculumVersion":1,"data":{"id":101,"semesterNumber":1,"name":"Semester I","version":0}}}`
4. **Subject/Lab Assignment (`POST /api/v1/academic/semesters/101/subjects` -> `201`):**
   - Req: `{"subjectId":50,"assignmentCode":null,"unitType":"LAB","requirementType":"CORE","electiveGroupId":null,"credits":2.00,"maxMarks":100.00,"passingMarks":40.00,"displayOrder":2,"expectedCurriculumVersion":1}`
   - Res: `{"success":true,"message":"Subject assigned.","data":{"curriculumId":25,"curriculumVersion":2,"data":{"id":301,"subjectId":50,"snapshotSubjectCode":"CS101L","snapshotSubjectName":"Programming Lab","effectiveCode":"CS101L","unitType":"LAB","requirementType":"CORE","credits":2.00,"maxMarks":100.00,"passingMarks":40.00,"displayOrder":2,"version":0}}}`
5. **Elective Group Config (`POST /api/v1/academic/semesters/101/elective-groups` -> `201`):**
   - Req: `{"code":"EL-1","name":"Open Elective I","minSelectCount":1,"maxSelectCount":1,"requiredCredits":3.00,"expectedCurriculumVersion":2}`
   - Res: `{"success":true,"message":"Elective group created.","data":{"curriculumId":25,"curriculumVersion":3,"data":{"id":201,"code":"EL-1","name":"Open Elective I","minSelectCount":1,"maxSelectCount":1,"requiredCredits":3.00,"version":0}}}`
6. **Full Curriculum Detail (`GET /api/v1/academic/curricula/25` -> `200`):**
   - Returns `id`, `courseId`, `versionNumber`, `versionLabel`, `snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, `durationSemesters`, `status`, `version`, `semesters` (each with `electiveGroups`, `subjects`, `coreCredits`, `requiredElectiveCredits`, `availableElectiveCredits`, `totalRequiredCredits`), and `creditSummary.totalRequiredCredits`.
7. **Publication (`POST /api/v1/academic/curricula/25/publish` -> `200`):**
   - Req: `{"expectedCurriculumVersion":5}` -> Res: `{"success":true,"data":{"id":25,"status":"PUBLISHED","publishedAt":"2026-12-05T11:00:00Z","version":6,...}}`
8. **Stale Aggregate Conflict (`409`):**
   - `{"success":false,"errorCode":"STALE_CURRICULUM_VERSION","message":"Curriculum has been modified. Refresh and retry."}`
9. **Publication Validation Failure (`400`):**
   - `{"success":false,"errorCode":"CURRICULUM_ELECTIVE_GROUP_INFEASIBLE","message":"Elective group EL-1 in Semester 1 cannot achieve 4.00 required credits with [1..1] selections."}`

---

## 15. Error-Code Matrix & Scoped Constraint Translation

`GlobalExceptionHandler` translates only `V13` constraint names (`uq_courses_college_code` -> `COURSE_CODE_ALREADY_EXISTS`, `uq_curricula_course_version` -> `CURRICULUM_VERSION_CONFLICT`, `uq_semesters_curriculum_number` -> `SEMESTER_NUMBER_ALREADY_EXISTS`, `uq_eg_semester_code` -> `ELECTIVE_GROUP_CODE_ALREADY_EXISTS`, `uq_subjects_college_code` -> `SUBJECT_CODE_ALREADY_EXISTS`, `uq_cs_semester_subject` -> `SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER`, `uq_cs_semester_effective_code` -> `EFFECTIVE_SUBJECT_CODE_CONFLICT`) and `PessimisticLockingFailureException` -> `409 LOCK_CONFLICT`, leaving unrelated modules untouched.

---

## 16. Audit Event Mapping

Uses `AuditEventService.record(...)` (`Propagation.REQUIRED`, rolling back atomically on failure) with `collegeId`, `actorUserId`, `actorRole`, `clientIp`, and resource-ID/before-after metadata across all 15 `ACADEMIC_*` events.

---

## 17. Exact Proposed File Inventory

- **Repository Additions (`CurriculumRepository`, `SubjectRepository`, `CourseRepository`):** `deleteByIdAndCollegeId`, `findAllByIdInAndCollegeIdWithLock`, `existsByCourseIdAndCollegeIdAndStatus`, `countByCollegeId`.
- **Exception Handler:** Scoped `V13` constraint + `PessimisticLockingFailureException` mappings in `GlobalExceptionHandler`.
- **Services & Helpers (`com.acadlytic.modules.academic.service`):** `AcademicCourseService`, `AcademicSubjectService`, `AcademicCurriculumService`, `AcademicSemesterService`, `AcademicCurriculumConfigService`, `AcademicSummaryService`, `ElectiveFeasibilityValidator`, `AcademicCreditCalculator`.
- **DTOs (`com.acadlytic.modules.academic.dto`)** & **Controllers (`com.acadlytic.modules.academic.controller`)**.
- **Focused Tests:** `ElectiveFeasibilityValidatorUnitTest`, `AcademicStructureIntegrationTest`, `AcademicSecurityAndConcurrencyIntegrationTest`.

---

## 18. Implementation Sequence

1. Repository additions & scoped `GlobalExceptionHandler` updates.
2. `ElectiveFeasibilityValidator` & `AcademicCreditCalculator`.
3. Services (Workgroups A, B, C, Summary) with `READ_COMMITTED` + 5-step aggregate protocol.
4. DTOs & REST controllers (Workgroup D).
5. Focused unit + Testcontainers MySQL `8.0.36` tests.

---

## 19. Minimal Focused Verification Plan

**Command (for future execution; not run now):**  
`mvn -f backend/pom.xml test "-Dtest=ElectiveFeasibilityValidatorUnitTest,AcademicStructureIntegrationTest,AcademicSecurityAndConcurrencyIntegrationTest"`

Covers all v1.0 scenarios plus `COR-5.2` additions: returned vs committed DB `curriculumVersion` check, stale `publish` after child mutation, multi-thread concurrent `version_number` allocation, wrong-parent same-tenant `404`, concurrent `College` suspension vs academic mutation, `subjectId` immutable on `PUT`, snapshot refresh no-op, `DRAFT` deletion rollback, clone-source block, fractional/zero-credit DP & complexity limit `400`, and audit rollback verification. Exclusive Testcontainers MySQL `8.0.36` only; Phase 13 full-regression & 59 legacy frontend tests remain deferred.

---

## 20. Original `IG-05-01` – `IG-05-08` Guardrail Traceability

Preserved identically to `v1.0`, strengthened by `READ_COMMITTED` + `College` lock coordination (`IG-05-06`), `refresh(curriculum)` (`IG-05-06`), and computational resource bounds (`IG-05-05`).

---

## 21. Module Acceptance Criteria & 22. Material Blockers

- **Acceptance Criteria:** All `COR-5.2-01`–`COR-5.2-06` contracts, DTOs, lock matrices, and verification scenarios are implementation-ready without schema or Module 5.1 redesign.
- **Material Blockers:** **None.**

MODULE 5.2 FINAL CONSOLIDATED PLAN v1.1 — READY FOR IMPLEMENTATION APPROVAL
