# Acadlytic — Canonical Academic Dataset Contract (Schema `1.0.0`)

**Contract Reference:** `Acadlytic_Module_5.7C_Canonical_Dataset_Contract_v1.3.md`  
**Enforcing Classes:** `CanonicalDatasetModels.java`, `DatasetContractReader.java`, `DatasetContractValidator.java`, `GenericAcademicDatasetImporter.java`

---

## 1. Release Directory Structure & Naming

A release is a self-contained directory containing **only** `manifest.json` and the exact files enumerated in `manifest.includedFiles`:

```text
<release-dir>/
├── manifest.json
├── university.json
├── sources.json
├── courses.json                        (required for DIRECTORY_ONLY, FULL; optional for SUBJECT_CATALOG, CURRICULUM_FULL)
├── subjects.json                       (required for SUBJECT_CATALOG, FULL; optional for CURRICULUM_FULL)
└── curricula/
    └── <courseCode>/
        └── v<versionNumber>.json       (required for CURRICULUM_FULL, FULL)
```

- **Path Rules:** Filesystem-safe ASCII letters, digits, `_`, `-`, `.` only; no `..` traversal, symlinks, unknown/unlisted files, duplicate JSON keys, trailing tokens, or invalid UTF-8.
- **Curriculum Path Binding:** `curricula/<courseCode>/<safeSchemeVersion>.json` (`v<versionNumber>.json` recommended); folder `<courseCode>` must match `CurriculumFile.courseCode`.

---

## 2. Supported `releaseType` Values

| `releaseType` | Required Payloads (beyond `manifest.json`, `university.json`, `sources.json`) |
|---|---|
| `UNIVERSITY_ONLY` | None (`courses`, `subjects`, `curricula` must be empty/absent) |
| `DIRECTORY_ONLY` | `courses.json` only |
| `SUBJECT_CATALOG` | `subjects.json` (+ optional `courses.json`; no `curricula`) |
| `CURRICULUM_FULL` | `curricula/<courseCode>/v<n>.json` (+ optional `courses.json` / `subjects.json`; missing ones must already exist in DB) |
| `FULL` | `courses.json`, `subjects.json`, and `curricula/<courseCode>/v<n>.json` |

---

## 3. Exact JSON Schemas & Field Constraints

### 3.1 `manifest.json`
Top-level fields (exact):
- `schemaVersion` (`string`, required): must be `"1.0.0"`.
- `datasetId` (`string`, required, non-blank).
- `releaseVersion` (`integer`, required, `>= 1`).
- `academicCertificationRef` (`string`, required when `synthetic == false`, non-secret external approval reference).
- `universityCode` (`string`, required, trimmed uppercase canonical code `<= 32` chars, must match `university.json`).
- `releaseType` (`string`, required): `UNIVERSITY_ONLY | DIRECTORY_ONLY | SUBJECT_CATALOG | CURRICULUM_FULL | FULL`.
- `status` (`string`, required): must be `"CANONICAL_READY"`.
- `synthetic` (`boolean`, required): must be `false` for shared/production DBs (`true` is rejected on shared DBs).
- `includedFiles` (`string[]`, required): distinct relative paths matching `checksums` keys exactly.
- `checksums` (`map<string, string>`, required): exact lowercase 64-hex SHA-256 of each included file's bytes.

### 3.2 `university.json`
Top-level fields:
- `schemaVersion`: `"1.0.0"`
- `v14Fields`:
  - `code` (`string`, `<= 32`, canonical uppercase)
  - `name` (`string`, `<= 200`, non-blank)
  - `shortName` (`string | null`, `<= 64`)
  - `location` (`string | null`, `<= 200`)
  - `universityType` (`STATE | CENTRAL | PRIVATE | DEEMED`)
  - `status` (`ACTIVE | INACTIVE`)
  - `sourceRefs` (`string[]`, non-empty, distinct, all present in `sources.json`)

### 3.3 `sources.json`
Top-level fields: `schemaVersion` (`"1.0.0"`), `universityCode`, `sources` (non-empty array):
- `sourceId` (`string`, non-blank, unique within `sources.json`)
- `publishingAuthority` (`string`, non-blank)
- `title` (`string`, non-blank, `<= 255` when referenced as primary curriculum source)
- `url` (`string`, valid `http://` or `https://` URL with host and no userinfo, `<= 512`)
- `academicYear` (`string | null`)
- `dateAccessed` (`string`, ISO `YYYY-MM-DD`)

### 3.4 `courses.json`
Top-level fields: `schemaVersion`, `universityCode`, `courses` (array of `CoursePayload`):
- `code` (`string`, `<= 32`, canonical uppercase, no `::`)
- `name` (`string`, `<= 200`, non-blank)
- `degreeType` (`UG | PG | DIPLOMA | CERTIFICATE`)
- `courseFamily` (`string`, `<= 64`, canonical uppercase, e.g. `"BCA"`, `"B.COM."`, `"B.SC."`, `"M.SC."`)
- `variantName` (`string | null`, `<= 200`)
- `offeringScope` (`AFFILIATED_COLLEGE | UNIVERSITY_CAMPUS | BOTH`)
- `durationSemesters` (`integer`, `1..20`)
- `status` (`ACTIVE | INACTIVE`)
- `sourceRefs` (`string[]`, non-empty, distinct, valid)

