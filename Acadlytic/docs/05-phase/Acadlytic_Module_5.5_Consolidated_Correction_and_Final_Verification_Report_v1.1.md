# Acadlytic — Module 5.5 Consolidated Correction & Final Verification Report v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-06  
**Phase:** Phase 05 — Academic Structure Refinement  
**Module:** 5.5 — Central Academic Schema & Complete Backend Services  
**Approved Baseline:** `docs/05-phase/Acadlytic_Phase_05_Central_Academic_Management_Refinement_Plan_v1.1.md` (`BD-AR-01`–`04`, `AR-G01`–`07`, `IG-AR-01`–`07`)  
**Implementation Baseline:** `docs/05-phase/Acadlytic_Module_5.5_Central_Academic_Backend_Implementation_Report_v1.0.md` (preserved unchanged)  
**Final Status:** `MODULE 5.5 CONSOLIDATED CORRECTION & FINAL VERIFICATION COMPLETE — READY FOR OWNER APPROVAL`

---

## 1. CF-01 through CF-07 Resolution Matrix

| Item | Area | Classification | Resolution Summary |
| --- | --- | --- | --- |
| **CF-01** | Course Directory & Curriculum Readiness | Genuine Defect Fixed | Updated `CourseAdoptionService.listAdoptableCentralCourses(search, degreeType, courseFamily)` and `AcademicCentralAdoptionController` so active central courses for the college's university and `AFFILIATED_COLLEGE`/`ALL` offering scopes remain discoverable even when `curriculumReady=false` (`publishedTemplates=[]`), while excluding `CAMPUS_ONLY` and cross-university records and supporting `search`, `degreeType`, and `courseFamily` filters. Enforced `offeringScope.isCollegeAdoptable()` in both `adoptCourse` and `adoptTemplate`. |
| **CF-02** | Genuine Adoption Rollback Verification | Evidence Added (Verified) | Added `genuineLateStageAdoptionRollbackLeavesZeroOrphanRecords` in `CentralAcademicAndAdoptionIntegrationTest`, injecting a late-stage failure at `AuditEventService.record` after `Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `Subject`, and `CurriculumSubject` flush, confirming zero orphan records and intact pre-existing local subjects. |
| **CF-03** | Concurrent Central Lifecycle Protection | Genuine Defect Fixed + Verified | Aligned `CentralAcademicCatalogService` (`updateCentralCourseStatus`, `publishCentralCurriculum`, `archiveCentralCurriculum`) to the canonical lock order `College -> University -> [Local Course ->] CentralCourse -> CentralCurriculum`, eliminating lock-inversion risk against `CourseAdoptionService`. Verified concurrent central course deactivation vs. adoption in `CentralAcademicAndAdoptionIntegrationTest`. |
| **CF-04** | Mandatory Requirement & Deviation Scope | Genuine Defect Fixed | Removed `REQUIREMENT_TYPE` and `MANDATORY_EXCLUSION` from `DeviationTargetField` and `AcademicDeviationService`; removed deviation bypasses from `AcademicCurriculumConfigService.removeAssignment` and `updateAssignment` (`requirementType` changes on `isMandatoryOfficial=true` are unconditionally blocked with `409 MANDATORY_OFFICIAL_REQUIREMENT`). Required `curriculumSubjectId` and `sourceCentralCsId != null` in `authorizeDeviation`. |
| **CF-05** | Clone & Historical Deviation Integrity | Genuine Defect Fixed + Verified | Updated `AcademicCurriculumService.cloneCurriculum` to reset deviated `credits`/`maxMarks`/`passingMarks` on `sourceCentralCsId != null` back to `official*` values with `CustomizationOrigin.OFFICIAL_ADOPTED` and zero copied deviation authorizations. Updated `AcademicCurriculumService.validateForPublication` to reject unsupported deviations (`409 UNSUPPORTED_OFFICIAL_DEVIATION`) unless backed by `DEVIATION_AUTHORIZED` and a `CONSUMED` authorization row. Locked `code` mutation on adopted `Subject`s in `AcademicSubjectService.updateSubject`. |
| **CF-06** | Registration & Affiliation Compatibility | Stale Unit Test Fixed + Verified | Updated stale assertions in `CollegeRegistrationServiceUnitTest.successfulRegistration` from `Role.COLLEGE_ADMIN` to the V10 `Role.COLLEGE_OWNER` role (production ownership architecture preserved). Verified structured `universityId` intake, legacy `null` compatibility, `SUPER_ADMIN` reconciliation, and post-adoption lock (`AFFILIATION_LOCKED_BY_ADOPTED_COURSES`). |
| **CF-07** | Missing Evidence & Runtime Compatibility | Evidence & Tests Added | Added Hibernate `ddl-auto=validate` checks in `V14CentralAcademicMigrationTest` proving `V13` schema is rejected (`SchemaManagementException`) and `V14` schema passes on `mysql:8.4.0` (`--lower-case-table-names=1`). Confirmed `V1`–`V13` files untouched and default `spring.flyway.target` remains `13`. |

---

## 2. Genuine Defects Found vs. Evidence-Only Findings

- **Genuine Defects Fixed (4):**
  1. **CF-01:** `listAdoptableCentralCourses` previously omitted courses without ready templates, lacked `search`/`degreeType`/`courseFamily` filters, and did not filter or guard `CentralCourseOfferingScope.CAMPUS_ONLY` in discovery/`adoptTemplate`.
  2. **CF-03:** `CentralAcademicCatalogService` (`updateCentralCourseStatus`, `publishCentralCurriculum`, `archiveCentralCurriculum`) acquired locks in `CentralCurriculum -> CentralCourse -> University` order instead of the canonical `University -> CentralCourse -> CentralCurriculum` order used by `CourseAdoptionService`.
  3. **CF-04:** `DeviationTargetField` exposed `REQUIREMENT_TYPE` and `MANDATORY_EXCLUSION`, and `AcademicCurriculumConfigService` allowed deviation tokens to bypass mandatory official removal/requirement-type guards.
  4. **CF-05:** `AcademicCurriculumService.cloneCurriculum` copied deviated values and `DEVIATION_AUTHORIZED` origin into cloned drafts without traceable authorization provenance, and `AcademicSubjectService.updateSubject` did not explicitly lock `code` on `centralSubjectId != null` subjects.
- **Evidence / Stale Test Updates (3):**
  1. **CF-02:** Added genuine late-stage rollback integration test (`genuineLateStageAdoptionRollbackLeavesZeroOrphanRecords`).
  2. **CF-06:** Corrected stale `Role.COLLEGE_ADMIN` expectation to `Role.COLLEGE_OWNER` in `CollegeRegistrationServiceUnitTest`.
  3. **CF-07:** Added Hibernate `ddl-auto=validate` incompatibility check on `V13` vs. compatibility check on `V14` in `V14CentralAcademicMigrationTest`.

---

## 3. Exact Files Modified in v1.1 Correction Round

- `backend/src/main/java/com/acadlytic/modules/academic/service/CourseAdoptionService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/controller/AcademicCentralAdoptionController.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/DeviationTargetField.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicDeviationService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumConfigService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/AcademicDeviationAuthorizationRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicSubjectService.java`
- `backend/src/test/java/com/acadlytic/modules/academic/CentralAcademicAndAdoptionIntegrationTest.java`
- `backend/src/test/java/com/acadlytic/modules/academic/V14CentralAcademicMigrationTest.java`
- `backend/src/test/java/com/acadlytic/modules/colleges/service/CollegeRegistrationServiceUnitTest.java`

---

## 4. Final API Contracts Required by Module 5.6

- **Public University Discovery:** `GET /api/v1/public/universities` -> `ApiResponse<List<UniversityResponse>>`
- **Super Admin Universities & Reconciliation:**
  - `GET /api/v1/super-admin/universities`, `GET /api/v1/super-admin/universities/{id}`, `POST /api/v1/super-admin/universities`, `PUT /api/v1/super-admin/universities/{id}`, `PATCH /api/v1/super-admin/universities/{id}/status`
  - `PATCH /api/v1/super-admin/colleges/{collegeId}/university`
- **Super Admin Central Catalog & Deviations:**
  - `/api/v1/super-admin/central-catalog/courses/**`, `/api/v1/super-admin/central-catalog/subjects/**`, `/api/v1/super-admin/central-catalog/curricula/**` (`verify`, `publish`, `archive`)
  - `POST /api/v1/super-admin/colleges/{collegeId}/curricula/{curriculumId}/deviations` & `GET`
- **College Central Catalog Discovery & Adoption (`COLLEGE_OWNER`, `COLLEGE_ADMIN`):**
  - `GET /api/v1/academic/central-catalog/courses?search=&degreeType=&courseFamily=` -> `ApiResponse<List<CentralCatalogDiscoveryResponse>>` where each item returns `course` (`CentralCourseResponse` including `curriculumReady`, `adopted`, `offeringScope`, `courseFamily`, `variantName`) and `publishedTemplates` (`List<CentralCurriculumSummaryResponse>`, empty when `curriculumReady=false`).
  - `POST /api/v1/academic/courses/adopt` -> `ApiResponse<CourseDetailResponse>`
  - `POST /api/v1/academic/courses/{courseId}/adopt-template` -> `ApiResponse<CurriculumSummaryResponse>`

---

## 5. Final Schema and Table Count

- **V14 New Tables (8):** `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`, `academic_deviation_authorizations`.
- **V14 Extended Tables (5):** `colleges`, `courses`, `curricula` (including generated column `is_direct_adoption` and unique index `uq_curricula_direct_template_adoption`), `subjects`, `curriculum_subjects`.
- **Verified on `mysql:8.4.0` (`--lower-case-table-names=1`):** All 14 Flyway migrations execute cleanly (`freshV14MigrationSucceedsOnMysql84` and `v13ToV14UpgradeAndDbConstraintsWorkOnMysql84LowerCaseTableNames`), composite FK `fk_ccurr_course_univ` rejects cross-university inserts, and `uq_curricula_direct_template_adoption` blocks duplicate direct template adoptions while allowing clones.

---

## 6. Final Locking Protocol

Canonical cross-domain pessimistic lock acquisition order (`PESSIMISTIC_WRITE`):
1. `College` (`collegeRepository.findByIdWithLock`)
2. `University` (`universityRepository.findByIdWithLock`)
3. Local `Course` (`courseRepository.findByIdAndCollegeIdWithLock`, when applicable)
4. `CentralCourse` (`centralCourseRepository.findByIdWithLock`)
5. `CentralCurriculum` (`centralCurriculumRepository.findByIdWithLock`)
6. Local `Curriculum` / `Subject` (`curriculumRepository.findByIdAndCollegeIdWithLock`, `subjectRepository.findAllByIdInAndCollegeIdWithLock`)

Both `CourseAdoptionService`, `CentralAcademicCatalogService`, and `UniversityMasterService` follow this non-inverting order.

---

## 7. Deviation Authorization and Clone Behavior

| Aspect | Rule Enforced |
| --- | --- |
| **Trusted Actor** | `ROLE_SUPER_ADMIN` only (`@PreAuthorize("hasRole('SUPER_ADMIN')")` on `SuperAdminCentralCatalogController`); College users cannot self-authorize. Super Admin cannot mutate college tenant academic CRUD directly. |
| **Permitted `DeviationTargetField` Values** | `CREDITS`, `MAX_MARKS`, `PASSING_MARKS` only. |
| **Mandatory Official Guards** | Removal (`removeAssignment`), requirement-type change (`updateAssignment` when `isMandatoryOfficial=true`), adopted curriculum duration shrink (`updateDraftMetadata`), and adopted semester deletion (`deleteSemester`) are unconditionally blocked (`409 MANDATORY_OFFICIAL_REQUIREMENT` / `OFFICIAL_CURRICULUM_DURATION_LOCKED`). |
| **Binding & Consumption** | Bound to exact `(collegeId, curriculumId, curriculumSubjectId, targetField, authorizedValue)` on a `DRAFT` curriculum; one-time `ACTIVE -> CONSUMED` transition inside `@Transactional(rollbackFor = Exception.class)` (failed mutations roll back consumption). |
| **Clone & Publication Behavior** | `cloneCurriculum` resets deviated official assignments to `officialCredits`/`officialMaxMarks`/`officialPassingMarks` and `OFFICIAL_ADOPTED` without copying authorization rows. `validateForPublication` blocks publishing any official deviation lacking `DEVIATION_AUTHORIZED` + `CONSUMED` authorization provenance (`409 UNSUPPORTED_OFFICIAL_DEVIATION`). |

---

## 8. Registration and Affiliation Compatibility

- `RegisterCollegeRequest` preserves its 15-argument constructor and adds optional `universityId` and `affiliationRequestNote`.
- `CollegeRegistrationService.registerInternal` validates `universityId` against `ACTIVE` universities and persists it on `College` (leaving `universityId=null` for legacy registrations without guessing).
- `UniversityMasterService.reconcileCollegeUniversity` allows `SUPER_ADMIN` reconciliation before course adoption and rejects reassignment afterward with `409 AFFILIATION_LOCKED_BY_ADOPTED_COURSES`.
- `CollegeProfileService` continues to block self-service affiliation edits.

---

## 9. Focused Verification Commands and Results

> [!IMPORTANT]
> The counts below represent the **newly executed** v1.1 verification run after all final code edits. They are not added to v1.0 counts.

1. **Focused Test Suite:**
   - Command: `mvn.cmd -f backend/pom.xml test "-Dtest=V14CentralAcademicMigrationTest,CentralAcademicAndAdoptionIntegrationTest,CollegeRegistrationServiceUnitTest" -o`
   - Result: **13/13 PASS, 0 Failures, 0 Errors, 0 Skipped**
     - `CentralAcademicAndAdoptionIntegrationTest` (Testcontainers `mysql:8.0.36`): **6/6 PASS** (`universityMasterReconciliationAndRegistrationCompatibility`, `centralCatalogDiscoveryAtomicAdoptionSubjectAliasAndTemplateAdoption`, `concurrentDuplicateAdoptionAllowsExactlyOneWinner`, `courseFirstWorkflowRetiredBlankEndpointsAndControlledDeviations`, `genuineLateStageAdoptionRollbackLeavesZeroOrphanRecords`, `concurrentCentralLifecycleDeactivationVersusAdoptionMaintainsConsistentState`)
     - `V14CentralAcademicMigrationTest` (Testcontainers `mysql:8.4.0`, `--lower-case-table-names=1`): **2/2 PASS** (`v13ToV14UpgradeAndDbConstraintsWorkOnMysql84LowerCaseTableNames` including V13 Hibernate `validate` rejection & V14 Hibernate `validate` success, `freshV14MigrationSucceedsOnMysql84`)
     - `CollegeRegistrationServiceUnitTest`: **5/5 PASS**
2. **Production Package Build:**
   - Command: `mvn.cmd -f backend/pom.xml package -DskipTests -o`
   - Result: **BUILD SUCCESS** (`backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar`)

---

## 10. IG-AR-01 through IG-AR-07 Traceability

- `IG-AR-01`: Fail-closed `V14CentralAcademicPreflightCallback` + default `spring.flyway.target: ${FLYWAY_TARGET:13}` verified in `V14CentralAcademicMigrationTest` and `application.yml`.
- `IG-AR-02`: Composite cross-university FKs verified in `V14` DDL and `V14CentralAcademicMigrationTest`.
- `IG-AR-03`: Canonical non-inverting lock order enforced across `CourseAdoptionService`, `CentralAcademicCatalogService`, and `UniversityMasterService` and concurrency-tested.
- `IG-AR-04`: `is_direct_adoption` + `uq_curricula_direct_template_adoption` + clone provenance isolation verified in both MySQL 8.4.0 DDL test and `CentralAcademicAndAdoptionIntegrationTest`.
- `IG-AR-05`: Retired `POST /api/v1/academic/courses` (`403 CENTRAL_COURSE_ADOPTION_REQUIRED`), course-first `createSubject` (`409 COLLEGE_COURSE_ADOPTION_REQUIRED`), and blank curriculum rejection (`409 CENTRAL_TEMPLATE_ADOPTION_REQUIRED`) verified.
- `IG-AR-06`: Deterministic `subjects.code` alias collision handling (`<= 32` chars, `officialSubjectCode` preserved) verified.
- `IG-AR-07`: One-time scoped `AcademicDeviationService` + mandatory official protection verified.

---

## 11. V13/V14 Runtime Compatibility

- **Against V13:** Tested in isolated Testcontainers `mysql:8.4.0` (`V14CentralAcademicMigrationTest`): Hibernate `hbm2ddl.auto=validate` **rejects** the V13 schema (`SchemaManagementException`) because V14 tables/columns are mapped by JPA entities. The new backend must **not** be started against a V13 database without executing the controlled V14 cutover.
- **Against V14:** Hibernate `hbm2ddl.auto=validate` **succeeds** against the V14 schema on `mysql:8.4.0`, and full Spring Boot context startup + integration flows pass on isolated V14 Testcontainers MySQL.
- **Default Configuration:** `spring.flyway.target` remains `${FLYWAY_TARGET:13}` in `application.yml`.

---

## 12. Read-Only Shared Database Non-Mutation Evidence

- `git status -s backend/src/main/resources/db/migration/` returned only `?? backend/src/main/resources/db/migration/V14__central_academic_catalog_and_adoption_schema.sql`, confirming `V1`–`V13` are completely unmodified.
- `application.yml` retains `spring.flyway.target: ${FLYWAY_TARGET:13}` and `app.flyway.v14.cutover-authorized: ${FLYWAY_V14_AUTHORIZED:false}`.
- All migration and integration tests executed strictly against disposable Testcontainers MySQL containers (`acadlytic_v14_test`, `acadlytic_v14_fresh`, `acadlytic_test`); `127.0.0.1:3306/acadlytic` was not migrated or mutated.

---

## 13. Remaining Material Limitations

- Pre-existing historical academic integration tests (`AcademicStructureIntegrationTest`, `AcademicSecurityAndConcurrencyIntegrationTest`) were intentionally not re-run per directive; any historical test calling retired `createCourse` directly will require adoption-based setup in future test maintenance.
- Frontend management UI (Module 5.6) and Osmania University dataset seeding (Module 5.7) remain out of scope for Module 5.5.

---

## 14. Authorization Boundary Compliance

- Shared database (`127.0.0.1:3306/acadlytic`) remains at `V13` and unmodified.
- Default `spring.flyway.target` remains `13`.
- `V1`–`V13` migration files remain unmodified.
- No frontend, Osmania University seeding, Master Context/roadmap/ADR updates, Stage B resumption, or Phase 05 closure were performed.
