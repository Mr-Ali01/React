# Acadlytic Phase 07 Consolidated Architecture and Functional Baseline Reconciliation v1.0

## Executive verdict

The 61 approved requirements are compatible with an additive Results architecture. The Phase 05–06 platform provides tenant controls, historical academic placements, Curriculum pinning, private file handling, and import and form patterns. The inspected baseline does not provide examination attempts, a Result Policy resolver, common Results staging, or an authoritative Result revision ledger. These are implementation prerequisites for authoritative processing. No existing approved requirement was found to require reversal. This reconciliation does not establish university-specific compatibility or implementation readiness.

## Scope and evidence

- Functional authority is the [Consolidated Research and Functional Baseline v1.0](Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md), particularly the RC/RI decision tables and shared rules in section 6. The repository evidence is the [Read-Only Architecture Compatibility Inspection v1.0](Acadlytic_Phase_07_Read_Only_Architecture_Compatibility_Inspection_Report_v1.0.md), RA-01–12. The source and migration citations below use the file names and line ranges from that inspection. Full source paths are available in its linked RA sections.
- Read-only Git inspection confirmed `main` tracking `origin/main` at `94d568c6fcc5feeabeb6742ab1b4373a5418ba3e`. Status showed the unstaged College review page modification, the untracked Phase 07 documents and two untracked sibling-project files. The RA report established MySQL 8.4.0, Flyway V17 and 44 base tables at inspection time. No live database inspection or automated tests were repeated.
- `git diff HEAD -- frontend/src/pages/admin/CollegeReviewDetailPage.tsx` shows one added `console.log("just a test");` at line 74 immediately after the same existing call and before `handleBackToQueue`. The observed effect is a duplicate static console message when the component renders. The diff establishes neither authorship nor intent. The change was left in place and is outside Results scope.
- Repository evidence below describes what exists. The minimum extensions, contract shapes and phase handoffs are proposals for R3–R5. Official regulations, exports and exception semantics remain R1 evidence gaps. The initial OU reference carries no special application dispatch or implied coverage of other authorities.

## RA-01–12 consolidated resolution

Statuses describe compatibility with the approved requirement, rather than whether a Results feature exists today. REUSABLE identifies an existing mechanism. EXTENSION_REQUIRED identifies an existing foundation requiring adaptation. NEW_CAPABILITY_REQUIRED identifies a missing domain capability. CONFLICT denotes incompatible behavior if retained for the proposed use. UNVERIFIED denotes insufficient evidence or feasibility review outstanding.

| Area | Status | Inspected evidence | Resolution and minimum extension | RC/RI trace | Phase dependencies |
|---|---|---|---|---|---|
| RA-01 | EXTENSION_REQUIRED | V17:148–188,213–245; StudentIdGeneratorService.java:43–145; HallTicketService.java:54–80,84–154; StudentEnrollmentRepository.java:26–28 | Reuse immutable College identity, string Hall Tickets and scoped enrollment lookup. Add source-scoped matching against tenant, enrollment and historical academic context. Guard ambiguous links and preserve leading zeros and registration uniqueness. | RI-04, RI-05, RI-11, RI-16 | 07–11 |
| RA-02 | EXTENSION_REQUIRED | V14:30–37; V15:90–108; College.java:92–98; UniversityMasterService.java:158–185; CourseAdoptionService.java:129–176,366–433 | Affiliation and adoption establish offering provenance. Their use as the sole academic authority would conflict with approved policy scope. Add a distinct effective authority and regulation relationship while retaining existing reconciliation safeguards. | RC-01, RC-03, RC-04, RC-05, RC-06, RC-11, RC-14, RC-18, RC-22, RC-27, RC-29, RC-30, RC-32, RC-35, RI-09 | 07–09, 11–12 |
| RA-03 | EXTENSION_REQUIRED | UniversityType.java:3–9; CentralCourseOfferingScope.java:3–11; CourseAdoptionService.java:138–146,397–432; V16:13 | Existing type and offering classification support discovery. Add effective authority per offering, program/regulation and cohort where applicable. Preserve affiliation while handling autonomous or independent authority. | RC-01, RC-03, RC-05, RC-06, RC-14, RC-18, RC-22, RC-30, RC-35, RI-09 | 07–09, 11–12 |
| RA-04 | NEW_CAPABILITY_REQUIRED | V17:17–75,213–284; SemesterPromotionService.java:99–137,188–225; frontend/src/config/navigation.ts:334–336 | Semester progression is distinct from an examination event and sitting. Add explicit exam context, eligibility and attempt identity for regular, supplementary, backlog and improvement with historical academic linkage. | RC-23, RC-26, RC-32, RI-01, RI-05, RI-07, RI-08, RI-10, RI-11, RI-14, RI-16, RI-17, RI-18, RI-19, RI-25, RI-26 | 07–11 |
| RA-05 | EXTENSION_REQUIRED | V17:251–310; SemesterPromotionService.java:188–225; StudentLifecycleService.java:428–445; StudentSubjectAllocationService.java:226–307 | Reuse historical placement and allocations. Historical matching must tolerate genuine gaps such as Senior Entry by routing unverified cases to review. Add assessment attempts without fabricating placements. | RC-09, RC-10, RC-12, RC-13, RC-19, RC-28, RC-32, RC-33, RI-01, RI-02, RI-03, RI-04, RI-05, RI-10, RI-11, RI-12, RI-13, RI-14, RI-16, RI-23, RI-25, RI-26 | 07–11 |
| RA-06 | NEW_CAPABILITY_REQUIRED | V17:312–337; HallTicketService.java:116–154 | Existing audit and Hall Ticket correction concern Student administration. Add staged correction history and authoritative revision lineage with separate revaluation, correction and cancellation operations, source evidence and versioned effective selection. | RC-02, RC-07, RC-09, RC-10, RC-11, RC-12, RC-13, RC-15, RC-16, RC-17, RC-19, RC-20, RC-23, RC-26, RC-27, RC-28, RC-29, RC-31, RC-33, RC-34, RI-05, RI-14, RI-15, RI-16, RI-19, RI-20, RI-21, RI-22, RI-23, RI-24, RI-25, RI-26 | 08–13 |
| RA-07 | EXTENSION_REQUIRED | V17:340–396; StudentImportService.java:188–270,325–367; StudentImportRowExecutor.java:115–175,188–245,252–285 | Reuse validation, execution fencing and atomic row patterns. Define Result-specific keys, staging revisions and business deduplication. Preview hashes alone cannot establish attempt identity. Revalidate current ownership, policy and issues at authoritative commit. | RC-03, RC-04, RC-07, RC-08, RC-09, RC-10, RC-11, RC-12, RC-13, RC-14, RC-16, RC-20, RC-25, RC-27, RC-28, RC-29, RC-30, RC-31, RC-33, RC-34, RC-35, RI-03, RI-06, RI-07, RI-09, RI-11, RI-12, RI-14, RI-15, RI-16, RI-20, RI-21, RI-22, RI-23, RI-24, RI-25, RI-26 | 07–09, 13 |
| RA-08 | EXTENSION_REQUIRED | V13:31–60,121–148; AcademicCurriculumService.java:199–218,235–324; CurriculumSubject.java:84–102; StudentSubjectAllocationService.java:405–411; OperationalCurriculumUsageCheckService.java:24–28 | Reuse published Curriculum pins, assignments and historical subject snapshots. Add scoped alias/equivalence and explicit provenance. Guard resolved historical identity against edits to catalog labels, mappings and current Curriculum. | RC-04, RC-05, RC-06, RC-09, RC-11, RC-12, RC-19, RC-24, RC-27, RC-28, RC-29, RC-30, RC-32, RC-33, RI-01, RI-02, RI-03, RI-04, RI-05, RI-06, RI-07, RI-08, RI-10, RI-11, RI-12, RI-13, RI-14, RI-17, RI-18, RI-21, RI-23, RI-26 | 07–11 |
| RA-09 | NEW_CAPABILITY_REQUIRED | V13:109,134–136; V17:297–299; CurriculumSubject.java:92–98 | Subject types, credits and maximum marks seed academic context. Add independent assessment components, policy-defined bounds/outcomes, decimal representation and rules that preserve original marks and supported derived values. | RC-02, RC-06, RC-10, RC-14, RC-15, RC-17, RC-18, RC-19, RC-20, RC-21, RC-22, RC-23, RC-24, RC-25, RC-26, RC-30, RC-32, RI-02, RI-08, RI-10, RI-13, RI-17, RI-18, RI-19, RI-20, RI-23, RI-26 | 07–12 |
| RA-10 | EXTENSION_REQUIRED | StudentImportSpreadsheetHelper.java:45–65,125–151,311–422,430–518; CollegeStudentImportController.java:72–79,126–147; frontend/src/pages/students/BulkStudentImportPage.tsx:63–190 | Reuse safe parsing, mapping, preview and job UX patterns. Result records need shape-specific adapters, component parsing, provenance, reusable profiles and explicitly supported mixed contexts. Isolate registration parser semantics. | RC-17, RC-21, RC-22, RC-24, RC-25, RC-26, RI-01, RI-02, RI-03, RI-04, RI-06, RI-07, RI-08, RI-09, RI-10, RI-12, RI-14, RI-15, RI-17, RI-18, RI-19, RI-20, RI-21, RI-22, RI-23, RI-24, RI-25, RI-26 | 07–08, 13 |
| RA-11 | REUSABLE | SecurityConfig.java:68–112; AcademicTenantSupport.java:55–75,157–169; CollegeStudentController.java:44–45,131–149; StudentDocumentService.java:65–87,118–131; DocumentValidator.java:28–87; LocalFileSystemDocumentStorageService.java:122–130 | Reuse server-enforced tenant boundaries, role gates and private file access. Extend action-specific authorization, provenance, audit and retention to Result sources and operations. | RC-01, RC-03, RC-05, RC-07, RC-08, RC-09, RC-13, RC-16, RC-29, RC-31, RC-33, RC-34, RC-35, RI-04, RI-06, RI-09, RI-11, RI-14, RI-15, RI-16, RI-20, RI-22, RI-24, RI-25, RI-26 | 07–13 |
| RA-12 | EXTENSION_REQUIRED | V13–V17; OperationalCurriculumUsageCheckService.java:24–28; frontend/src/services/api.ts:106–112; frontend/src/hooks/useStudents.ts:33–51; frontend/src/hooks/useFormFeedback.ts:14–57; frontend/src/lib/formNotifications.ts:1–18 | Reuse existing Phase 05–06 services and UX patterns. Add Result-owned contracts across phases, preserving existing API envelopes and workflow behavior. | RC-01, RC-02, RC-04, RC-07, RC-08, RC-10, RC-15, RC-16, RC-17, RC-18, RC-19, RC-21, RC-31, RC-34, RC-35, RI-11, RI-12, RI-13, RI-26 | 07–13 |

## RC/RI compatibility traceability

The RA links resolve to the source citations above. Each disposition describes the dominant implementation need, with individual sub-decisions retained in the appendix. RI-12 is feasibility-only. The RC-08 reuse status applies to the notification mechanism. Policy impact analysis and activation semantics remain new work under RC-09 and RC-33.

