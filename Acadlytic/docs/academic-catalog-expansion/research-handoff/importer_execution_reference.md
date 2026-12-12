# Acadlytic — Generic Academic Dataset Importer Execution Reference

**Primary Classes:**
- `AcademicDatasetImportCliRunner.java`
- `DatasetContractReader.java`
- `DatasetContractValidator.java`
- `GenericAcademicDatasetImporter.java`
- `SignedDirectoryExecutionPolicy.java`

---

## 1. Supported Entity Types & Strict Dependency Order

1. `University` (`universities`, matched by `code`)
2. `CentralCourse` (`central_courses`, `university_id = NULL`, canonicalized code via `toCanonicalCourseCode(universityCode, sourceCode)`) + `UniversityCentralCourse` (`university_central_courses`, storing `source_course_code`)
3. `CentralSubject` (`central_subjects`, `university_id = NULL`, deduplicated globally by `officialCode::contextKey` with MySQL `utf8mb4_unicode_ci` collation weight checks)
4. `CentralCurriculum` (`central_curricula`, starts `DRAFT` + `UNVERIFIED`)
5. `CentralSemester` (`central_semesters`, contiguous `1..durationSemesters`)
6. `CentralElectiveGroup` (`central_elective_groups`, per semester)
7. `CentralCurriculumSubject` (`central_curriculum_subjects`, linked to `central_subject_id` and optional `central_elective_group_id`)

---

## 2. Operation Semantics & Idempotency

- **Operations:** `CREATE`, `SKIP_IDENTICAL`, `REJECT_CONFLICT`. **No `UPDATE` mode exists.**
- Any non-identical existing University, Course, Subject, or Curriculum version triggers `REJECT_CONFLICT` and aborts execution before any DB write (`CONFLICTS_DETECTED_NO_WRITES`).
- Incremental releases (`SUBJECT_CATALOG`, `CURRICULUM_FULL`) can resolve existing Courses/Subjects from the DB without re-declaring them, and re-running an already-imported identical release produces `SKIP_IDENTICAL` while preserving existing `PUBLISHED`/`VERIFIED` lifecycle metadata.
- Execution acquires MySQL named session lock `GET_LOCK('acadlytic_dataset_import', 5)` on a dedicated connection and commits atomically in a single `READ_COMMITTED` transaction.

---

## 3. CLI Dry-Run & Execution Command Shape

```powershell
# Read-only DRY_RUN (never mutates DB; requires read-only DB user)
$env:ACADLYTIC_IMPORT_JDBC_URL = 'jdbc:mysql://localhost:<port>/<schema>'
$env:ACADLYTIC_IMPORT_DB_USER = '<read-only-user>'
# Set $env:ACADLYTIC_IMPORT_DB_PASSWORD securely in environment

java -jar backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar `
  --acadlytic.importer.enabled=true `
  --acadlytic.importer.mode=DRY_RUN `
  --acadlytic.importer.dataset-path='<dedicated-release-directory>' `
  --acadlytic.importer.target-schema='<schema>' `
  --acadlytic.importer.target-endpoint='jdbc:mysql://localhost:<port>/<schema>' `
  --acadlytic.importer.target-server-uuid='<verified-server-uuid>'
```

- `EXECUTE` mode additionally requires `--acadlytic.importer.authorization-ref=<grant-id>` backed by a signed grant under `C:\ProgramData\Acadlytic\import-trust` (Windows) or `/etc/acadlytic/import-trust` (Linux) bound to `datasetFingerprint`, `targetSchema`, `targetServerUuid`, and `planSha256`.

---

## 4. Confirmed Importer Blocker on Current V17 Database

- `GenericAcademicDatasetImporter.verifyConnection(...)` (lines `109–110`) currently enforces:
  ```java
  if (next != 16)
      throw new TargetGuardException("Exactly V1-V15 required");
  ```
- Because the live `acadlytic` database is now at **Flyway V17** (`next == 18`), **neither `DRY_RUN` nor `EXECUTE` can run against `localhost:3306/acadlytic` without a future authorized update to `GenericAcademicDatasetImporter.java`** (supporting `V17` / `next >= 16`).
- Additionally, every `CurriculumFile` must provide **all** `1..durationSemesters` contiguous semesters with `>= 1` assignment each (partial semester curricula fail validation).
