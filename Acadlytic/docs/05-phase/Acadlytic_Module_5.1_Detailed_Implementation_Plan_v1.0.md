# Acadlytic — Module 5.1 Detailed Implementation Plan v1.0

**Document ID:** `Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.0.md`  
**Date:** `2026-12-05`  
**Phase / Module:** Phase 05 — Module 5.1: Academic Structure Schema & Entity Foundation  
**Implementation Status:** `NOT_STARTED`  
**Current Database Baseline:** `V12` (`127.0.0.1:3306/acadlytic` — shared DB cutover NOT AUTHORIZED)  
**Classification:** Detailed implementation planning only (no source code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This plan provides the implementation-ready technical blueprint for **Module 5.1 — Academic Structure Schema & Entity Foundation**, establishing the forward-only `V13` MySQL 8.0.36 schema, JPA entities, enums, tenant-scoped repositories with pessimistic locking, `AuditEventType` constants, and fail-closed migration safeguards without implementing Module 5.2 business services or REST endpoints.

Key design highlights:
- **Six-Table Tenant-Safe Schema (`V13__academic_structure_schema.sql`):** `courses`, `curricula`, `semesters`, `elective_groups`, `subjects`, and `curriculum_subjects` with composite tenant-safe foreign keys, `ON DELETE RESTRICT`, `STORED` generated `effective_code`, and NULL-safe marks `CHECK` constraints.
- **Complete Historical Identity (`IG-05-03`):** Adds `snapshot_course_code`, `snapshot_course_name`, and `snapshot_degree_type` to `curricula` alongside `snapshot_subject_code` / `snapshot_subject_name` on `curriculum_subjects` and composite clone lineage `fk_curricula_cloned_from`.
- **Scalar-FK JPA Convention:** Follows `College.java` conventions (`@Entity`, `@Version`, `@PrePersist`/`@PreUpdate` UTC timestamps, scalar FK IDs, no recursive bidirectional collections or unsafe cascades, read-only `insertable = false, updatable = false` mapping for `effective_code`).
- **Fail-Closed `V13` Safeguard (`IG-05-02`):** Combines base-profile `spring.flyway.target: ${FLYWAY_TARGET:12}` with `V13AcademicStructurePreflightCallback` (`app.flyway.v13.cutover-authorized=${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}`), ensuring normal runtime startup cannot accidentally migrate the shared `V12` database while Testcontainers MySQL `8.0.36` tests verify `V13` in isolation.

---

## 2. Approved Baseline & Scope

- **Authoritative Baselines:** [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md) and [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md) (`BD-05-01`–`BD-05-08`, `COR-05-01`–`COR-05-05`, `IG-05-01`–`IG-05-08`).
- **In Scope (Module 5.1):** `V13` SQL DDL, `V13AcademicStructurePreflightCallback`, Flyway profile safeguard config, 6 JPA entities, 5 domain enums, 6 Spring Data JPA repositories, `AuditEventType` additions, and focused Testcontainers MySQL `8.0.36` migration/persistence tests.
- **Out of Scope (Deferred to Module 5.2+):** Business services, DTOs, REST controllers, subset-sum elective validation logic, cloning/publication orchestration, frontend UI, and shared DB cutover.

---

## 3. Exact Proposed V13 SQL DDL

**Target File:** `backend/src/main/resources/db/migration/V13__academic_structure_schema.sql`  
**Dependency Creation Order:** `courses` -> `curricula` -> `semesters` -> `subjects` -> `elective_groups` -> `curriculum_subjects`  
*(Applied `V1`–`V12` migrations remain strictly untouched.)*

```sql
-- ==============================================================================
-- Acadlytic Phase 05 Academic Structure Schema Foundation
-- Version: V13__academic_structure_schema.sql
-- Description:
--   - courses, curricula (with course identity snapshots & clone lineage),
--     semesters, subjects (reusable college catalog), elective_groups,
--     and curriculum_subjects (with generated effective_code & NULL-safe marks).
--   - Enforces tenant-safe composite FKs and ON DELETE RESTRICT throughout.
-- ==============================================================================

CREATE TABLE courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    degree_type VARCHAR(30) NOT NULL,
    duration_semesters INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_courses_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT uq_courses_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_courses_college_code UNIQUE (college_id, code),
    CONSTRAINT chk_courses_degree_type CHECK (degree_type IN ('UG', 'PG', 'DIPLOMA', 'CERTIFICATE')),
    CONSTRAINT chk_courses_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_courses_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_courses_college_status ON courses (college_id, status);

CREATE TABLE curricula (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    version_label VARCHAR(64) NOT NULL,
    snapshot_course_code VARCHAR(32) NOT NULL,
    snapshot_course_name VARCHAR(200) NOT NULL,
    snapshot_degree_type VARCHAR(30) NOT NULL,
    duration_semesters INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    cloned_from_curriculum_id BIGINT NULL,
    published_at TIMESTAMP NULL,
    archived_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_curricula_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT fk_curricula_course_college FOREIGN KEY (course_id, college_id)
        REFERENCES courses (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_curricula_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_curricula_id_college_course UNIQUE (id, college_id, course_id),
    CONSTRAINT fk_curricula_cloned_from FOREIGN KEY (cloned_from_curriculum_id, college_id, course_id)
        REFERENCES curricula (id, college_id, course_id) ON DELETE RESTRICT,
    CONSTRAINT uq_curricula_course_version UNIQUE (course_id, version_number),
    CONSTRAINT chk_curricula_version_number CHECK (version_number >= 1),
    CONSTRAINT chk_curricula_snapshot_degree_type CHECK (snapshot_degree_type IN ('UG', 'PG', 'DIPLOMA', 'CERTIFICATE')),
    CONSTRAINT chk_curricula_duration CHECK (duration_semesters BETWEEN 1 AND 20),
    CONSTRAINT chk_curricula_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_curricula_college_course_status ON curricula (college_id, course_id, status);

CREATE TABLE semesters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_number INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_semesters_curriculum_college FOREIGN KEY (curriculum_id, college_id)
        REFERENCES curricula (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT uq_semesters_id_college_curriculum UNIQUE (id, college_id, curriculum_id),
    CONSTRAINT uq_semesters_curriculum_number UNIQUE (curriculum_id, semester_number),
    CONSTRAINT chk_semesters_number CHECK (semester_number >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    default_unit_type VARCHAR(20) NOT NULL DEFAULT 'THEORY',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_subjects_college_id FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT,
    CONSTRAINT uq_subjects_id_college UNIQUE (id, college_id),
    CONSTRAINT uq_subjects_college_code UNIQUE (college_id, code),
    CONSTRAINT chk_subjects_unit_type CHECK (default_unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_subjects_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_subjects_college_status ON subjects (college_id, status);

CREATE TABLE elective_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    min_select_count INT NOT NULL DEFAULT 1,
    max_select_count INT NOT NULL DEFAULT 1,
    required_credits DECIMAL(5,2) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_eg_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT uq_eg_id_semester_owner UNIQUE (id, college_id, curriculum_id, semester_id),
    CONSTRAINT uq_eg_semester_code UNIQUE (semester_id, code),
    CONSTRAINT chk_eg_counts CHECK (min_select_count >= 1 AND max_select_count >= min_select_count),
    CONSTRAINT chk_eg_required_credits CHECK (required_credits >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE curriculum_subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id BIGINT NOT NULL,
    curriculum_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    elective_group_id BIGINT NULL,
    assignment_code VARCHAR(32) NULL,
    snapshot_subject_code VARCHAR(32) NOT NULL,
    snapshot_subject_name VARCHAR(200) NOT NULL,
    effective_code VARCHAR(32) GENERATED ALWAYS AS (COALESCE(assignment_code, snapshot_subject_code)) STORED,
    unit_type VARCHAR(20) NOT NULL,
    requirement_type VARCHAR(20) NOT NULL,
    credits DECIMAL(4,2) NOT NULL,
    max_marks DECIMAL(6,2) NULL,
    passing_marks DECIMAL(6,2) NULL,
    display_order INT NOT NULL DEFAULT 1,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cs_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id)
        REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cs_subject_college FOREIGN KEY (subject_id, college_id)
        REFERENCES subjects (id, college_id) ON DELETE RESTRICT,
    CONSTRAINT fk_cs_elective_group_owner FOREIGN KEY (elective_group_id, college_id, curriculum_id, semester_id)
        REFERENCES elective_groups (id, college_id, curriculum_id, semester_id) ON DELETE RESTRICT,
    CONSTRAINT uq_cs_semester_subject UNIQUE (semester_id, subject_id),
    CONSTRAINT uq_cs_semester_effective_code UNIQUE (semester_id, effective_code),
    CONSTRAINT chk_cs_unit_type CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR')),
    CONSTRAINT chk_cs_requirement_type CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT')),
    CONSTRAINT chk_cs_credits CHECK (credits >= 0 AND (requirement_type <> 'NON_CREDIT' OR credits = 0)),
    CONSTRAINT chk_cs_elective_group_link CHECK (
        (requirement_type = 'ELECTIVE' AND elective_group_id IS NOT NULL)
        OR (requirement_type <> 'ELECTIVE' AND elective_group_id IS NULL)
    ),
    CONSTRAINT chk_cs_marks CHECK (
        (max_marks IS NULL AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NULL)
        OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NOT NULL AND passing_marks >= 0 AND passing_marks <= max_marks)
    ),
    CONSTRAINT chk_cs_display_order CHECK (display_order >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cs_curriculum_effective_code ON curriculum_subjects (curriculum_id, effective_code);
CREATE INDEX idx_cs_subject_id ON curriculum_subjects (subject_id);
```

---

## 4. Schema Constraints & Tenant Integrity

- **Composite Tenant-Safe FKs:** Every parent-child link (`curricula -> courses`, `semesters -> curricula`, `elective_groups -> semesters`, `curriculum_subjects -> semesters/subjects/elective_groups`) includes `college_id` (and `curriculum_id`/`semester_id` where applicable) in the foreign key, making cross-tenant or cross-curriculum mismatches impossible at the DB layer.
- **`ON DELETE RESTRICT`:** Prevents physical deletion of any `College`, `Course`, `Curriculum`, `Semester`, `ElectiveGroup`, or `Subject` while child/clone rows exist. Controlled `DRAFT` deletion in Module 5.2 will delete children in reverse dependency order (`curriculum_subjects` -> `elective_groups` -> `semesters` -> `curricula`).
- **Effective Code (`effective_code`):** `STORED` generated column `COALESCE(assignment_code, snapshot_subject_code)` inherits table `utf8mb4_unicode_ci` collation (case-insensitive uniqueness in MySQL 8.0.36; services also normalize codes to uppercase). `uq_cs_semester_effective_code UNIQUE (semester_id, effective_code)` blocks explicit/fallback collisions within a semester while allowing repeated codes across different semesters. Future Phases 07–09 matching uses `(curriculum_id, semester_id, effective_code)`.
- **Credits & Marks:** `DECIMAL(4,2)` (`BigDecimal`) supports zero and fractional credits; `NON_CREDIT` is constrained to `0.00`; `chk_cs_marks` rejects passing marks without max marks, `max_marks <= 0`, `passing_marks < 0`, and `passing_marks > max_marks`.

---

## 5. Historical Identity Storage Strategy (`IG-05-03`)

To guarantee that `PUBLISHED` and `ARCHIVED` curriculum history never silently changes when `Course` or `Subject` catalog metadata is edited:
1. **Course Identity Snapshot on `curricula`:** `snapshot_course_code`, `snapshot_course_name`, `snapshot_degree_type`, and `duration_semesters` are stored directly on `curricula`.
2. **Subject Identity Snapshot on `curriculum_subjects`:** `snapshot_subject_code` and `snapshot_subject_name` are stored directly on `curriculum_subjects`.
3. **Module 5.2 Capture/Freeze Contract:**
   - Creating a `DRAFT` curriculum captures `Course.code`, `Course.name`, `Course.degreeType`, and `Course.durationSemesters` into `curricula`.
   - Assigning a `Subject` to a `DRAFT` semester captures `Subject.code` and `Subject.name` into `curriculum_subjects`.
   - Cloning preserves source curriculum and subject snapshots verbatim (never overwriting with current catalog values), and `fk_curricula_cloned_from` enforces same-college, same-course lineage and blocks deleting a referenced source curriculum.
   - `PUBLISHED` and `ARCHIVED` snapshots are permanently frozen; `Course`/`Subject` edits never propagate to non-`DRAFT` curricula.

---

## 6. JPA Entities & Enums

**Package:** `com.acadlytic.modules.academic.entity` (`backend/src/main/java/com/acadlytic/modules/academic/entity/`)

### 6.1 Enums
- `CourseDegreeType`: `UG`, `PG`, `DIPLOMA`, `CERTIFICATE`
- `AcademicRecordStatus`: `ACTIVE`, `INACTIVE` *(shared by `Course.status` and `Subject.status`, matching `chk_courses_status` and `chk_subjects_status`)*
- `CurriculumStatus`: `DRAFT`, `PUBLISHED`, `ARCHIVED`
- `AcademicUnitType`: `THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`
- `CurriculumRequirementType`: `CORE`, `ELECTIVE`, `NON_CREDIT`

### 6.2 Entities (Conventions Matching `College.java`)
All 6 entities use `@Entity`, `@Table`, `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)`, `@Enumerated(EnumType.STRING)`, `@Version @Column(name = "version", nullable = false) private Long version = 0L;`, `@PrePersist`/`@PreUpdate` UTC `Instant` timestamps, scalar FK `Long` fields (no bidirectional collections, no cascades, no `orphanRemoval`), and explicit getters/setters (no Lombok `@Data`/`@EqualsAndHashCode`/`@ToString`):

1. **`Course` (`courses`):** `id`, `collegeId`, `code`, `name`, `degreeType`, `durationSemesters`, `status`, `version`, `createdAt`, `updatedAt`.
2. **`Curriculum` (`curricula`):** `id`, `collegeId`, `courseId`, `versionNumber`, `versionLabel`, `snapshotCourseCode`, `snapshotCourseName`, `snapshotDegreeType`, `durationSemesters`, `status`, `clonedFromCurriculumId`, `publishedAt`, `archivedAt`, `version`, `createdAt`, `updatedAt`.
3. **`Semester` (`semesters`):** `id`, `collegeId`, `curriculumId`, `semesterNumber`, `name`, `version`, `createdAt`, `updatedAt`.
4. **`ElectiveGroup` (`elective_groups`):** `id`, `collegeId`, `curriculumId`, `semesterId`, `code`, `name`, `minSelectCount`, `maxSelectCount`, `requiredCredits` (`BigDecimal`), `version`, `createdAt`, `updatedAt`.
5. **`Subject` (`subjects`):** `id`, `collegeId`, `code`, `name`, `defaultUnitType`, `status`, `version`, `createdAt`, `updatedAt`.
6. **`CurriculumSubject` (`curriculum_subjects`):** `id`, `collegeId`, `curriculumId`, `semesterId`, `subjectId`, `electiveGroupId`, `assignmentCode`, `snapshotSubjectCode`, `snapshotSubjectName`, **`effectiveCode` (`@Column(name = "effective_code", length = 32, insertable = false, updatable = false)`)**, `unitType`, `requirementType`, `credits` (`BigDecimal`), `maxMarks` (`BigDecimal`), `passingMarks` (`BigDecimal`), `displayOrder`, `version`, `createdAt`, `updatedAt`.

*Technical Note on Composite FKs in JPA:* Using scalar `Long` FK fields (`collegeId`, `courseId`, `curriculumId`, `semesterId`, `subjectId`, `electiveGroupId`) avoids Hibernate `@JoinColumns` / `@MapsId` composite-FK complexity while MySQL enforces every composite constraint in `V13`.

---

## 7. Repository Inventory & Locking Methods

**Package:** `com.acadlytic.modules.academic.repository` (`backend/src/main/java/com/acadlytic/modules/academic/repository/`)  
All tenant operations use `collegeId`-scoped queries (never unrestricted `findById` for authorization) and `@Lock(LockModeType.PESSIMISTIC_WRITE)` with `@QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})` matching `CollegeRepository`, preserving lock order **`Course -> Curriculum -> Subject`**:

1. **`CourseRepository` (`JpaRepository<Course, Long>, JpaSpecificationExecutor<Course>`):**
   - `Optional<Course> findByIdAndCollegeId(Long id, Long collegeId)`
   - `@Lock(PESSIMISTIC_WRITE) findByIdAndCollegeIdWithLock(Long id, Long collegeId)`
   - `boolean existsByCollegeIdAndCode(Long collegeId, String code)`
   - `boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id)`
   - `long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status)` *(for `Active Courses` dashboard summary)*
2. **`CurriculumRepository` (`JpaRepository<Curriculum, Long>`):**
   - `Optional<Curriculum> findByIdAndCollegeId(Long id, Long collegeId)`
   - `@Lock(PESSIMISTIC_WRITE) findByIdAndCollegeIdWithLock(Long id, Long collegeId)`
   - `List<Curriculum> findByCourseIdAndCollegeIdOrderByVersionNumberDesc(Long courseId, Long collegeId)`
   - `Optional<Integer> findMaxVersionNumberByCourseIdAndCollegeId(Long courseId, Long collegeId)`
   - `boolean existsByCourseIdAndCollegeId(Long courseId, Long collegeId)`
   - `boolean existsByClonedFromCurriculumIdAndCollegeId(Long sourceCurriculumId, Long collegeId)`
   - `long countByCollegeIdAndStatus(Long collegeId, CurriculumStatus status)`
3. **`SemesterRepository` (`JpaRepository<Semester, Long>`):**
   - `Optional<Semester> findByIdAndCollegeId(Long id, Long collegeId)`
   - `List<Semester> findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(Long curriculumId, Long collegeId)`
   - `boolean existsByCurriculumIdAndSemesterNumberAndIdNot(Long curriculumId, Integer semesterNumber, Long id)`
   - `long countByCurriculumId(Long curriculumId)`
   - `@Modifying deleteByCurriculumIdAndCollegeId(Long curriculumId, Long collegeId)` *(for controlled `DRAFT` deletion)*
4. **`ElectiveGroupRepository` (`JpaRepository<ElectiveGroup, Long>`):**
   - `Optional<ElectiveGroup> findByIdAndCollegeId(Long id, Long collegeId)`
   - `List<ElectiveGroup> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(Long curriculumId, Long collegeId)`
   - `List<ElectiveGroup> findBySemesterIdAndCollegeIdOrderByCodeAsc(Long semesterId, Long collegeId)`
   - `boolean existsBySemesterIdAndCodeAndIdNot(Long semesterId, String code, Long id)`
   - `boolean existsBySemesterId(Long semesterId)`
   - `@Modifying deleteByCurriculumIdAndCollegeId(Long curriculumId, Long collegeId)`
5. **`SubjectRepository` (`JpaRepository<Subject, Long>, JpaSpecificationExecutor<Subject>`):**
   - `Optional<Subject> findByIdAndCollegeId(Long id, Long collegeId)`
   - `@Lock(PESSIMISTIC_WRITE) findByIdAndCollegeIdWithLock(Long id, Long collegeId)`
   - `boolean existsByCollegeIdAndCode(Long collegeId, String code)`
   - `boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id)`
   - `long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status)`
6. **`CurriculumSubjectRepository` (`JpaRepository<CurriculumSubject, Long>`):**
   - `Optional<CurriculumSubject> findByIdAndCollegeId(Long id, Long collegeId)`
   - `List<CurriculumSubject> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(Long curriculumId, Long collegeId)`
   - `List<CurriculumSubject> findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(Long semesterId, Long collegeId)`
   - `List<CurriculumSubject> findByElectiveGroupIdAndCollegeIdOrderByDisplayOrderAscIdAsc(Long electiveGroupId, Long collegeId)`
   - `boolean existsBySubjectId(Long subjectId)`
   - `boolean existsBySemesterId(Long semesterId)`
   - `boolean existsByElectiveGroupId(Long electiveGroupId)`
   - `boolean existsBySemesterIdAndSubjectIdAndIdNot(Long semesterId, Long subjectId, Long id)`
   - `boolean existsBySemesterIdAndEffectiveCodeAndIdNot(Long semesterId, String effectiveCode, Long id)`
   - `@Modifying deleteByCurriculumIdAndCollegeId(Long curriculumId, Long collegeId)`

---

## 8. Audit Event Additions

Add to `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` (all `<= 40` chars, fully compatible with `V3` `audit_events.event_type VARCHAR(64)` which has no `CHECK` constraint):
- `ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_COURSE_DELETED`
- `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_UPDATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_CURRICULUM_DELETED`, `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`
- `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_SUBJECT_DELETED`

---

## 9. Fail-Closed Migration Safety Design (`IG-05-02`)

### 9.1 Two-Layer Startup Safeguard
1. **Base Flyway Target (`application.yml`):** Add `spring.flyway.target: ${FLYWAY_TARGET:12}` and `app.flyway.v13.cutover-authorized: ${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}` in `backend/src/main/resources/application.yml` (covering `dev`, `prod`, and default profiles). Remove profile-only reliance so neither `dev` nor `prod` can run `V13` implicitly.
2. **Executable Callback (`V13AcademicStructurePreflightCallback`):** Implements `org.flywaydb.core.api.callback.Callback` (`supports(Event.BEFORE_EACH_MIGRATE, ...)` for `version = "13"`). Fails closed with `FlywayException` unless `app.flyway.v13.cutover-authorized == true`. Additionally, if `app.flyway.v13.testcontainers-only=true` is set by tests, rejects any JDBC URL targeting `127.0.0.1:3306/acadlytic` or `localhost:3306/acadlytic`. Existing `V1`–`V12` migrations are unaffected.
3. **Hibernate `ddl-auto: validate` Behavior:** Because `application-dev.yml`, `application-prod.yml`, and `application-test.yml` all enforce `ddl-auto: validate`, once Module 5.1 entities exist while the shared DB remains at `V12`, normal startup against the `V12` shared DB will **intentionally fail schema validation** (`missing table [courses]`). We must **not** disable `ddl-auto: validate`; development verification runs against Testcontainers MySQL `8.0.36` until owner-authorized cutover.

### 9.2 Isolated Verification & Future Cutover Boundary
- **Testcontainers Config:** `V13AcademicStructureMigrationTest` uses `@DynamicPropertySource` to set `spring.flyway.target=latest`, `app.flyway.v13.cutover-authorized=true`, and `app.flyway.v13.testcontainers-only=true` against the ephemeral `MySQLContainer("mysql:8.0.36")` URL.
- **Future Shared DB Cutover:** Requires separate owner authorization, verified DB backup, restore rehearsal, and passing read-only preflight (preserving the recorded `V12` historical limitation). Post-cutover, update `FLYWAY_TARGET` default to `13` (or `latest` after `V13` is applied and verified).

---

## 10. File-by-File Change Inventory

| Action | File Path | Purpose |
|---|---|---|
| **Create** | `backend/src/main/resources/db/migration/V13__academic_structure_schema.sql` | 6 academic tables, composite FKs, generated `effective_code`, `UNIQUE`/`CHECK` constraints, indexes |
| **Create** | `backend/src/main/java/com/acadlytic/config/flyway/V13AcademicStructurePreflightCallback.java` | Fail-closed `BEFORE_EACH_MIGRATE` guard for `V13` |
| **Modify** | `backend/src/main/resources/application.yml` | Default `spring.flyway.target: ${FLYWAY_TARGET:12}` and `app.flyway.v13.cutover-authorized: ${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}` |
| **Create** | `backend/src/main/java/com/acadlytic/modules/academic/entity/*.java` (11 files) | 5 enums (`CourseDegreeType`, `AcademicRecordStatus`, `CurriculumStatus`, `AcademicUnitType`, `CurriculumRequirementType`) + 6 entities (`Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `Subject`, `CurriculumSubject`) |
| **Create** | `backend/src/main/java/com/acadlytic/modules/academic/repository/*.java` (6 files) | 6 tenant-scoped repositories with `PESSIMISTIC_WRITE` lock methods |
| **Modify** | `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Add 15 `ACADEMIC_*` enum constants |
| **Create** | `backend/src/test/java/com/acadlytic/modules/academic/V13AcademicStructureMigrationTest.java` | Isolated Testcontainers MySQL `8.0.36` migration, constraint, JPA & fail-closed safeguard tests |

---

## 11. Implementation Sequence

1. **Migration Safeguards First:** Update `application.yml` (`FLYWAY_TARGET:12`, `ACADLYTIC_V13_CUTOVER_AUTHORIZED:false`) and create `V13AcademicStructurePreflightCallback`.
2. **`V13` Schema:** Create `V13__academic_structure_schema.sql`.
3. **Enums & Entities:** Create the 5 enums and 6 JPA entities in dependency order.
4. **Repositories & Audit Enum:** Create the 6 repositories and append `AuditEventType` constants.
5. **Focused Isolated Verification:** Create and run `V13AcademicStructureMigrationTest` against Testcontainers MySQL `8.0.36`.

---

## 12. Focused Verification Plan

**Proposed Test Class:** `V13AcademicStructureMigrationTest` (Testcontainers `mysql:8.0.36`; **not executed** during planning; full regression & Phase 13 legacy tests remain deferred).  
**Focused Maven Command (for future execution):** `mvn test -Dtest=V13AcademicStructureMigrationTest`

Essential DB-enforceable vs. Module 5.2 boundary:
- **Tested in Module 5.1:** Fail-closed `V13` rejection without authorization; clean `V12 -> V13` migration in Testcontainers; 6 tables created; composite tenant-safe FK rejection (cross-college/cross-course/cross-curriculum); same-college/same-course `cloned_from_curriculum_id` FK & delete block; `effective_code` collision (explicit vs fallback) within same semester & allowed repeat across different semesters; `DECIMAL(4,2)` zero/fractional credits & `NON_CREDIT != 0` rejection; NULL-safe `chk_cs_marks` (all valid & invalid NULL/negative/exceeding combinations); `elective_groups` count/credit checks & `ELECTIVE` link check; `ON DELETE RESTRICT` blocking parent deletes; Hibernate `ddl-auto: validate` + JPA read-only `effectiveCode` + `@Version` increment.
- **Deferred to Module 5.2:** Publication completeness, cloning orchestration, elective subset-sum feasibility algorithm, and REST APIs.

---

## 13. Acceptance Criteria

**Planning Acceptance Criteria (Current Gate):**
- Six-table `V13` DDL, composite tenant-safe FKs, `effective_code`, `chk_cs_marks`, and course/subject historical snapshots are completely specified.
- Entities, enums, repositories, `AuditEventType` constants, and fail-closed `V13` safeguards are implementation-ready.
- No genuine architectural blocker remains.

*(Note: Implementation verification results will be recorded only after Module 5.1 code and `V13AcademicStructureMigrationTest` are implemented and executed.)*

---

## 14. Implementation Guardrail Traceability

- **`IG-05-01` (V10 Tenant Isolation):** Enforced via composite `college_id` FKs and `collegeId`-scoped repository methods.
- **`IG-05-02` (Fail-Closed `V13` Migration Safety):** Enforced via `FLYWAY_TARGET:12` + `V13AcademicStructurePreflightCallback` (`ACADLYTIC_V13_CUTOVER_AUTHORIZED:false`) + Testcontainers isolation.
- **`IG-05-03` (Historical Identity):** Enforced via `curricula` course snapshots (`snapshot_course_code`, `snapshot_course_name`, `snapshot_degree_type`, `duration_semesters`), `curriculum_subjects` subject snapshots, and `fk_curricula_cloned_from`.
- **`IG-05-04`–`IG-05-08` (Effective Code, Marks `CHECK`, Concurrency, Audit, Minimal Tests):** Enforced via `STORED` `effective_code` + `uq_cs_semester_effective_code`, 3-branch `chk_cs_marks`, `@Version` + `PESSIMISTIC_WRITE` (`3000ms`), `AuditEventType` additions, and focused `V13AcademicStructureMigrationTest`.

---

## 15. Material Blockers

- **None.** All architectural and business prerequisites are resolved.

MODULE 5.1 DETAILED IMPLEMENTATION PLAN v1.0 — READY FOR OWNER APPROVAL