| Requirement | Approved subject | Status | Evidence areas | Minimum implementation consequence |
|---|---|---|---|---|
| RC-01 | Mandatory Result System Setup | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-11, RA-12 | Gate confirmed Result ingestion on applicable setup only. Provide guided setup and readiness checks. |
| RC-02 | Multiple Result Metrics | NEW_CAPABILITY_REQUIRED | RA-06, RA-09, RA-12 | Store official and derived metric types independently and expose supported views without inferring conversion. |
| RC-03 | College Global Configuration | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-07, RA-11 | Version College-owned defaults with one explicit current pointer per applicable scope. |
| RC-04 | Automatic Course Inheritance | NEW_CAPABILITY_REQUIRED | RA-02, RA-07, RA-08, RA-12 | Resolve compatible inheritance and persist the selected version at the historical binding boundary. |
| RC-05 | Course-Level Override | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-08, RA-11 | Support explicit compatible Course overrides with ownership, scope and historical binding checks. |
| RC-06 | Regulation-Level Configuration | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-08, RA-09 | Model regulation and Curriculum applicability independently of affiliation and validate compatible policy selection. |
| RC-07 | Editable Global Configuration | NEW_CAPABILITY_REQUIRED | RA-06, RA-07, RA-11, RA-12 | Edit through a new version and advance the current pointer under concurrency control. |
| RC-08 | SweetAlert2 Confirmation | REUSABLE | RA-07, RA-11, RA-12 | Reuse workflow-owned SweetAlert2 feedback and pending locks. Add academic impact confirmation at the relevant policy action. |
| RC-09 | Configuration Impact Preview | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-08, RA-11 | Compute impact by policy, Course and affected historical scope and fence the preview to its inputs. |
| RC-10 | Automatic Eligible Recalculation | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-09, RA-12 | Queue only eligible derived projections after approved activation. Preserve original and authoritative history. |
| RC-11 | Course Override Protection | NEW_CAPABILITY_REQUIRED | RA-02, RA-06, RA-07, RA-08 | Respect explicit overrides when defaults advance and show exclusions in impact results. |
| RC-12 | Historical Policy Preservation | EXTENSION_REQUIRED | RA-05, RA-06, RA-07, RA-08 | Reuse historic pinning principles. Add immutable Result Policy binding and forward restoration. |
| RC-13 | Original Result Preservation | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-11 | Persist original evidence and authoritative Result history separately from derived projections and corrections. |
| RC-14 | Configurable Conversion Formulas | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-07, RA-09 | Use bounded versioned formula templates and validated parameters. Resolve MVP support from scheme evidence. |
| RC-15 | Calculation and Display Separation | NEW_CAPABILITY_REQUIRED | RA-06, RA-09, RA-12 | Separate academic calculations and rounding from display formatting and serialization. |
| RC-16 | Configuration Versioning & Audit | EXTENSION_REQUIRED | RA-06, RA-07, RA-11, RA-12 | Extend existing audit and version patterns to policy lineage, activation and recalculation outcomes. |
| RC-17 | Missing Calculation Data Handling | NEW_CAPABILITY_REQUIRED | RA-06, RA-09, RA-10, RA-12 | Represent missing inputs and non-computable outcomes explicitly with reason codes and guards. |
| RC-18 | University-Independent Calculations | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-09, RA-12 | Resolve data-driven academic compatibility and calculation templates without institution-name dispatch. |
| RC-19 | Downstream Phase Compatibility | EXTENSION_REQUIRED | RA-05, RA-06, RA-08, RA-09, RA-12 | Publish stable versioned logical outputs with scope, lineage, coverage and metric semantics for downstream consumers. |
| RC-20 | Configurable Grade-to-Point Mapping | NEW_CAPABILITY_REQUIRED | RA-06, RA-07, RA-09 | Version grade-to-point maps with validation and preserve source grade and resolved point. |
| RC-21 | Decimal Grade Points | NEW_CAPABILITY_REQUIRED | RA-09, RA-10, RA-12 | Use decimal arithmetic and explicit precision across ingestion, storage, computation and transport. |
| RC-22 | Configurable Grade Scale & Codes | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-09, RA-10 | Version grade scales and code semantics per applicable policy with independent display support. |
| RC-23 | Separate Academic Outcomes | NEW_CAPABILITY_REQUIRED | RA-04, RA-06, RA-09 | Separate grade, academic outcome and examination/publication status to avoid numeric substitution. |
| RC-24 | Marks-to-Grade Mapping | NEW_CAPABILITY_REQUIRED | RA-08, RA-09, RA-10 | Validate versioned marks bands against component/assessment scope and explicit numeric boundaries. |
| RC-25 | Grade Alias & Duplicate Validation | NEW_CAPABILITY_REQUIRED | RA-07, RA-09, RA-10 | Scope normalized aliases, guard duplicate or ambiguous mappings and preserve original source tokens. |
| RC-26 | Non-Numeric & Interim Results | NEW_CAPABILITY_REQUIRED | RA-04, RA-06, RA-09, RA-10 | Preserve nonnumeric and interim statuses and exclude them from numeric processing where policy requires. |
| RC-27 | Selective Course Application | NEW_CAPABILITY_REQUIRED | RA-02, RA-06, RA-07, RA-08 | Apply new defaults only to the explicitly chosen eligible Courses and report skipped/excluded Courses. |
| RC-28 | Retain Previous Global Version | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-08 | Bind excluded Courses to a retained approved version until a subsequent explicit policy action. |
| RC-29 | Explicit Custom Policy Replacement | NEW_CAPABILITY_REQUIRED | RA-02, RA-06, RA-07, RA-08, RA-11 | Require explicit compatible replacement of a custom policy after impact review and preserve its history. |
| RC-30 | Regulation & Curriculum Validation | EXTENSION_REQUIRED | RA-02, RA-03, RA-07, RA-08, RA-09 | Reuse Curriculum version and compatibility guards. Add corresponding regulation and policy applicability checks. |
| RC-31 | Configuration Version Comparison | NEW_CAPABILITY_REQUIRED | RA-06, RA-07, RA-11, RA-12 | Compare versioned policy content, applicability and impact without mutating history. |
| RC-32 | Effective Academic Scope | NEW_CAPABILITY_REQUIRED | RA-02, RA-04, RA-05, RA-08, RA-09 | Resolve explicit effective scope and reject incompatible, ambiguous or uncovered contexts. |
| RC-33 | Mandatory Impact Analysis | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-08, RA-11 | Block activation without valid impact analysis and revalidate stale previews against current dependencies. |
| RC-34 | Auditable Changes & Recalculation | EXTENSION_REQUIRED | RA-06, RA-07, RA-11, RA-12 | Reuse audit/fence patterns. Add immutable policy changes and auditable recalculation commands/outcomes. |
| RC-35 | Academic Policy Authorization | EXTENSION_REQUIRED | RA-02, RA-03, RA-07, RA-11, RA-12 | Reuse tenant and role enforcement. Add explicit Result action permissions with audit and separation of power. |
| RI-01 | Dynamic Semester-wise Subject Count | EXTENSION_REQUIRED | RA-04, RA-05, RA-08, RA-10 | Generate dynamic counts from pinned Semester allocations and contextual expectations. |
| RI-02 | Theory, Lab, Practical, Project & Seminar Support | EXTENSION_REQUIRED | RA-05, RA-08, RA-09, RA-10 | Reuse academic Subject types. Add typed assessment-component mapping independent of Subject category. |
| RI-03 | Curriculum-Based Subject Matching | EXTENSION_REQUIRED | RA-05, RA-07, RA-08, RA-10 | Resolve Subject plus assignment/historical context and reject ambiguity. |
| RI-04 | Student-Specific Subject & Elective Matching | EXTENSION_REQUIRED | RA-01, RA-05, RA-08, RA-10, RA-11 | Bind to authorized enrollment and historical student-specific mandatory/elective assignments. |
| RI-05 | Historical Semester & Examination Context Matching | EXTENSION_REQUIRED | RA-01, RA-04, RA-05, RA-06, RA-08 | Resolve historical placement and add explicit examination event and attempt context. |
| RI-06 | Subject Code Aliases & Controlled Manual Mapping | EXTENSION_REQUIRED | RA-07, RA-08, RA-10, RA-11 | Add effective scoped alias rules and authorized audited manual mapping without overwriting catalog identity. |
| RI-07 | Flexible Subject-wise & Student-wise File Layouts | EXTENSION_REQUIRED | RA-04, RA-07, RA-08, RA-10 | Reuse parsing and mapping controls. Define supported layouts that normalize to common staged items. |
| RI-08 | Multi-Header & Assessment Component Mapping | EXTENSION_REQUIRED | RA-04, RA-08, RA-09, RA-10 | Extend mapping for grouped headers and assessment components. Reject unsupported or ambiguous layouts with guidance. |
| RI-09 | Reusable Result Mapping Profiles | NEW_CAPABILITY_REQUIRED | RA-02, RA-03, RA-07, RA-10, RA-11 | Persist explicitly reusable scoped mapping profiles with versions and compatibility checks. |
| RI-10 | Context-Aware Missing Subject Detection | EXTENSION_REQUIRED | RA-04, RA-05, RA-08, RA-09, RA-10 | Compute missing expectations from historical assignment, eligible attempts and publication scope. |
| RI-11 | Individual Manual Result Entry | NEW_CAPABILITY_REQUIRED | RA-01, RA-04, RA-05, RA-07, RA-08, RA-11, RA-12 | Create individual entry with authoritative selection and use common validation and staging. |
| RI-12 | Spreadsheet-Style Manual Bulk Entry | UNVERIFIED | RA-05, RA-07, RA-08, RA-10, RA-12 | Assess spreadsheet-style manual entry feasibility only, using common staging if separately selected. |
| RI-13 | Dynamic Subject Fields Based on Curriculum | EXTENSION_REQUIRED | RA-05, RA-08, RA-09, RA-12 | Reuse dynamic allocation and render only applicable historical Subject and component inputs. |
| RI-14 | Common Staging Pipeline | NEW_CAPABILITY_REQUIRED | RA-04, RA-05, RA-06, RA-07, RA-08, RA-10, RA-11 | Unify file and manual entry in a Result-specific pipeline with typed provenance, validation, corrections and handoff. |
| RI-15 | Save Draft & Resume Incomplete Manual Entry | EXTENSION_REQUIRED | RA-06, RA-07, RA-10, RA-11 | Reuse owned-draft and resume patterns. Persist incomplete Result drafts privately and fence stale edits. |
| RI-16 | Manual Entry Duplicate Prevention & Revision Safeguards | NEW_CAPABILITY_REQUIRED | RA-01, RA-04, RA-05, RA-06, RA-07, RA-11 | Separate attempt, revision and import observation identities. Apply authoritative duplicate guards when processing. |
| RI-17 | Missing Column Detection | EXTENSION_REQUIRED | RA-04, RA-08, RA-09, RA-10 | Extend header validation to context-required columns and distinct missing mapping issues. |
| RI-18 | Missing Cell Value Detection | EXTENSION_REQUIRED | RA-04, RA-08, RA-09, RA-10 | Extend cell validation with context, component and row provenance and keep distinct from missing columns. |
| RI-19 | Missing, Zero, Absent & Withheld Differentiation | NEW_CAPABILITY_REQUIRED | RA-04, RA-06, RA-09, RA-10 | Represent missing, zero, absent and withheld separately through source, staging and downstream contracts. |
| RI-20 | Inline Manual Result Correction | NEW_CAPABILITY_REQUIRED | RA-06, RA-07, RA-09, RA-10, RA-11 | Allow authorized typed staged edits with provenance and revalidation, before authoritative handoff. |
| RI-21 | Bulk Column Remapping & Re-parsing | EXTENSION_REQUIRED | RA-06, RA-07, RA-08, RA-10 | Version remapping and reparse in a successor candidate against original bytes with fresh validation. |
| RI-22 | Corrected Source File Re-import | EXTENSION_REQUIRED | RA-06, RA-07, RA-10, RA-11 | Bind replacements to traceable new candidates. Preserve historical validation and deduplicate by business identity. |
| RI-23 | Targeted Revalidation After Corrections | NEW_CAPABILITY_REQUIRED | RA-05, RA-06, RA-07, RA-08, RA-09, RA-10 | Revalidate impacted dependencies and force wider checks when scope changes, including final authoritative guards. |
| RI-24 | Original Value Preservation & Correction Audit | NEW_CAPABILITY_REQUIRED | RA-06, RA-07, RA-10, RA-11 | Preserve raw values and correction history with authorization, actor and lineage. |
| RI-25 | Partial Examination Result Publication Support | NEW_CAPABILITY_REQUIRED | RA-04, RA-05, RA-06, RA-07, RA-10, RA-11 | Represent explicit publication coverage and later declarations with independent valid scope and no implied deletions. |
| RI-26 | Unresolved Issue Restrictions Before Authoritative Processing | NEW_CAPABILITY_REQUIRED | RA-04, RA-05, RA-06, RA-07, RA-08, RA-09, RA-10, RA-11, RA-12 | Enforce issue gates at authoritative handoff/processing boundaries with audit and meaningful per-scope results. |

