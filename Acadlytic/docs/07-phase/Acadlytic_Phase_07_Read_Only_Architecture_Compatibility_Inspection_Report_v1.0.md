# Acadlytic Phase 07 — Read-Only Architecture Compatibility Inspection v1.0

17 December 2026

## Verdict and baseline

Phase 05–06 provides reusable identity, tenant boundaries, curriculum provenance, placement history and import workflow patterns. Phase 07 requires result-specific staging, authority, examination context and policy resolution contracts. Phase 09 requires a separate authoritative attempt and revision model. Treating affiliation as result authority or semester placement as an attempt would conflict with the existing architecture.

Read-only Git inspection found `main` at `94d568c6fcc5feeabeb6742ab1b4373a5418ba3e`, matching the local `origin/main` reference. The Acadlytic index and working tree were clean at intake. Two untracked sibling `resultPoint` files are outside scope. Repository migrations end at V17. A read-only local database query confirmed MySQL 8.4.0, schema `acadlytic`, latest successful Flyway V17 and 44 base tables. A targeted table-name check found no examination, result, assessment, regulation, policy or authority tables. This corroborates the inspected code rather than proving all capabilities absent by name alone.

The owner supplied RC-01–35 and RI-01–26 as approved. The exact numbered decision texts were not located in the inspected repository, so clause-by-clause traceability is UNVERIFIED. Inspected local references include the [Result Import](../09-development/feature-specifications/result-import.md), [Result Validation](../09-development/feature-specifications/result-validation.md) and [Result Processing](../09-development/feature-specifications/result-processing.md) specifications and the [Master Context](../00-project-overview/ACADLYTIC_MASTER_CONTEXT.md) roadmap §13.2. External university evidence was not inspected. This is read-only source and database evidence, with no runtime behavior or regression tests executed.

## Consolidated compatibility matrix

Final Git inspection also observed a working-tree edit to `frontend/src/pages/admin/CollegeReviewDetailPage.tsx` that appeared after intake. The inspection wrote only this report.

| Area | Status | Phase dependency |
| --- | --- | --- |
| RA-01 Student identifiers and Hall Tickets | EXTENSION_REQUIRED | 07 capture, 08 match, 09–11 stable identity |
| RA-02 Affiliation versus academic authority | CONFLICT | 07–09 resolution and persistence, 11–12 provenance |
| RA-03 Affiliated, autonomous and independent Colleges | EXTENSION_REQUIRED | 07–09 context/authorization, 12 grouping |
| RA-04 Examination contexts | NEW_CAPABILITY_REQUIRED | 07 capture, 08 validate, 09 attempts, 10–12 consumers |
| RA-05 Historical placement and attempts | EXTENSION_REQUIRED | 08 attribution, 09 attempt storage, 10–12 history |
| RA-06 Revision, revaluation, correction and cancellation | NEW_CAPABILITY_REQUIRED | 08 review, 09 authoritative mutation, 10–13 propagation |
| RA-07 Duplicates, transactions, idempotency and concurrency | EXTENSION_REQUIRED | 07–09 staging and commits, 10 safe projections, 13 regression |
| RA-08 Curriculum versioning, equivalence and allocations | EXTENSION_REQUIRED | 08 matching, 09 persistence, 10–12 reproducibility |
| RA-09 Components, credits, maximum marks and decimals | NEW_CAPABILITY_REQUIRED | 07 capture, 08 validation, 09 calculation, 10–12 interpretation |
| RA-10 Spreadsheet mapping and shared staging | EXTENSION_REQUIRED | 07 staging, 08 shared validation, 09 explicit commit, 13 file-format checks |
| RA-11 Tenant isolation, authorization, audit and private files | REUSABLE | 07–13 security boundary and regression |
| RA-12 Phase 05–06 architecture compatibility | EXTENSION_REQUIRED | 07–09 core, 10–12 read models, 13 hardening |

## Inspection evidence and proposed minimum extensions

V13–V17 line references correspond to the named migration files in `backend/src/main/resources/db/migration/`. Java references name the source class and line under `backend/src/main/java/com/acadlytic/`. Frontend paths are repository-relative.

### RA-01 · Student identifiers and Hall Tickets

