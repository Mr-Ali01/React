# Acadlytic — Academic Catalog Expansion: Stage 01 Inspection and Research Handoff Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Stage:** Stage 01 — Existing Catalog & Importer Inspection (Non-Mutating)  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Module 6.7 paused; MySQL `8.4.0`, Flyway `V17` (`44` tables); all Phase 06 uncommitted changes and `DBR-06-01` / `DV-06-01`–`10` preserved.

---

## 1. Documentation & Source Code Inspected

- [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md)
- [data-ownership.md](file:///C:/React/Acadlytic/docs/05-architecture/data-ownership.md) and [api-architecture.md](file:///C:/React/Acadlytic/docs/05-architecture/api-architecture.md)
- [Acadlytic_Module_5.7C_Canonical_Dataset_Contract_v1.3.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.7C_Canonical_Dataset_Contract_v1.3.md) and [Acadlytic_Module_5.7C_Generic_Importer_Usage_Guide_v1.3.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.7C_Generic_Importer_Usage_Guide_v1.3.md)
- [Acadlytic_Module_6.7_Stage_A_Manual_Verification_Preparation_Report_v1.0.md](file:///C:/React/Acadlytic/docs/06-phase/Acadlytic_Module_6.7_Stage_A_Manual_Verification_Preparation_Report_v1.0.md)
- Canonical releases & research reports under `datasets/canonical-releases/osmania-university/`, `datasets/osmania-university/reports/`, `datasets/research-correction/`, and `datasets/research-staging/`.
- Importer source files: [AcademicDatasetImportCliRunner.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/AcademicDatasetImportCliRunner.java), [CanonicalDatasetModels.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/CanonicalDatasetModels.java), [DatasetContractValidator.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/DatasetContractValidator.java), [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java), and [SyntheticDatasetFixtures.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/SyntheticDatasetFixtures.java).

---

## 2. Existing Database Catalog Counts (`127.0.0.1:3306/acadlytic`, Flyway V17)

| Table | Exact Row Count | Notes |
|---|---:|---|
| `universities` | `1` | `OU` — `Osmania University` (`STATE`, `ACTIVE`) |
| `central_courses` | `52` | Global Courses (`university_id = NULL`, `ACTIVE`) |
| `university_central_courses` | `52` | All linked to `OU` (`university_id = 1`) with `source_course_code` (`OU-*`) and `default_central_curriculum_id = NULL` |
| `central_subjects` | `0` | Empty |
| `central_curricula` | `0` | Empty |
| `central_semesters` | `0` | Empty |
| `central_elective_groups` | `0` | Empty |
| `central_curriculum_subjects` | `0` | Empty |
| `central_subject_requests` | `0` | Empty |
| `courses` (College-local) | `1` | College `10` (`NISM-TEST-2026-01`, `bca`, `6` sem) |
| `curricula` (College-local) | `1` | College `10` (`DRAFT`, `1` semester, `0` subjects) |
| `semesters` (College-local) | `1` | Semester 1 under College `10` draft curriculum |
| `elective_groups` / `curriculum_subjects` | `0` / `0` | Empty |

---

## 3. Importer Capabilities & Confirmed Limitations

### 3.1 Capabilities
- Supports 5 release types (`UNIVERSITY_ONLY`, `DIRECTORY_ONLY`, `SUBJECT_CATALOG`, `CURRICULUM_FULL`, `FULL`) across 7 entity types in strict dependency order (`University` → `CentralCourse` + `UniversityCentralCourse` → `CentralSubject` → `CentralCurriculum` → `CentralSemester` → `CentralElectiveGroup` → `CentralCurriculumSubject`).
- **V15 Global Catalog Alignment:** Resolves existing global `central_courses` and `university_central_courses.source_course_code`, creates new Courses/Subjects globally (`university_id = NULL`), deduplicates `CentralSubject` by `officialCode::contextKey` with MySQL `utf8mb4_unicode_ci` collation weight checks, and preserves existing `PUBLISHED`/`VERIFIED` curricula on `SKIP_IDENTICAL`.
- Enforces `ElectiveFeasibilityValidator` per Curriculum, `NON_CREDIT` zero-credit rule, contiguous `1..durationSemesters` completeness, SHA-256 manifest verification, named lock `GET_LOCK('acadlytic_dataset_import', 5)`, and signed-directory authorization for `EXECUTE`.

### 3.2 Confirmed Limitations (Cannot Import Into Live V17 DB Without Future Importer Update)
1. **Hardcoded Flyway V15 Guard (`BLOCKER`):** [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java#L109-L110) enforces `if (next != 16) throw new TargetGuardException("Exactly V1-V15 required")`. Since `acadlytic` is at **Flyway V17** (`next == 18`), both `DRY_RUN` and `EXECUTE` will be rejected until an authorized update permits V17.
2. **No `UPDATE` Operation:** Only `CREATE`, `SKIP_IDENTICAL`, and `REJECT_CONFLICT` are supported; non-identical existing Courses/Subjects/Curriculum versions abort with `CONFLICTS_DETECTED_NO_WRITES`.
3. **Full-Semester Completeness Required:** Every `CurriculumFile` must include all `1..durationSemesters` contiguous semesters with `>= 1` assignment each; partial curricula fail validation.
4. **No `studyMode` Enum:** Evening/distance variants (e.g. `MBA (Evening)`) remain unresolved in the V14–V17 schema.

---

## 4. Research Handoff Deliverables Created

All handoff artifacts are stored under [research-handoff/](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/):

1. [existing_52_courses.json](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/existing_52_courses.json) — Exact export of all 52 `central_courses`, `university_central_courses`, and canonical `sourceRefs` provenance.
2. [existing_academic_catalog_snapshot.json](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/existing_academic_catalog_snapshot.json) — Current central/college catalog counts and breakdowns.
3. [academic_dataset_contract.md](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/academic_dataset_contract.md) — Schema `1.0.0` contract, field rules, identity keys, and validation constraints.
4. [official_source_inventory.md](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/official_source_inventory.md) — Verified official OU URLs, prior research candidates, and 9 unresolved candidate families.
5. [importer_execution_reference.md](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/importer_execution_reference.md) — CLI dry-run/execute commands, dependency order, and confirmed V17 blocker.
6. [course_research_coverage.csv](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/course_research_coverage.csv) — All 52 Courses with canonical/source codes, duration, scope, provenance, and readiness status.
7. `canonical-examples/` — Real OU directory release files (`ou-directory-manifest.json`, `ou-directory-university.json`, `ou-directory-sources.json`, `ou-directory-courses.json`) plus contract-compliant synthetic examples (`synthetic-full-manifest-example.json`, `synthetic-subjects-example.json`, `synthetic-curriculum-example.json`).

---

## 5. Readiness Verdict

**READY FOR EXTERNAL RESEARCH & DATASET PREPARATION.**  
All 52 existing Global Courses, canonical `1.0.0` contract rules, source inventory, and JSON examples are packaged under `docs/academic-catalog-expansion/research-handoff/`. Note for Stage 02/import execution: [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java) will require a separate authorized update to accept Flyway `V17` before running `DRY_RUN` or `EXECUTE` against `acadlytic`.
