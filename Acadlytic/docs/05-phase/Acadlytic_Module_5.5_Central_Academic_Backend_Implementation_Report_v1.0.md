# Acadlytic — Module 5.5 Central Academic Backend Implementation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-06  
**Phase:** Phase 05 — Academic Structure Refinement  
**Module:** 5.5 — Central Academic Schema & Complete Backend Services  
**Approved Planning Baseline:** `docs/05-phase/Acadlytic_Phase_05_Central_Academic_Management_Refinement_Plan_v1.1.md`  
**Shared Database Safety:** Preserved (`127.0.0.1:3306/acadlytic` untouched at `V13`; `spring.flyway.target` default remains `${FLYWAY_TARGET:13}`).

---

## 1. Executive Summary

Module 5.5 has been implemented on the backend in accordance with `Acadlytic_Phase_05_Central_Academic_Management_Refinement_Plan_v1.1.md`, incorporating business decisions `BD-AR-01` through `BD-AR-04`, architectural guardrails `AR-G01` through `AR-G07`, and implementation guardrails `IG-AR-01` through `IG-AR-07`.

- **Flyway V14 Schema & Fail-Closed Preflight:** Added `V14__central_academic_catalog_and_adoption_schema.sql` and `V14CentralAcademicPreflightCallback.java`, verified on isolated Testcontainers `mysql:8.4.0` (`--lower-case-table-names=1`) for both `V13 -> V14` upgrade and fresh `V14` bootstrap.
- **Central Catalog & Affiliation Domain:** Implemented `UniversityMasterService`, `CentralAcademicCatalogService`, `AcademicDeviationService`, and `CourseAdoptionService` with deterministic locking, cross-university composite FK enforcement, atomic template materialization, and subject alias collision handling.
- **Course-First & Official Value Protection:** Retired direct blank course creation (`403 CENTRAL_COURSE_ADOPTION_REQUIRED`), enforced course-first subject creation (`409 COLLEGE_COURSE_ADOPTION_REQUIRED`), blocked blank curriculum creation on adopted courses (`409 CENTRAL_TEMPLATE_ADOPTION_REQUIRED`), enforced official value locks (`409 OFFICIAL_VALUE_LOCKED`) with one-time scoped deviations, and protected mandatory official requirements (`409 MANDATORY_OFFICIAL_REQUIREMENT`).
- **Focused Verification:** `V14CentralAcademicMigrationTest` (2/2 PASS on MySQL 8.4.0) and `CentralAcademicAndAdoptionIntegrationTest` (4/4 PASS on Testcontainers MySQL 8.0.36), plus clean `mvn.cmd -f backend/pom.xml package -DskipTests -o` build.

---

## 2. Database Migration V14 & Fail-Closed Preflight

### 2.1 Migration Script
- `backend/src/main/resources/db/migration/V14__central_academic_catalog_and_adoption_schema.sql`
  - **New tables:** `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`, `academic_deviation_authorizations`.
  - **Extended tables:**
    - `colleges`: `university_id`, `affiliation_reconciled_at`, `affiliation_reconciled_by`, `affiliation_request_note`.
    - `courses`: `central_course_id`, `source_university_id`, `adopted_at`.
    - `curricula`: `source_central_curriculum_id`, `source_scheme_label`, generated column `is_direct_adoption` (`CASE WHEN source_central_curriculum_id IS NOT NULL AND cloned_from_curriculum_id IS NULL THEN 1 ELSE NULL END`) with unique index `uq_curricula_direct_template_adoption (course_id, source_central_curriculum_id, is_direct_adoption)`.
    - `subjects`: `central_subject_id`, `official_subject_code`.
    - `curriculum_subjects`: `source_central_cs_id`, `official_subject_code`, `official_subject_name`, `official_credits`, `official_max_marks`, `official_passing_marks`, `is_mandatory_official`, `customization_origin`.
  - **Integrity Constraints:** Composite foreign keys (including `fk_ccurr_course_univ` on `(central_course_id, university_id)`) prevent cross-university mismatches at the database layer.

### 2.2 Fail-Closed Preflight & Configuration
- `backend/src/main/java/com/acadlytic/modules/academic/migration/V14CentralAcademicPreflightCallback.java`
  - Enforces `app.flyway.v14.cutover-authorized=true`, JDBC URL/schema validation, and `V13` baseline preconditions before `V14` DDL executes.