**Inspected evidence** Immutable College-scoped Student code and College-unique enrollment ticket. Corrections are audited. Current ticket and case-insensitive lookup cannot distinguish previous or issuer-scoped identifiers. Numeric spreadsheet conversion can lose zeros.

**Source references** V17:148–188,213–245; StudentIdGeneratorService.java:43–145; HallTicketService.java:54–80,84–154; StudentEnrollmentRepository.java:26–28.

**Proposed minimum extension** Preserve existing identity and uniqueness. Keep the raw ticket as text. Resolve to a tenant-owned enrollment using approved context. Add scoped historical aliases only where required, and route ambiguity to review.

**Dependencies** 07 capture, 08 match, 09–11 stable identity.

### RA-02 · Affiliation versus academic authority

**Inspected evidence** Reconciled affiliation and university-course links drive catalog discovery and adoption. A global PLATFORM_DEFAULT template, its publisher and a College affiliation do not specify who issues or governs a result. Direct reuse as authority would reinterpret history on affiliation change.

**Source references** V14:30–37; V15:90–108; College.java:92–98; UniversityMasterService.java:158–185; CourseAdoptionService.java:129–176,366–433.

**Proposed minimum extension** Keep authority separate and effective-dated, preserve resolved authority on exam/release context, and retain source provenance. Keep College as the tenant boundary.

**Dependencies** 07–09 resolution and persistence, 11–12 provenance.

### RA-03 · Affiliated, autonomous and independent Colleges

**Inspected evidence** The catalog has autonomous classifications, and an affiliated offering predicate admits AFFILIATED_COLLEGE and ALL. Local customization and catalog classification do not establish College result-issuing power. A missing University link is ambiguous.

**Source references** UniversityType.java:3–9; CentralCourseOfferingScope.java:3–11; CourseAdoptionService.java:138–146,397–432; V16:13.

**Proposed minimum extension** Add configured authority coverage for the applicable College, Course and regulation with effective dates and explicit permissions. Preserve adoption gates. Review missing or overlapping assignments without institutional hardcoding.

**Dependencies** 07–09 context/authorization, 12 grouping.

### RA-04 · Examination contexts

**Inspected evidence** Academic Year and semester placement exist; runtime assessment session and release were not located. Regular, supplementary and improvement cannot be inferred from admission dates. Backlog status is not an attempt key.

**Source references** V17:17–75,213–284; SemesterPromotionService.java:99–137,188–225; frontend/src/config/navigation.ts:334–336.

**Proposed minimum extension** Introduce controlled exam contexts and separate release provenance. Bind each row explicitly where a file mixes contexts, and resolve ambiguities before processing.

**Dependencies** 07 capture, 08 validate, 09 attempts, 10–12 consumers.

### RA-05 · Historical placement and attempts

**Inspected evidence** One placement per enrollment/semester and historical subject allocations preserve progression. Current section and electives can change. Multiple sittings for a historical paper have a different cardinality from placements.

**Source references** V17:251–310; SemesterPromotionService.java:188–225; StudentLifecycleService.java:428–445; StudentSubjectAllocationService.java:226–307.

**Proposed minimum extension** Link attempts to historically applicable enrollment and allocation plus examination context. Freeze relevant facts, review missing history, and never create admissions or derive attempts from file order.

**Dependencies** 08 attribution, 09 attempt storage, 10–12 history.

### RA-06 · Revision, revaluation, correction and cancellation

**Inspected evidence** Lifecycle/audit and Hall Ticket corrections establish audited administrative changes. No result-specific revision ledger or cancellation semantics were located. A new sitting differs from a revision to an existing attempt.

**Source references** V17:312–337; HallTicketService.java:116–154; Result Processing specification §§16–20.

**Proposed minimum extension** Give attempts stable identity. Append revisions and explicit cancellation/supersession with reason, actor, source, effective outcome and version check or locked pointer. Keep earlier revisions queryable and permit downstream reconciliation.

**Dependencies** 08 review, 09 authoritative mutation, 10–13 propagation.

### RA-07 · Duplicates, transactions, idempotency and concurrency

**Inspected evidence** Admission uses source SHA-256 metadata, job claims, row fences and atomic admission/status updates. The unique row key is job plus row number. File hash and row fence do not identify the same business result across different jobs.

**Source references** V17:340–396; StudentImportService.java:188–270,325–367; StudentImportRowExecutor.java:115–175,188–245,252–285.

