# Acadlytic — Module 5.7B.3: Curriculum Batch 2 & Subject Catalog Extension Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Execution Stage:** 5.7B.3 — Curriculum Batch 2  
**Dataset Preparation:** PARTIAL (Pending Official PDF Extraction)  
**Importer Implementation & Database Import:** NOT_AUTHORIZED / NOT_PERFORMED  

---

## 1. Executive Summary

Module 5.7B.3 evaluated all **31 authorized Batch 2 courses** from `courses.json` across `B.Sc.` (7), `B.A.` (4), `M.Sc.` (9), `M.A.` (10), and `M.Com.` (1).

In strict compliance with **BD-57-06**, no curriculum JSON files or subject records were fabricated because full semester-wise official OU PDFs (subject codes, credits, marks, and elective groups) could not be downloaded and parsed in this environment. All 31 courses are accurately recorded as `SOURCE_PARTIAL` in `reports/curriculum-batch-2-readiness.json`.

---

## 2. Actual Authorized Course Inventory (31 Courses)

- `B.Sc.`: 7 (`OU-BSC-MPC`, `OU-BSC-MPCS`, `OU-BSC-MSCS`, `OU-BSC-MECS`, `OU-BSC-BZC`, `OU-BSC-BBC`, `OU-BSC-BMC`)
- `B.A.`: 4 (`OU-BA-HEP`, `OU-BA-EPP`, `OU-BA-HPS`, `OU-BA-MSE`)
- `M.Sc.`: 9 (`OU-MSC-CS`, `OU-MSC-DS`, `OU-MSC-MATH`, `OU-MSC-PHY`, `OU-MSC-CHEM`, `OU-MSC-BOT`, `OU-MSC-ZOO`, `OU-MSC-MIC`, `OU-MSC-ELE`)
- `M.A.`: 10 (`OU-MA-ENG`, `OU-MA-ECO`, `OU-MA-HIS`, `OU-MA-POL`, `OU-MA-JMC`, `OU-MA-TEL`, `OU-MA-HIN`, `OU-MA-PUB`, `OU-MA-PSY`, `OU-MA-SOC`)
- `M.Com.`: 1 (`OU-MCOM-REG`)

---

## 3. Readiness, Counts, Validation, and Manifest Checksums

- **Batch 2 Courses Investigated:** `31`
- **Complete Curriculum Candidates Prepared:** `0`
- **Partial (`SOURCE_PARTIAL`) Candidates:** `31`
- **Central Subjects Added:** `0` (`subjects.json` remains `0` pending official PDF extraction)
- **Offline Validation:** `PASS` (structural JSON & manifest integrity)
- **Manifest SHA-256 Checksums:** `9/9` payload files verified via `Python hashlib.sha256`

---

## 4. Exact Created and Modified Files

- Created: `datasets/osmania-university/reports/curriculum-batch-2-readiness.json`
- Modified: `datasets/osmania-university/manifest.json`
- Created: `docs/05-phase/Acadlytic_Module_5.7B.3_Curriculum_Batch_2_and_Subject_Catalog_Extension_Report_v1.0.md`

---

## 5. Authorization Boundary Compliance

- Batch 1 findings & `courses.json`: **PRESERVED**
- Batch 3 Curriculum preparation: **NOT_STARTED**
- Importer implementation: **NOT_STARTED**
- Application source code: **UNMODIFIED**
- Shared database: **UNMODIFIED**
- Dataset import: **NOT_PERFORMED**
- Schema changes: **NONE**
- New migrations: **NONE**

**`MODULE 5.7B.3 — PARTIAL — PENDING FINDINGS PRESERVED FOR CONSOLIDATED RESEARCH AND CORRECTION`**