## Cross-cutting resolutions

| Boundary | Approved constraint and proposed responsibility | Trace and evidence |
|---|---|---|
| Academic authority | Keep College affiliation and catalog provenance intact. Resolve Results authority by applicable program, regulation and effective academic scope, with auditable exceptions and evidence. Equating affiliated University with academic authority is a genuine incompatibility for autonomous/independent or split-authority programs. No existing affiliation field needs repurposing. | RC-03–06, RC-18, RC-30, RC-32, RC-35 · RI-05, RI-09 · RA-02–03, RA-08, RA-11 |
| Identifier and academic history | Match the tenant-scoped Student and enrollment before resolving historical Semester, pinned Curriculum and allocated Subjects/electives. Treat Hall Tickets and candidate references as strings and honor approved registration uniqueness. Do not infer a match from a name or a currently active placement. Unknown historical assignments and legitimate Senior Entry gaps require review. | RC-12, RC-30, RC-32 · RI-03–06, RI-10, RI-13, RI-16 · RA-01, RA-04–05, RA-08 |
| Examination identity | Represent event/sitting and eligible enrollment/academic units explicitly. A genuine new sitting can create a new attempt. Revaluation, correction, cancellation and later releases for the same sitting act on existing identity and retain provenance. Model regular, supplementary, backlog and improvement without conflating them with enrollment lifecycle. | RC-12–13, RC-23, RC-26, RC-32 · RI-05, RI-16, RI-25–26 · RA-04–07 |
| Policy resolution | Apply authority/regulation and Curriculum, cohort and exam eligibility as compatibility constraints. Use historical bindings where established. For otherwise eligible scope resolve explicit custom or retained Course assignment or compatible inherited College default. Reject unresolved ambiguity. Require versioned impact preview and authorization before changing active pointers. Retention and explicit custom replacement remain distinguishable. | RC-03–18, RC-27–35 · RI-05, RI-14, RI-26 · RA-02–03, RA-05–09, RA-11–12 |
| Metrics and academic status | Preserve imported official marks, grades and aggregates, even when independent derived values cannot be computed. Use decimal rules per version, with display formatting separate. Keep credits, grade points, academic outcome and missing/absent/withheld/non-applicable status distinct. No fallback calculation or numeric-zero substitution for unknowns. | RC-02, RC-13–17, RC-20–26 · RI-02, RI-08, RI-17–19, RI-25 · RA-06, RA-08–10 |
| Shared staging and provenance | Normalize supported spreadsheets and individual manual entries into candidate-versioned staged records. Carry source coordinates or field identity, original values, scope, mappings and validation evidence. Remap or replace through a successor candidate; revalidate affected scopes, and only retain prior corrections when still compatible. Preview does not authorize processing. Omitted rows do not imply deletion. | RC-01, RC-09, RC-13, RC-16, RC-33–35 · RI-07–15, RI-17–26 · RA-06–11 |
| Duplicate prevention and stale work | Separate source identity/digest, academic attempt and authoritative revision. Compare exact or equivalent repeats against authoritative state, route conflicting values to review, and make retry/resume safe. Re-run policy, eligibility, duplicate and validation gates under commit-time concurrency control. Allow independent valid publication scope only when supported by evidence and rules. | RC-09–10, RC-16, RC-32–35 · RI-14–16, RI-21–26 · RA-01, RA-04–07, RA-10–11 |
| Revision and recalculation | Phase 08 corrections preserve original evidence and audit and yield a reviewable candidate. Phase 09 controls authoritative revisions, effective version and separate eligible derived recalculation. Where processing fails, preserve recoverable states and report per-scope success, blocked, skipped and failed outcomes. Never overwrite imported authoritative evidence or historical policy. Restore by forward version. | RC-07, RC-09–13, RC-16, RC-28–34 · RI-16, RI-20–26 · RA-05–07, RA-11–12 |

Other incompatible shortcuts are changing Hall Ticket registration uniqueness to accommodate external identifiers, reconstructing historical Result truth from current Subject choices, treating a digest as a business key, and overwriting a Result on re-import. The approved baseline already rules out those shortcuts. The observed repository contains no existing authoritative Results behavior requiring such a conflict. RA-02's conditional conflict is resolved at the conceptual level by separating authority from affiliation.

## Phase responsibilities and dependencies

| Phase | Proposed ownership and handoff | Trace |
|---|---|---|
| 07 · Configuration and ingestion | Own guided setup, policy modeling/versioning and reviewed activation, source selection, mapping, parsing, individual entry, preview and common staging. Produce versioned candidates with identity, exam scope, provenance, expected units and policy/Curriculum bindings. Policy activation and Result publication are separate actions. | RC-01–09, RC-11–18, RC-20–35 · RI-01–19, RI-21–26 · RA-01–12 |
| 08 · Validation and correction | Own detailed validation, authorized issue resolution, corrections, comparisons and readiness handoff using the same staging pipeline. Preserve original evidence, revision links and versioned validation snapshot. Escalate validation scope when dependencies change. No authority to overwrite published Results. | RC-12–13, RC-16–17, RC-23, RC-26, RC-35 · RI-14–26 · RA-04–11 |
| 09 · Authoritative processing | Own commit-time gates, attempts and Result versions, effective version/publication transitions, and separately tracked eligible derived recalculation. Supply immutable lineage, effective outcomes, coverage and recovery status downstream. | RC-09–19, RC-23, RC-26, RC-32–35 · RI-05, RI-14, RI-16, RI-23–26 · RA-04–12 |
| 10 · Backlog | Consume effective outcome and attempt history by academic unit and scope. Distinguish genuine arrears and clearance from absent, withheld, not-yet-declared or revised results using applicable rules. | RC-12, RC-19, RC-23, RC-26 · RI-05, RI-25–26 · RA-04–06, RA-09 |
| 11 · Academic Passport | Consume verified historical allocations, official/effective Results and amendment lineage. Preserve authority, credits, Course and policy provenance when presenting longitudinal records. | RC-12–13, RC-19, RC-23 · RI-03–05, RI-24–25 · RA-01–06, RA-08–09, RA-11 |
| 12 · Analytics | Consume metric definitions, effective versions, coverage and denominators. Guard comparisons across scales and missing/partial populations. Reconcile projections after authorized revisions. | RC-02, RC-10, RC-15, RC-17, RC-19, RC-21–26 · RI-19, RI-23, RI-25–26 · RA-06–07, RA-09, RA-12 |
| 13 · Integration and verification | Verify phased contracts end to end, including historical revisions, cross-tenant access, concurrency/recovery, migration compatibility and downstream consistency. | RC-16, RC-19, RC-33–35 · RI-14, RI-16, RI-23–26 · RA-07, RA-10–12 |

## Reuse inventory and safeguards

- Reuse Course/Batch Curriculum pins, Semester placement and assignment snapshots, tenant-scoped enrollment lookup, and validated academic calendar context. Keep these as reference inputs to Results. [RA-01, RA-04–05, RA-08; RC-12, RC-30, RC-32; RI-01–05]
- Reuse role gating, tenant resolution, private document access and audit patterns with separate Result permissions and value/file access. Existing Student document rules do not by themselves define Result retention or role scope. [RA-07, RA-11; RC-34–35; RI-15–16, RI-24–26]
- Reuse spreadsheet parsing and configurable mapping components where format and validations apply, candidate preview association, isolated execution and optimistic/fenced confirmation patterns. Keep registration-specific column/row rules out of Results normalization. [RA-07, RA-10; RC-09, RC-33; RI-07–09, RI-14, RI-21–26]
- Reuse awaitable SweetAlert2 workflow feedback, submission locks and tenant-scoped query practices. Confirm authorized academic actions from the server contract and keep preview, mutation failure and uncertain post-persistence outcomes distinguishable. [RA-11–12; RC-08–09, RC-33–35; RI-14, RI-26]
- **DV-06-05.** Preserve existing upload, data-row and archive-entry guards. They leave aggregate decompression/materialization and concurrent preview resource usage unproven. Specify and verify bounded workbook/ZIP expansion, sheets, cells, memory, CPU/time and concurrent staging before broader layout support. Include malformed input, CSV bounds and spreadsheet report cell handling in verification. [RA-10–12; RC-35; RI-07–09, RI-14, RI-21–22]
- **DV-06-11.** Preserve the mandatory pre-deployment dependency security remediation gate recorded in Phase 06. Carry production and development exposure into technical review and assess any proposed parser or rendering dependencies before deployment. Current findings were not re-audited in this reconciliation. DBR-06-09, DBR-06-16, DV-06-10, ACE-REF-01 and the previously documented unmapped endpoint behavior retain existing dispositions. [RA-10–12; RC-19, RC-35; RI-07, RI-14, RI-26]

## Open decisions and readiness gates

| Baseline gaps | Decision still needed or evidence outstanding | Trace |
|---|---|---|
| GAP-01 | R1 needs official versioned schemes, evidenced authority and representative redacted source layouts, including publication and revision cases. Portal examples alone establish neither export availability nor semantics. | RC-06, RC-14, RC-18, RC-30, RC-32 · RI-05, RI-07–08, RI-25 · RA-02–04, RA-09–10 |
| GAP-02–05 | Confirm authentic identifier namespaces, authority and scheme scope, the smallest formula and exception catalog, and academic rounding boundaries. The resolver must represent approved inheritance and historical precedence; ambiguous compatibility remains blocked. Storage scales and serialization are design choices informed by approved precision and source evidence. | RC-03–06, RC-12, RC-14–18, RC-20–26, RC-30, RC-32 · RI-03–06, RI-08, RI-19 · RA-01–03, RA-08–09 |
| GAP-06, GAP-08 | Decide launch layouts and whether mixed contexts are accepted only when independently and securely partitionable. RI-12 grid remains an optional feasibility assessment. File and individual entry stay in scope. DV-06-05 assurance is an engineering gate. | RC-01, RC-35 · RI-07–12, RI-14, RI-25–26 · RA-04, RA-07, RA-09–12 |
| GAP-07, GAP-09, GAP-12 | Business input is needed only for scheme-specific attempt identity, distinct publication units and authority to release independently. Key design, stale fences, transaction granularity, stage states and projection refresh are R3/R4 design deliverables under approved duplicate, history and readiness rules. | RC-09–13, RC-16, RC-19, RC-32–34 · RI-05, RI-14–16, RI-20–26 · RA-04–08, RA-11–12 |
| GAP-10, GAP-11 | Agree retention/access rules for raw files, drafts and audit and exact College actor privileges for activation, processing and revision. Apply existing authorization boundaries pending any separately approved additions. | RC-16, RC-33–35 · RI-09, RI-14–16, RI-20, RI-24–26 · RA-02, RA-07, RA-10–12 |
| GAP-13, GAP-14 | Prior inspected migration baseline captured above. Deployment security remains gated. PDF ingestion, portal integration and a central policy verification library remain separately scoped possibilities. | RC-18–19, RC-35 · RI-07–09, RI-14, RI-26 · RA-03, RA-10–12 |

