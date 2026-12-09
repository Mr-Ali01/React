# Acadlytic — Module 5.7C Canonical Dataset Contract, remediation v1.3

**Status:** Proposed corrected implementation; pending local Maven/Testcontainers verification and owner review. **JSON schema version:** `1.0.0` (no approved real release exists yet).

## Release boundary

A release is a dedicated directory containing only `manifest.json` and the payload files enumerated in that manifest. Reports, README files, source PDFs and research staging files belong outside this directory. Old draft formats and research candidates are not implicitly converted or certified. The following are required even for a University-only release: `university.json`, `sources.json`, `manifest.json`. Optional payloads may be absent but, when present, contain nonempty record arrays. A Curriculum file is `curricula/<courseCode>/<safeSchemeVersion>.json`; its folder must match its payload Course code. A `v<versionNumber>.json` basename is recommended, but the database identity is not the filename or label. Directory/file names use filesystem-safe ASCII letters, digits, underscore, hyphen and dot, without traversal, aliases or symlinks. The release must be staged in a trusted local directory with no concurrent filesystem manipulation.

## Manifest and file schemas

| File | Exact top-level fields |
|---|---|
| manifest.json | schemaVersion, datasetId, releaseVersion, academicCertificationRef, universityCode, releaseType, status, synthetic, includedFiles, checksums |
| university.json | schemaVersion, v14Fields |
| sources.json | schemaVersion, universityCode, sources |
| courses.json | schemaVersion, universityCode, courses |
| subjects.json | schemaVersion, universityCode, subjects |
| Curriculum JSON | schemaVersion, universityCode, courseCode, versionNumber, versionLabel, schemeLabel, academicYearRef, durationSemesters, syllabusSourceTitle, syllabusSourceUrl, sourceRefs, semesters |

The manifest identifies an immutable release (`datasetId`, positive `releaseVersion`); `schemaVersion` is exactly `1.0.0`; `synthetic` is an explicit boolean; `status` must be `CANONICAL_READY`. `academicCertificationRef` is required for non-synthetic releases and must be a non-secret external approval reference. It is **not** trusted just because it appears in JSON. `includedFiles` and `checksums` have exactly the same distinct paths. Checksums are 64-hex SHA-256 values. The reader hashes and parses the same byte snapshots. Fingerprint = SHA-256 of the exact manifest bytes, transitively binding its payload hashes. Unknown and unlisted files, duplicate JSON keys, trailing tokens, invalid UTF-8 and unsafe paths are rejected. The in-memory record graph uses immutable collections.

### Release types

| Type | Required academic payloads beyond University and sources |
|---|---|
| UNIVERSITY_ONLY | None |
| DIRECTORY_ONLY | Courses only |
| SUBJECT_CATALOG | Subjects; optional Courses; no Curricula |
| CURRICULUM_FULL | One or more complete Curricula; Courses/Subjects may be supplied or resolved from exact existing University-scoped identities |
| FULL | Courses, Subjects and one or more complete Curricula |

## Record fields

- University: `code`, `name`, nullable `shortName`, nullable `location`, `universityType`, `status`, `sourceRefs`.
- Course: `code`, `name`, `degreeType`, `courseFamily`, nullable `variantName`, `offeringScope`, `durationSemesters`, `status`, `sourceRefs`.
- Subject: `officialCode`, `officialName`, `contextKey`, `defaultUnitType`, `status`, `sourceRefs`.
- Source: `sourceId`, `publishingAuthority`, `title`, `url`, `academicYear` (nullable where not applicable), `dateAccessed` (ISO date).
- Semester: `semesterNumber`, `name`, `electiveGroups` (empty allowed), `assignments` (nonempty).
- Elective Group: `code`, `name`, `minSelectCount`, `maxSelectCount`, `requiredCredits`.
- Assignment: `officialSubjectCode`, `contextKey`, nullable `officialAssignmentCode`, `officialSubjectName`, `unitType`, `requirementType`, `isMandatoryOfficial`, `credits`, nullable `maxMarks`, nullable `passingMarks`, nullable `electiveGroupCode`, `displayOrder`.

University, Course, Subject and Curriculum sourceRefs must be nonempty, distinct and resolve to the current registry. Curriculum primary syllabus title/URL must match a referenced source. Source syntax and reference checks do not independently verify an official syllabus or its applicability. All unresolved academic conditions, unsupported regulatory rules or missing evidence must remain outside a real certified release. V14 stores primary Curriculum source title/URL but not the complete source registry or per-record sourceRefs; these remain external release evidence, not fields that can be reconstructed from the database. The importer does not claim to compare non-persisted provenance against existing database rows.

## Identity and constraints

| Entity | Stable V14 identity |
|---|---|
| University | code |
| Course | University + code |
| Subject | University + officialCode + contextKey |
| Curriculum | Course + versionNumber (positive integer) |
| Semester | Curriculum + semesterNumber |
| Elective Group | Semester + code |
| Assignment | Semester + Subject identity; effective assignment code also unique |

Business codes/context keys and Course family use the current service's trimmed uppercase convention. Exact identities are preserved; no official code is generated. Database-dependent planning checks collisions against V14 `utf8mb4_unicode_ci` using MySQL collation weights and resolves existing dependencies by University scope. Curriculum duration must agree with its parent Course; Semester numbering is contiguous, with at least one assignment per Semester. V14 duration range is 1–20; lengths follow the actual migration (University/Course codes and official assignment/Subject codes 32; context/family/version labels/year 64; names 200 except Semester 100 and Elective Group 120; source title 255, URL 512). See the validator and V14 for full constraints. Credit values are DECIMAL(4,2), range 0–99.99; NON_CREDIT is zero. Group required Credits are DECIMAL(5,2), also subject to the existing ElectiveFeasibilityValidator's lower technical work limits. Marks are DECIMAL(6,2); maximum Marks, if present, are positive and at most 9999.99; passing Marks require maximum Marks and lie between zero and maximum Marks. Passing Marks may remain null. Elective membership is required only for ELECTIVE; actual selection feasibility is checked with the existing validator per Curriculum.

## Lifecycle and authorization

New Curricula start DRAFT + UNVERIFIED. Existing identical Curriculum graphs retain their lifecycle and database-generated technical metadata. Production/runtime writes are denied in this remediation. A test-only policy explicitly bound to the running disposable Testcontainers server permits synthetic integration verification. A successful dry-run is structural/database planning only, not academic certification or authorization. Independent production release, operator, backup and maintenance-window approval must be provisioned and reviewed before a real import path may be enabled.

## Example

The test fixture `SyntheticDatasetFixtures.java` produces a complete, hash-covered synthetic release and incremental examples. It contains no real University data and must never be treated as an approved release.
