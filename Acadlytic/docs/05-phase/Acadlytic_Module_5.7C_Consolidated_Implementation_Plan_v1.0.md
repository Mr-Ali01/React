# Acadlytic — Module 5.7C: Generic Multi-University Dataset Importer — Consolidated Implementation Plan v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-09  
**Parent Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Submodules:** 5.7C.1 (Canonical Contract & Validation), 5.7C.2 (Generic CLI Importer), 5.7C.3 (Focused Testcontainers Verification)  
**Status:** `PLAN COMPLETE — AWAITING PROJECT-OWNER APPROVAL`  

---

## 1. Executive Summary

This plan defines the **Module 5.7C** generic, multi-university dataset contract, non-destructive CLI importer, and focused Testcontainers verification suite.
- **No V15 Migration:** Reuses existing V14 tables (`universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`) and services (`CentralAcademicCatalogService`, `CourseAdoptionService`).
- **No Frontend / No Auto-Seeding:** Invoked only via explicit Spring Boot CLI (`--acadlytic.importer.enabled=true` / `ApplicationRunner` gated by `@ConditionalOnProperty`), with **dry-run as the safe default**.
- **Incremental Rollout:** Supports University-only, University + Course directory, Subject catalog, or complete verified Curricula without requiring all 64 OU Curricula upfront.

---

## 2. Actual Repository Inspection Findings

- **Entities & Constraints (V14):** `University` (`code` <=32), `CentralCourse` (`code` <=32, `degreeType`, `courseFamily` <=64, `offeringScope`), `CentralSubject` (`officialCode` <=32, `contextKey` <=64, `defaultUnitType`), `CentralCurriculum` (`versionNumber`, `versionLabel` <=64, `schemeLabel` <=64, `academicYearRef` <=64, `verificationStatus`, `status`), `CentralSemester` (`semesterNumber`, `name` <=100), `CentralElectiveGroup` (`code` <=32, `minSelectCount`, `maxSelectCount`, `requiredCredits` `decimal(5,2)`), `CentralCurriculumSubject` (`credits` `decimal(4,2)`, `maxMarks`/`passingMarks` nullable `decimal(6,2)`).
- **Services:** `UniversityMasterService`, `CentralAcademicCatalogService.validateCentralStructureComplete`, `CourseAdoptionService.validateEligibleCentralTemplate` (`PUBLISHED` + `VERIFIED_OFFICIAL` + complete structure).
- **Datasets:** `datasets/osmania-university/` (`64` courses, `0` curricula) and `datasets/research-correction/osmania-university/` (`824` research rows, `0` import-ready curricula).

---

## 3. Canonical Dataset Contract (`5.7C.1`)

Extends the existing `datasets/<university-slug>/` layout:
```text
datasets/<university-slug>/
  manifest.json        # schemaVersion, universityCode, scope, sha256 checksums
  university.json      # v14Fields (code, name, shortName, location, universityType, status)
  courses.json         # CentralCourse[] (code, name, degreeType, courseFamily, variantName, offeringScope, durationSemesters, status, sourceRefs)
  subjects.json        # CentralSubject[] (officialCode, officialName, contextKey, defaultUnitType, status)
  sources.json         # Official source provenance registry
  curricula/<courseCode>/<schemeVersion>.json  # CentralCurriculum + semesters[] + electiveGroups[] + assignments[]
```
- **Strict Rejection Rules:** Rejects `RESEARCH_ONLY`, `importAllowed: false`, missing SHA-256 checksums, invalid enums/lengths, orphan references, incomplete semesters, infeasible electives, or fabricated codes.

---

## 4. Proposed Importer Architecture (`5.7C.2`)

- **Package:** `com.acadlytic.modules.academic.importer`
  - `DatasetContractReader` (Jackson UTF-8 + SHA-256 verification)
  - `DatasetContractValidator` (structural, referential, and academic completeness checks)
  - `GenericAcademicDatasetImporter` (`@Transactional(rollbackFor = Exception.class)`)
  - `AcademicDatasetImportCliRunner` (`ApplicationRunner` with `@ConditionalOnProperty(name = "acadlytic.importer.enabled", havingValue = "true")`)