- `backend/src/main/resources/application.yml`
  - Preserves `spring.flyway.target: ${FLYWAY_TARGET:13}` and configures fail-closed `app.flyway.v14.*` defaults.
- `backend/src/test/java/com/acadlytic/support/AbstractMySqlIntegrationTest.java`
  - Enables `app.flyway.v14.*` properties for isolated Testcontainers integration tests only.

---

## 3. Domain Model, Enums, Repositories & Exception Handling

### 3.1 New Enums (`backend/src/main/java/com/acadlytic/modules/academic/entity/`)
- `UniversityType` (`STATE`, `CENTRAL`, `PRIVATE`, `DEEMED`, `AUTONOMOUS`)
- `CentralCourseOfferingScope` (`AFFILIATED_COLLEGE`, `CAMPUS_ONLY`, `AUTONOMOUS`, `ALL`)
- `CentralTemplateVerificationStatus`
- `CustomizationOrigin` (`OFFICIAL_ADOPTED`, `DEVIATION_AUTHORIZED`, `LOCAL_CUSTOM`)
- `DeviationTargetField` (`CREDITS`, `MAX_MARKS`, `PASSING_MARKS`, `REQUIREMENT_TYPE`, `MANDATORY_EXCLUSION`)
- `DeviationAuthorizationStatus` (`ACTIVE`, `CONSUMED`, `REVOKED`)

### 3.2 New & Extended Entities
- New: `University`, `CentralCourse`, `CentralSubject`, `CentralCurriculum`, `CentralSemester`, `CentralElectiveGroup`, `CentralCurriculumSubject`, `AcademicDeviationAuthorization`.
- Extended: `College`, `Course`, `Curriculum`, `Subject`, `CurriculumSubject`, and `AuditEventType` (22 new `CENTRAL_*`, `COLLEGE_UNIVERSITY_RECONCILED`, `ACADEMIC_COURSE_ADOPTED`, `ACADEMIC_TEMPLATE_ADOPTED`, and `ACADEMIC_DEVIATION_*` event types).

### 3.3 Repositories & Global Exception Translation
- New repositories: `UniversityRepository`, `CentralCourseRepository`, `CentralSubjectRepository`, `CentralCurriculumRepository`, `CentralSemesterRepository`, `CentralElectiveGroupRepository`, `CentralCurriculumSubjectRepository`, `AcademicDeviationAuthorizationRepository`.
- Extended repositories: `CourseRepository`, `CurriculumRepository`, `SubjectRepository`, `CurriculumSubjectRepository`.
- `GlobalExceptionHandler.java`: Added V14 unique/FK constraint translations.

---

## 4. Backend Services & Business Rules Implemented

- `UniversityMasterService.java`: Super-admin university CRUD, status updates, public active university listing for registration, and `reconcileCollegeUniversity` (blocked with `AFFILIATION_LOCKED_BY_ADOPTED_COURSES` once central courses are adopted).
- `CentralAcademicCatalogService.java`: Super-admin central course, subject, curriculum template, semester, elective group, subject assignment, verification (`VERIFIED_OFFICIAL`), publication (`PUBLISHED`), and archival (`ARCHIVED`) with `ElectiveFeasibilityValidator` checks.
- `CourseAdoptionService.java`:
  - `listAdoptableCentralCourses()`: Returns active central courses for the college's reconciled university with verified, published, and structurally complete templates.
  - `adoptCourse(...)` & `adoptTemplate(...)`: Atomic materialization using deterministic cross-domain lock ordering (`College -> University -> [Course ->] CentralCourse -> CentralCurriculum`), duplicate adoption prevention, and deterministic `subjects.code` alias generation when local code collisions occur while preserving `officialSubjectCode`.
