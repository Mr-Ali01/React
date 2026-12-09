# Acadlytic — Module 5.7C: Canonical Dataset Contract v1.2

**Date:** 2026-12-09  
**Schema Version:** `1.0.0`  

## 1. Supported Files & Manifest Integrity (`DatasetContractReader`)
- `manifest.json` (`schemaVersion`, `datasetId`, `universityCode`, `releaseType`, `status`, `synthetic`, `includedFiles`, `checksums`)
- `university.json` (`v14Fields`: `code` <=32, `name` <=200, `shortName` <=64, `location` <=200, `universityType`, `status`)
- `sources.json` (official source provenance registry; required when courses or curricula are present)
- `courses.json` (`code` <=32, `name` <=200, `courseFamily` <=64, `variantName` <=200, `degreeType`, `offeringScope`, `durationSemesters` > 0, `sourceRefs`)
- `subjects.json` (`officialCode` <=32, `officialName` <=200, `contextKey` <=64, `defaultUnitType`, `status`)
- `curricula/<courseCode>/<schemeVersion>.json` (`versionNumber` >= 1, `versionLabel` <=64, `schemeLabel` <=64, `academicYearRef` <=64, `durationSemesters`, `sourceRefs`, `semesters[]`, `electiveGroups[]`, `assignments[]`)

## 2. Strict Validation Rules (`DatasetContractValidator`)
- Allowlisted `status`: `CANONICAL_READY` (rejects `RESEARCH_ONLY`, `UNVERIFIED`, `PROPOSED`).
- Allowlisted `releaseType`: `UNIVERSITY_ONLY`, `DIRECTORY_ONLY`, `SUBJECT_CATALOG`, `CURRICULUM_FULL`, `FULL`.
- 1:1 `includedFiles` <-> `checksums` with 64-hex SHA-256 verification from single byte snapshot.
- Strict UTF-8 decoding, duplicate JSON key rejection, unknown property rejection, trailing token rejection.
- Intermediate directory symlink escape & path traversal rejection (`resolveSafe`).
- Reuses `ElectiveFeasibilityValidator.validatePublicationGroups(...)` for elective feasibility.
- Nullable `passingMarks` supported per V14.
