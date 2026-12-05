# Acadlytic — Module 5.1 Implementation Report v1.0

**Document ID:** `Acadlytic_Module_5.1_Implementation_Report_v1.0.md`  
**Date:** `2026-12-05`  
**Phase / Module:** Phase 05 — Module 5.1: Academic Structure Schema & Entity Foundation  
**Qualified Status:** `MODULE 5.1 IMPLEMENTATION COMPLETED (CODE & TESTS COMPILED) — RUNTIME VERIFICATION BLOCKED (DOCKER / TESTCONTAINERS UNAVAILABLE)`  
**Shared Database Cutover Status:** `NOT_AUTHORIZED / NOT_PERFORMED`  
**Master Context Status:** `NOT_MODIFIED`  
**Module 5.2 Status:** `NOT_STARTED`  

---

## 1. Executive Summary & Implementation Status

All Module 5.1 deliverables—the fail-closed `V13` migration safeguard, `V13__academic_structure_schema.sql` DDL, 5 domain enums, 6 JPA entities, 6 tenant-scoped repositories, 15 `AuditEventType` constants, Testcontainers `V13` target binding, and `V13AcademicStructureMigrationTest`—have been implemented and compiled cleanly (`199` main source files and `53` test source files).

However, **runtime Testcontainers verification is currently `BLOCKED`** because Docker Desktop / Docker Engine is not running on the host (`NpipeSocketClientProviderStrategy` could not find a valid Docker environment). Per `IG-5.1-01`, no local or shared MySQL fallback was used.

---

## 2. Approved Plan Compliance

Implemented strictly in accordance with:
- [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md)
- [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md)
- [Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.1.md)
- Mandatory guardrails `IG-5.1-01` through `IG-5.1-05`.

No Module 5.2 services, DTOs, REST controllers, or frontend components were created.

---

## 3. Exact Files Created & Modified

### Created Files (24 files)
- `backend/src/main/resources/db/migration/V13__academic_structure_schema.sql`
- `backend/src/main/java/com/acadlytic/modules/academic/migration/V13AcademicStructurePreflightCallback.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CourseDegreeType.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/AcademicRecordStatus.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CurriculumStatus.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/AcademicUnitType.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CurriculumRequirementType.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/Course.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/Curriculum.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/Semester.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/ElectiveGroup.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/Subject.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CurriculumSubject.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CourseRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CurriculumRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/SemesterRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/ElectiveGroupRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/SubjectRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CurriculumSubjectRepository.java`
- `backend/src/test/java/com/acadlytic/modules/academic/V13AcademicStructureMigrationTest.java`

### Modified Files (3 files)
- `backend/src/main/resources/application.yml` — Added `spring.flyway.target: ${FLYWAY_TARGET:12}` and `app.flyway.v13.*` defaulting closed (`cutover-authorized: false`, blank target URL/schema).
- `backend/src/test/java/com/acadlytic/support/AbstractMySqlIntegrationTest.java` — Added `spring.flyway.target=latest` and container-derived `app.flyway.v13.*` properties exclusively inside the active Docker/Testcontainers branch.
- `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` — Appended 15 `ACADEMIC_*` constants.

---

## 4. Implemented V13 Schema & Constraints

