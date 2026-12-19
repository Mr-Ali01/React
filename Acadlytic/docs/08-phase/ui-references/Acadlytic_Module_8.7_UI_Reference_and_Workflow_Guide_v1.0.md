# Acadlytic — Module 8.7 UI Reference and Workflow Guide v1.0

18 December 2026 · **DESIGN REVIEW ONLY — PENDING OWNER APPROVAL**

---

## 1. Baseline & Design Boundary

- **Backend Authority:** Modules 8.1–8.6 are implemented and focused-verified (`ResultValidationController`, `ResultCandidateController`, `ResultImportController`, V18–V23). Persistent DB remains at V22 (`127.0.0.1:3306/acadlytic`); `app.results.validation.auto-worker.enabled=false` remains preserved.
- **No Production Frontend Code Here:** This package authorizes UI reference design and workflow specification only. No React/TypeScript production code, DB migrations, worker activation, Master Context edits, or Git operations are included.
- **Synthetic Data Only:** All Student IDs, leading-zero Hall Tickets (`0007`, `0008`), filenames (`MSC_S3_demo.xlsx`), contexts (`EX-031`, `REL-014`), policies (`Demo CBCS v2`), marks, and counts in the 12 PNGs are synthetic examples.
- **Preserved Limitations:** `DV-08-04` (multi-instance worker profiling), `DV-08-11` (Phase 09 duplicate-contribution prevention), `DV-08-20`–`24` (Module 8.8 closure gates), `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `0/6` university export verification, and SPPU contradiction blocker remain preserved.

---

## 2. Proposed Navigation & `/college/results/validation/*` Route Inventory

Preserve the existing 9 `RESULT MANAGEMENT` sidebar items (`Overview`, `Result System Setup`, `Policy Library`, `Policy Assignments`, `Examination Contexts`, `Bulk Result Import`, `Manual Result Entry`, `Drafts & Staged Results`, `Governance Audit`) and add **one** consolidated group: **`Validation & Correction`**.

| Route Path | Screen(s) Covered | Subordinate Tabs / Drawers / Modals |
|---|---|---|
| `/college/results/validation` | `UI-87-01` Validation Dashboard | Summary KPIs, Recent Validation Activity, Discover Unvalidated action |
| `/college/results/validation/queue` | `UI-87-02` Validation Queue | Filter bar, paginated flagged partitions/issues, Bulk-Select launcher |
| `/college/results/validation/candidates/:candidateId/partitions/:partitionKey` | `UI-87-03` Candidate Validation Detail<br>`UI-87-04` Individual Correction Workspace<br>`UI-87-09` Mapping Correction<br>`UI-87-10` Warning Acknowledgment<br>`UI-87-11` Correction Revision History | Tabs: `Issues`, `Original vs Effective`, `Correction History`, `Readiness Evidence`; Drawers/Modals for `REPLACE`/`ADD`/`EXCLUDE`/`CONFLICT_RECONCILE`, `MAPPING_CORRECTION`, and `ACK_REQUIRED` acknowledgment/revocation |
| `/college/results/validation/bulk` | `UI-87-05` Limited Bulk Correction Grid<br>`UI-87-06` Bulk Correction Review | Step 1: Bounded Grid (<= 100 partitions, flagged observations only); Step 2: Server Dependency-Group Preview & Partial-Success Confirmation |
| `/college/results/validation/reimports` | `UI-87-07` Corrected File Reimport<br>`UI-87-08` Reimport Reconciliation | Step 1: Upload / Select Profile & Target Candidate; Step 2: `UNCHANGED`/`CHANGED`/`ADDED`/`OMITTED`/`CONFLICT`/`AMBIGUOUS` Reconciliation & Confirmation |
| `/college/results/validation/readiness` | `UI-87-12` Processing Readiness Queue | Partition readiness list (`READY_FOR_PROCESSING`, `NOT_READY`, `STALE`), digest inspector, Revalidate action (no Phase 09 calculation controls) |

---

## 3. Screen-to-Backend API Mapping (`ResultValidationController` & Existing Controllers)

| Screen ID & PNG | Primary Backend Endpoints & DTOs | Notes |
|---|---|---|
| **UI-87-01** (`01_validation-dashboard.png`) | `GET /api/v1/college/results/candidates` (`CandidateSummaryView`)<br>`GET /api/v1/college/results/validation/issues?currentOnly=true`<br>`POST /api/v1/college/results/validation/discover-unvalidated?limit=20` (`DiscoveryResult`) | Composes confirmed candidate list + current issues + `readiness` per visible partition (see Section 7 for summary endpoint gap). |
| **UI-87-02** (`02_validation-queue.png`) | `GET /api/v1/college/results/validation/issues` (`candidateId`, `partitionKey`, `severity`, `issueCode`, `currentOnly`, `page`, `size` -> `Page<ValidationIssueDetailView>`)<br>`GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/readiness` (`ReadinessDetailView`)<br>`POST /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/revalidate` (`RevalidateCommand` -> `RevalidateResult`) | Uses `expectedCandidateRevision`, `expectedCorrectionRevision`, and stable `idempotencyKey`. |
| **UI-87-03** (`03_candidate-validation-detail.png`) | `GET /api/v1/college/results/candidates/{id}` (`CandidateDetailView`)<br>`GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/readiness` (`ReadinessDetailView`)<br>`GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/validation-history` (`PartitionValidationHistoryView`) | Displays pinned policy, `EX-*`/`REL-*` sitting, `latestRun`, `unresolvedBlockingIssues`, `unacknowledgedWarnings`. |
| **UI-87-04** (`04_individual-correction-workspace.png`) | `POST /api/v1/college/results/candidates/{id}/corrections` (`IndividualCorrectionCommand` -> `IndividualCorrectionResult`) | Supports `REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE`, `CONFLICT_RECONCILE` with `expectedCandidateRevision`, `expectedCorrectionRevision`, `expectedCandidateVersion`, `idempotencyKey`, and non-blank `reason`. |
| **UI-87-05** (`05_limited-bulk-correction-grid.png`) | `GET /api/v1/college/results/validation/issues?currentOnly=true`<br>`POST /api/v1/college/results/validation/bulk-corrections/previews` (`BulkCorrectionPreviewCommand` -> `BulkCorrectionPreviewResult`) | Bounded to max `100` partitions; flagged observations only; exact decimal strings preserved. |
| **UI-87-06** (`06_bulk-correction-review.png`) | `POST /api/v1/college/results/validation/bulk-corrections/confirmations` (`BulkCorrectionConfirmCommand` -> `BulkCorrectionConfirmResult`) | Binds `previewDigest`, `selectedGroupIds`, per-operation `idempotencyKey`; displays `ELIGIBLE`/`BLOCKED`/`SKIPPED` group outcomes. |
| **UI-87-07** (`07_corrected-file-reimport.png`) | `POST /api/v1/college/results/imports` (multipart upload)<br>`GET /api/v1/college/results/mapping-profiles`<br>`POST /api/v1/college/results/validation/reimports/previews` (`ReimportReconcilePreviewCommand` -> `ReimportReconcilePreviewResult`) | Reuses Phase 07 upload, `DV-06-05` parser limits, and immutable profile versions. |
| **UI-87-08** (`08_reimport-reconciliation.png`) | `POST /api/v1/college/results/validation/reimports/confirmations` (`ReimportReconcileConfirmCommand` -> `ReimportReconcileConfirmResult`) | Binds `sourceDigest`, `mappingProfileId`/`version`, `selectedOperationKeys`, `expectedCandidateRevision`, `expectedCorrectionRevision`, `idempotencyKey`. `OMITTED` preserved; `EXCLUDED` conflicts blocked (`409`). |
| **UI-87-09** (`09_mapping-correction.png`) | `POST /api/v1/college/results/candidates/{id}/corrections` (`operation = MAPPING_CORRECTION`)<br>`GET /api/v1/college/results/mapping-profiles` / `POST /mapping-profiles/{id}/versions` | One-time mapping correction never mutates saved mapping profiles; only historically allocated Subjects/components selectable. |
| **UI-87-10** (`10_warning-acknowledgment.png`) | `POST /api/v1/college/results/candidates/{id}/warning-acknowledgments` (`WarningAckCommand` -> `WarningAckResult`)<br>`POST /api/v1/college/results/candidates/{id}/warning-acknowledgments/{ackId}/revoke` (`WarningRevokeCommand` -> `WarningAckResult`) | Only `WARNING` (`ACK_REQUIRED`) acknowledgeable; `BLOCKING` issues disabled (`409 RESULT_BLOCKING_NOT_ACKNOWLEDGEABLE`). |
| **UI-87-11** (`11_correction-revision-history.png`) | `GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/validation-history` (`PartitionValidationHistoryView`)<br>`GET /api/v1/college/results/candidates/{id}` | Read-only ordered `correctionRevisions`, `correctionEntries`, `validationRuns`, `acknowledgments`, and immutable V21 observations. |
| **UI-87-12** (`12_processing-readiness-queue.png`) | `GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/readiness` (`ReadinessDetailView`)<br>`POST /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/revalidate`<br>`POST /api/v1/college/results/validation/outbox/{outboxId}/retry` | Displays `READY_FOR_PROCESSING`, `NOT_READY`, `STALE`, `validationDigest`, `dependencyDigest`. **Zero Phase 09 calculation/processing triggers.** |

---

## 4. Functional Workflow & Action Eligibility Matrix

| Workflow / Action | Eligible State | Ineligible / Blocked State | Backend Enforcement |
|---|---|---|---|
| **Individual Correction (`REPLACE`/`ADD`/`MAPPING_CORRECTION`/`EXCLUDE`/`CONFLICT_RECONCILE`)** | Confirmed partition (`CONFIRMED` or `PARTIALLY_CONFIRMED`), matching `expectedCandidateRevision`, `expectedCorrectionRevision`, `expectedCandidateVersion`, non-blank `reason` | Unconfirmed (`DRAFT`/`PREVIEWED`/`BLOCKED`), stale revision/version (`409`), duplicate `ADD` target, unauthorized mapping, missing conflict target (`DV-08-12`) | `ResultCorrectionAndIssueService.applyIndividualCorrection` |
| **Warning Acknowledgment / Revocation** | Latest `COMPLETED` run, matching `policyVersionId`, `severity == WARNING` (`ACK_REQUIRED`), non-blank `reason` | `BLOCKING` issue (`409`), stale run (`409`), already acknowledged (`409`), concurrent version mismatch on revoke (`409`) | `ResultCorrectionAndIssueService.acknowledgeWarning` / `revokeWarningAcknowledgment` |
| **Bulk Correction Preview & Confirm** | <= `100` partitions, flagged observations only, matching `previewDigest` and `selectedGroupIds` | > `100` partitions (`400`), stale `previewDigest` (`409`), blocked dependency group (reported `BLOCKED`, never silently skipped) | `ResultBulkCorrectionService` |
| **Reimport Reconciliation Preview & Confirm** | Confirmed target candidate + valid XLSX/CSV + explicit operation selection + matching `sourceDigest` | Excluded observation conflict (`409 RESULT_REIMPORT_EXCLUDED_CONFLICT`), `AMBIGUOUS` identity, stale `previewDigest` (`409`) | `ResultReimportReconciliationService` |
| **Manual Revalidation & Outbox Retry** | Confirmed partition (`revalidate`) or `FAILED` outbox row (`retry`) in current College | Unconfirmed partition (`404`), non-`FAILED` outbox row (`409`), stale revision (`409`) | `ResultValidationOrchestrator` |

---

## 5. Permission & Error-State Matrix

- **Role & Tenant Guards:**
  - `COLLEGE_OWNER` and `COLLEGE_ADMIN`: Authorized for all `/college/results/validation/*` routes within their own locked `collegeId`.
  - `SUPER_ADMIN`: **No routine tenant correction access** (`403 Forbidden` from `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`); UI hides/redirects College validation routes.
  - Cross-tenant candidate/outbox IDs: Backend returns `404 Not Found` (`RESULT_STAGING_NOT_FOUND` / `OUTBOX_NOT_FOUND`).
- **Required UI States (Every Screen):**
  - **Loading:** Skeleton rows/cards; mutation submit buttons disabled during in-flight requests to prevent duplicate submissions.
  - **Empty / Filtered Empty:** Clear empty-state message with "Reset filters" or "Discover unvalidated partitions" CTA.
  - **Feature Disabled (`404` / `FEATURE_DISABLED`):** Reuses `isResultFeatureDisabledError()` banner explaining Results/Validation module is disabled.
  - **Stale Concurrency (`409 RESULT_VALIDATION_STALE` / `RESULT_READINESS_STALE` / `RESULT_ACKNOWLEDGMENT_STALE`):** SweetAlert2 warning; **preserves all unsaved user form/grid inputs** and offers explicit "Reload latest revision" action without silent overwrite.
  - **Success Feedback:** SweetAlert2 success toast/modal triggered **only after HTTP 2xx** backend confirmation; targeted TanStack Query invalidation (`['results', 'validation', ...]`, `['results', 'candidates', id]`).
  - **Decimal & Identifier Fidelity:** All numeric mark/credit/SGPA values handled as exact decimal strings (never JS `Number` rounding); Hall Tickets (`0007`, `0008`) rendered as verbatim strings; blank, `0`, `AB`, `WH`, `NA` rendered with distinct badges.

---

## 6. Applicable `AC-87` Acceptance Criteria & Reused Phase 07 Components

- **`DV-08-15` / `AC-87` Traceability:**
  - **AC-87-01 (Navigation & Shell):** Existing `AppLayout` + `RESULT MANAGEMENT` sidebar with 1 consolidated `Validation & Correction` group; `/college/results/validation/*` routes guarded by `RoleGuard`.
  - **AC-87-02 (Validation Queue & Detail):** `GET /validation/issues`, `GET .../readiness`, `GET .../validation-history` with `BLOCKING`, `ACK_REQUIRED`, `ADVISORY`, `INFO` badges and original vs effective comparison.
  - **AC-87-03 (Individual & Mapping Corrections):** Full `REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE`, `CONFLICT_RECONCILE` support with `expectedCandidateRevision`, `expectedCorrectionRevision`, `expectedCandidateVersion`, `idempotencyKey`, and input preservation on `409`.
  - **AC-87-04 (Limited Bulk Correction Grid & Review):** <= `100` partitions cap, flagged-only editing, dependency-group preview, partial-success confirmation receipts.
  - **AC-87-05 (Corrected File Reimport & Reconciliation):** Reuses Phase 07 upload, `DV-06-05` limits, `MappingProfilesPage` immutable versioning, `UNCHANGED`/`CHANGED`/`ADDED`/`OMITTED`/`CONFLICT`/`AMBIGUOUS` review, `OMITTED` preservation, `EXCLUDED` conflict block.
  - **AC-87-06 (Warning Acknowledgment & History):** `ACK_REQUIRED` ack/revoke with mandatory reason & `expectedVersion`; `BLOCKING` non-waivable; read-only `correctionRevisions` & `validationRuns`.
  - **AC-87-07 (Processing Readiness Queue):** `READY_FOR_PROCESSING`, `NOT_READY`, `STALE` states + `validationDigest` / `dependencyDigest` inspection + `revalidate` / `retry` / `discover` with zero Phase 09 processing triggers.
- **Reused Phase 07 Components & Services:**
  - `AppLayout`, `RoleGuard`, `resultService.ts` (`unwrapResult`, `isResultFeatureDisabledError`, `generateIdempotencyKey`), TanStack Query `queryKeys.ts`, SweetAlert2 conventions, `BulkResultImportPage` upload/profile-versioning patterns, `CandidateDetailPage` provenance/receipts/retention-hold badges.

---

## 7. Existing Backend Contract Gaps (Documented Without Inventing Backend)

1. **No Cross-Candidate Readiness / Dashboard Summary List Endpoint:**
   - `ResultValidationController` currently exposes per-partition `GET /candidates/{id}/partitions/{partitionKey}/readiness` and cross-candidate `GET /validation/issues`, while `ResultCandidateController` exposes `GET /candidates`.
   - **Module 8.7 UI Strategy:** `UI-87-01` (Validation Dashboard) and `UI-87-12` (Processing Readiness Queue) compose `GET /candidates` (filtered to `CONFIRMED` / `PARTIALLY_CONFIRMED`) + `GET /validation/issues?currentOnly=true` + batched `GET .../readiness` queries for visible rows, OR (if separately authorized during Module 8.7 implementation) add a read-only `GET /api/v1/college/results/validation/readiness` paginated query endpoint.
2. **No Validation Outbox List Endpoint:**
   - `POST /validation/outbox/{outboxId}/retry` exists, while outbox entries are currently returned on enqueue/revalidation/acknowledge responses rather than a standalone `GET /validation/outbox` list endpoint. `UI-87-12` surfaces retry actions using the outbox ID from `PartitionValidationHistoryView` / mutation responses unless a read-only list endpoint is separately authorized.

---

## 8. Reference Asset Inventory (`docs/08-phase/ui-references/`)

1. `01_validation-dashboard.png`
2. `02_validation-queue.png`
3. `03_candidate-validation-detail.png`
4. `04_individual-correction-workspace.png`
5. `05_limited-bulk-correction-grid.png`
6. `06_bulk-correction-review.png`
7. `07_corrected-file-reimport.png`
8. `08_reimport-reconciliation.png`
9. `09_mapping-correction.png`
10. `10_warning-acknowledgment.png`
11. `11_correction-revision-history.png`
12. `12_processing-readiness-queue.png`
13. `Acadlytic_Module_8.7_UI_Reference_and_Workflow_Guide_v1.0.md`
