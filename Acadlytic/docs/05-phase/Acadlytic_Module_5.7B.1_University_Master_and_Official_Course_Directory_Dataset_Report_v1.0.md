# Acadlytic — Module 5.7B.1: University Master & Official Course Directory Dataset Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Execution Stage:** 5.7B.1 — University Master & Comprehensive Course Directory  
**Dataset Preparation:** COMPLETE  
**Database Import:** NOT_AUTHORIZED / NOT_PERFORMED  

---

## 1. Executive Summary

Module 5.7B.1 prepared the deterministic, versioned JSON dataset for **Osmania University (OU)** master metadata and **47 confirmed official Course records** across **18 course families**, backed by **6 official source records** and **4 tracked unresolved candidates** in `datasets/osmania-university/`.

---

## 2. Approved Business Decisions & Guardrails

- **BD-57-01 through BD-57-08** and **IG-57-01 through IG-57-06** followed.
- No Curricula, Subjects, Labs, Credits, Marks, or Elective Groups were created.
- No database connections, Flyway migrations, or application code changes were made.

---

## 3. Actual V14 Field & Constraint Compatibility

Verified directly against `University.java`, `CentralCourse.java`, `CourseDegreeType.java`, `UniversityType.java`, `CentralCourseOfferingScope.java`, and `AcademicRecordStatus.java`:
- `University`: `code` (<=32), `name` (<=200), `shortName` (<=64), `location` (<=200), `universityType` (`STATE`), `status` (`ACTIVE`). Website is stored in `provenance`.
- `CentralCourse`: `code` (<=32), `name` (<=200), `degreeType` (`UG`, `PG`, `DIPLOMA`, `CERTIFICATE`), `courseFamily` (<=64), `variantName` (<=200), `offeringScope` (`AFFILIATED_COLLEGE`, `CAMPUS_ONLY`, `AUTONOMOUS`, `ALL`), `durationSemesters` (Integer), `status` (`ACTIVE`).

---

## 4. University Master Verification

- `university.json` defines `OU` (`Osmania University`, `Hyderabad, Telangana, India`, `STATE`, `ACTIVE`) with provenance `https://www.osmania.ac.in/`.

---

## 5. Official Source Inventory

6 official sources in `sources.json`: `SRC-OU-HOME-01`, `SRC-OU-UG-01`, `SRC-OU-PG-01`, `SRC-OU-ENG-01`, `SRC-OU-AFF-01`, `SRC-DOST-01`.

---

## 6. Course Identity & Code Convention

Deterministic internal code format: `OU-<FAMILY>-<VARIANT>` (uppercase alphanumeric/hyphen, <=32 chars).

---

## 7. Course-Family & Variant Coverage

47 confirmed courses across 18 families: `B.A.` (4), `B.Sc.` (7), `B.Com.` (5), `BBA` (4), `BCA` (1), `M.A.` (5), `M.Sc.` (5), `M.Com.` (1), `MCA` (1), `MBA` (1), `B.E.` (5), `M.E.` (1), `LL.B.` (2), `B.Ed.` (1), `B.Pharm.` (1), `BHMCT` (1), `MSW` (1), `M.Li.Sc.` (1).

---

## 8. B.A. / B.Sc. Combination Evidence

Confirmed via `SRC-OU-UG-01` and `SRC-DOST-01` (`dost.cgg.gov.in`): `HEP`, `EPP`, `HPS`, `MSE` (B.A.) and `MPC`, `MPCs`, `MSCs`, `MECs`, `BZC`, `BBC`, `BMC` (B.Sc.).

---

## 9. Offering-Scope Classification

- `AFFILIATED_COLLEGE`: 45 courses
- `CAMPUS_ONLY`: 2 courses (`OU-MA-JMC`, `OU-MLISC-REG`)
- `AUTONOMOUS`: 0
- `ALL`: 0

---

## 10. Actual Dataset File Inventory

- `datasets/osmania-university/manifest.json`
- `datasets/osmania-university/university.json`
- `datasets/osmania-university/courses.json`
- `datasets/osmania-university/sources.json`
- `datasets/osmania-university/reports/coverage-report.json`
- `datasets/osmania-university/reports/validation-report.json`
- `datasets/osmania-university/reports/unresolved-sources.json`

---

## 11. Confirmed Course Counts

- Total: 47 (`UG`: 31, `PG`: 16, `DIPLOMA`: 0, `CERTIFICATE`: 0)

---

## 12. Unresolved Candidates & Source Limitations

4 unresolved candidates in `reports/unresolved-sources.json`: `MBA (Evening)`, `MBA (Technology Management)`, `PG Diplomas`, and `Certificates`.

---

## 13. Offline Dataset Validation Results

`reports/validation-report.json`: `PASS_WITH_WARNINGS` (all structural, enum, length, uniqueness, and provenance checks PASS; SHA-256 checksums skipped due to sandboxed PowerShell exit `-1073740791`).

---

## 14. Manifest Integrity & Checksums

`manifest.json` records exact counts (`universities: 1`, `courses: 47`, `sources: 6`, `unresolvedCandidates: 4`) and explicitly notes deferred SHA-256 computation.

---

## 15. Confirmed Limitations of Comprehensive Coverage

Representative confirmed variants are included for `B.A.`, `B.Sc.`, `B.E.`, and `M.A.`; exhaustive per-college DOST combinations and PG Diploma/Certificate durations remain for future expansion.

---

## 16. Recommended Curriculum Batch 1 Candidates

`OU-BCA-REG`, `OU-MCA-REG`, `OU-BCOM-GEN`, `OU-BCOM-CA`, `OU-BBA-REG`, `OU-MBA-DAY`.

---

## 17. Authorization Boundary Compliance

- Dataset preparation: COMPLETE
- Curriculum preparation: NOT_STARTED
- Subject Catalog dataset: NOT_STARTED
- Importer implementation: NOT_STARTED
- Application source code: UNMODIFIED
- Shared database: UNMODIFIED
- Dataset import: NOT_PERFORMED
- Schema changes: NONE
- New migrations: NONE
- Master Context: NOT_MODIFIED
- Stage B: ON_HOLD
- Module 5.8: NOT_STARTED

**`MODULE 5.7B.1 — UNIVERSITY MASTER & OFFICIAL COURSE DIRECTORY DATASET COMPLETE — READY FOR OWNER REVIEW`**