[V13__academic_structure_schema.sql](file:///C:/React/Acadlytic/backend/src/main/resources/db/migration/V13__academic_structure_schema.sql) implements all 6 approved tables in dependency order (`courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects`) with:
- Composite tenant-safe foreign keys (`(course_id, college_id)`, `(curriculum_id, college_id)`, `(semester_id, college_id, curriculum_id)`, `(subject_id, college_id)`, `(elective_group_id, college_id, curriculum_id, semester_id)`) and `ON DELETE RESTRICT` throughout.
- Same-college, same-course clone lineage (`fk_curricula_cloned_from`).
- `STORED` generated `effective_code = COALESCE(assignment_code, snapshot_subject_code)` with `uq_cs_semester_effective_code UNIQUE (semester_id, effective_code)`.
- `DECIMAL(4,2)` credits (`chk_cs_credits` enforcing `>= 0` and `NON_CREDIT => 0`), 3-branch NULL-safe `chk_cs_marks` (`DECIMAL(6,2)`), and `chk_cs_elective_group_link`.

---

## 5. Entities, Enums & Repositories Implemented

- **5 Enums:** `CourseDegreeType`, `AcademicRecordStatus`, `CurriculumStatus`, `AcademicUnitType`, `CurriculumRequirementType`.
- **6 Scalar-FK Entities:** `Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `Subject`, `CurriculumSubject` (with `@Version`, UTC `@PrePersist`/`@PreUpdate` timestamps, and read-only `@Generated(event = {EventType.INSERT, EventType.UPDATE}) @Column(insertable = false, updatable = false)` for `effectiveCode`).
- **6 Tenant-Scoped Repositories:** `CourseRepository`, `CurriculumRepository`, `SemesterRepository`, `ElectiveGroupRepository`, `SubjectRepository`, `CurriculumSubjectRepository` with explicit JPQL `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`3000ms` timeout), `COALESCE(MAX(c.versionNumber), 0)` returning `int`, `collegeId`-scoped dependency/uniqueness checks, and `@Modifying(clearAutomatically = true, flushAutomatically = true)` bulk deletes.

---

## 6. Historical Identity Foundation

