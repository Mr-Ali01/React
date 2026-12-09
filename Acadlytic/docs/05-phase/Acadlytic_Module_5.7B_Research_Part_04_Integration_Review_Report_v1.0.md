# Acadlytic — Module 5.7B: Research Part 04 Integration Review Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Scope:** Non-mutating integration review of `datasets/research-staging/Acadlytic_OU_Research_Part04/`  
**Verdict:** `RESEARCH_ONLY — NOT READY FOR CANONICAL INTEGRATION OR IMPORT`  

---

## 1. Executive Summary

Reviewed `Acadlytic_OU_Research_Part04/` without modifying any canonical dataset, research package, application code, or database state.
- **Reconciliation:** Exact match with expected **18 semester tables** and **90 academic research rows** (`OU-BCOM-HONS`: 6 sem / 32 rows; `OU-BCOM-BA`: 6 sem / 32 rows; `OU-BCOM-BFSI`: 6 sem / 26 rows).
- **Readiness:** `importReadyCurricula: 0`, `status: STRUCTURAL_PASS_ACADEMIC_PENDING`.

---

## 2. Course, Semester, and Row Reconciliation

| Course | File | Semester Tables | Research Rows | Calculated Credits | Printed Credits | Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `OU-BCOM-HONS` | `research/OU-BCOM-HONS/CBCS-2026-27.json` | 6 | 32 | `136` (`[24,24,24,24,20,20]`) | `132` (`[24,25,25,25,20,20]`) | `RESEARCH_ONLY` |
| `OU-BCOM-BA` | `research/OU-BCOM-BA/CBCS-2026-27.json` | 6 | 32 | `132` (`[23,23,23,23,20,20]`) | `132` (`[23,23,23,23,20,20]`) | `RESEARCH_ONLY` |
| `OU-BCOM-BFSI` | `research/OU-BCOM-BFSI/CBCS-2026-27.json` | 6 | 26 | `132` (`[23,23,24,24,19,19]`) | `132` (`[23,23,24,24,19,19]`) | `RESEARCH_ONLY` |
| **Total** | **3 files** | **18** | **90** | — | — | **`RESEARCH_ONLY`** |

---

## 3. Course-Specific Findings

- **B.Com. Honours (`OU-BCOM-HONS`):** Confirmed discrepancy — calculated row sum is **136 credits** (`[24,24,24,24,20,20]`), whereas printed semester totals are `[24,25,25,25,20,20]` and printed grand total is **132 credits**. Preserved without forcing a match.
- **B.Com. Business Analytics (`OU-BCOM-BA`):** Calculated **132 credits** matches printed **132 credits**. Requires verification of Sem V–VI linked elective choices, possible MDC applicability, and combined Theory+Practical / Internship / Project / Viva representation.
- **B.Com. BFSI (`OU-BCOM-BFSI`):** Calculated **132 credits** matches printed **132 credits**. Contains repeated AEC code, missing apprenticeship/outreach codes, and Sem V–VI alternative regular vs. apprenticeship pathway dependencies.

---

## 4. V14 Compatibility Matrix

- **Combined Theory + Practical:** `AcademicUnitType` (`THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`) requires either split assignments or a model decision.
- **Apprenticeship / Alternative Pathways (BFSI) & Cross-Semester Electives (BA):** V14 `CentralElectiveGroup` is per-semester; cross-semester pathway continuity requires a model decision or explicit grouping rules.
- **Nullable Passing Marks:** `CentralCurriculumSubject.passingMarks` is nullable in V14, so missing passing marks are not a universal schema blocker, though original PDF verification is still required.

---

## 5. Traceable Field Mappings & Row Dispositions (90 Rows)

- `OU-BCOM-HONS` (`HONS-1..32`, 32 rows): `REQUIRES_DATA_CORRECTION` (136 vs. 132 credit discrepancy & printed semester total mismatch).
- `OU-BCOM-BA` (`BA-1..32`, 32 rows): `MAPPABLE_AFTER_EVIDENCE_VERIFICATION` (24 core/sem I–IV rows) + `REQUIRES_MODEL_DECISION` (8 Sem V–VI linked elective/project rows).
- `OU-BCOM-BFSI` (`BFSI-1..26`, 26 rows): `REQUIRES_DATA_CORRECTION` (repeated AEC code & missing apprenticeship/outreach codes) / `REQUIRES_MODEL_DECISION` (apprenticeship pathway).
- **Disposition Totals:** `REQUIRES_DATA_CORRECTION`: `58` (`32` HONS + `26` BFSI), `MAPPABLE_AFTER_EVIDENCE_VERIFICATION`: `24` (`BA`), `REQUIRES_MODEL_DECISION`: `8` (`BA` Sem V–VI), `MAPPABLE_AS_IS`: `0`, `BLOCKED_INCOMPLETE_SOURCE`: `0` (**Total = 90**).

---

## 6. Findings Register (`IR-57-P04-XX`)

- **`IR-57-P04-01` (Dataset Inconsistency):** `OU-BCOM-HONS` calculated credits (`136`) conflict with printed semester totals (`[24,25,25,25,20,20]`) and printed grand total (`132`).
- **`IR-57-P04-02` (Dataset Inconsistency):** `OU-BCOM-BFSI` has repeated AEC code and missing apprenticeship/outreach official codes.
- **`IR-57-P04-03` (V14 Model Limitation):** `OU-BCOM-BFSI` alternative apprenticeship vs. regular pathways and `OU-BCOM-BA` Sem V–VI linked electives require model-level decision.

---

## 7. Final Review Verdict & Non-Mutation Confirmation

- **Verdict:** `RESEARCH_ONLY — NOT READY FOR CANONICAL INTEGRATION OR IMPORT`
- **Non-Mutation Confirmed:** Canonical dataset (`datasets/osmania-university/`), research packages (`datasets/research-staging/`), prior reports, application code, migrations, database, Master Context, ADRs, and roadmap were **NOT modified**.
