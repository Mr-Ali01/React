# Acadlytic — Module 9.7 Approved Functional Working Flow v1.0

**Module:** 9.7 — Result Processing, Result Records & Historical Recalculation Frontend  
**Phase:** 09 — Result Processing & Calculation  
**Status:** OWNER APPROVED FUNCTIONAL BASELINE  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`

---

## Section A — Approved Functional Working Flow

- **Phase 07:** Result configuration and policy governance -> Bulk result import or individual result entry -> Confirmed staged result data.
- **Phase 08:** Automatic/manual validation -> Issue correction and warning acknowledgment -> Revalidation -> `READY_FOR_PROCESSING` partitions.
- **Phase 09:** Processing dashboard -> Manual eligible partition selection -> Server-generated read-only processing preview -> Explicit confirmation -> Transactional backend processing -> Processing receipt and authorized retry -> Policy-permitted discrepancy resolution -> Authoritative student and semester result records.
- **Historical Recalculation (Separate Owner-Only Workflow):** Deferred recalculation intent -> Read-only impact preview -> Before/after comparison -> Mandatory reason -> Explicit Owner confirmation -> Atomic recalculation -> Immutable successor revisions -> Recalculation history and audit evidence.

---

## Section B — Approved Business Decisions (`BD-97-01`–`13`)

| ID | Approved Business Decision |
|---|---|
| `BD-97-01` | Add three functional navigation groups: **Result Processing**, **Result Records**, **Historical Recalculation**. Preserve existing Phase 07–08 navigation and functionality. |
| `BD-97-02` | Support manual multi-partition selection, mandatory processing preview and explicit confirmation. |
| `BD-97-03` | Dependency groups and processing outcomes are server-defined. Frontend must not override them. |
| `BD-97-04` | Authoritative records are view-only. Corrections and recalculation use dedicated authorized workflows. No direct result editing or deletion. |
| `BD-97-05` | Student result profile supports semester-wise navigation and policy-configured academic metrics. Do not force SGPA/CGPA where not configured. |
| `BD-97-06` | Semester Results provides academic result records, not advanced analytics. |
| `BD-97-07` | Preserve examination attempt history and authoritative revision history through detail views. |
| `BD-97-08` | Only policy-permitted `REVIEW_REQUIRED` discrepancies offer resolution controls. Mandatory integrity blockers cannot be bypassed. |
| `BD-97-09` | Historical recalculation impact preview, confirmation and execution are `COLLEGE_OWNER`-only. |
| `BD-97-10` | `COLLEGE_OWNER` and `COLLEGE_ADMIN` may view authorized recalculation history. |
| `BD-97-11` | Reuse existing Acadlytic frontend design conventions, navigation, breadcrumbs, forms, tables, filters, role guards and SweetAlert2 confirmation/feedback patterns. |
| `BD-97-12` | No fabricated data, invented APIs, client-side authoritative academic calculations or university-hardcoded formulas. Preserve leading-zero identifiers and exact decimal values. |
| `BD-97-13` | Missing Result Records read APIs require actual repository inspection and separately authorized minimal read-only backend extensions. Do not implement unapproved extensions. |

---

## Section C — Approved Navigation

- **Result Processing:**
  - Processing Dashboard
  - Processing Queue
  - Processing History
  - Discrepancy Management
- **Result Records:**
  - Student Results
  - Semester Results
- **Historical Recalculation:**
  - Recalculation Intents
  - Recalculation History

Preview, receipt, attempt history and detail workflows use appropriate subroutes, tabs or dialogs rather than unnecessary sidebar items.

---

## Section D — Approved Functional Screens (`UI-97-01`–`15`)

*(These are 15 functional workflows, not a requirement to create 15 separate routes.)*

| Screen ID | Workflow | Approved Requirements |
|---|---|---|
| `UI-97-01` | **Processing Dashboard** | Display server-derived ready/not-ready/stale/processed indicators, failed requests and recent processing history. Do not invent summary metrics unavailable from actual APIs. |
| `UI-97-02` | **Processing Queue** | Provide supported server-side filters for academic year, course, batch, semester, exam context, publication release, student identity and eligibility. Support paginated manual selection of `READY_FOR_PROCESSING` partitions. Blocked/stale partitions must not be selectable. Select-all scope must be explicit. Proceed to preview, not direct processing. |
| `UI-97-03` | **Processing Preview** | Display exact selected scope, applicable historical policy, processing mode, dependency groups, blockers, discrepancies and available expected outcomes. Require explicit confirmation. Reject stale previews and require refresh/reconfirmation. No authoritative business writes during preview. |
| `UI-97-04` | **Processing History** | Display paginated processing requests, timestamps, status and summary. Support actual backend status definitions including `IN_PROGRESS`, `COMPLETED`, `PARTIAL` and `FAILED` where applicable. |
| `UI-97-05` | **Processing Receipt Detail** | Display selected scope, partition/group outcomes, processing evidence, failure reasons and authorized retry. Retry only previously approved failed scope. Do not duplicate committed partitions. |
| `UI-97-06` | **Discrepancy Management** | Provide paginated discrepancy listing/filtering with affected student, attempt, revision, severity and review status. Distinguish reviewable discrepancies from mandatory blockers. |
| `UI-97-07` | **Discrepancy Detail** | Display official vs calculated values independently, effective outcome state, policy rule and audit history. Allow `APPROVED_OFFICIAL` or `APPROVED_CALCULATED` only where authorized by the backend policy. Require mandatory reason, explicit confirmation and optimistic concurrency protection. Do not permit direct marks editing or historical override. |
| `UI-97-08` | **Student Result Directory** | Display searchable/filterable processed student result records, including student ID, Hall Ticket, student name, course, batch, available processed semesters and applicable academic metrics. Primary action: `View Results`. No direct edit/delete controls. |
| `UI-97-09` | **Student Result Detail** | Display student information, semester tabs, subject/component results, marks, grades, grade points, assigned/earned/eligible credits, applicable semester/cumulative metrics, official/calculated/effective distinctions, publication finality, historical policy binding and revision lineage. Display only metrics configured by the applicable policy. |
| `UI-97-10` | **Semester Result Directory** | Display course/batch/semester/exam-context result records, supported filters, finality and student-result navigation. No advanced analytics, prediction or institutional trend features. |
| `UI-97-11` | **Examination Attempt History** | Display preserved regular, supplementary, backlog and improvement attempts where applicable. Show effective attempt, policy-defined selection evidence, publication and revision history. No arbitrary frontend attempt-selection override. |
| `UI-97-12` | **Recalculation Intents** | Display deferred policy amendment intents, prior/target policy versions, authorized academic scope, status and history. Owner-only action for material impact preview. Authorized Admin read-only access. |
| `UI-97-13` | **Recalculation Impact Preview** | `COLLEGE_OWNER` only. Display exact affected academic scope, subject/semester/cumulative before-after values, blockers, unchanged results and dependencies according to actual backend contract. Require mandatory reason and explicit confirmation bound to server-generated impact/dependency digests. Reject stale or tampered confirmation. |
| `UI-97-14` | **Recalculation History** | Display authorized paginated recalculation run history, actor, reason, mode, status, policy versions and affected scope. |
| `UI-97-15` | **Recalculation Detail** | Display authorization evidence, before/after values, run outcome, historical/target policies, immutable predecessor/successor lineage, timestamps and audit evidence. Read-only. |

---

## Section E — Authorization

- **`COLLEGE_OWNER` and `COLLEGE_ADMIN`:** Standard result processing; policy-authorized routine discrepancy review; authorized result record reads; authorized recalculation history reads.
- **`COLLEGE_OWNER` ONLY:** Material historical recalculation impact preview; recalculation confirmation and execution.
- **`SUPER_ADMIN`:** No routine tenant result-processing or recalculation access.
- Neither Owner nor Admin may bypass mandatory academic integrity blockers or silently modify historical academic results.
- Frontend guards supplement, but never replace, backend authorization.

---

## Section F — Scope Exclusions

No backlog lifecycle management, automatic promotion, Academic Passport, advanced Analytics, student-facing result portal, official university marksheet generation or production deployment.
