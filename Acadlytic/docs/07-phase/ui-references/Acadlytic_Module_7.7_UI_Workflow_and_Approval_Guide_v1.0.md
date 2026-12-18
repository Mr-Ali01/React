# Acadlytic — Module 7.7 Result Management Frontend UI Reference & Functional Workflow v1.0

18 December 2026 · **DESIGN REVIEW ONLY — PENDING OWNER APPROVAL**

## 1. Baseline and design boundary

Modules 7.1–7.6 are owner-approved with documented limitations. Module 7.7 is authorized for UI design/workflow preparation only. The existing backend is the authority: Java 21, Spring Boot, MySQL, V18–V22 Result domain/configuration/governance/staging/import/manual adapters; persistent target V17. No database migration, application implementation, Git operation or Master Context change is part of this deliverable. The next step after approval is a single direct Gemini implementation prompt, not another technical planning round.

Read the approved Final Functional Specification, Consolidated Technical Implementation Plan, R1–R5 decisions, Module 7.1–7.6 reports, and IG-07-01–10 before implementation. Actual controllers, DTOs, feature gates, permissions and acceptance cases supersede illustrative names in this design. No new business rules or backend capabilities are authorized here.

All names, IDs, grades, counts, dates, course scopes, mappings and marks shown are synthetic examples, not verified OU or any university data. University export compatibility remains 0/6; contradictory SPPU conversion remains blocked. DV-06-05 process-local limits and remaining distributed/load evidence, DV-06-11 deployment gate, and earlier deferred findings remain preserved.

## 2. Navigation and design system

Use the existing Acadlytic College application shell, responsive sidebar, breadcrumb, page container, modal, table, input, notification and theme components. Nine result navigation groups, one active child at a time, with nested workflows owned by that child. No independent layout or replacement dashboard. Reference uses light surfaces, navy text, blue primary actions and semantic status colors inspired by the existing College UI; use actual project tokens in implementation (including dark mode). The HTML is a standalone offline navigation reference: links switch views, non-navigation controls/tabs are illustrative only, no real data, API, real actions or validation. PNGs are programmatically drawn design mockups from the same content, not captures of a working application. Some views extend below the fold. Responsive behavior is a requirement, not verified by the desktop references.

Proposed client paths below show intended structure, not required API routes; reconcile with the approved plan and existing router. Prefix is /college/results.

| Navigation group | Proposed route / children | Main actions |
| --- | --- | --- |
| Overview | / | Setup readiness, work queues, entry points |
| Result System Setup | /setup | Draft policy configuration, configure metrics/grades/components/rules, review |
| Policy Library | /policies, /policies/:id | List, draft, compare, view immutable versions |
| Policy Assignments | /assignments | Global default, exact scope, retained/custom, impact review, historical assignments, separate display |
| Examination Contexts | /contexts | Authority, regulation, scope, examination, release, external identifiers, approved subject equivalence |
| Bulk Result Import | /imports, /imports/new, /imports/:id, /mapping-profiles | Upload/map/preview/confirm, history, profiles, corrected-file comparison |
| Manual Result Entry | /manual-entry | Lookup, dynamic fields, draft, preview, stage |
| Drafts & Staged Results | /drafts, /drafts/:id, /candidates/:id | Resume, inspect, eligible continuation, receipts, evidence |
| Governance Audit | /audit | Scoped audit history, impact/activation evidence |

Route query parameters, details, drawers and dialogs may follow current app conventions. Do not create a route merely to mirror every PNG. Parent menu recognition must not make sibling pages simultaneously active.

## 3. Screen inventory and functional workflows