- `Curriculum` stores `snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, `durationSemesters`, and `clonedFromCurriculumId`.
- `CurriculumSubject` stores `snapshotSubjectCode` and `snapshotSubjectName`.

---

## 7. Audit Event Additions

Added 15 `ACADEMIC_*` constants (`<= 40` chars, compatible with `V3` `audit_events.event_type VARCHAR(64)`): `ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_COURSE_DELETED`, `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_UPDATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_CURRICULUM_DELETED`, `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`, `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_SUBJECT_DELETED`.

---

## 8. Migration Safeguard Implementation

- [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml) pins `spring.flyway.target: ${FLYWAY_TARGET:12}` and defaults `app.flyway.v13.cutover-authorized` to `false` with blank `authorized-jdbc-url` / `authorized-schema` across all profiles.
- [V13AcademicStructurePreflightCallback.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/migration/V13AcademicStructurePreflightCallback.java) intercepts `Event.BEFORE_EACH_MIGRATE` for version `"13"`, rejects false/blank/multi-host/failover/mismatched targets, verifies `Connection.getMetaData().getURL()` and `SELECT DATABASE()` positively against the authorized target, and verifies `V12` prerequisite (`college_correction_explanations`) + absence of all 6 `V13` tables before any DDL runs.

---

## 9. Testcontainers Authorization & Isolation Evidence

In [AbstractMySqlIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/support/AbstractMySqlIntegrationTest.java), `spring.flyway.target=latest` and `app.flyway.v13.*` authorization properties are registered **exclusively** inside the `if (DOCKER_AVAILABLE && MYSQL != null && MYSQL.isRunning())` block using `MYSQL.getJdbcUrl()` and `MYSQL.getDatabaseName()`, with zero authorization in the local fallback branch.

---

## 10. Mandatory `IG-5.1-01` – `IG-5.1-05` Compliance

- **`IG-5.1-01` (Exclusive Testcontainers Isolation):** Complied. No local/shared DB fallback was used when Docker was unavailable; runtime verification stopped and reported as blocked.
- **`IG-5.1-02` (Fail-Closed Migration Authorization):** Complied. `FLYWAY_TARGET:12`, `cutover-authorized=false`, single-host URI parsing, and positive URL + `DATABASE()` verification implemented.
- **`IG-5.1-03` (Existing Config & Test Compatibility):** Complied. `ddl-auto: validate` preserved; `application-test.yml` not globally authorized; historical migration tests untouched.
- **`IG-5.1-04` (Actual Persistence & Constraint Verification):** Code and `V13AcademicStructureMigrationTest` written and compiled; **runtime execution blocked** by missing Docker Engine.
- **`IG-5.1-05` (Original Guardrail Traceability):** Preserved (`§11`).

---

## 11. Original Phase 05 Guardrail Traceability

| Guardrail | Module 5.1 Enforcement / Foundation | Deferred to Module 5.2 / 5.4 |
|---|---|---|
| `IG-05-01` | `STORED` `effective_code`, composite tenant FKs, NULL-safe `chk_cs_marks` | Service-level code normalization & validation (5.2) |
| `IG-05-02` | `FLYWAY_TARGET:12` + `V13AcademicStructurePreflightCallback` | Shared DB cutover execution (separate authorization) |
| `IG-05-03` | `curricula` course snapshots & `curriculum_subjects` subject snapshots | Snapshot capture/freeze/refresh orchestration (5.2) |
| `IG-05-04` | `fk_curricula_cloned_from` & `ON DELETE RESTRICT` | Inactive-subject clone vs. assignment rules (5.2) |
| `IG-05-05` | `elective_groups` schema & `chk_cs_elective_group_link` | Subset-sum elective feasibility algorithm (5.2) |
| `IG-05-06` | `@Version` on 6 entities & `@Lock(PESSIMISTIC_WRITE)` repositories | 5-step aggregate protocol & lock orchestration (5.2) |
| `IG-05-07` | Bulk `@Modifying` delete queries & `AuditEventType` constants | Transactional clone/delete/audit & `409` contracts (5.2) |
| `IG-05-08` | `V13AcademicStructureMigrationTest` written & compiled | Runtime execution once Docker is running (5.1 re-run) + integrated QA (5.4) |

---

## 12. Exact Verification Commands Executed

1. Sandboxed: `mvn -f backend/pom.xml test "-Dtest=V13AcademicStructureMigrationTest,AcadlyticApplicationTests"`
2. Unsandboxed (to verify host Docker Engine availability): `mvn -f backend/pom.xml test "-Dtest=V13AcademicStructureMigrationTest,AcadlyticApplicationTests"`

---

## 13. Actual Test Counts & Results

- **Compilation:** **PASSED** (`199` main source files + `53` test source files compiled cleanly with `javac` release `21`).
- **Test Execution (`V13AcademicStructureMigrationTest` + `AcadlyticApplicationTests`):**
  - **Tests run:** `5` (`AcadlyticApplicationTests`: `1`; `V13AcademicStructureMigrationTest`: `4`)
  - **Passed:** `0`
  - **Failed:** `0`
  - **Errors:** `5` (`ExceptionInInitializerError` / `NoClassDefFoundError` in `AbstractMySqlIntegrationTest.<clinit>` — `IllegalStateException: Docker environment not available` / `NpipeSocketClientProviderStrategy` failed)
  - **Skipped:** `0`

---

## 14. Evidence Supporting Essential Database & Persistence Invariants

- **Compile-time evidence:** All 6 JPA entities, 5 enums, 6 Spring Data JPA repositories, `V13AcademicStructurePreflightCallback`, `AuditEventType`, and `V13AcademicStructureMigrationTest` compiled without errors.
- **Runtime DB/Flyway/Hibernate `ddl-auto: validate` evidence:** **`NOT_EXECUTED / BLOCKED`** until Docker Desktop / Docker Engine is started and the focused command is re-run.

---

## 15. Confirmation That `V1`–`V12` Migrations Remain Unchanged

No `V1`–`V12` migration files were modified, repaired, or re-checksummed.

---

## 16. Evidence That Shared Database Was Not Targeted or Modified

- `V13` migration was never executed against `127.0.0.1:3306/acadlytic`.
- `application.yml` defaults `spring.flyway.target` to `12` and `app.flyway.v13.cutover-authorized` to `false`.
- No `-Dacadlytic.test.local-mysql=true` fallback was used.

---

## 17. Deviations, Limitations & Genuine Blockers

- **Genuine Blocker:** Docker Desktop / Docker Engine is not running on the host machine, blocking Testcontainers `mysql:8.0.36` initialization for `V13AcademicStructureMigrationTest` and `AcadlyticApplicationTests`.
- **Action Required to Unblock Verification:** Start Docker Desktop on Windows and re-run `mvn -f backend/pom.xml test "-Dtest=V13AcademicStructureMigrationTest,AcadlyticApplicationTests"`.

---

## 18. Module 5.2 Handoff Readiness

Module 5.1 source code and `V13` DDL are complete and compiled, but **Module 5.2 implementation should not begin** until Docker Desktop is started and the focused `V13AcademicStructureMigrationTest,AcadlyticApplicationTests` verification passes against isolated Testcontainers MySQL `8.0.36`.