No confirmed repository blocker prevents architecture design. Missing domain capabilities prevent authoritative Results processing on the current baseline. R1 evidence prevents claiming support for specific schemes, exports or formats. DV-06-11 remains a deployment blocker.

Proceed with R1 evidence collection and R3 architecture design in parallel where the approved requirements suffice. Use R4 to agree stable downstream Result and revision contracts. Bring only the outstanding launch scope, academic semantics, retention and permissions decisions to R5 for owner approval and executable acceptance criteria. Implementation requires separate authorization.

## Appendix · Sub-decision traceability

The following 899 rows retain the approved baseline wording. Each group resolves to the corresponding RC/RI row above, which supplies the implementation disposition and the RA source citations. Linked RA areas support the relevant foundations and identify missing capabilities. They do not imply that the individual approved behavior is already implemented or externally verified.

### RC-01 · Mandatory Result System Setup

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-01-A | Applicable setup before confirmed result ingestion. |
| RC-01-B | Setup does not block registration or existing academic/Student operations. |
| RC-01-C | Guided first-time setup wizard. |
| RC-01-D | College Global Default. |
| RC-01-E | Course and regulation-specific applicable policies. |
| RC-01-F | Compatible reference adoption or authorized custom configuration. |
| RC-01-G | Dynamic conditional required fields. |
| RC-01-H | Consider Import Official, Calculate from Data and Import & Verify modes. |
| RC-01-I | Save incomplete configuration draft. |
| RC-01-J | Invalid or incomplete applicable setup blocks confirmed staging. |
| RC-01-K | Other eligible Courses unaffected. |
| RC-01-L | Provenance, version, applicability and audit. |
| RC-01-M | Preserve Phase 05–06 architecture. |
| RC-01-N | No unsupported silent calculation in Phase 07. |

### RC-02 · Multiple Result Metrics

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-02-A | Support simultaneous multiple metrics. |
| RC-02-B | Keep marks, grades, points, credits and outcomes separate. |
| RC-02-C | Support subject, semester, term, annual and cumulative scopes. |
| RC-02-D | Import, calculate, verify and display separately configurable. |
| RC-02-E | College Global Metrics Configuration. |
| RC-02-F | Course metric override. |
| RC-02-G | Separate academic calculation policy and display-only override. |
| RC-02-H | SGPA and CGPA independent; prohibit invalid reverse conversion. |
| RC-02-I | Configurable scales, units and precision. |
| RC-02-J | Original, manual and derived provenance. |
| RC-02-K | No silent overwrite of originals. |
| RC-02-L | Distinguish missing, zero, N/A, pending and ineligible. |
| RC-02-M | Calculate only with applicable policy, eligible units and sufficient input. |
| RC-02-N | Preserve coverage and policy version. |
| RC-02-O | Configurable primary display. |
| RC-02-P | No blind cross-scale normalization/comparison. |
| RC-02-Q | Phase 07 config/ingestion; Phase 09 authoritative calculation. |
| RC-02-R | Preserve Phase 05–06 data/history. |

### RC-03 · College Global Configuration

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-07, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-03-A | Tenant-scoped global configuration. |
| RC-03-B | One current Global Default per College. |
| RC-03-C | Multiple reusable alternative academic policy profiles. |
| RC-03-D | Global configuration covers metrics, grading, assessment, calculations and display. |
| RC-03-E | Global default is administrative, not unconditional academic authority. |
| RC-03-F | Compatible reference policy adoption. |
| RC-03-G | Authorized custom policy creation. |
| RC-03-H | Clone existing policies to editable drafts. |
| RC-03-I | Compatible Courses inherit unless separately configured. |
| RC-03-J | Incompatible Courses require separate applicable policy. |
| RC-03-K | Academic policy and display preferences separate. |
| RC-03-L | Protect custom Course policies on global update unless explicitly replaced. |
| RC-03-M | Preserve versions and historical bindings. |
| RC-03-N | Validate and authorize new policy activation. |
| RC-03-O | Central reference updates do not silently mutate adopted policies. |
| RC-03-P | In-progress imports retain traceable binding; review if invalidated. |
| RC-03-Q | Tenant isolation, audit and concurrency. |
| RC-03-R | Incomplete result setup does not block Phase 05–06 operations. |

### RC-04 · Automatic Course Inheritance

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-07, RA-08, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-04-A | New compatible Courses inherit applicable global default. |
| RC-04-B | Course creation allowed without global setup. |
| RC-04-C | Existing compatible Courses inherit initial activation after review. |
| RC-04-D | Validate authority, Curriculum and regulation compatibility. |
| RC-04-E | Unknown/incompatible applicability requires review. |
| RC-04-F | Support global inheritance, retained global and custom modes. |
| RC-04-G | Versioned references rather than unnecessary duplication. |
| RC-04-H | Course default distinct from historical binding. |
| RC-04-I | Different Curriculum versions may have different policies. |
| RC-04-J | Historical/supplementary use academic context, not latest policy. |
| RC-04-K | Selective global update protects retained/custom policies. |
| RC-04-L | Keep interconnected rules coherent. |
| RC-04-M | Independent display overrides. |
| RC-04-N | Visible source and effective version. |
| RC-04-O | Traceable preview/staged binding; review invalidated binding. |
| RC-04-P | No silent recalc/overwrite. |
| RC-04-Q | Tenant isolation, audit and integrity. |
| RC-04-R | Existing Phase 05–06 unaffected. |

### RC-05 · Course-Level Override

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-08, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-05-A | Optional override with compatible global fallback. |
| RC-05-B | Separate academic policy, result metrics and display overrides. |
| RC-05-C | Custom grading must satisfy applicable regulation. |
| RC-05-D | Reusable College policy library with compatible adoption. |
| RC-05-E | Clone Global/Course policy into draft. |
| RC-05-F | Interconnected rules internally consistent. |
| RC-05-G | Display-only change does not duplicate academic policy. |
| RC-05-H | Global changes do not overwrite custom. |
| RC-05-I | Shared policy modifications versioned with controlled adoption. |
| RC-05-J | Material changes compatibility/impact reviewed. |
| RC-05-K | Applicable Curriculum/regulation/Batch scope. |
| RC-05-L | Save draft without active effect. |
| RC-05-M | Explicit return to compatible global. |
| RC-05-N | Preserve previous custom/historical bindings. |
| RC-05-O | No silent recalc or overwrite original/completed records. |
| RC-05-P | Visible policy source, overrides and version. |
| RC-05-Q | Authorized material confirmation and audit. |
| RC-05-R | No silent published Curriculum mutation. |
| RC-05-S | Protect in-progress result bindings. |
| RC-05-T | Tenant isolation, authorization and concurrency. |

### RC-06 · Regulation-Level Configuration

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-08, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-06-A | Regulation and Result Policy version logically distinct. |
| RC-06-B | Same Course supports multiple regulations. |
| RC-06-C | Applicability uses authority, Course, Curriculum, Batch and exam context. |
| RC-06-D | Admission year alone insufficient. |
| RC-06-E | Maximum reuse of pinned Curriculum architecture. |
| RC-06-F | Regulation may apply to multiple compatible Courses/Curricula. |
| RC-06-G | Regulation-specific grading, assessment, passing, credits and calculation. |
| RC-06-H | Policy amendments versioned. |
| RC-06-I | Historical bindings preserved. |
| RC-06-J | Global/Course settings cannot bypass regulation. |
| RC-06-K | Regular, supplementary, improvement and historical exams use applicable context. |
| RC-06-L | Revaluation/correction retains original attempt and applicable policy. |
| RC-06-M | Auto resolve only when unambiguous and validated. |
| RC-06-N | Missing/conflicting applicability prevents confirmed staging. |
| RC-06-O | Staging preserves exact policy version/provenance. |
| RC-06-P | Activation compatibility validation and authorization. |
| RC-06-Q | Retrospective amendment explicit authority, impact and revision. |
| RC-06-R | No destructive deletion of referenced regs/policies. |
| RC-06-S | No silent modification of Phase 05–06 structures. |
| RC-06-T | Tenant isolation, integrity, audit. |
| RC-06-U | No fabricated policies or historical applicability. |
| RC-06-V | Phase 09 authoritative calculation uses validated applicable policy. |

### RC-07 · Editable Global Configuration

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-07-A | Editable after activation. |
| RC-07-B | Classify administrative, display, academic and applicability changes. |
| RC-07-C | Simplify non-material changes. |
| RC-07-D | Display-only is not academic change. |
| RC-07-E | Material changes require new version. |
| RC-07-F | Do not overwrite activated historical policy. |
| RC-07-G | Save/resume draft. |
| RC-07-H | Active policy unaffected before activation. |
| RC-07-I | Validate completeness and compatibility. |
| RC-07-J | Version comparison. |
| RC-07-K | Material impact and SweetAlert2 confirmation. |
| RC-07-L | Selective Course adoption. |
| RC-07-M | Protect custom policies. |
| RC-07-N | Protect history and original source. |
| RC-07-O | Review in-progress bindings. |
| RC-07-P | Only eligible authorized derived recalculation. |
| RC-07-Q | Controlled restoration. |
| RC-07-R | Atomic activation. |
| RC-07-S | Stale, concurrent and duplicate safeguards. |
| RC-07-T | Authorization, tenant and audit. |
| RC-07-U | No silent Phase 05–06 mutation. |
| RC-07-V | No fabricated conversions. |

### RC-08 · SweetAlert2 Confirmation

REUSABLE · Evidence areas RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-08-A | Reuse existing SweetAlert2. |
| RC-08-B | Risk-based confirmation levels. |
| RC-08-C | Explicit material confirmation. |
| RC-08-D | Show changed settings and scope. |
| RC-08-E | Custom replacement acknowledgement. |
| RC-08-F | Detailed high-impact preview. |
| RC-08-G | Cancel leaves active state unchanged. |
| RC-08-H | Backend validation mandatory. |
| RC-08-I | Prevent stale/duplicate confirmation. |
| RC-08-J | Audit actor, time and scope. |
| RC-08-K | Simplify non-material actions. |
| RC-08-L | Confirmation cannot bypass academic restrictions. |

### RC-09 · Configuration Impact Preview

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-08, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-09-A | Material impact preview. |
| RC-09-B | Previous/proposed settings. |
| RC-09-C | Affected, retained, custom and incompatible Courses. |
| RC-09-D | Applicable Batches and unique Students. |
| RC-09-E | Distinct result counts. |
| RC-09-F | Historical records protected. |
| RC-09-G | Eligible, missing and unsupported calculations. |
| RC-09-H | Pending preview/staged bindings. |
| RC-09-I | Preview causes no active writes. |
| RC-09-J | Update selected scope. |
| RC-09-K | Bind preview to exact version. |
| RC-09-L | Reject stale preview. |
| RC-09-M | Preview estimates separate from execution outcomes. |
| RC-09-N | Downstream dependencies. |
| RC-09-O | Tenant authorization. |
| RC-09-P | Protect originals/history. |

### RC-10 · Automatic Eligible Recalculation

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-10-A | Automatically recalculate eligible derived metrics. |
| RC-10-B | Validated applicable policy. |
| RC-10-C | Sufficient eligible inputs and authorization. |
| RC-10-D | No recalculation for display-only changes. |
| RC-10-E | No fabricated values. |
| RC-10-F | Protect originals and historical records. |
| RC-10-G | Target dependencies. |
| RC-10-H | Version prior/new values. |
| RC-10-I | Inputs, formula and precision provenance. |
| RC-10-J | Separate tracked execution job. |
| RC-10-K | Success/failure/skipped/ineligible counts. |
| RC-10-L | Controlled retry. |
| RC-10-M | Stale and idempotency safeguards. |
| RC-10-N | Downstream effects. |
| RC-10-O | Phase 09 authoritative calculation. |
| RC-10-P | Final design subject to R3–R5. |

### RC-11 · Course Override Protection

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-06, RA-07, RA-08.