**Proposed minimum extension** Use tenant-scoped business uniqueness and processing receipts. Distinguish file replay, row retry, same fact and conflicting outcome. Commit the revision and receipt together, reuse lock-order discipline and test concurrent jobs across instances.

**Dependencies** 07–09 staging and commits, 10 safe projections, 13 regression.

### RA-08 · Curriculum versioning, equivalence and allocations

**Inspected evidence** Published versions and cloned drafts, central provenance and allocation snapshots are reusable. Code/name similarity or common provenance alone cannot establish paper equivalence. Current operational-usage check delegates to Batch usage.

**Source references** V13:31–60,121–148; AcademicCurriculumService.java:199–218,235–324; CurriculumSubject.java:84–102; StudentSubjectAllocationService.java:405–411; OperationalCurriculumUsageCheckService.java:24–28.

**Proposed minimum extension** Match within pinned curriculum and historical allocation. Add approved, scoped and effective-dated equivalence only where needed and persist the selected mapping. Protect versions and mappings referenced by authoritative results.

**Dependencies** 08 matching, 09 persistence, 10–12 reproducibility.

### RA-09 · Components, credits, maximum marks and decimals

**Inspected evidence** Assignment credits use DECIMAL(4,2) and marks DECIMAL(6,2), with BigDecimal in the entity. Existing snapshots carry subject-level totals. Component thresholds, optional components, weights and rounding rules are absent from this model.

**Source references** V13:109,134–136; V17:297–299; CurriculumSubject.java:92–98; Result Validation specification §§18–22.

**Proposed minimum extension** Version component definitions and policy. Preserve raw token and validated decimal, distinguish zero, blank, absent and withheld, and agree scale, rounding and aggregation before processing. Avoid binary floating-point for authoritative marks.

**Dependencies** 07 capture, 08 validation, 09 calculation, 10–12 interpretation.

### RA-10 · Spreadsheet mapping and shared staging

**Inspected evidence** OpenCSV/POI, strict normalized mappings, templates, row diagnostics, input safeguards and candidate invalidation are reusable patterns. Admission DTOs, first-sheet reading and capacity-based validation are admission-specific.

**Source references** StudentImportSpreadsheetHelper.java:45–65,125–151,311–422,430–518; CollegeStudentImportController.java:72–79,126–147; frontend/src/pages/students/BulkStudentImportPage.tsx:63–190.

**Proposed minimum extension** Keep file and manual entry as input adapters into a single result staging schema/review flow. Retain raw fields and source location, context defaults and row overrides. Bind preview to file, mapping, context and policy revision so stale previews cannot proceed.

**Dependencies** 07 staging, 08 shared validation, 09 explicit commit, 13 file-format checks.

### RA-11 · Tenant isolation, authorization, audit and private files

**Inspected evidence** Session/CSRF, tenant eligibility and locks, audit recording and private storage/download are reusable. Student document allowlists do not validate spreadsheets. Admission roles alone do not define who can confirm or revise results.

**Source references** SecurityConfig.java:68–112; AcademicTenantSupport.java:55–75,157–169; CollegeStudentController.java:44–45,131–149; StudentDocumentService.java:65–87,118–131; DocumentValidator.java:28–87; LocalFileSystemDocumentStorageService.java:122–130.

**Proposed minimum extension** Apply resource-level tenant and authority checks to staging, downloads, search, confirmation and revisions. Define permissions and retention, validate files by format, and retain authorized audit provenance without raw marks or personal details in operational logs.

**Dependencies** 07–13 security boundary and regression.

### RA-12 · Phase 05–06 architecture compatibility

**Inspected evidence** The catalog → local curriculum → Batch → enrollment → placement/allocation dependency supports additive results. Admission transactions and mutable current placement are inappropriate result persistence boundaries.

**Source references** V13–V17; OperationalCurriculumUsageCheckService.java:24–28; frontend/src/services/api.ts:106–112; frontend/src/hooks/useStudents.ts:33–51; frontend/src/hooks/useFormFeedback.ts:14–57; Master Context §13.2.

**Proposed minimum extension** Keep staged intent and authoritative outcomes separate. Reuse tenant-scoped IDs and UI patterns. Extend usage protection and publish a single effective-outcome contract for downstream views. Result validation must have no admission or progression side effects.