### 3.5 `subjects.json`
Top-level fields: `schemaVersion`, `universityCode`, `subjects` (array of `SubjectPayload`):
- `officialCode` (`string`, `<= 32`, canonical uppercase, no `::`)
- `officialName` (`string`, `<= 200`, non-blank)
- `contextKey` (`string`, `<= 64`, canonical uppercase, no `::`, e.g. `"BCA"`, `"BCOM"`, `"BSC-CS"`, `"GENERAL"`)
- `defaultUnitType` (`THEORY | PRACTICAL | LAB | PROJECT | SEMINAR`)
- `status` (`ACTIVE | INACTIVE`)
- `sourceRefs` (`string[]`, non-empty, distinct, valid)
- **Global Identity & Deduplication Key:** `officialCode.toUpperCase() + "::" + contextKey.toUpperCase()`, persisted globally in `central_subjects` (`university_id = NULL`) and checked against MySQL `utf8mb4_unicode_ci` collation weights.

### 3.6 `curricula/<courseCode>/v<versionNumber>.json`
Top-level fields:
- `schemaVersion`: `"1.0.0"`
- `universityCode`: must match `manifest.universityCode`
- `courseCode`: canonical uppercase, must exist in `courses.json` or DB (`central_courses.code` / `university_central_courses.source_course_code`)
- `versionNumber`: integer `>= 1`
- `versionLabel`: `string`, non-blank, `<= 64` (e.g. `"2026-R1"`)
- `schemeLabel`: `string`, non-blank, `<= 64` (e.g. `"CBCS"`)
- `academicYearRef`: `string | null`, `<= 64` (e.g. `"2026-27"`)
- `durationSemesters`: integer `1..20`, must equal `Course.durationSemesters` and `semesters.size()`
- `syllabusSourceTitle`: `string`, `<= 255`, must **exact-match** `SourceEntry.title` of a source in `sourceRefs`
- `syllabusSourceUrl`: `string`, `<= 512`, must **exact-match** `SourceEntry.url` of that same referenced source
- `sourceRefs`: `string[]`, non-empty, distinct, valid
- `semesters`: contiguous array `1..durationSemesters`:
  - `semesterNumber`: `1, 2, ..., durationSemesters`
  - `name`: `string`, non-blank, `<= 100` (e.g. `"Semester 1"`)
  - `electiveGroups`: array (may be empty `[]`):
    - `code` (`<= 32`, canonical uppercase, unique within semester)
    - `name` (`<= 120`, non-blank)
    - `minSelectCount` (`>= 1`)
    - `maxSelectCount` (`>= minSelectCount`)
    - `requiredCredits` (`DECIMAL(5,2)`, `>= 0`, `<= 999.99`)
  - `assignments`: non-empty array:
    - `officialSubjectCode` (`<= 32`, canonical uppercase)
    - `contextKey` (`<= 64`, canonical uppercase; `(officialSubjectCode, contextKey)` must exist in `subjects.json` or DB `central_subjects`, and for new curricula `Subject.status == ACTIVE` and `officialSubjectName == Subject.officialName`)
    - `officialAssignmentCode` (`string | null`, `<= 32`, canonical uppercase; effective code = `officialAssignmentCode ?? officialSubjectCode`, unique within semester)
    - `officialSubjectName` (`<= 200`, non-blank, must match `Subject.officialName` for new curricula)
    - `unitType` (`THEORY | PRACTICAL | LAB | PROJECT | SEMINAR`)
    - `requirementType` (`CORE | ELECTIVE | NON_CREDIT`)
    - `isMandatoryOfficial` (`boolean`)
    - `credits` (`DECIMAL(4,2)`, `0.00..99.99`; **must be `0` if `NON_CREDIT`**)
    - `maxMarks` (`DECIMAL(6,2) | null`, `> 0`, `<= 9999.99`)
    - `passingMarks` (`DECIMAL(6,2) | null`, requires `maxMarks != null`, `0 <= passingMarks <= maxMarks`)
    - `electiveGroupCode` (`string | null`; **required** if `ELECTIVE`, **must be `null`** if `CORE` or `NON_CREDIT`)
    - `displayOrder` (`integer >= 1`)

---

## 4. Elective Feasibility & Lifecycle Rules

- Every `ELECTIVE` group is validated per curriculum by `ElectiveFeasibilityValidator.validatePublicationGroups(...)` (option count `>= minSelectCount`, achievable credit sum against `requiredCredits`, etc.).
- Imported `CentralCurriculum` records always start as `status = DRAFT`, `verificationStatus = UNVERIFIED` and require Super Admin review/verification/publication in the platform.