| Sub-decision | Approved baseline |
|---|---|
| RC-11-A | Default protect custom academic policy. |
| RC-11-B | No silent overwrite. |
| RC-11-C | Retain previous global for excluded inherited Courses. |
| RC-11-D | Preserve independent custom display. |
| RC-11-E | Retain compatible custom metrics. |
| RC-11-F | Flag conflicts. |
| RC-11-G | Explicit selected authorized replacement. |
| RC-11-H | Regulation/Curriculum compatibility. |
| RC-11-I | Impact and SweetAlert2. |
| RC-11-J | Preserve previous custom/history. |
| RC-11-K | Shared policy changes do not silently mutate adopted policies. |
| RC-11-L | Exclude protected Courses from unrelated global recalc. |
| RC-11-M | Visible source and overrides. |
| RC-11-N | Tenant, version, audit. |

### RC-12 · Historical Policy Preservation

EXTENSION_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-08.

| Sub-decision | Approved baseline |
|---|---|
| RC-12-A | Immutable historical policy versions. |
| RC-12-B | Full historical rules traceable. |
| RC-12-C | Exact historical binding. |
| RC-12-D | Current default independent. |
| RC-12-E | Simultaneous regulations per Course. |
| RC-12-F | Historical/supplementary exam applicability. |
| RC-12-G | Version amendments. |
| RC-12-H | Retrospective authority, impact and revision. |
| RC-12-I | No destructive delete of referenced policy. |
| RC-12-J | Superseded/archived accessible. |
| RC-12-K | Authorized visibility. |
| RC-12-L | No silent Phase 05–06 mutation. |
| RC-12-M | Tenant isolation and audit. |
| RC-12-N | Provenance and historical integrity. |

### RC-13 · Original Result Preservation

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-13-A | Preserve original authority-provided values. |
| RC-13-B | Logical raw, normalized, derived and effective layers. |
| RC-13-C | Private integrity-protected source files subject to retention. |
| RC-13-D | Source row, sheet and column. |
| RC-13-E | Preserve original identifier, code and format. |
| RC-13-F | Distinguish missing, zero and exceptional states. |
| RC-13-G | Non-overwriting corrections with actor/reason/time/evidence. |
| RC-13-H | Imported vs calculated and verification discrepancies. |
| RC-13-I | Official correction/revaluation as applicable attempt revision. |
| RC-13-J | Supplementary/repeat as separate attempts where policy permits. |
| RC-13-K | Authorized effective outcome. |
| RC-13-L | Duplicate detection using file integrity and academic context. |
| RC-13-M | Controlled corrected re-import. |
| RC-13-N | Protect originals from configuration/recalc. |
| RC-13-O | History access. |
| RC-13-P | Audit. |
| RC-13-Q | Historical integrity. |
| RC-13-R | Downstream compatibility. |

### RC-14 · Configurable Conversion Formulas

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-07, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-14-A | University-independent configurable conversions. |
| RC-14-B | Common supported formula templates. |
| RC-14-C | Restricted custom builder feasibility; no arbitrary executable code. |
| RC-14-D | Authority/regulation/version applicability. |
| RC-14-E | Typed input/output, unit, scale and parameters. |
| RC-14-F | Eligibility conditions. |
| RC-14-G | No ambiguous reverse conversion. |
| RC-14-H | Prevent divide-by-zero, circular and unsupported operations. |
| RC-14-I | Range validation. |
| RC-14-J | Test preview. |
| RC-14-K | Applicable precision and rounding. |
| RC-14-L | Version, authorization and audit. |
| RC-14-M | Preserve historical formula. |
| RC-14-N | Protect originals. |
| RC-14-O | Phase 09 execution. |
| RC-14-P | Exact MVP formula catalog R1–R5 and repository review. |

### RC-15 · Calculation and Display Separation

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-15-A | Separate data, calculation and presentation. |
| RC-15-B | Configurable primary/secondary metrics. |
| RC-15-C | Display change does not modify stored data or recalc. |
| RC-15-D | Global/Course display preferences independent. |
| RC-15-E | Protect compatible custom preferences. |
| RC-15-F | Display vs academic precision. |
| RC-15-G | Represent missing/withheld states. |
| RC-15-H | Truthful fallback labels and scopes. |
| RC-15-I | Distinguish marks percentage from equivalent percentage. |
| RC-15-J | Provenance. |
| RC-15-K | Required official reporting information cannot be hidden. |
| RC-15-L | Analytics uses underlying values and definitions. |
| RC-15-M | Authorization/audit. |
| RC-15-N | Tenant isolation. |

### RC-16 · Configuration Versioning & Audit

EXTENSION_REQUIRED · Evidence areas RA-06, RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-16-A | Material academic changes immutable policy versions. |
| RC-16-B | Full historical rules traceable. |
| RC-16-C | Global/Course/regulation version-aware. |
| RC-16-D | Assignment/applicability history. |
| RC-16-E | Independent display audit without academic version. |
| RC-16-F | Draft has no active effect. |
| RC-16-G | Version comparison. |
| RC-16-H | Audit identity/action/time/reason/scope. |
| RC-16-I | Structured before/after. |
| RC-16-J | Impact/confirmation/recalc references. |
| RC-16-K | Activation and recalc outcomes independent. |
| RC-16-L | Controlled compatible restoration. |
| RC-16-M | Protect referenced versions. |
| RC-16-N | Prevent unauthorized audit changes; tenant isolation. |
| RC-16-O | Concurrency, stale and duplicate safeguards. |
| RC-16-P | Retention/minimization/storage R3–R5. |

### RC-17 · Missing Calculation Data Handling

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-09, RA-10, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-17-A | Automatically identify missing inputs. |
| RC-17-B | Distinguish missing, zero, absent, withheld and N/A. |
| RC-17-C | Context-aware validation. |
| RC-17-D | Explicit calculation dependencies. |
| RC-17-E | No fabricated values. |
| RC-17-F | Preserve valid imported metrics when independent calc unavailable. |
| RC-17-G | Separate missing/validation/eligibility states. |
| RC-17-H | Severity and affected scope. |
| RC-17-I | Unrelated valid operations not blocked. |
| RC-17-J | Verified manual correction/remap/reimport. |
| RC-17-K | Preserve source. |
| RC-17-L | Targeted revalidation and eligibility. |
| RC-17-M | No fabricated senior-entry/history. |
| RC-17-N | Partial calculation only if permitted and coverage labeled. |
| RC-17-O | Unsupported or missing formula prevents calculation. |
| RC-17-P | Visible readiness/issues. |
| RC-17-Q | Mandatory unresolved dependencies block affected processing. |
| RC-17-R | Reconcile RI-17–26 and Phase 08–09. |

### RC-18 · University-Independent Calculations

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-18-A | No particular university hardcoding. |
| RC-18-B | OU initial reference only. |
| RC-18-C | Reusable policy-driven calculation engine. |
| RC-18-D | Configurable university/Course/regulation academic rules. |
| RC-18-E | Configurable grading scales/mappings/outcomes. |
| RC-18-F | Configurable assessment weights and credit eligibility. |
| RC-18-G | Policy-driven formulas and precision. |
| RC-18-H | Affiliated, autonomous and independent authorities. |
| RC-18-I | Supported schemes adoptable via configuration without unnecessary code. |
| RC-18-J | Genuinely unsupported methods may need controlled extensions. |
| RC-18-K | Never fabricate unsupported rules/calculations. |
| RC-18-L | Consider reusable reference policy library. |
| RC-18-M | Platform templates not automatically university-verified. |
| RC-18-N | Central updates do not silently mutate adopted policy. |
| RC-18-O | University-independent resolution and history. |
| RC-18-P | Exact supported MVP capabilities R1–R5. |

### RC-19 · Downstream Phase Compatibility

EXTENSION_REQUIRED · Evidence areas RA-05, RA-06, RA-08, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-19-A | Collectively research/design shared Phase 07–09 architecture. |
| RC-19-B | Implement phase-wise; no premature downstream functionality. |
| RC-19-C | Reuse Phase 05 Curriculum and Phase 06 Enrollment. |
| RC-19-D | Phase 07 source, policy binding and staging provenance. |
| RC-19-E | Phase 08 detailed validation, resolution and readiness. |
| RC-19-F | Phase 09 authoritative calculations, processing, attempts and revisions. |
| RC-19-G | Shared academic result information contract. |
| RC-19-H | Attempt/effective outcome compatibility with Phase 10. |
| RC-19-I | Historical results/policies support Phase 11. |
| RC-19-J | Metric units, scale, definition and eligibility support Phase 12. |
| RC-19-K | Do not classify pending/missing as fail in analytics. |
| RC-19-L | No blind cross-scale comparison. |
| RC-19-M | Downstream common authoritative effective result source. |
| RC-19-N | Authorized revisions can update affected downstream information. |
| RC-19-O | Preserve history after downstream updates. |
| RC-19-P | Consistent tenant authorization and academic integrity. |
| RC-19-Q | Phase 13 full MVP integration/regression. |
| RC-19-R | Exact interfaces and boundaries R3–R5. |

### RC-20 · Configurable Grade-to-Point Mapping

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-07, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-20-A | Fully configurable mapping. |
| RC-20-B | Custom grade codes. |
| RC-20-C | No university hardcoding. |
| RC-20-D | Grade codes unique within applicable scope. |
| RC-20-E | Distinct grades may share points. |
| RC-20-F | Validate applicable scale. |
| RC-20-G | Separate grade, points, outcome and credit eligibility. |
| RC-20-H | Global/Course/regulation mappings. |
| RC-20-I | Compatible reference adoption/customization with authority. |
| RC-20-J | Add/Edit/controlled Remove. |
| RC-20-K | No destructive change/delete historical referenced grades. |
| RC-20-L | Prohibit ambiguous reverse mapping. |
| RC-20-M | Flag imported/configured point mismatch. |
| RC-20-N | Preserve original imported grades. |
| RC-20-O | Version, authorize, impact-review material changes. |
| RC-20-P | Tenant and audit. |

### RC-21 · Decimal Grade Points

NEW_CAPABILITY_REQUIRED · Evidence areas RA-09, RA-10, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-21-A | Integer and decimal points. |
| RC-21-B | Configurable applicable precision. |
| RC-21-C | No silent integer truncation. |
| RC-21-D | Validate numerical scale. |
| RC-21-E | Flag unsupported precision. |
| RC-21-F | Precision-safe authoritative arithmetic. |
| RC-21-G | Separate grade point, intermediate, official and display precision. |
| RC-21-H | Academic policy rounding. |
| RC-21-I | Compatible with SGPA/CGPA/credit calculations. |
| RC-21-J | Missing distinct from zero. |
| RC-21-K | Trace original and normalized numbers. |
| RC-21-L | Historical precision preserved. |
| RC-21-M | Consistent frontend/API/backend/database representation. |
| RC-21-N | Exact DB/API precision and serialization R3–R5. |

### RC-22 · Configurable Grade Scale & Codes

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RC-22-A | Configurable numerical/non-numerical scales. |
| RC-22-B | Not limited to 10-point. |
| RC-22-C | Configurable numerical min/max within supported limits. |
| RC-22-D | Custom codes and names. |
| RC-22-E | Numerical, letter-only, pass/fail, hybrid. |
| RC-22-F | Points not mandatory in non-numerical policies. |
| RC-22-G | Validate scale/precision. |
| RC-22-H | Multiple applicable scales per College. |
| RC-22-I | Global/Course/regulation scope. |
| RC-22-J | Code meaning depends on academic policy. |
| RC-22-K | Scale change requires version, compatible mapping and impact. |
| RC-22-L | No unsupported automatic conversion. |
| RC-22-M | Historical scales/codes/policy preserved. |
| RC-22-N | Tenant, authorization and audit. |