**Dependencies** 07–09 core, 10–12 read models, 13 hardening.


## Result Policy and common staging

**Policy compatibility.** The inspected production domain had no Global, Course or Regulation-level Result Policy resolver or immutable policy revision. Curriculum supplies academic structure and subject-level baselines. Resolve authority, scope, effective period and override precedence explicitly. Confirm whether policies compose, where overrides apply, and what constitutes ambiguity from the approved decisions. Persist the selected policy revision with validated and processed facts, and retain the values needed to reproduce historical evaluation. There is no proposed hardcoded precedence or university-specific formula.

**Shared staging.** A proposed common row carries tenant, input origin, source job/file/row or manual entry revision, raw and normalized fields, release/context, policy revision, validation evidence and processing state. Phase 07 stages intent. Phase 08 resolves and reviews it. Phase 09 alone mutates authoritative attempts and revisions. Manual entry and file input should traverse the same rules and confirmation controls. Keep raw payload retention separate from durable academic provenance so staging cleanup cannot remove the evidence needed to interpret a committed result.

| Downstream phase | Contract required from Phases 07–09 |
| --- | --- |
| 10 Backlog Lifecycle Tracking | Effective outcomes, approved equivalence, attempt chronology and deterministic reconciliation when revisions or cancellations change the effective result. |
| 11 Academic Passport | Immutable Student identity and readable enrollment, placement, attempt and revision history with authority provenance. |
| 12 College Academic Analytics | Tenant-scoped context and cohort dimensions, recorded policy and denominator rules, and effective results without revision double counting. |
| 13 End-to-End Integration & Release Hardening | Migration and historical backfill guardrails if later approved, cross-tenant and role regression, cross-job concurrency/replay, file-resource controls, revision rebuild and production security verification. |

## Reusable components

| Component | Reuse boundary |
| --- | --- |
| Student, enrollment, Batch, curriculum and allocations | Stable identifiers and historical matching. Preserve the tenant and version scopes. |
| Course adoption and curriculum lifecycle | Catalog provenance, versioning and usage checks. Result authority and equivalence need their own rules. |
| Spreadsheet helper and Student import job/row patterns | Format readers, mapping diagnostics, staging, fences, resume and reports. Use result-specific DTOs, repositories and commit rules. |
| Bulk Import, Student Registration, shared forms and SweetAlert2 | Candidate management, editable mapping, field errors, acknowledgement and pending states. Result validation and commit contracts remain explicit. |
| Tenant/audit helpers, credentialed API client and storage | Session and CSRF, role and resource checks, private evidence, audit and attachment delivery. Add source retention and result-operation permissions. |

## Material gates and deferred risks

Authority/regulation resolution, result attempt and revision identity, policy precedence/freeze point, and shared staging boundaries must be reconciled before a schema or authoritative processing design is approved. Other open design questions include identifier namespace and alias lifetime, mixed-context defaults, revision and cancellation permissions, duplicate versus conflicting outcomes, directed equivalence scope, decimal and component semantics, and private source retention. These are inspection-level questions pending direct RC/RI traceability. Existing decisions remain authoritative.

DV-06-05 aggregate workbook resource profiling directly affects Phase 07. The current byte, row and ZIP entry limits do not bound aggregate archive materialization or concurrent preview memory. Future verification should cover expanding workbooks, parser resource budgets, malformed files and report cell sanitization. DV-06-11 remains the recorded mandatory pre-deployment dependency remediation gate. The configured OpenAPI endpoint is /api-docs. The unmapped conventional endpoint's HTTP 500 is existing non-blocking debt. DBR-06-09, DBR-06-16, DV-06-10 and ACE-REF-01 retain their prior dispositions. [Consolidated verification](../06-phase/Acadlytic_Module_6.7_Consolidated_Technical_Verification_Report_v1.0.md) · [Final readiness v1.1](../06-phase/Acadlytic_Module_6.7_Final_Technical_Readiness_and_Narrow_Remediation_Report_v1.1.md)

For the next authorized design step, attach the approved numbered text and reconcile each gate to it. Agree Phase 07 staging and provenance contracts with Phase 08 review and Phase 09 processing before proposing schema work. Use source-neutral cases covering affiliated and College-issued results, mixed sittings, historical identifiers, duplicate/conflicting jobs, distinct attempts and revisions, and downstream corrections.