| PNG | Page/view | Workflow and approval points |
| --- | --- | --- |
| 01_overview | Results Overview | If no active setup, display setup-required state and permitted actions; if feature disabled, hide/inactivate the entry and provide supported explanation. No invented aggregate APIs or calculations. Show only server-supported counts (use explicit unavailable states). |
| 02_setup | Result System Setup | Configure authority/regulation scope, result modes, official/derived metric definitions and display defaults. Save a draft, validate evidence and permitted typed rules. No automatic activation. |
| 03_grades | Grade scale and assessment | Configure grade code, exact decimal points, aliases, outcome, component applicability, marks/credits and rules. Support exceptional values and configurable precision; only approved formula vocabulary; prevent duplicate/invalid definitions on server. Use separate logical form sections or tabs for extensive rules. |
| 04_policies | Policy Library | Search/filter, view sealed revision, compare semantic differences, create/copy drafts via supported endpoints. Never edit a sealed policy. |
| 05_assignments | Assignments | Show global pointer and effective assignments including exact scope, Course fallback, inherited/custom/retained/unresolved states. Restore inheritance and historical assignment via reviewed operations. Display preference separate from academic semantic policy. |
| 06_impact | Global impact review | Owner selects exact scopes, explicitly replaces custom only when eligible, reviews retained and unresolved choices, reason and confirmation. Enforce digest/version/expiry/idempotency; refresh stale review, never silently retry. Show deferred intent, not executed calculations. |
| 07_contexts | Exam contexts | Manage authority and regulation explicitly, effective scope/coverage, pinned curriculum/Batch/semester/year, sitting and publication release. Use tabs/drawers for other reference entities with existing API permissions. Historical overlap, ambiguity and unsupported scopes block resolution. |
| 08_imports | Import history | Filter and resume, inspect past jobs or receipts, distinguish rows, observations, candidates and partitions. History persists. |
| 09_upload | File selection | Drag and drop/Browse/Replace/Remove, filename/size/type, accepted limits from backend, sheet/header/layout selection, contextual defaults and optional prior job. Replacing source resets candidate preview. |
| 10_mapping | Mapping | Long: row-level identity, paper, component, raw observation and context. Wide: map arbitrary number of columns to subjects, labs, projects, components and aggregates, with supported per-column context overrides. Explicit mapping, no guessed fuzzy identity; review unresolved/duplicate/ambiguous mapping. Preserve leading zero identifiers; show raw tokens and source coordinates. |
| 11_profiles | Mapping profiles | Save, inspect, copy/version and reuse profile without overwriting prior evidence. Validate each file anew, respect actual backend profile scope and version operations. |
| 12_preview | Import preview | Eligible/blocked/skipped/confirmed partitions and separate issue stages, source coordinates, corrected-file comparison (unchanged/changed/added/omitted/conflict with confirmed), diagnostic download. Confirm selected eligible partitions after explicit acknowledgement; zero eligible or shared blockers disable confirmation. Continue unconfirmed partitions through supported same/successor revisions; confirmed facts immutable. |
| 13_manual | Manual entry | Look up existing enrollment by Student ID, Hall Ticket or issuer-scoped external ID. Choose exam/release and evidence reference. Server builds actual field plan from historical allocations and exact policy; dynamic input controls per component, grade/status, official aggregate, max/credits and applicability. Inapplicable fields disabled/read-only; selected electives only. Preserve missing, blank, absent, withheld and zero distinctly. One unified form with logical headings, save/resume/discard draft; retain values on failure. |
| 14_drafts | Work queue | Filter/resume manual drafts (actual expiry), import candidates and confirmed evidence; continue eligible partitions. Confirmed items read-only, not deletable; no invented archive or write actions. |
| 15_candidate | Candidate evidence | Raw vs normalized, coordinates or manual field paths, source/reference, historical policy binding, revision history, issues, confirmation receipt, private download and authorized hold operations. |
| 16_audit | Governance audit | Filter and inspect existing tenant-scoped audited operations, actors, reason and version/scope evidence; no raw personal information or marks in operational logs. |
| 17_manual-review | Manual draft preview | Show raw and normalized values, field-level issues and historical policy binding; confirm using the shared staging confirmation contract after explicit review. Stale dependencies require fresh preview/review, preserve entered values. |

## 4. Important cross-workflow states