### RC-23 · Separate Academic Outcomes

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-06, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-23-A | Marks, grade, points and outcome distinct. |
| RC-23-B | Outcome not determined by points alone. |
| RC-23-C | Overall and component passing rules. |
| RC-23-D | Pass without numerical points. |
| RC-23-E | Zero not automatically fail. |
| RC-23-F | Assigned, earned and calculation-eligible credits distinct. |
| RC-23-G | Outcome and calculation eligibility independently configurable. |
| RC-23-H | Outcome, publication and validation status distinct. |
| RC-23-I | Preserve exceptional academic outcomes. |
| RC-23-J | No fabricated pass/fail from missing/withheld. |
| RC-23-K | Imported and derived outcomes traceable. |
| RC-23-L | Flag discrepancies. |
| RC-23-M | Resolve effective outcome by applicable attempts/revisions. |
| RC-23-N | Preserve historical outcomes. |
| RC-23-O | Backlog separate from individual exam outcome. |
| RC-23-P | Downstream compatibility. |
| RC-23-Q | Authorize/version/audit outcome changes. |
| RC-23-R | Exceptional resolution R1–R5 and RC-26. |

### RC-24 · Marks-to-Grade Mapping

NEW_CAPABILITY_REQUIRED · Evidence areas RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RC-24-A | Configurable mapping. |
| RC-24-B | Absolute, percentage and supported weighted mapping. |
| RC-24-C | Explicit lower/upper boundaries. |
| RC-24-D | No overlapping/conflicting ranges. |
| RC-24-E | Detect unintended gaps before activation. |
| RC-24-F | Explicit boundary inclusivity/rounding. |
| RC-24-G | Different maxima supported. |
| RC-24-H | Separate grade band and component passing. |
| RC-24-I | No fabricated grade from missing marks. |
| RC-24-J | Imported/derived grades traceable. |
| RC-24-K | Version mapping and preserve history. |
| RC-24-L | Relative grading/advanced MVP scope R1–R5. |

### RC-25 · Grade Alias & Duplicate Validation

NEW_CAPABILITY_REQUIRED · Evidence areas RA-07, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RC-25-A | Configurable aliases. |
| RC-25-B | Preserve original code. |
| RC-25-C | Resolve applicable version. |
| RC-25-D | Authorized case/whitespace normalization. |
| RC-25-E | Canonical codes unique in normalized scope. |
| RC-25-F | Duplicate numerical points allowed. |
| RC-25-G | Prohibit alias/canonical conflicts. |
| RC-25-H | Unknown code review. |
| RC-25-I | Approximate matching not authoritative. |
| RC-25-J | No silent merge O and 0 or other distinct codes. |
| RC-25-K | Corrections do not overwrite original. |
| RC-25-L | Historical aliases/mapping traceable. |

### RC-26 · Non-Numeric & Interim Results

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-06, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RC-26-A | Support nonnumeric/interim results. |
| RC-26-B | Configurable exceptional meanings. |
| RC-26-C | Points nullable/not applicable. |
| RC-26-D | Distinguish blank, zero, absent, withheld, incomplete. |
| RC-26-E | Publication separate from academic outcome. |
| RC-26-F | Policy-driven credit treatment. |
| RC-26-G | Policy-driven calculation inclusion. |
| RC-26-H | Pending/withheld not automatic fail. |
| RC-26-I | Preserve partial official publication. |
| RC-26-J | Link later release to applicable attempt/history. |
| RC-26-K | Revalidate dependent calculations after authorized resolution. |
| RC-26-L | Preserve original/revised exceptional outcomes. |
| RC-26-M | Correct downstream classification. |
| RC-26-N | Verify university-specific rules R1–R5. |

### RC-27 · Selective Course Application

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-06, RA-07, RA-08.

| Sub-decision | Approved baseline |
|---|---|
| RC-27-A | Selective global adoption. |
| RC-27-B | Compatible inherited Courses may be preselected for proposal. |
| RC-27-C | Individual select/deselect. |
| RC-27-D | Bulk select/deselect. |
| RC-27-E | Default protect custom. |
| RC-27-F | Default retain pinned. |
| RC-27-G | Exclude incompatible contexts. |
| RC-27-H | Review unknown applicability. |
| RC-27-I | Selection cannot bypass Curriculum/regulation. |
| RC-27-J | Update impact with selected scope. |
| RC-27-K | Authorized final selection/confirmation. |
| RC-27-L | Audit adoption/exclusion. |

### RC-28 · Retain Previous Global Version

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-08.

| Sub-decision | Approved baseline |
|---|---|
| RC-28-A | Excluded inherited Courses retain previous applicable version. |
| RC-28-B | Retained binding independent of current default. |
| RC-28-C | Retained global vs custom distinct. |
| RC-28-D | Later global updates do not silently change retained. |
| RC-28-E | New compatible Courses may inherit current default. |
| RC-28-F | Explicit adoption allowed. |
| RC-28-G | Revalidate retained applicability for new contexts. |
| RC-28-H | Protect referenced previous versions. |
| RC-28-I | Exclude retained from unrelated global recalc. |
| RC-28-J | Visible version/reason/scope. |
| RC-28-K | Version/audit retention and adoption. |
| RC-28-L | Historical bindings protected. |

### RC-29 · Explicit Custom Policy Replacement

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-06, RA-07, RA-08, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-29-A | Allow explicit custom replacement. |
| RC-29-B | Not default behavior. |
| RC-29-C | Explicit individual custom Course selection. |
| RC-29-D | Academic compatibility mandatory. |
| RC-29-E | Preserve compatible display/metric overrides. |
| RC-29-F | Explicit independent reset possible. |
| RC-29-G | Compare previous/proposed. |
| RC-29-H | Detailed impact. |
| RC-29-I | Explicit acknowledgement and SweetAlert2. |
| RC-29-J | Preserve previous custom/historical bindings. |
| RC-29-K | Separate authorization for related recalc. |
| RC-29-L | Tenant/version/audit. |

### RC-30 · Regulation & Curriculum Validation

EXTENSION_REQUIRED · Evidence areas RA-02, RA-03, RA-07, RA-08, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-30-A | Validate regulation/Curriculum compatibility before adoption. |
| RC-30-B | Identify authority and regulation. |
| RC-30-C | Validate scales and mappings. |
| RC-30-D | Validate credits and assessment structures. |
| RC-30-E | Formula compatible with academic data. |
| RC-30-F | Passing/credit rules coherent. |
| RC-30-G | Student electives and historical applicability. |
| RC-30-H | Block affected activation if unresolved/conflicting. |
| RC-30-I | No silent published Curriculum mutation. |
| RC-30-J | Authorized versioned amendments. |
| RC-30-K | Visible validation and conflicts. |
| RC-30-L | Revalidate before confirmation. |
| RC-30-M | Exact evidence/compatibility rules R1–R5. |

### RC-31 · Configuration Version Comparison

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-31-A | Compare historical/active/proposed versions. |
| RC-31-B | Side-by-side values. |
| RC-31-C | Added/modified/removed/unchanged. |
| RC-31-D | Changed-only view. |
| RC-31-E | Identify grade/formula changes. |
| RC-31-F | Distinguish academic/display. |
| RC-31-G | Compare assignments/applicability. |
| RC-31-H | Historical comparison read-only. |
| RC-31-I | Highlight material changes. |
| RC-31-J | Trace compared versions/review in audit. |
| RC-31-K | Tenant authorization. |

### RC-32 · Effective Academic Scope

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-04, RA-05, RA-08, RA-09.

| Sub-decision | Approved baseline |
|---|---|
| RC-32-A | Explicit scope for material policies. |
| RC-32-B | Authority/regulation/Course/Curriculum applicability. |
| RC-32-C | Batch and academic period scope. |
| RC-32-D | Exam session/type where needed. |
| RC-32-E | Activation vs academic effective date distinct. |
| RC-32-F | Select future eligible contexts. |
| RC-32-G | Existing contexts explicit authorized review. |
| RC-32-H | Date alone not historical resolver. |
| RC-32-I | Prevent or resolve conflicting overlapping scope. |
| RC-32-J | Historical changes separate retrospective revision. |
| RC-32-K | Preserve supplementary/revaluation context. |
| RC-32-L | Impact/version/audit scope changes. |
| RC-32-M | Exact hierarchy R3–R5. |

### RC-33 · Mandatory Impact Analysis

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-08, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RC-33-A | Mandatory valid impact before material activation. |
| RC-33-B | Reuse RC-09 mechanism. |
| RC-33-C | Identify changes and affected scope. |
| RC-33-D | Separate custom/retained/incompatible/historical. |
| RC-33-E | Count Students/enrollments/results/calculation candidates separately. |
| RC-33-F | Consider import/staging bindings. |
| RC-33-G | Consider downstream dependencies. |
| RC-33-H | No active writes during analysis. |
| RC-33-I | Material proposal/data changes invalidate analysis. |
| RC-33-J | Server verifies impact validity. |
| RC-33-K | Confirmation bound to exact proposal/scope. |
| RC-33-L | Missing/stale analysis blocks activation. |
| RC-33-M | Estimates vs execution outcomes separate. |
| RC-33-N | Tenant/authorization/audit. |

### RC-34 · Auditable Changes & Recalculation

EXTENSION_REQUIRED · Evidence areas RA-06, RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-34-A | Audit configuration changes and recalc. |
| RC-34-B | Trace trigger configuration/revision. |
| RC-34-C | Record previous/new versions. |
| RC-34-D | Trace actor and approved scope. |
| RC-34-E | Preserve impact/confirmation refs. |
| RC-34-F | Trace inputs/formulas/precision/outputs. |
| RC-34-G | Preserve previous/new derived values. |
| RC-34-H | Activation and execution independent. |
| RC-34-I | Report success/fail/skipped/ineligible. |
| RC-34-J | Audit controlled retries. |
| RC-34-K | Prevent duplicate/stale execution. |
| RC-34-L | Authorized tenant-isolated historical audit. |

### RC-35 · Academic Policy Authorization

EXTENSION_REQUIRED · Evidence areas RA-02, RA-03, RA-07, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RC-35-A | Separate application and academic authorization. |
| RC-35-B | Reuse existing roles. |
| RC-35-C | Super Admin central reference management within approved scope. |
| RC-35-D | No normal Super Admin tenant academic mutation. |
| RC-35-E | Owner/Admin prepare authorized drafts. |
| RC-35-F | Material activation operation-level authorization. |
| RC-35-G | Owner high-impact authorization subject to compatibility. |
| RC-35-H | Admin material permission pending security inspection. |
| RC-35-I | Role cannot bypass official rules. |
| RC-35-J | Reference templates vs verified policies. |
| RC-35-K | No unauthorized original overwrite by any role. |
| RC-35-L | Backend tenant/authorization enforcement. |
| RC-35-M | Audit decisions/actions. |
| RC-35-N | No unnecessary roles or approval workflows. |
| RC-35-O | Exact permissions R3–R5 and repository inspection. |

### RI-01 · Dynamic Semester-wise Subject Count

EXTENSION_REQUIRED · Evidence areas RA-04, RA-05, RA-08, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-01-A | Dynamic Semester unit count. |
| RI-01-B | No fixed subject columns. |
| RI-01-C | Reuse published Curriculum/Course. |
| RI-01-D | Different Courses/Semesters independent counts. |
| RI-01-E | Support different Curriculum versions. |
| RI-01-F | Dynamic mapping/manual entry fields. |
| RI-01-G | Student-specific applicability. |
| RI-01-H | Not all elective alternatives mandatory. |
| RI-01-I | Supplementary/partial context-aware. |
| RI-01-J | Missing detection not fixed count. |
| RI-01-K | No silent academic/enrollment mutation. |
| RI-01-L | Practical limits/performance R3–R5. |