- **Import Dependency Order:** `University` -> `CentralCourse` & `CentralSubject` -> `CentralCurriculum` -> `CentralSemester` -> `CentralElectiveGroup` -> `CentralCurriculumSubject`.

---

## 5. Stable Identity & Idempotency Matrix

| Entity | Stable Business Key | `CREATE` | `SKIP_IDENTICAL` | `REJECT_CONFLICT` |
| :--- | :--- | :--- | :--- | :--- |
| `University` | `code` | Not found | Semantically equal | Differing name/type |
| `CentralCourse` | `(universityId, code)` | Not found | Semantically equal | Differing degree/duration/scope |
| `CentralSubject` | `(universityId, officialCode, contextKey)` | Not found | Semantically equal | Differing officialName/unitType |
| `CentralCurriculum` | `(universityId, centralCourseId, versionLabel)` | Not found | Identical parent + children | Any structural/credit/marks diff |

Never overwrites, deletes, or mutates published/adopted Curricula.

---

## 6. CLI & Dry-Run Design

- **Default Dry-Run:**
  `java -jar acadlytic.jar --acadlytic.importer.enabled=true --acadlytic.importer.dataset-path=datasets/osmania-university --acadlytic.importer.target-db=acadlytic --acadlytic.importer.mode=DRY_RUN`
- **Explicit Execution:**
  `--acadlytic.importer.mode=EXECUTE --acadlytic.importer.confirm-target-db=acadlytic`
- **Dry-Run Guarantee:** Zero DB writes (no audit or lifecycle writes); outputs machine-readable JSON plan (`CREATE`/`SKIP_IDENTICAL`/`REJECT_CONFLICT` counts).

---

## 7. Transaction, Concurrency & Execution Safeguards

- Revalidates SHA-256 checksums and DB conflicts at execution start (never trusts stale dry-run).
- Single `@Transactional` boundary per import run; full rollback on any constraint or validation failure.
- Target DB guard (`--confirm-target-db` must match active datasource schema).
- Machine-readable import report omits all passwords/secrets.

---

## 8. Academic Eligibility & Lifecycle Governance

- Imported Curricula default to `DRAFT` + `UNVERIFIED` (or `VERIFIED_OFFICIAL` only when explicitly authorized with provenance); never auto-published or auto-adopted.
- `CAMPUS_ONLY` and `AUTONOMOUS` scopes remain non-adoptable by affiliated colleges.

---

## 9. Submodule Implementation Breakdown

1. **5.7C.1:** Canonical JSON DTOs, SHA-256 verifier, `DatasetContractValidator`.
2. **5.7C.2:** `GenericAcademicDatasetImporter`, `AcademicDatasetImportCliRunner`, JSON report writer.
3. **5.7C.3:** `GenericAcademicDatasetImporterIT` (Testcontainers MySQL).

---

## 10. Focused Verification Strategy (`5.7C.3`)

Single focused integration test class `GenericAcademicDatasetImporterIT` using synthetic multi-university fixtures and Testcontainers MySQL covering all **16 required scenarios** (valid synthetic import, dry-run zero-mutation, execute creates records, idempotent re-import skips, conflict rejects, failure rolls back, bad checksum/missing file rejects, invalid ref/duplicate rejects, incomplete curriculum/bad elective rejects, `RESEARCH_ONLY` rejects, multi-university overlapping codes isolated, published/adopted untouched, university-only/directory-only import, incremental release, normal startup never triggers importer, post-dry-run conflict revalidation).

---

## 11. Required Business Decisions

None new; **BD-57-01–08** and **BD-57B-01–05** govern.

---

## 12. Acceptance Criteria

- All 16 `GenericAcademicDatasetImporterIT` scenarios PASS against Testcontainers MySQL.
- Normal `AcadlyticApplication` startup does not invoke importer.
- Zero changes to V14 schema or shared MySQL database.

---

## 13. Remaining Limitations

- Canonical OU Curricula remain `0` until original PDF verification is completed in a separate academic verification track.

---

## 14. Non-Mutation Confirmation

No application code, migrations, datasets, database records, Master Context, ADRs, or roadmap were modified during this planning task.