- Initial setup: no active default → setup; if exact applicable policy is absent or incompatible, show specific blocker. Affiliation is a reference, never result authority or policy inference. Configuration is not automatically imported or activated.
- Governance: view before/after semantic comparison, protected overrides, selected scopes, impact preview expiry, owner confirmation and audit receipt. Historical operation requires exact scope, past effective period, evidence/reason and review; actual activation timestamp remains independent. No automatic historical recalculation. Independent display preference is allowed only for applicable numerical metrics and never triggers an academic revision.
- Reference configuration: authorities, regulations, exact scopes, examination contexts, releases, external identifier namespaces/aliases and scoped directional paper equivalence must use the existing API forms, validations and role permissions. For unknown or ambiguous cases explicitly route to review. No university-specific hardcoding.
- Manual: missing historical placement (including senior entry with no earlier placement) blocks resolution. A resumed draft with changed dependencies displays warnings and stored binding; do not automatically switch policy, clear values, or create student/placement. Use exact decimal strings, not JavaScript floating point for authoritative values. Draft reads do not extend retention. No phantom grades or inferred outcomes.
- Spreadsheet: display server-configured size and resource limits, parser rejection, safe supported layouts and format. Mapping changes invalidate preview. Distinguish corrections from previously confirmed evidence, preserve raw data, and never show formula errors as valid values. A stale revision/dependency or uncertain operation requires reconciliation before retry.
- Staging: a confirmed receipt is not a final academic result. Distinguish DRAFT/PREVIEWED/PARTIALLY_CONFIRMED/CONFIRMED and actual server enum values. Labels such as "Staged" in PNGs mean confirmed staging only. An unresolved Phase 08 issue may be staged when allowed; shared confirmation blockers prevent staging. No calculations, passed/failed conclusions beyond original reported observations, academic revisions, promotions, backlog generation or authoritative persistence here.
- Loading, empty, filtered-empty, validation error, network error, access denied, disabled feature, expired preview, version conflict, unknown response and reconciliation states are required. No React Query undefined returns; no invented success. Tenant-scoped query keys, exact adapter shapes, successful invalidations, duplicate-submit protection and SweetAlert2 acknowledgement follow Phase 06 patterns. On error preserve draft or dialog input. All rights enforced server-side, not just hidden UI buttons. Owner-only operations use actual backend role; routine Admin access follows its existing permissions. Super Admin does not obtain College result access by this design.
- Private source files and retention: show actual server expiry and hold state. Reads don't prolong expiry. Use authenticated download and supported Owner hold/release operations, not public URLs. Do not expose credentials or private storage keys. Unavailable source bytes show honest unavailable state.
- Design accessibility: meaningful labels, keyboard and focus handling, predictable modal close, table scroll/mobile alternatives, responsive forms and dark mode via existing components. Status encoded by label and color, not color only.

## 5. Approval checklist

- [ ] 9 navigation groups and grouping of subordinate workflows.
- [ ] Mandatory setup, editable drafts, versioned grade/assessment rules and independent display preference.
- [ ] Course/exact scope governance, selective replacement, historical evidence and immutable policy binding.
- [ ] Explicit authority/regulation/exam/release management and historical identity mapping.
- [ ] Bulk history, drag/drop, flexible long/wide mapping, profiles, preview issues, comparison and partial continuation.
- [ ] Unified dynamic manual entry and separate preview/confirmation; draft lifecycle.
- [ ] Shared candidate review, provenance, private evidence, receipts, retention and audit.
- [ ] No Phase 08/09+ behavior or production cutover. Existing Acadlytic design system and actual backend API contracts remain authoritative.

## 6. Handoff

After Owner approval, attach this ZIP and/or the relevant PNGs to Gemini VS Code and provide the direct Module 7.7 implementation prompt referencing all approved repo documents. Reuse existing services/controller contracts; no extra planning round. Focused frontend component/contract tests, TypeScript and production build; only necessary isolated backend regression if an approved integration issue requires it. Do not run full-project suites or persistent DB migrations. Defer actual connected browser/manual acceptance to authorized consolidated verification. No Master Context change, Git push, or next module without separate authorization. If an API capability depicted here is unsupported, document it and do not fake it or expand the backend without authorization.

Design status: **NOT IMPLEMENTED / NOT MANUALLY TESTED**. The offline HTML is a navigational prototype with static fields and actions; it is not Acadlytic source code.
