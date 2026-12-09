# Acadlytic — Module 5.7B: Consolidated Findings Reconciliation & Final Correction Plan v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Task Classification:** Non-mutating consolidated findings reconciliation & final correction planning  
**Verdict:** `PLAN COMPLETE — AWAITING PROJECT-OWNER APPROVAL & DECISIONS`  

---

## 1. Executive Summary

This plan reconciles all findings across **Module 5.7B** (`64` canonical courses, `824` primary research rows across Parts 01–09, `16` supplementary engineering elective excerpts, `31` `CF-57B` findings, and `97` expected `IR-57-P01`–`P09` findings) into **five consolidated workstreams (`WS-01` through `WS-05`)**.

- **Locally Documented `IR` Findings:** `32`
- **Unresolved External `IR` Finding References (not in local Markdown):** `65` (explicitly listed in `unresolvedFindingReferences` in Deliverable B; no descriptions invented)
- **Zero Certified Import-Ready Curricula:** All `824` research rows remain `RESEARCH_ONLY` until original PDF verification and owner decisions are completed.

---

## 2. Five Consolidated Workstreams

1. **WS-01 — Technical Integrity & Programmatic Validation:** Build one reusable offline validator covering SHA-256 checksums, JSON/UTF-8, and row-mapping registers; generate missing standalone registers for Parts 01–04 (`277` rows).
2. **WS-02 — Academic Provenance & Scheme Applicability:** Acquire/visually verify original OU PDFs; separate historical (`BBA-BA 2021-22`, `ME-STR 2019-20`), proposed (`B.Sc Micro`, `M.Sc Micro`), and current schemes; enforce `CAMPUS_ONLY`/`AUTONOMOUS` boundaries.
3. **WS-03 — Academic Row Mapping & Subject Identity:** Consolidate all `824` primary rows + `16` supplementary excerpts into one unified register; resolve missing/duplicate official codes (`MCA PEC413`, `BFSI AEC`).
4. **WS-04 — Academic Totals & Regulation Reconciliation:** Reconcile `B.Com Hons` (`132` vs `136`), `M.A. Eng` (`90` vs `96`), `EEE Sem IV CIE` (`330` vs `255`), and `General English` (`6-sem` vs `4-sem`).
5. **WS-05 — V14 Compatibility & Canonical Readiness:** Prioritize V14-compatible candidates (e.g., `OU-MSC-CS` pending PDF verification) while holding courses with unsupported rules (`AEDP` apprenticeships, `MOOC` substitution, conditional `B.Ed` pedagogy, cross-semester electives).

---

## 3. Required Project-Owner Business Decisions

| Decision | Issue | Recommended Option | Impact |
| :--- | :--- | :--- | :--- |
| **BD-57B-01** | Full 64-course completion vs. incremental V14-compatible rollout | **Incremental rollout** (prioritize `OU-MSC-CS` and clean CBCS courses first) | Unblocks 5.7C/5.7D without delaying for complex schemes |
| **BD-57B-02** | Unsupported advanced rules (AEDP apprenticeships, MOOC substitution, conditional B.Ed pedagogy, cross-sem electives) | **Hold affected curricula** as `RESEARCH_ONLY` for MVP; defer V15 schema extensions | Preserves V14 schema stability |
| **BD-57B-03** | Combined Theory + Practical assessments & missing official Subject codes | **Require official PDF verification**; split only where official scheme specifies separate papers | Prevents lossy/fabricated data |
| **BD-57B-04** | Additional B.Com. directory candidates (`Tax Procedure`, `Advertising & Sales Promotion`, `Foreign Trade`, `Finance`) | **Defer** directory expansion until post-MVP or separate Batch | Keeps 64-course canonical baseline stable |

---

## 4. Dependency-Aware Execution Plan & Stopping Point

1. **Step 1 (Owner Decisions):** Approve `BD-57B-01` through `BD-57B-04`.
2. **Step 2 (WS-01):** Implement reusable offline validator + Part 01–04 registers (`277` rows).
3. **Step 3 (WS-02 & WS-04):** Complete targeted PDF verification & academic totals reconciliation for Priority Batch (`OU-MSC-CS`, `OU-BCA-REG`, `OU-BCOM-GEN`, `OU-BCOM-CA`).
4. **Step 4 (WS-03 & WS-05):** Produce final canonical Curriculum JSONs for verified V14-compatible courses only -> **Module 5.7B Completion**, then hand off to **Module 5.7C (Importer)**.

---

## 5. Deliverables & Non-Mutation Confirmation

- **Deliverable A:** [Acadlytic_Module_5.7B_Consolidated_Findings_Reconciliation_and_Final_Correction_Plan_v1.0.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.7B_Consolidated_Findings_Reconciliation_and_Final_Correction_Plan_v1.0.md)
- **Deliverable B:** [Acadlytic_Module_5.7B_Consolidated_Findings_Register_v1.0.json](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.7B_Consolidated_Findings_Register_v1.0.json)
- **Non-Mutation Confirmed:** Canonical dataset, research packages, prior reports, application code, migrations, database, Master Context, ADRs, and roadmap were **NOT modified**.