### RI-02 · Theory, Lab, Practical, Project & Seminar Support

EXTENSION_REQUIRED · Evidence areas RA-05, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-02-A | Support THEORY/LAB/PRACTICAL/PROJECT/SEMINAR. |
| RI-02-B | Reuse Phase 05 unit types. |
| RI-02-C | Unit type separate from requirement classification. |
| RI-02-D | Separate labs/practicals independent result records. |
| RI-02-E | Combined theory/practical components within one unit. |
| RI-02-F | Unit and component identity distinct. |
| RI-02-G | Marks/grades/non-numerical outcomes. |
| RI-02-H | Different maxima and assessment structures. |
| RI-02-I | Policy-driven credit/calculation eligibility. |
| RI-02-J | Non-credit not automatically included. |
| RI-02-K | Dynamic evaluation fields for import/manual. |
| RI-02-L | Advanced types/components R1–R5. |

### RI-03 · Curriculum-Based Subject Matching

EXTENSION_REQUIRED · Evidence areas RA-05, RA-07, RA-08, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-03-A | Match applicable published Curriculum. |
| RI-03-B | Course/version/regulation context. |
| RI-03-C | Relevant Semester/exam context. |
| RI-03-D | Exact applicable codes preferred candidates. |
| RI-03-E | Authorized aliases. |
| RI-03-F | Name-assisted suggestions. |
| RI-03-G | Position alone not authoritative identity. |
| RI-03-H | Resolve ambiguity/conflicts. |
| RI-03-I | No auto catalog creation. |
| RI-03-J | Preserve source code/name. |
| RI-03-K | Historical context uses applicable historical Curriculum. |
| RI-03-L | Distinct components may associate with same unit. |
| RI-03-M | Integrate Student allocation/electives. |
| RI-03-N | Authorized traceable tenant-isolated correction. |

### RI-04 · Student-Specific Subject & Elective Matching

EXTENSION_REQUIRED · Evidence areas RA-01, RA-05, RA-08, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-04-A | Use actual Student allocations. |
| RI-04-B | Reuse Phase 06 enrollment/allocation. |
| RI-04-C | Resolve core and elective context. |
| RI-04-D | Unselected electives not mandatory. |
| RI-04-E | Detect mismatched elective. |
| RI-04-F | Review unresolved allocation. |
| RI-04-G | No silent elective mutation. |
| RI-04-H | Use authorized allocation correction workflow. |
| RI-04-I | Preserve historical allocations. |
| RI-04-J | Different combinations within same Semester. |
| RI-04-K | Manual entry dynamic Student fields. |
| RI-04-L | Tenant/audit. |

### RI-05 · Historical Semester & Examination Context Matching

EXTENSION_REQUIRED · Evidence areas RA-01, RA-04, RA-05, RA-06, RA-08.

| Sub-decision | Approved baseline |
|---|---|
| RI-05-A | Current and exam Semester distinct. |
| RI-05-B | Historical imports. |
| RI-05-C | Resolve historical Curriculum/allocation. |
| RI-05-D | Admission vs examination AY distinct. |
| RI-05-E | Trace exam session/type. |
| RI-05-F | Historical applicable policy. |
| RI-05-G | Regular/supplementary/improvement context. |
| RI-05-H | Attempt vs publication revision distinct. |
| RI-05-I | Associate revaluation/later release to existing attempt where applicable. |
| RI-05-J | Review ambiguous context. |
| RI-05-K | No silent current placement mutation. |
| RI-05-L | No fabricated earlier history. |
| RI-05-M | Phase 09/10 compatibility. |
| RI-05-N | Verify university-specific rules R1–R5. |

### RI-06 · Subject Code Aliases & Controlled Manual Mapping

EXTENSION_REQUIRED · Evidence areas RA-07, RA-08, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-06-A | Configurable aliases. |
| RI-06-B | Preserve source code/name. |
| RI-06-C | Academic scope/version applicability. |
| RI-06-D | Text codes preserve leading zeros. |
| RI-06-E | Resolve conflicting aliases. |
| RI-06-F | Controlled manual mapping. |
| RI-06-G | Restrict to applicable Curriculum/Student. |
| RI-06-H | One-time vs reusable mapping distinct. |
| RI-06-I | Explicit authorization for persistent alias. |
| RI-06-J | No auto catalog creation. |
| RI-06-K | Approximate names suggestions only. |
| RI-06-L | Academic evidence for equivalence. |
| RI-06-M | No source overwrite. |
| RI-06-N | Version/tenant/audit. |

### RI-07 · Flexible Subject-wise & Student-wise File Layouts

EXTENSION_REQUIRED · Evidence areas RA-04, RA-07, RA-08, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-07-A | Flexible supported layouts. |
| RI-07-B | Long subject-wise rows. |
| RI-07-C | Wide Student-wise rows. |
| RI-07-D | Standard Acadlytic templates. |
| RI-07-E | Recommend standard long template subject to final design. |
| RI-07-F | Common normalized representation. |
| RI-07-G | Dynamic subject columns within practical limits. |
| RI-07-H | Suggest header/layout. |
| RI-07-I | Review/override mapping. |
| RI-07-J | Evaluate multi-sheet/subject-specific sheet feasibility. |
| RI-07-K | Preserve sheet/row/column provenance. |
| RI-07-L | Unsupported or ambiguous layout restricts confirmed staging. |
| RI-07-M | XLSX/CSV primary candidates. |
| RI-07-N | PDF/portal integrations separate scope review. |
| RI-07-O | Parser safety and resource limits technical design. |

### RI-08 · Multi-Header & Assessment Component Mapping

EXTENSION_REQUIRED · Evidence areas RA-04, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-08-A | Multi-header within validated limits. |
| RI-08-B | Grouped Subject/assessment headers. |
| RI-08-C | Repeated components distinguished by unit context. |
| RI-08-D | Map unit and target field. |
| RI-08-E | Multiple distinct components per unit. |
| RI-08-F | Conflicting target field review. |
| RI-08-G | Dynamic applicable components. |
| RI-08-H | Internal/external/assignment/practical/viva etc.. |
| RI-08-I | Imported vs derived totals separate. |
| RI-08-J | Validate maxima/eligibility/rules. |
| RI-08-K | Explicit traceable ignore columns. |
| RI-08-L | Identify required unmapped fields. |
| RI-08-M | Preserve header paths/sheet/row/column. |
| RI-08-N | Review/correct mappings. |
| RI-08-O | Merged-cell/header-depth/workbook capability R1–R5. |

### RI-09 · Reusable Result Mapping Profiles

NEW_CAPABILITY_REQUIRED · Evidence areas RA-02, RA-03, RA-07, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-09-A | Reusable profiles. |
| RI-09-B | Explicit save after validated mapping. |
| RI-09-C | Preserve layout/headers/identifier/assessment mappings. |
| RI-09-D | Separate profile and academic policy. |
| RI-09-E | Academic/source-format scope. |
| RI-09-F | Suggest compatible profiles. |
| RI-09-G | Revalidate source and academic compatibility. |
| RI-09-H | Changed/missing headers review. |
| RI-09-I | One-time correction does not silently modify profile. |
| RI-09-J | Version material changes. |
| RI-09-K | Historical jobs retain mapping version. |
| RI-09-L | Clone/edit/controlled archive. |
| RI-09-M | Profile cannot bypass preview. |
| RI-09-N | Tenant/authorization/audit. |

### RI-10 · Context-Aware Missing Subject Detection

EXTENSION_REQUIRED · Evidence areas RA-04, RA-05, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-10-A | Automatic missing unit detection. |
| RI-10-B | Use Student allocations. |
| RI-10-C | Context and publication scope. |
| RI-10-D | Unselected electives not missing. |
| RI-10-E | Supplementary expected units. |
| RI-10-F | Verified partial publications avoid false errors. |
| RI-10-G | Missing unit vs field distinct. |
| RI-10-H | Absent/withheld vs missing record distinct. |
| RI-10-I | Review unexpected/out-of-scope units. |
| RI-10-J | Identify unresolved allocation. |
| RI-10-K | No fabricated zero/fail/records. |
| RI-10-L | Targeted completeness revalidation. |
| RI-10-M | Mandatory unresolved units block affected processing. |
| RI-10-N | Source/context/audit. |

### RI-11 · Individual Manual Result Entry

NEW_CAPABILITY_REQUIRED · Evidence areas RA-01, RA-04, RA-05, RA-07, RA-08, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RI-11-A | Support individual entry. |
| RI-11-B | Select existing Student/Enrollment. |
| RI-11-C | Require exam/academic context. |
| RI-11-D | Resolve applicable policy when unambiguous. |
| RI-11-E | Dynamic units/components. |
| RI-11-F | Enter marks/grades/points/exceptional outcomes. |
| RI-11-G | Capture official aggregate metrics separately. |
| RI-11-H | Manual source provenance/evidence references. |
| RI-11-I | Do not misclassify manual as original import. |
| RI-11-J | Preliminary input/compatibility checks. |
| RI-11-K | Duplicate/attempt safeguards. |
| RI-11-L | Save incomplete draft. |
| RI-11-M | Confirmed common staging. |
| RI-11-N | No direct authoritative overwrite. |
| RI-11-O | Tenant/authorization/audit. |

### RI-12 · Spreadsheet-Style Manual Bulk Entry

UNVERIFIED · Evidence areas RA-05, RA-07, RA-08, RA-10, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RI-12-A | Evaluate grid feasibility. |
| RI-12-B | Individual entry and spreadsheet import primary required methods. |
| RI-12-C | Lightweight grid over Excel replacement. |
| RI-12-D | Consider Student-wise and Subject-wise views. |
| RI-12-E | Resolve applicable Students/units. |
| RI-12-F | Dynamic fields/maxima. |
| RI-12-G | Inline validation if implemented. |
| RI-12-H | Draft/resume required if implemented. |
| RI-12-I | Evaluate keyboard navigation and multi-cell paste. |
| RI-12-J | Common preview/duplicates/staging. |
| RI-12-K | No arbitrary formulas or overengineered editor. |
| RI-12-L | Exact grid MVP scope R3–R5 and owner approval. |

### RI-13 · Dynamic Subject Fields Based on Curriculum

EXTENSION_REQUIRED · Evidence areas RA-05, RA-08, RA-09, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RI-13-A | Dynamic result fields. |
| RI-13-B | Reuse published Curriculum and allocations. |
| RI-13-C | Policy determines assessment fields. |
| RI-13-D | Independent unit evaluation structures. |
| RI-13-E | Contextual required/optional. |
| RI-13-F | Grade-only/nonnumeric support. |
| RI-13-G | No unnecessary mandatory numerical fields. |
| RI-13-H | Historical field definitions. |
| RI-13-I | Review unresolved assessment configuration. |
| RI-13-J | Shared import/manual field definitions. |
| RI-13-K | No silent Curriculum mutation. |
| RI-13-L | Resolver architecture R3–R5. |

### RI-14 · Common Staging Pipeline

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-05, RA-06, RA-07, RA-08, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-14-A | All supported entry methods shared staging. |
| RI-14-B | No separate authoritative engines. |
| RI-14-C | Common normalized representation. |
| RI-14-D | Preserve source-specific provenance. |
| RI-14-E | Consistent Student/unit/exam identities. |
| RI-14-F | Trace Curriculum and policy version. |
| RI-14-G | Preview no authoritative writes. |
| RI-14-H | Explicit confirmed staging. |
| RI-14-I | Permitted incomplete records retained with issues. |
| RI-14-J | Mandatory unresolved staging identity/policy restricts confirmation. |
| RI-14-K | Common duplicates/revisions. |
| RI-14-L | Staging separate from authoritative processing. |
| RI-14-M | Phase 08/09 consume shared representation. |
| RI-14-N | Tenant/authorization/audit/retry safety. |
| RI-14-O | Transactions/status lifecycle R3–R5. |

