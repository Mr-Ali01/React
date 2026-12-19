# Acadlytic — Module 9.7 Consolidated Frontend Specification v1.0

**Module:** 9.7 — Result Processing, Result Records & Historical Recalculation Frontend  
**Phase:** 09 — Result Processing & Calculation  
**Status:** SPECIFICATION & READ-ONLY INSPECTION — OWNER REVIEW REQUIRED  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Controlling Functional Baseline:** [Acadlytic_Module_9.7_Approved_Functional_Working_Flow_v1.0.md](file:///C:/React/Acadlytic/docs/09-phase/Acadlytic_Module_9.7_Approved_Functional_Working_Flow_v1.0.md)

---

## 1. Repository Inspection Findings

### 1.1 Controlling Documentation Inspected
- **Phase 07–09 Research & Architecture (`docs/07-phase/`):**
  - `Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md` (`RC-01`–`35`, `RI-01`–`26`)
  - `Acadlytic_Phase_07_R1_Consolidated_Evidence_and_R2_Final_Reconciliation_v1.0.md`
  - `Acadlytic_Phase_07_R3_R4_Consolidated_Shared_Architecture_Design_v1.0.md` (`RA-01`–`12`)
  - `Acadlytic_Phase_07_Final_Functional_Specification_v1.0.md`
- **Phase 09 Controlling Baseline (`docs/09-phase/`):**
  - `Acadlytic_Phase_09_Final_Functional_Specification_v1.0.md` (`BD-09-01`–`27`, `IG-09-01`–`16`)
  - `Acadlytic_Phase_09_Consolidated_Technical_Implementation_Plan_v1.1.md` (`OBS-09-01`–`07`)
  - Approved Modules `9.1`–`9.6` Implementation & Final Focused Verification Reports (`v1.0` / `v1.1` / `9.5 Addendum v1.2`).
- **Backend Controllers Inspected (`backend/src/main/java/com/acadlytic/modules/results/controller/`):**
  - Phase 07–08: `CollegeResultGovernanceController`, `CollegeResultPolicyController`, `CollegeResultReferenceController`, `ResultCandidateController`, `ResultImportController`, `ResultManualEntryController`, `ResultValidationController`.
  - Phase 09: `ResultProcessingController` (`/api/v1/college/results/processing/*`), `ResultRecalculationController` (`/api/v1/college/results/recalculation/*`).
  - **Finding:** No `ResultRecordsController` exists in the repository yet.
- **Frontend Architecture Inspected (`frontend/src/`):**
  - Routing: `frontend/src/routes/index.tsx` (lines 401–471 cover `/college/results/*` under `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` + `CollegeApprovalGuard`).
  - Navigation: `frontend/src/config/navigation.ts` (lines 335–385) already has `ca-results` (`Result Management`), `ca-result-validation` (`Validation & Correction`), and disabled placeholders `ca-result-processing` and `ca-academic-records` (`available: false`), plus `ca-backlogs`, `ca-academic-passport`, `ca-analytics` (`available: false`).
  - Feature-gate handling: `frontend/src/services/resultService.ts` (`isResultFeatureDisabledError`), `frontend/src/components/results/ResultStatusBadge.tsx` (`FeatureUnavailableState`), `frontend/src/services/resultValidationService.ts` (`unwrap` envelope helper).

---

## 2. Actual Navigation and Route Mapping

Preserving all existing Phase 07–08 routes (`/college/results`, `/setup`, `/policies`, `/assignments`, `/contexts`, `/imports`, `/mapping-profiles`, `/manual-entry`, `/drafts`, `/candidates/:candidateId`, `/validation/*`, `/audit`), Module 9.7 activates three navigation groups under `Examination Management` in `frontend/src/config/navigation.ts`:

| Sidebar Group | Sidebar Item | Route | Covered Workflows (`UI-97-*`) |
|---|---|---|---|
| **Result Processing** | Processing Dashboard | `/college/results/processing` | `UI-97-01` |
| **Result Processing** | Processing Queue | `/college/results/processing/queue` | `UI-97-02`, `UI-97-03` (Preview modal/subview) |
| **Result Processing** | Processing History | `/college/results/processing/history` | `UI-97-04`, `UI-97-05` (Receipt subroute `/history/:requestId`) |
| **Result Processing** | Discrepancy Management | `/college/results/processing/discrepancies` | `UI-97-06`, `UI-97-07` (Detail subroute `/discrepancies/:revisionId`) |
| **Result Records** | Student Results | `/college/results/records/students` | `UI-97-08`, `UI-97-09` (`/records/students/:enrollmentId`), `UI-97-11` (Attempts tab/subroute `/records/students/:enrollmentId/attempts`) |
| **Result Records** | Semester Results | `/college/results/records/semesters` | `UI-97-10` |
| **Historical Recalculation** | Recalculation Intents | `/college/results/recalculation/intents` | `UI-97-12`, `UI-97-13` (Owner-only Impact Preview subview/dialog) |
| **Historical Recalculation** | Recalculation History | `/college/results/recalculation/history` | `UI-97-14`, `UI-97-15` (Detail subroute `/recalculation/history/:runId`) |

`ca-backlogs`, `ca-academic-passport`, and `ca-analytics` remain `available: false` (`Soon`).

---

## 3. `UI-97-01`–`15` Screen-Wise API Contract Mapping

| Screen ID | Workflow | Target Backend Endpoint(s) | Status |
|---|---|---|---|
| `UI-97-01` | Processing Dashboard | `GET /api/v1/college/results/processing/dashboard` | **Available** |
| `UI-97-02` | Processing Queue | `GET /api/v1/college/results/processing/eligible-partitions` | **Partial** (missing filter params) |
| `UI-97-03` | Processing Preview & Confirm | `POST /api/v1/college/results/processing/preview`, `POST /api/v1/college/results/processing/confirm` | **Available** |
| `UI-97-04` | Processing History | `GET /api/v1/college/results/processing/requests` | **Available** |
| `UI-97-05` | Processing Receipt Detail | `GET /api/v1/college/results/processing/requests/{requestId}`, `POST /api/v1/college/results/processing/requests/{requestId}/retry-failed` | **Available** |
| `UI-97-06` | Discrepancy Management | `GET /api/v1/college/results/processing/discrepancies/queue` | **Missing** (needs auth) |
| `UI-97-07` | Discrepancy Detail | `GET /api/v1/college/results/processing/discrepancies/{revisionId}`, `GET .../discrepancies?revisionId=`, `POST .../discrepancies/review` | **Partial** (detail read missing) |
| `UI-97-08` | Student Result Directory | `GET /api/v1/college/results/records/students` | **Missing** (needs auth) |
| `UI-97-09` | Student Result Detail | `GET /api/v1/college/results/records/students/{enrollmentId}` | **Missing** (needs auth) |
| `UI-97-10` | Semester Result Directory | `GET /api/v1/college/results/records/semesters` | **Missing** (needs auth) |
| `UI-97-11` | Examination Attempt History | `GET /api/v1/college/results/records/students/{enrollmentId}/attempts` | **Missing** (needs auth) |
| `UI-97-12` | Recalculation Intents | `GET /api/v1/college/results/recalculation/intents` | **Available** |
| `UI-97-13` | Recalculation Impact Preview | `POST /api/v1/college/results/recalculation/preview`, `POST /api/v1/college/results/recalculation/confirm` | **Available** (`COLLEGE_OWNER` only) |
| `UI-97-14` | Recalculation History | `GET /api/v1/college/results/recalculation/runs` | **Available** |
| `UI-97-15` | Recalculation Detail | `GET /api/v1/college/results/recalculation/runs/{runId}` (+ attempt/revision outcomes) | **Partial** (outcomes list missing) |

---

## 4. Available vs Missing Backend Read APIs

- **Available & Verified (Modules 9.5–9.6):** Dashboard summary, eligible partition pagination, preview/confirm orchestration, request history & receipt detail, retry-failed, discrepancy review submission & review audit list, deferred `V20` intents list, Owner-only recalculation preview/confirm, and recalculation run history.
- **Missing / Partial Read APIs (Per `BD-97-13`, Not Yet Implemented):**
  1. Server-side filter parameters on `GET /processing/eligible-partitions` (academic year, course, batch, semester, exam context, publication release, student/hall-ticket search).
  2. Paginated discrepancy queue (`GET /processing/discrepancies/queue`) and discrepancy detail (`GET /processing/discrepancies/{revisionId}`) exposing official vs calculated vs effective subject/component values, `attempt.version`, and policy disposition.
  3. Complete `ResultRecordsController` read-only endpoints under `/api/v1/college/results/records/*` (gated by `app.results.records.enabled=true`).
  4. Per-attempt outcome/lineage details on `GET /recalculation/runs/{runId}`.

---

## 5. Minimal Proposed Backend Read Extensions (Requiring Separate Authorization)

Per `BD-97-13`, **no backend code was added**. Before Module 9.7 implementation begins, the Owner is requested to authorize one minimal, read-only backend extension slice:
1. Extend `ResultProcessingController`: add optional filter params to `GET /eligible-partitions`, add `GET /discrepancies/queue`, and add `GET /discrepancies/{revisionId}` (read-only, `COLLEGE_OWNER`/`COLLEGE_ADMIN`, `app.results.processing.enabled=true`).
2. Add read-only `ResultRecordsController` (`@ConditionalOnProperty(name = "app.results.records.enabled", havingValue = "true")`, `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`) with `GET /students`, `GET /students/{enrollmentId}`, `GET /semesters`, and `GET /students/{enrollmentId}/attempts`, querying `V24` authoritative tables only (never mutating `V1`–`V24` or enabling feature gates by default).
3. Enrich `GET /recalculation/runs/{runId}` with immutable successor revision/attempt outcome rows linked by `recalculation_run_id`.

---

## 6. Reusable Frontend Components & Design Conventions

- **Layout & Chrome:** `PageContainer`, `PageHeader`, `AppLayout`, `Sidebar` (`frontend/src/components/`).
- **UI & Results Primitives:** `DashboardCard`, `KpiCard`, `EmptyState`, `UnavailableState`, `FeatureUnavailableState`, `ResultCard`, `ResultStatusBadge`, `DecimalTextInput`, `Button`, `LoadingSpinner`, `SweetAlert2` (`Swal.fire`) for confirmation/feedback, `TanStack Query` + `Axios` (`apiClient` with CSRF interceptor) + `Zod` validation.
- **Formatting & Fidelity (`BD-97-12`):** Render Hall Ticket numbers and codes as strings (preserving leading zeros), render all marks/credits/SGPA/CGPA from backend `DecimalText` / strings without floating-point coercion, and hide unconfigured metrics (`BD-97-05`).

---

## 7. Role-Access & Feature-Gate Matrix

| Capability | `COLLEGE_OWNER` | `COLLEGE_ADMIN` | `SUPER_ADMIN` | Feature Gate |
|---|---|---|---|---|
| Processing Dashboard, Queue, Preview, Confirm, History, Retry | Allowed | Allowed | Denied (`403`) | `app.results.processing.enabled` |
| Discrepancy Queue, Detail & Policy-Permitted Review | Allowed | Allowed | Denied (`403`) | `app.results.processing.enabled` |
| Student Results, Semester Results, Attempt History (Read-Only) | Allowed | Allowed | Denied (`403`) | `app.results.records.enabled` |
| Recalculation Intents & History (Read-Only) | Allowed | Allowed | Denied (`403`) | `app.results.processing.enabled` |
| Recalculation Impact Preview & Confirmation | **Allowed** | **Denied (`403`)** | **Denied (`403`)** | `app.results.processing.enabled` |

When backend returns `404`/`503` feature-disabled (`isResultFeatureDisabledError`), frontend renders `FeatureUnavailableState` cleanly without crashing.

---

## 8. Screen-Wise UI Reference Generation Requirements

Before production frontend coding in Module 9.7 implementation, generate/review UI reference mocks covering all `UI-97-01`–`15` workflows (following the `docs/07-phase/ui-references/` and `docs/08-phase/ui-references/` pattern):
- Processing group: Dashboard, Queue with blocked-row lockouts & explicit selection, Preview modal/view with dependency groups, History & Receipt detail with retry, Discrepancy queue & official-vs-calculated detail.
- Records group: Student Result directory (leading-zero Hall Tickets), Student Result detail (semester tabs, policy-configured metrics only, official/calculated/effective badges, revision lineage), Semester Result directory, Attempt History (regular/supp/backlog/improvement + selection evidence).
- Recalculation group: Intents list (Owner-only preview button hidden/disabled for Admin), Owner-only Impact Preview (before/after deltas + digest binding), History & Read-only Detail.

---

## 9. Focused Verification Requirements (For Module 9.7 Implementation Stage)

- **Vitest / React Testing Library:** Role-guard tests (`COLLEGE_ADMIN` blocked from Recalculation Impact Preview/Confirm; `SUPER_ADMIN` blocked from all tenant result routes), `FeatureUnavailableState` rendering when Phase 09 gates are disabled, leading-zero Hall Ticket & exact `DecimalText` rendering, blocked/stale partition non-selectability, digest-bound preview confirmation, mandatory discrepancy reason, and zero edit/delete controls on Result Records.
- **TypeScript & Production Build:** `npx tsc --noEmit` and `npm run build` must pass cleanly.

---

## 10. Research Traceability & Preserved Limitations

- **Traceability:** Preserves `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `BD-09-01`–`27`, `IG-09-01`–`16`, and `BD-97-01`–`13`.
- **Preserved Limitations & Gates:** Persistent `127.0.0.1:3306/acadlytic` remains at `V23` (`83` tables); `V1`–`V24` migrations immutable; `app.results.processing.enabled` and `app.results.records.enabled` remain disabled by default; `EXT-07-01`–`02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`, and mandatory Module 9.8 closure gates (`IMPORT_OFFICIAL` end-to-end processing, integrated concurrency/recovery, inherited-only verification, Stage 3 dataset) remain preserved.
