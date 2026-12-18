# Acadlytic — Revised Testing Strategy and Milestones v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Status:** OWNER APPROVED — GOVERNANCE & STRATEGY BASELINE  
**Source Baseline:** `Acadlytic_Phase_07_Final_Functional_Specification_v1.0.md`, `Acadlytic_Phase_07_Consolidated_Technical_Implementation_Plan_v1.0.md`, `Acadlytic_Module_7.8-B_Consolidated_Integration_Verification_Report_v1.0.md`.

---

## 1. Purpose & Governance Distinctions

This document establishes the revised, milestone-aligned quality governance strategy for Acadlytic while preserving the existing 13-phase MVP roadmap and all `IG-07-01`–`10` implementation guardrails.

It explicitly distinguishes five separate lifecycle gates:
1. **Implementation Completion:** Authorized module code, migrations (if applicable), and unit/component coverage are written and type-checked.
2. **Automated Verification:** Isolated backend integration suites (disposable MySQL 8.4.0), focused frontend Vitest suites, TypeScript checks (`npx tsc -b`), and production builds (`npm run build`) pass.
3. **Development Closure:** Stage `7.8-G` formal closure of Phase 07 engineering deliverables under separate Owner authorization, without implying live production deployment. Local development database cutover (`Stage 7.8-F` local dev V22) is strictly distinct from production deployment authorization. (`DOC-04`)
4. **Manual Acceptance:** Owner end-to-end browser verification against an isolated live React + Spring Boot + MySQL 8.4.0 environment using the Shared Testing Dataset.
5. **Production Readiness:** Separate deployment gate requiring persistent database cutover authorization (`Stage 7.8-F`), `DV-06-05` production multi-instance parser profiling, and `DV-06-11` deployment remediation.

---

## 2. Approved Testing Strategy Decisions

- **Preserve 13-Phase MVP Roadmap:** No phases are merged or removed; Phase 07–13 boundaries remain intact.
- **Result Processing Core Milestone (Phases 07–09):** Treat Phases 07 (Staging & Configuration), 08 (Detailed Validation & Correction), and 09 (Authoritative Attempts & Calculations) as one unified Result Processing Core acceptance milestone.
- **Academic Intelligence Milestone (Phases 10–12):** Treat Phases 10–12 (Backlog Tracking, Academic Passport, Analytics) as the Academic Intelligence testing milestone.
- **Continuous Focused Verification:** During active development of Phases 08, 09, and 10–12, execute focused automated tests and essential dependency regression checks (never full-project regression on every small module).
- **Deferred Combined Manual Acceptance:** Defer Phase 07–09 Owner manual browser acceptance (including Stages `7.8-C`, `7.8-D`, and manual-acceptance-related `7.8-E` activities) until **Phase 09 implementation completion**.
- **Deferred Full MVP Acceptance:** Defer full-project regression, security penetration verification, performance profiling, and complete MVP acceptance until **Phase 13**.
- **Defect Triage Discipline:**
  - **Immediate Resolution:** Critical security, tenant-isolation, architecture, or data-integrity defects must be resolved immediately when discovered.
  - **Consolidated Resolution:** Non-critical UI/UX polish and minor presentation adjustments are logged in `Acadlytic_Central_Defect_Register_v1.0.md` and resolved in a consolidated pass at the corresponding acceptance milestone.

---

## 3. Approved Testing Milestones Sequence

| Milestone | Scope & Verification Activity | Manual Acceptance | Cutover / Closure Gate |
|---|---|---|---|
| **Phase 07** | Consolidated automated integration verification completed (`Stage 7.8-B`: `56/56` backend on disposable MySQL 8.4.0 V22, `11/11` Result frontend, `11/11` Phase 06 import regression, `5/6` Phase 05 suite, `tsc` + `vite build` PASS). | Deferred (`7.8-C`, `7.8-D`, manual `7.8-E` deferred to post-Phase 09). | `Stage 7.8-F` (cutover) & `Stage 7.8-G` (dev closure) require separate Owner authorization. |
| **Phase 08** | Focused automated validation, correction, and revalidation tests + Phase 07 staging dependency regression on isolated MySQL. | Deferred to post-Phase 09. | Isolated DB only (`FLYWAY_TARGET=17` preserved on persistent DB unless separately authorized). |
| **Phase 09** | Focused authoritative attempt, revision, and calculation engine tests + Phase 07–08 dependency regression on isolated MySQL. | Trigger point for combined Phase 07–09 manual acceptance. | Isolated DB only. |
| **Post-Phase 09 (Result Core Acceptance)** | Combined Phase 07–09 Owner manual browser acceptance (`7.8-C`/`7.8-D` + Phase 08/09), consolidated UI/UX defect fixes, and affected-workflow retesting. | **PLANNED / PENDING** (Live React → Spring Boot → MySQL 8.4.0; `DOC-01`). | Result Processing Core acceptance sign-off (local development acceptance, not production deployment). |
| **Phases 10–12** | Focused module verification and essential Phase 07–09 read-only/downstream regression checks. | **PLANNED / PENDING** (Milestone-scoped review). | Isolated DB only. |
| **Phase 13** | Full MVP integration, full-project regression, security audit, multi-instance performance/profiling (`DV-06-05`, `DV-06-11`), and final MVP manual acceptance. | **PLANNED / PENDING** (Complete MVP; `DOC-01`). | Production readiness & production deployment authorization (`DOC-04`). |

---

## 4. Combined Manual Acceptance Framework (Post-Phase 09)

Once Phase 09 implementation is complete, the executable manual acceptance checklist will exercise the complete end-to-end academic lifecycle on a live isolated React + Spring Boot + MySQL 8.4.0 environment:

```
Academic Structure (Courses, Published Curricula, Subjects, Batches, Academic Years)
  → Student Registration & Historical Subject/Elective Allocations (incl. Leading-Zero Hall Tickets)
  → Result System & Policy Configuration (Authorities, Regulations, Scopes, Modes, Grade Scales, Activation)
  → Bulk XLSX/CSV Import & Individual Manual Result Entry
  → Common Result Staging Confirmation (Receipts, Idempotency, Partial Continuation, Evidence Holds)
  → Phase 08 Detailed Validation, Confirmed-Record Correction & Revalidation
  → Phase 09 Authoritative Result Attempts, Revisions & Calculations (SGPA, CGPA, %, Credits, Outcomes; grace, moderation, attempt-selection rules, and promotion outcomes tested only where separately approved and implemented — `DOC-03`)
  → Independent Expected-vs-Actual Outcome Comparison (Shared Testing Dataset Stage 3/4)
  → Historical Policy Revisions, Supplementary/Backlog Attempts & Release Amendments
  → Defect Recording, Consolidated Corrections & Affected-Workflow Retesting
```

*Note: The detailed step-by-step executable manual checklist will be authored after Phase 09 implementation completion.*

---

## 5. Preserved Guardrails, Baseline Limitations & Revision History
- Local development persistent database cutover (`Stage 7.8-F`, V22) is distinct from production deployment authorization (`DOC-04`).
- `IG-07-01`–`10` remain mandatory across Phases 08–13.
- Preserved unresolved external/deployment limitations: `0/6` actual university export verification, SPPU conversion contradiction blocker, `DV-06-05` production multi-instance parser profiling, and `DV-06-11` deployment remediation.
- **Consolidated Revision (`v1.1`, 2026-12-18):** Applied `DOC-01` (`PLANNED / PENDING` for future manual acceptance), `DOC-03` (grace/moderation/attempt-selection/promotion boundary), and `DOC-04` (local dev cutover vs production deployment distinction) while preserving `v1.0` history.
