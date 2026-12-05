# Acadlytic — Module 5.1 Detailed Implementation Plan v1.1

**Document ID:** `Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.1.md`  
**Date:** `2026-12-05`  
**Supersedes:** `Acadlytic_Module_5.1_Detailed_Implementation_Plan_v1.0.md`  
**Phase / Module:** Phase 05 — Module 5.1: Academic Structure Schema & Entity Foundation  
**Implementation Status:** `NOT_STARTED`  
**Current Database Baseline:** `V12` (`127.0.0.1:3306/acadlytic` — shared DB cutover NOT AUTHORIZED)  
**Classification:** Consolidated technical planning correction only (no source code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This consolidated `v1.1` plan resolves all four technical review findings (`COR-5.1-01` through `COR-5.1-04`) and refines guardrail traceability for **Module 5.1 — Academic Structure Schema & Entity Foundation**, while preserving the accepted six-table `V13` schema, historical Course/Subject snapshots, scalar-FK entity architecture, five domain enums, `AuditEventType` additions, and Module 5.1 boundaries.

### Correction Traceability Table (`COR-5.1-01` – `COR-5.1-04`)

| Correction ID | Finding Resolved | Key `v1.1` Resolution | Target Sections |
|---|---|---|---|
| **`COR-5.1-01`** | Invalid derived query names (`findByIdAndCollegeIdWithLock`, `findMaxVersionNumber...`), missing `collegeId` on dependency queries, and bulk delete semantics | Replaced with explicit JPQL `@Query` + `@Lock(PESSIMISTIC_WRITE)` + `3000ms` timeout, `COALESCE(MAX(c.versionNumber), 0)` JPQL returning `int`, `collegeId` predicates on all dependency/uniqueness queries, and `@Modifying(clearAutomatically = true, flushAutomatically = true)` bulk JPQL deletes | §7 |
| **`COR-5.1-02`** | Target verification relied only on rejecting known shared URLs | Added **positive target-verification** in `V13AcademicStructurePreflightCallback`: requires `cutoverAuthorized=true` AND exact match of actual JDBC URL (`Connection.getMetaData().getURL()`) + `SELECT DATABASE()` against `authorizedJdbcUrl` & `authorizedSchema` (defaulting blank/false across all profiles) | §9.1 |
| **`COR-5.1-03`** | Base `FLYWAY_TARGET:12` would break existing `AbstractMySqlIntegrationTest` contexts with `ddl-auto: validate` | Updated `AbstractMySqlIntegrationTest.@DynamicPropertySource` to bind `spring.flyway.target=latest` + positive `V13` authorization specifically to the provisioned Testcontainer (`MYSQL.getJdbcUrl()`, `MYSQL.getDatabaseName()`), keeping `application.yml` at `12`/`false`, preserving historical migration tests, and keeping `ddl-auto: validate` enabled | §9.2, §10 |
| **`COR-5.1-04`** | Incomplete `effectiveCode` post-insert/update visibility and entity mapping precision | Added `@org.hibernate.annotations.Generated` (or `flush` + `refresh`/reload) for `effectiveCode`, explicit precision/scale/length/nullability across all 6 entities, and expanded `V13AcademicStructureMigrationTest` + `AcadlyticApplicationTests` context verification | §6.2, §12 |

---

## 2. Approved Baseline & Scope

- **Authoritative Baselines:** [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md) (`BD-05-01`–`BD-05-08`, `IG-05-01`–`IG-05-08`).
- **In Scope (Module 5.1):** `V13` SQL DDL, `V13AcademicStructurePreflightCallback`, Flyway safeguard config in `application.yml`, `AbstractMySqlIntegrationTest` Testcontainers target binding, 6 JPA entities, 5 domain enums, 6 Spring Data JPA repositories, `AuditEventType` additions, and focused Testcontainers MySQL `8.0.36` verification.
- **Out of Scope (Deferred to Module 5.2+):** Business services, DTOs, REST controllers, publication/cloning/subset-sum logic, frontend UI, and shared DB cutover.

---

## 3. Exact Proposed V13 SQL DDL

**Target File:** `backend/src/main/resources/db/migration/V13__academic_structure_schema.sql`  
**Dependency Creation Order:** `courses` -> `curricula` -> `semesters` -> `subjects` -> `elective_groups` -> `curriculum_subjects`  
*(Applied `V1`–`V12` migrations remain strictly untouched; the accepted `v1.0` six-table SQL DDL is preserved unchanged.)*

```sql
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

- **Composite Tenant-Safe FKs:** Every parent-child link includes `college_id` (and `curriculum_id`/`semester_id`), preventing cross-tenant or cross-curriculum mismatches at the database layer.
- **`ON DELETE RESTRICT`:** Prohibits physical deletion of referenced `Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `Subject`, or clone-source `Curriculum` rows.
- **Effective Code:** `STORED` generated `effective_code = COALESCE(assignment_code, snapshot_subject_code)` with `uq_cs_semester_effective_code UNIQUE (semester_id, effective_code)` prevents explicit/fallback collisions within a semester while allowing repeated codes across semesters. Future Phases 07–09 matching uses `(curriculum_id, semester_id, effective_code)`.
- **Credits & Marks:** `DECIMAL(4,2)` (`BigDecimal`), `NON_CREDIT` constrained to `0.00`, and 3-branch NULL-safe `chk_cs_marks`.

---

## 5. Historical Identity Storage Strategy (`IG-05-03`)

- `curricula` stores `snapshot_course_code`, `snapshot_course_name`, `snapshot_degree_type`, and `duration_semesters`.
- `curriculum_subjects` stores `snapshot_subject_code` and `snapshot_subject_name`.
- `fk_curricula_cloned_from` enforces same-college, same-course lineage and blocks deleting a referenced source curriculum.
- Module 5.2 will capture snapshots on `DRAFT` creation/assignment, preserve source snapshots verbatim on `clone`, and freeze all snapshots on `PUBLISHED`/`ARCHIVED` curricula.

---

## 6. JPA Entities & Enums

**Package:** `com.acadlytic.modules.academic.entity`

### 6.1 Enums
- `CourseDegreeType`: `UG`, `PG`, `DIPLOMA`, `CERTIFICATE`
- `AcademicRecordStatus`: `ACTIVE`, `INACTIVE`
- `CurriculumStatus`: `DRAFT`, `PUBLISHED`, `ARCHIVED`
- `AcademicUnitType`: `THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`
- `CurriculumRequirementType`: `CORE`, `ELECTIVE`, `NON_CREDIT`

### 6.2 Entities & Exact Column Mappings (`COR-5.1-04`)
All 6 entities follow `College.java` conventions (`@Entity`, `@Table`, `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)`, `@Enumerated(EnumType.STRING)`, `@Version @Column(name = "version", nullable = false) private Long version = 0L`, `@PrePersist`/`@PreUpdate` UTC `Instant`, scalar `Long` FKs, no Lombok `@Data`/`@EqualsAndHashCode`/`@ToString`):

1. **`Course` (`courses`):** `collegeId` (`nullable=false`), `code` (`length=32, nullable=false`), `name` (`length=200, nullable=false`), `degreeType` (`length=30, nullable=false`), `durationSemesters` (`nullable=false`), `status` (`length=20, nullable=false`).
2. **`Curriculum` (`curricula`):** `collegeId` (`nullable=false`), `courseId` (`nullable=false`), `versionNumber` (`nullable=false`), `versionLabel` (`length=64, nullable=false`), `snapshotCourseCode` (`length=32, nullable=false`), `snapshotCourseName` (`length=200, nullable=false`), `snapshotDegreeType` (`length=30, nullable=false`), `durationSemesters` (`nullable=false`), `status` (`length=20, nullable=false`), `clonedFromCurriculumId` (`nullable=true`), `publishedAt` (`nullable=true`), `archivedAt` (`nullable=true`).
3. **`Semester` (`semesters`):** `collegeId` (`nullable=false`), `curriculumId` (`nullable=false`), `semesterNumber` (`nullable=false`), `name` (`length=100, nullable=false`).
4. **`ElectiveGroup` (`elective_groups`):** `collegeId` (`nullable=false`), `curriculumId` (`nullable=false`), `semesterId` (`nullable=false`), `code` (`length=32, nullable=false`), `name` (`length=120, nullable=false`), `minSelectCount` (`nullable=false`), `maxSelectCount` (`nullable=false`), `requiredCredits` (`precision=5, scale=2, nullable=false`).
5. **`Subject` (`subjects`):** `collegeId` (`nullable=false`), `code` (`length=32, nullable=false`), `name` (`length=200, nullable=false`), `defaultUnitType` (`length=20, nullable=false`), `status` (`length=20, nullable=false`).
6. **`CurriculumSubject` (`curriculum_subjects`):** `collegeId` (`nullable=false`), `curriculumId` (`nullable=false`), `semesterId` (`nullable=false`), `subjectId` (`nullable=false`), `electiveGroupId` (`nullable=true`), `assignmentCode` (`length=32, nullable=true`), `snapshotSubjectCode` (`length=32, nullable=false`), `snapshotSubjectName` (`length=200, nullable=false`), `unitType` (`length=20, nullable=false`), `requirementType` (`length=20, nullable=false`), `credits` (`precision=4, scale=2, nullable=false`), `maxMarks` (`precision=6, scale=2, nullable=true`), `passingMarks` (`precision=6, scale=2, nullable=true`), `displayOrder` (`nullable=false`), plus:
   - **`effectiveCode`:**
     ```java
     @org.hibernate.annotations.Generated(event = {EventType.INSERT, EventType.UPDATE})
     @Column(name = "effective_code", nullable = false, length = 32, insertable = false, updatable = false)
     private String effectiveCode;
     ```
     Using Hibernate 6 `@Generated(event = {EventType.INSERT, EventType.UPDATE})` together with `insertable = false, updatable = false` prevents JPA writes to the generated column and automatically refreshes `effectiveCode` from MySQL after `saveAndFlush` (or `EntityManager.flush()`/`refresh()`).

---

## 7. Repository Inventory & Locking Methods (`COR-5.1-01`)

**Package:** `com.acadlytic.modules.academic.repository`  
All queries are `collegeId`-scoped and preserve lock order **`Course -> Curriculum -> Subject`** (3000ms lock timeout matching `CollegeRepository`):

1. **`CourseRepository` (`JpaRepository<Course, Long>, JpaSpecificationExecutor<Course>`):**
   - `Optional<Course> findByIdAndCollegeId(Long id, Long collegeId);`
   - `@Lock(LockModeType.PESSIMISTIC_WRITE) @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")}) @Query("SELECT c FROM Course c WHERE c.id = :id AND c.collegeId = :collegeId") Optional<Course> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);`
   - `boolean existsByCollegeIdAndCode(Long collegeId, String code);`
   - `boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id);`
   - `long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status);`

2. **`CurriculumRepository` (`JpaRepository<Curriculum, Long>`):**
   - `Optional<Curriculum> findByIdAndCollegeId(Long id, Long collegeId);`
   - `@Lock(LockModeType.PESSIMISTIC_WRITE) @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")}) @Query("SELECT c FROM Curriculum c WHERE c.id = :id AND c.collegeId = :collegeId") Optional<Curriculum> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);`
   - `List<Curriculum> findByCourseIdAndCollegeIdOrderByVersionNumberDesc(Long courseId, Long collegeId);`
   - `@Query("SELECT COALESCE(MAX(c.versionNumber), 0) FROM Curriculum c WHERE c.courseId = :courseId AND c.collegeId = :collegeId") int findMaxVersionNumberByCourseIdAndCollegeId(@Param("courseId") Long courseId, @Param("collegeId") Long collegeId);` *(Returns `0` when no curricula exist so Module 5.2 allocates `max + 1 = 1`.)*
   - `boolean existsByCourseIdAndCollegeId(Long courseId, Long collegeId);`
   - `boolean existsByClonedFromCurriculumIdAndCollegeId(Long sourceCurriculumId, Long collegeId);`
   - `long countByCollegeIdAndStatus(Long collegeId, CurriculumStatus status);`

3. **`SemesterRepository` (`JpaRepository<Semester, Long>`):**
   - `Optional<Semester> findByIdAndCollegeId(Long id, Long collegeId);`
   - `List<Semester> findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(Long curriculumId, Long collegeId);`
   - `boolean existsByCurriculumIdAndSemesterNumberAndCollegeId(Long curriculumId, Integer semesterNumber, Long collegeId);`
   - `boolean existsByCurriculumIdAndSemesterNumberAndCollegeIdAndIdNot(Long curriculumId, Integer semesterNumber, Long collegeId, Long id);`
   - `long countByCurriculumIdAndCollegeId(Long curriculumId, Long collegeId);`
   - `@Modifying(clearAutomatically = true, flushAutomatically = true) @Query("DELETE FROM Semester s WHERE s.curriculumId = :curriculumId AND s.collegeId = :collegeId") void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);`

4. **`ElectiveGroupRepository` (`JpaRepository<ElectiveGroup, Long>`):**
   - `Optional<ElectiveGroup> findByIdAndCollegeId(Long id, Long collegeId);`
   - `List<ElectiveGroup> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(Long curriculumId, Long collegeId);`
   - `List<ElectiveGroup> findBySemesterIdAndCollegeIdOrderByCodeAsc(Long semesterId, Long collegeId);`
   - `boolean existsBySemesterIdAndCodeAndCollegeId(Long semesterId, String code, Long collegeId);`
   - `boolean existsBySemesterIdAndCodeAndCollegeIdAndIdNot(Long semesterId, String code, Long collegeId, Long id);`
   - `boolean existsBySemesterIdAndCollegeId(Long semesterId, Long collegeId);`
   - `@Modifying(clearAutomatically = true, flushAutomatically = true) @Query("DELETE FROM ElectiveGroup eg WHERE eg.curriculumId = :curriculumId AND eg.collegeId = :collegeId") void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);`

5. **`SubjectRepository` (`JpaRepository<Subject, Long>, JpaSpecificationExecutor<Subject>`):**
   - `Optional<Subject> findByIdAndCollegeId(Long id, Long collegeId);`
   - `@Lock(LockModeType.PESSIMISTIC_WRITE) @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")}) @Query("SELECT s FROM Subject s WHERE s.id = :id AND s.collegeId = :collegeId") Optional<Subject> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);`
   - `boolean existsByCollegeIdAndCode(Long collegeId, String code);`
   - `boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id);`
   - `long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status);`

6. **`CurriculumSubjectRepository` (`JpaRepository<CurriculumSubject, Long>`):**
   - `Optional<CurriculumSubject> findByIdAndCollegeId(Long id, Long collegeId);`
   - `List<CurriculumSubject> findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(Long curriculumId, Long collegeId);`
   - `List<CurriculumSubject> findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(Long semesterId, Long collegeId);`
   - `List<CurriculumSubject> findByElectiveGroupIdAndCollegeIdOrderByDisplayOrderAscIdAsc(Long electiveGroupId, Long collegeId);`
   - `boolean existsBySubjectIdAndCollegeId(Long subjectId, Long collegeId);`
   - `boolean existsBySemesterIdAndCollegeId(Long semesterId, Long collegeId);`
   - `boolean existsByElectiveGroupIdAndCollegeId(Long electiveGroupId, Long collegeId);`
   - `boolean existsBySemesterIdAndSubjectIdAndCollegeId(Long semesterId, Long subjectId, Long collegeId);`
   - `boolean existsBySemesterIdAndSubjectIdAndCollegeIdAndIdNot(Long semesterId, Long subjectId, Long collegeId, Long id);`
   - `boolean existsBySemesterIdAndEffectiveCodeAndCollegeId(Long semesterId, String effectiveCode, Long collegeId);`
   - `boolean existsBySemesterIdAndEffectiveCodeAndCollegeIdAndIdNot(Long semesterId, String effectiveCode, Long collegeId, Long id);`
   - `@Modifying(clearAutomatically = true, flushAutomatically = true) @Query("DELETE FROM CurriculumSubject cs WHERE cs.curriculumId = :curriculumId AND cs.collegeId = :collegeId") void deleteAllByCurriculumIdAndCollegeId(@Param("curriculumId") Long curriculumId, @Param("collegeId") Long collegeId);`

*Bulk Delete Contract for Module 5.2:* `@Modifying(clearAutomatically = true, flushAutomatically = true)` bulk JPQL deletes must execute inside `@Transactional` in strict reverse dependency order (`CurriculumSubject -> ElectiveGroup -> Semester -> Curriculum`) so `ON DELETE RESTRICT` is satisfied and the persistence context cannot retain stale child entities.

---

## 8. Audit Event Additions

Add 15 constants to `AuditEventType.java` (all `<= 40` chars, compatible with `V3` `audit_events.event_type VARCHAR(64)`):
`ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_COURSE_DELETED`, `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_UPDATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_CURRICULUM_DELETED`, `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`, `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_SUBJECT_DELETED`.

---

## 9. Fail-Closed Migration Safety & Test-Infrastructure Compatibility (`COR-5.1-02`, `COR-5.1-03`)

### 9.1 Two-Layer Startup Safeguard with Positive Target Verification
1. **Base Flyway Target (`application.yml`):** Set `spring.flyway.target: ${FLYWAY_TARGET:12}` and `app.flyway.v13`:
   - `cutover-authorized: ${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}`
   - `authorized-jdbc-url: ${ACADLYTIC_V13_AUTHORIZED_JDBC_URL:}`
   - `authorized-schema: ${ACADLYTIC_V13_AUTHORIZED_SCHEMA:}`
   Because these live in base `application.yml`, protection applies across `dev`, `prod`, and default profiles.
2. **Executable Callback (`V13AcademicStructurePreflightCallback` in `com.acadlytic.modules.academic.migration`):**
   - `@Component` implementing `org.flywaydb.core.api.callback.Callback` (Flyway `10.10.0`, Spring Boot `3.3.4`), matching `V6`–`V12` callback conventions.
   - `supports(...)`: `Event.BEFORE_EACH_MIGRATE` where `info != null && info.getVersion() != null && "13".equals(info.getVersion().getVersion())`. `canHandleInTransaction(...)` returns `true`.
   - `handle(...)` fails closed with `FlywayException` unless **all** pass before any V13 DDL runs:
     1. `cutoverAuthorized == true`.
     2. `authorizedJdbcUrl` and `authorizedSchema` are both non-blank.
     3. **Positive Connection Identity Match:** Normalize `context.getConnection().getMetaData().getURL()` (strip `?query` params) and verify exact equality with normalized `authorizedJdbcUrl`; query `SELECT DATABASE()` and verify exact equality with `authorizedSchema`.
     4. **Schema Preflight:** Confirm `college_correction_explanations` (V12) exists and none of the 6 V13 tables exist in `information_schema.tables`.
   - `V1`–`V12` migrations are untouched and unaffected.
   - **Hibernate `ddl-auto: validate`:** Remains enabled everywhere (`dev`, `prod`, `test`). Until owner-authorized `V13` cutover, normal startup against the `V12` shared DB intentionally fails schema validation (`missing table [courses]`) rather than silently migrating or disabling validation.

### 9.2 Existing Integration-Test Infrastructure Compatibility (`COR-5.1-03`)
- **`AbstractMySqlIntegrationTest.@DynamicPropertySource`:** Sets `spring.flyway.target=latest`, `app.flyway.v13.cutover-authorized=true`, `app.flyway.v13.authorized-jdbc-url` = container/test-DB JDBC URL (`MYSQL.getJdbcUrl()` or `127.0.0.1:3306/acadlytic_test`), and `app.flyway.v13.authorized-schema` = `acadlytic_test`.
- **`application-test.yml` remains safe:** Does **not** globally enable `V13` authorization, so `V13` test authorization is bound strictly to `AbstractMySqlIntegrationTest`'s isolated target.
- **Historical migration tests (`V6`, `V7`, `V10`, `V11`):** Preserve their programmatic `Flyway.configure().target("5"/"6"/"7"/"9"/"10"/"11")` setups unchanged.
- **Future Shared DB Cutover:** Requires separate owner authorization, verified backup, restore rehearsal, passing preflight, and explicit `FLYWAY_TARGET=13` + matching `ACADLYTIC_V13_*` target parameters (preserving the `V12` historical limitation).

---

## 10. File-by-File Change Inventory

| Action | File Path | Purpose |
|---|---|---|
| **Create** | `backend/src/main/resources/db/migration/V13__academic_structure_schema.sql` | 6 academic tables, composite FKs, `effective_code`, `UNIQUE`/`CHECK` constraints |
| **Create** | `backend/src/main/java/com/acadlytic/modules/academic/migration/V13AcademicStructurePreflightCallback.java` | Fail-closed `BEFORE_EACH_MIGRATE` guard with positive URL + schema match |
| **Modify** | `backend/src/main/resources/application.yml` | Base `spring.flyway.target: ${FLYWAY_TARGET:12}` and `app.flyway.v13.*` defaulting closed |
| **Modify** | `backend/src/test/java/com/acadlytic/support/AbstractMySqlIntegrationTest.java` | Bind `spring.flyway.target=latest` + Testcontainer-scoped `app.flyway.v13.*` in `@DynamicPropertySource` |
| **Create** | `backend/src/main/java/com/acadlytic/modules/academic/entity/*.java` (11 files) | 5 enums + 6 JPA entities (`@Version`, UTC timestamps, `@Generated` `effectiveCode`) |
| **Create** | `backend/src/main/java/com/acadlytic/modules/academic/repository/*.java` (6 files) | 6 tenant-scoped repositories with `@Lock(PESSIMISTIC_WRITE)` & bulk `@Modifying` deletes |
| **Modify** | `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Add 15 `ACADEMIC_*` enum constants |
| **Create** | `backend/src/test/java/com/acadlytic/modules/academic/V13AcademicStructureMigrationTest.java` | Focused Testcontainers MySQL `8.0.36` migration, constraint, JPA & safeguard tests |

---

## 11. Implementation Sequence

1. Update `application.yml` (`FLYWAY_TARGET:12`, `app.flyway.v13.*` closed) and create `V13AcademicStructurePreflightCallback`.
2. Create `V13__academic_structure_schema.sql`.
3. Create the 5 enums and 6 JPA entities.
4. Create the 6 repositories and add `AuditEventType` constants.
5. Update `AbstractMySqlIntegrationTest.@DynamicPropertySource` for isolated `V13` target binding.
6. Create `V13AcademicStructureMigrationTest` and run focused verification (`V13AcademicStructureMigrationTest,AcadlyticApplicationTests`).

---

## 12. Focused Verification Plan (`COR-5.1-04`)

**Proposed Focused Test Command (for future execution; not run now):**  
`mvn test -Dtest=V13AcademicStructureMigrationTest,AcadlyticApplicationTests`

- **`V13AcademicStructureMigrationTest` (Testcontainers MySQL `8.0.36`):**
  1. Fail-closed `V13` rejection when `cutoverAuthorized=false` or `authorizedJdbcUrl`/`authorizedSchema` is missing or points to an unintended DB target.
  2. Clean `V12 -> V13` migration on an ephemeral DB creating all 6 tables while preserving `V1`–`V12`.
  3. Composite tenant-safe FK rejection (cross-college/cross-course/cross-curriculum) and same-college/same-course `cloned_from_curriculum_id` FK & delete block.
  4. Generated `effectiveCode` populated after `saveAndFlush` on insert and update; explicit vs. fallback collision rejected in same semester; repeated codes allowed across different semesters.
  5. `DECIMAL(4,2)` zero/fractional credits, `NON_CREDIT != 0` rejection, NULL-safe `chk_cs_marks`, `elective_groups` count/credit checks, and `ON DELETE RESTRICT` parent delete rejection.
  6. JPA `@Version` increment on update (`OptimisticLockException` / version bump) and repository query initialization.
- **`AcadlyticApplicationTests`:** Essential existing Spring Boot application-context & `ddl-auto: validate` regression check.
- *Full regression & 59 legacy frontend tests remain deferred to Phase 13.*

---

## 13. Acceptance Criteria

**Planning Acceptance Criteria (Current Gate):**
- All 6 repository interfaces use valid Spring Data JPA `@Query` / `@Lock` / `@Modifying` declarations with `collegeId` scoping.
- `V13AcademicStructurePreflightCallback` and `AbstractMySqlIntegrationTest` enforce positive target binding without disabling `ddl-auto: validate` or affecting `V1`–`V12`.
- Entity precision/scale/nullability and `@Generated` `effectiveCode` mappings are complete.

---

## 14. Implementation Guardrail Traceability (`IG-05-01` – `IG-05-08`)

| Guardrail | Enforced in Module 5.1 | Foundation Provided for Module 5.2 | Deferred to Module 5.2+ |
|---|---|---|---|
| **`IG-05-01` (V10 Tenant Isolation)** | Composite `college_id` FKs & `collegeId`-scoped repository methods | Tenant-locked `Course`/`Curriculum`/`Subject` lookups | `CollegeAccessGuard` service & `@PreAuthorize` enforcement |
| **`IG-05-02` (Migration Safety)** | `FLYWAY_TARGET:12` + `V13AcademicStructurePreflightCallback` positive URL/schema check + Testcontainers binding | Safe `V13` schema for service development | Shared DB cutover (owner auth + backup + restore rehearsal) |
| **`IG-05-03` (Historical Identity)** | `curricula` course snapshots + `curriculum_subjects` subject snapshots + `fk_curricula_cloned_from` | Snapshot columns & clone-lineage FK ready | Snapshot capture/freeze/clone orchestration in Module 5.2 |
| **`IG-05-04` (Effective Code Identity)** | `STORED` `effective_code` + `uq_cs_semester_effective_code` + `@Generated` read-only JPA field | `existsBySemesterIdAndEffectiveCodeAndCollegeId*` checks | Service-level code normalization & Phase 07–09 matching |
| **`IG-05-05` (Credits, Marks & Electives)** | `DECIMAL(4,2)`/`DECIMAL(6,2)`, `NON_CREDIT=0`, 3-branch `chk_cs_marks`, `elective_groups` schema | `ElectiveGroupRepository` & `CurriculumSubjectRepository` queries | Subset-sum elective feasibility & credit totals in Module 5.2 |
| **`IG-05-06` (Concurrency & Lifecycle)** | `@Version` on all 6 entities, `PESSIMISTIC_WRITE` (`3000ms`), `ON DELETE RESTRICT`, bulk `@Modifying` deletes | Repository locks in `Course -> Curriculum -> Subject` order | 5-step aggregate protocol, `409` mapping & `DRAFT` delete orchestration |
| **`IG-05-07` (Audit Compatibility)** | 15 `ACADEMIC_*` `AuditEventType` constants (`<= 40` chars, `V3`-compatible) | Enum constants ready | Transactional `AuditEventService.record(...)` calls in Module 5.2 |
| **`IG-05-08` (Minimal Verification)** | Focused `V13AcademicStructureMigrationTest` + `AcadlyticApplicationTests` plan | Isolated Testcontainers MySQL `8.0.36` foundation | Integrated verification (5.4) & full regression / 59 tests (Phase 13) |

---

## 15. Material Blockers

- **None.** All technical findings (`COR-5.1-01` through `COR-5.1-04`) are resolved within approved scope.

MODULE 5.1 FINAL CONSOLIDATED PLAN v1.1 — READY FOR IMPLEMENTATION APPROVAL