### RI-15 · Save Draft & Resume Incomplete Manual Entry

EXTENSION_REQUIRED · Evidence areas RA-06, RA-07, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-15-A | Save incomplete manual draft. |
| RI-15-B | Authorized resume. |
| RI-15-C | Preserve values/context. |
| RI-15-D | Complete academic data not mandatory for draft. |
| RI-15-E | No authoritative writes. |
| RI-15-F | Visible draft/completion status. |
| RI-15-G | Revalidate relevant context on resume. |
| RI-15-H | No silent policy substitution. |
| RI-15-I | Detect concurrent edits. |
| RI-15-J | Confirm requires duplicate/staging validation. |
| RI-15-K | Protect already confirmed drafts. |
| RI-15-L | Controlled discard of unconfirmed draft. |
| RI-15-M | Tenant/authorization/audit. |
| RI-15-N | Retention/autosave/persistence R3–R5. |

### RI-16 · Manual Entry Duplicate Prevention & Revision Safeguards

NEW_CAPABILITY_REQUIRED · Evidence areas RA-01, RA-04, RA-05, RA-06, RA-07, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-16-A | Mandatory duplicate prevention. |
| RI-16-B | Across manual and bulk sources. |
| RI-16-C | Academic identity includes enrollment/unit/exam context. |
| RI-16-D | Attempt and revision distinct. |
| RI-16-E | No uncontrolled identical duplicate result. |
| RI-16-F | Conflicting values review. |
| RI-16-G | New supplementary attempts with evidence. |
| RI-16-H | Revaluation/corrected publication revision candidates. |
| RI-16-I | No normal manual overwrite of processed results. |
| RI-16-J | Consider relevant draft/staged/processed records. |
| RI-16-K | Concurrency-safe uniqueness/transactions. |
| RI-16-L | Idempotent retries. |
| RI-16-M | Explicit authorization and evidence for revisions. |
| RI-16-N | Preserve history. |
| RI-16-O | Exact academic identity/conflict rules R1–R5. |

### RI-17 · Missing Column Detection

EXTENSION_REQUIRED · Evidence areas RA-04, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-17-A | Detect required missing columns. |
| RI-17-B | Requirements depend on policy and ingestion mode. |
| RI-17-C | Required vs optional. |
| RI-17-D | Missing vs existing unmapped distinct. |
| RI-17-E | Review ambiguous/conflicting headers. |
| RI-17-F | Validated import-level context may substitute for column. |
| RI-17-G | Dynamic unit/assessment awareness. |
| RI-17-H | Profile reuse does not bypass validation. |
| RI-17-I | Restrict affected staging/processing. |
| RI-17-J | Optional omissions do not block unrelated operations. |
| RI-17-K | Remap or corrected file. |
| RI-17-L | Verified manual supplementation. |
| RI-17-M | No fabricated missing data. |
| RI-17-N | Source/mapping provenance. |

### RI-18 · Missing Cell Value Detection

EXTENSION_REQUIRED · Evidence areas RA-04, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-18-A | Detect required missing cells. |
| RI-18-B | Separate missing column. |
| RI-18-C | Zero not missing. |
| RI-18-D | Separate missing/absent/withheld/N/A. |
| RI-18-E | Missing vs invalid distinct. |
| RI-18-F | Contextual Student/unit/policy requirements. |
| RI-18-G | Optional blank not unnecessarily blocking. |
| RI-18-H | Unselected elective not automatically missing. |
| RI-18-I | Sheet/row/column trace. |
| RI-18-J | Shared validation principles manual/import. |
| RI-18-K | No default zero/fail. |
| RI-18-L | Verified correction/re-import. |
| RI-18-M | Targeted revalidation. |
| RI-18-N | Mandatory unresolved cells restrict affected processing. |
| RI-18-O | Trace originals and corrections. |

### RI-19 · Missing, Zero, Absent & Withheld Differentiation

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-06, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-19-A | Distinguish all four. |
| RI-19-B | No missing-to-zero conversion. |
| RI-19-C | Preserve actual zero. |
| RI-19-D | Policy-specific code interpretation. |
| RI-19-E | Separate numerical/outcome/publication. |
| RI-19-F | Absence numerical treatment policy-driven. |
| RI-19-G | Withheld not automatic fail. |
| RI-19-H | N/A authorized context. |
| RI-19-I | Review unknown codes. |
| RI-19-J | Trace original and normalized values. |
| RI-19-K | Eligibility considers exceptional rules. |
| RI-19-L | Correct backlog/analytics classification. |

### RI-20 · Inline Manual Result Correction

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-07, RA-09, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-20-A | Support inline correction. |
| RI-20-B | Resolve missing/invalid values in workspace. |
| RI-20-C | Dynamic field validation. |
| RI-20-D | Preserve original and corrected values. |
| RI-20-E | Reason and applicable evidence for material corrections. |
| RI-20-F | Visible source/context. |
| RI-20-G | Restrict Student/unit mapping to applicable identities. |
| RI-20-H | No silent academic structure/allocation mutation. |
| RI-20-I | Invalidate affected validation. |
| RI-20-J | Protect authoritative results from normal inline editing. |
| RI-20-K | Controlled processed revision. |
| RI-20-L | Targeted revalidation. |
| RI-20-M | Concurrent/stale edit protection. |
| RI-20-N | Tenant/authorization/audit. |

### RI-21 · Bulk Column Remapping & Re-parsing

EXTENSION_REQUIRED · Evidence areas RA-06, RA-07, RA-08, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-21-A | Support bulk remapping. |
| RI-21-B | Correct Subject/assessment mappings. |
| RI-21-C | Reparse preserved source. |
| RI-21-D | Do not modify uploaded file. |
| RI-21-E | Regenerate affected normalized records. |
| RI-21-F | Updated preview before confirmation. |
| RI-21-G | Trace mapping versions and changes. |
| RI-21-H | No silent discard of manual corrections. |
| RI-21-I | Changed identity/field correction conflicts reviewed. |
| RI-21-J | Repeat relevant duplicates/missing/academic checks. |
| RI-21-K | No automatic profile mutation. |
| RI-21-L | No direct processed overwrite. |
| RI-21-M | Stale/concurrent mapping safeguards. |
| RI-21-N | Tenant/authorization/audit. |

### RI-22 · Corrected Source File Re-import

EXTENSION_REQUIRED · Evidence areas RA-06, RA-07, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-22-A | Support corrected re-import. |
| RI-22-B | Link previous import/context. |
| RI-22-C | Preserve both files subject to retention. |
| RI-22-D | Revalidate structure/mapping. |
| RI-22-E | Compare academic identity not row position. |
| RI-22-F | Distinguish unchanged/changed/added/omitted/conflicting. |
| RI-22-G | Omissions do not delete existing results. |
| RI-22-H | Review prior correction compatibility. |
| RI-22-I | Difference preview and authorized confirmation. |
| RI-22-J | Detect exact/equivalent duplicates. |
| RI-22-K | Controlled unprocessed staging update. |
| RI-22-L | Processed revision candidates. |
| RI-22-M | Preserve attempt/publication history. |
| RI-22-N | Retry-safe. |
| RI-22-O | Version/tenant/audit. |
| RI-22-P | Comparison/retention/revision architecture R3–R5. |

### RI-23 · Targeted Revalidation After Corrections

NEW_CAPABILITY_REQUIRED · Evidence areas RA-05, RA-06, RA-07, RA-08, RA-09, RA-10.

| Sub-decision | Approved baseline |
|---|---|
| RI-23-A | Targeted revalidation. |
| RI-23-B | Identify affected academic records/dependencies. |
| RI-23-C | Range/completeness/consistency checks after numerical correction. |
| RI-23-D | Revalidate affected Student/unit identities after mapping change. |
| RI-23-E | Repeat affected completeness checks. |
| RI-23-F | Recheck duplicate/revision conflict. |
| RI-23-G | Old validation stale after affected input change. |
| RI-23-H | Retain unaffected valid checks where safe. |
| RI-23-I | Broader revalidation when shared dependencies change. |
| RI-23-J | Report resolved/remaining issues. |
| RI-23-K | Revalidation separate from authoritative recalculation. |
| RI-23-L | Processed correction uses controlled revision/recalc. |
| RI-23-M | Stale validation cannot authorize processing. |
| RI-23-N | Tenant/audit/retry safety. |

### RI-24 · Original Value Preservation & Correction Audit

NEW_CAPABILITY_REQUIRED · Evidence areas RA-06, RA-07, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-24-A | No destructive original overwrite. |
| RI-24-B | Trace raw/normalized separately. |
| RI-24-C | Corrections independent of original. |
| RI-24-D | Before/corrected comparison. |
| RI-24-E | Reason/applicable evidence. |
| RI-24-F | Source file/sheet/row/column provenance. |
| RI-24-G | Actor/server timestamp. |
| RI-24-H | Trace correction/revalidation outcomes. |
| RI-24-I | Preserve previous authoritative revisions. |
| RI-24-J | Controlled reversal, no destructive removal. |
| RI-24-K | Remap/re-import preserve correction history. |
| RI-24-L | Effective vs original/corrected distinct. |
| RI-24-M | Tenant and audit tamper protection. |
| RI-24-N | Retention/archive/storage R3–R5. |

### RI-25 · Partial Examination Result Publication Support

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-05, RA-06, RA-07, RA-10, RA-11.

| Sub-decision | Approved baseline |
|---|---|
| RI-25-A | Support partial publications. |
| RI-25-B | Identify Students/units/exam scope. |
| RI-25-C | Publication vs academic completeness distinct. |
| RI-25-D | Preserve available valid source despite broader incompleteness. |
| RI-25-E | Pending not fabricated zero/fail. |
| RI-25-F | Verified partial scope avoids false missing errors. |
| RI-25-G | Require academic evidence for partial classification. |
| RI-25-H | Link later publications to academic/exam context. |
| RI-25-I | New declaration vs revision distinct. |
| RI-25-J | No automatic new attempt. |
| RI-25-K | No deletion from omission. |
| RI-25-L | Preserve official aggregate despite incomplete details. |
| RI-25-M | No full calculated metric from incomplete coverage unless policy allows. |
| RI-25-N | Revalidate dependent completeness/eligibility. |
| RI-25-O | Audit publication/scope/processing and tenant isolation. |

### RI-26 · Unresolved Issue Restrictions Before Authoritative Processing

NEW_CAPABILITY_REQUIRED · Evidence areas RA-04, RA-05, RA-06, RA-07, RA-08, RA-09, RA-10, RA-11, RA-12.

| Sub-decision | Approved baseline |
|---|---|
| RI-26-A | Mandatory unresolved issues block affected authoritative processing. |
| RI-26-B | Scope job/Student/unit/metric/dependencies. |
| RI-26-C | Separate blockers/warnings/info. |
| RI-26-D | Do not unnecessarily block unrelated independent eligible records. |
| RI-26-E | Scoped partial processing subject to policy/transactions. |
| RI-26-F | Unresolved mandatory identity blocks. |
| RI-26-G | Missing/incompatible policy blocks. |
| RI-26-H | Missing mandatory calculation inputs block dependent metrics. |
| RI-26-I | Resolve duplicate/revision conflict. |
| RI-26-J | Stale validation insufficient. |
| RI-26-K | No arbitrary acknowledgement bypass. |
| RI-26-L | Shared dependency can expand scope. |
| RI-26-M | Backend enforces readiness. |
| RI-26-N | Keep blocked records for correction/revalidation. |
| RI-26-O | Report success/blocked/skipped/failed separately. |
| RI-26-P | Audit authorization/checks/outcomes. |
| RI-26-Q | Phase 07 staging not authoritative processing; Phase 08/09 reconcile. |
| RI-26-R | Exact gates/transaction scope/recovery R3–R5. |
