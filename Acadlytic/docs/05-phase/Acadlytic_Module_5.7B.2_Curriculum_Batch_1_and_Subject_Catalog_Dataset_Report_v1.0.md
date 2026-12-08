# Acadlytic — Module 5.7B.2: Curriculum Batch 1 & Subject Catalog Dataset Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Execution Stage:** 5.7B.2 — Curriculum Batch 1  
**Dataset Preparation:** PARTIAL (Pending Official PDF Extraction)  
**Importer Implementation & Database Import:** NOT_AUTHORIZED / NOT_PERFORMED  

---

## 1. Executive Summary

Module 5.7B.2 inspected the V14 central academic contracts (`CentralSubject`, `CentralCurriculum`, `CentralSemester`, `CentralElectiveGroup`, `CentralCurriculumSubject`, `AcademicUnitType`, `CurriculumRequirementType`) and evaluated all **6 authorized Batch 1 courses** (`OU-BCA-REG`, `OU-MCA-REG`, `OU-BCOM-GEN`, `OU-BCOM-CA`, `OU-BBA-REG`, `OU-MBA-DAY`).

In strict compliance with **BD-57-06** ("no fabricated academic values"), **no curriculum JSON files or subject records were fabricated** because full semester-wise official OU PDFs (subject codes, credits, marks, and elective groups) could not be downloaded and parsed in this environment. All 6 courses are accurately recorded as `SOURCE_PARTIAL` in `reports/curriculum-batch-1-readiness.json`.

---

## 2. Approved Scope and Baseline

- **Baseline:** Module 5.7B.1 v1.1 (`1` University, `64` Courses, `23` families, `6` sources, `9` unresolved candidates).
- **Batch 1 Scope:** `OU-BCA-REG`, `OU-MCA-REG`, `OU-BCOM-GEN`, `OU-BCOM-CA`, `OU-BBA-REG`, `OU-MBA-DAY`.

---

## 3. Actual V14 Contract Mapping

Verified directly from backend entities:
- `CentralSubject`: `officialCode` (<=32), `officialName` (<=200), `contextKey` (<=64), `defaultUnitType` (`THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`), `status` (`ACTIVE`, `INACTIVE`).
- `CentralCurriculum`: `versionNumber`, `versionLabel` (<=64), `schemeLabel` (<=64), `academicYearRef` (<=64), `durationSemesters`, `syllabusSourceTitle` (<=255), `syllabusSourceUrl` (<=512), `verificationStatus`, `status`.
- `CentralSemester`: `semesterNumber`, `name` (<=100).
- `CentralElectiveGroup`: `code` (<=32), `name` (<=120), `minSelectCount`, `maxSelectCount`, `requiredCredits` (`decimal(5,2)`).
- `CentralCurriculumSubject`: `officialSubjectCode` (<=32), `officialSubjectName` (<=200), `unitType`, `requirementType` (`CORE`, `ELECTIVE`, `NON_CREDIT`), `isMandatoryOfficial`, `credits` (`decimal(4,2)`), `maxMarks` (`decimal(6,2)` nullable), `passingMarks` (`decimal(6,2)` nullable), `displayOrder`.

---

## 4. Curriculum Readiness Matrix (All 6 Batch 1 Courses)

| Course Code | Official Name | Scheme | Required Semesters | Readiness Status | Complete Candidate? | Missing Information |
| :--- | :--- | :--- | :---: | :--- | :---: | :--- |
| `OU-BCA-REG` | Bachelor of Computer Applications | R25 / CBCS | 6 | `SOURCE_PARTIAL` | No | Full 6-sem PDF subject codes, credits, marks, electives |
| `OU-MCA-REG` | Master of Computer Applications | R24 / CBCS | 4 | `SOURCE_PARTIAL` | No | Full 4-sem PCC/PEC/LCC PDF extraction |
| `OU-BCOM-GEN` | Bachelor of Commerce (General) | CBCS / AY 2025-26 | 6 | `SOURCE_PARTIAL` | No | Major/Minor/SEC/MDC/AEC PDF extraction |
| `OU-BCOM-CA` | Bachelor of Commerce (Computer Applications) | CBCS / AY 2025-26 | 6 | `SOURCE_PARTIAL` | No | Commerce + CA lab PDF extraction |
| `OU-BBA-REG` | Bachelor of Business Administration (Regular) | CBCS / AY 2026-27 | 6 | `SOURCE_PARTIAL` | No | Full 6-sem AY 2026-27 PDF extraction |
| `OU-MBA-DAY` | Master of Business Administration (Day) | CBCS / AICTE | 4 | `SOURCE_PARTIAL` | No | Full 4-sem core/elective/viva/project PDF extraction |

---

## 5. Counts, Validation, and Manifest Checksums

- **Central Subjects:** `0` (`subjects.json` initialized with `PENDING_OFFICIAL_PDF_EXTRACTION`)
- **Complete Curricula:** `0`
- **Partial Curricula:** `6`
- **Semesters / Assignments / Elective Groups:** `0` / `0` / `0`
- **Offline Validation:** `PASS` (0 errors)
- **Manifest SHA-256 Checksums:** `8/8` payload files verified via `Python hashlib.sha256`

---

## 6. Exact Created and Modified Files

- Created: `datasets/osmania-university/subjects.json`
- Created: `datasets/osmania-university/reports/curriculum-batch-1-readiness.json`
- Modified: `datasets/osmania-university/manifest.json`
- Created: `docs/05-phase/Acadlytic_Module_5.7B.2_Curriculum_Batch_1_and_Subject_Catalog_Dataset_Report_v1.0.md`

---

## 7. Authorization Boundary Compliance

- Approved Course directory: **PRESERVED**
- Importer implementation: **NOT_STARTED**
- Application source code: **UNMODIFIED**
- Shared database: **UNMODIFIED**
- Dataset import: **NOT_PERFORMED**
- Schema changes: **NONE**
- New migrations: **NONE**
- Subsequent Curriculum batches: **NOT_STARTED**
- Master Context: **NOT_MODIFIED**
- Stage B: **ON_HOLD**
- Module 5.8: **NOT_STARTED**

**`MODULE 5.7B.2 — PARTIAL (PENDING OFFICIAL PDF EXTRACTION FOR BATCH 1 CURRICULA)`**