- `AcademicDeviationService.java`: Super-admin one-time scoped deviation authorization (`authorizeDeviation`), curriculum listing (`listForCurriculum`), and atomic consumption (`tryConsumeAuthorization`).
- `AcademicCourseService.java`: Retired `createCourse` (`403 CENTRAL_COURSE_ADOPTION_REQUIRED`); locked official identity fields (`code`, `name`, `degreeType`, `durationSemesters`) on adopted courses (`409 CENTRAL_COURSE_IDENTITY_LOCKED`).
- `AcademicSubjectService.java`: Enforced course-first prerequisite on `createSubject` (`409 COLLEGE_COURSE_ADOPTION_REQUIRED`).
- `AcademicCurriculumService.java`: Blocked blank `createCurriculum` for centrally adopted courses (`409 CENTRAL_TEMPLATE_ADOPTION_REQUIRED`), locked duration on adopted curricula (`409 OFFICIAL_CURRICULUM_DURATION_LOCKED`), and updated `cloneCurriculum` to preserve provenance without copying `AcademicDeviationAuthorization` rows.
- `AcademicSemesterService.java` & `AcademicCurriculumConfigService.java`: Protected adopted semesters from deletion, prevented unauthorized modification of official credits/marks (`409 OFFICIAL_VALUE_LOCKED`) and mandatory official assignments (`409 MANDATORY_OFFICIAL_REQUIREMENT`), and consumed authorized one-time deviations with `CustomizationOrigin.DEVIATION_AUTHORIZED`.
- `RegisterCollegeRequest.java` & `CollegeRegistrationService.java`: Added backward-compatible optional `universityId` and `affiliationRequestNote` support validated against active universities.

---

## 5. REST API Controllers & Security Configuration

- `SuperAdminUniversityController.java`: `/api/v1/super-admin/universities/**` and `PATCH /api/v1/super-admin/colleges/{collegeId}/university` (`@PreAuthorize("hasRole('SUPER_ADMIN')")`).
- `PublicUniversityController.java`: `GET /api/v1/public/universities` (permitted in `SecurityConfig.java`).
- `SuperAdminCentralCatalogController.java`: `/api/v1/super-admin/central-catalog/**` and `/api/v1/super-admin/colleges/{collegeId}/curricula/{curriculumId}/deviations` (`@PreAuthorize("hasRole('SUPER_ADMIN')")`).
- `AcademicCentralAdoptionController.java`: `GET /api/v1/academic/central-catalog/courses`, `POST /api/v1/academic/courses/adopt`, `POST /api/v1/academic/courses/{courseId}/adopt-template` (`@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`).

---

## 6. Verification Results (Isolated Only)

| Check | Command | Scope & Environment | Result |
| --- | --- | --- | --- |
| V14 Migration & Constraints | `mvn.cmd -f backend/pom.xml test "-Dtest=V14CentralAcademicMigrationTest,CentralAcademicAndAdoptionIntegrationTest" -o` | `V14CentralAcademicMigrationTest` on Testcontainers `mysql:8.4.0` (`--lower-case-table-names=1`) | **2/2 PASS** (`v13ToV14UpgradeAndDbConstraintsWorkOnMysql84LowerCaseTableNames`, `freshV14MigrationSucceedsOnMysql84`) |
| Central Catalog, Adoption, Concurrency & Deviations | Same command above | `CentralAcademicAndAdoptionIntegrationTest` on Testcontainers `mysql:8.0.36` | **4/4 PASS** (`universityMasterReconciliationAndRegistrationCompatibility`, `centralCatalogDiscoveryAtomicAdoptionSubjectAliasAndTemplateAdoption`, `concurrentDuplicateAdoptionAllowsExactlyOneWinner`, `courseFirstWorkflowRetiredBlankEndpointsAndControlledDeviations`) |
| Production Packaging | `mvn.cmd -f backend/pom.xml package -DskipTests -o` | Full backend compilation & Spring Boot JAR repackage | **BUILD SUCCESS** (`acadlytic-backend-0.0.1-SNAPSHOT.jar`) |

> [!NOTE]
> Earlier run of `CollegeRegistrationServiceUnitTest` (`successfulRegistration`) showed a pre-existing unit-test expectation mismatch (`COLLEGE_ADMIN` vs `COLLEGE_OWNER` in `CollegeRegistrationService`, unrelated to Module 5.5). Public registration compatibility with and without `universityId` was verified end-to-end in `CentralAcademicAndAdoptionIntegrationTest`. Shared database `127.0.0.1:3306/acadlytic` was not modified.
