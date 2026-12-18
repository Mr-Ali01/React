# Acadlytic — Phase 07 Final Functional Specification

Version 1.0 | 17 December 2026 | READY FOR OWNER REVIEW

**Status:** R1–R4 deliverables approved; R5 business decisions approved; this specification awaits owner acceptance. Phase 07 implementation NOT_STARTED. This document is a functional specification, not authorization to modify code, schema, Git or Master Context.

## 1. Executive scope and authority

Build an additive, university-independent Results foundation in the existing modular Spring Boot/React/MySQL application. Configure applicable academic policies and ingest official or manually transcribed results into common, version-bound staging. Existing academic setup and student operations must continue even when Results setup is incomplete. No authoritative results, final academic calculations, progression changes or backlog clearance occur in Phase 07.

Approved inputs (keep these companion documents with this specification in `docs/07-phase/`):

- `Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md` — §5, 61 requirements and 899 documented sub-decisions; §§6–10 workflows and safeguards.
- `Acadlytic_Phase_07_Read_Only_Architecture_Compatibility_Inspection_Report_v1.0.md` — approved agent report.
- `Acadlytic_Phase_07_Consolidated_Architecture_and_Functional_Baseline_Reconciliation_Report_v1.0.md` — approved agent report, with OBS-07-01/02.
- `Acadlytic_Phase_07_R1_Consolidated_Evidence_and_R2_Final_Reconciliation_v1.0.md` — approved evidence-limited report; source register E01–E13 and gaps retained.
- `Acadlytic_Phase_07_R3_R4_Consolidated_Shared_Architecture_Design_v1.0.md` — approved logical architecture, subject to evidence and technical design.
- Owner approval of BD-R07-01–06 (64 sub-decisions) on 17 December 2026, reproduced in Appendix A.

The approved decisions govern; this document allocates their implementation to phases and modules. A newer default does not replace historical policy; an authority-specific rule is not inferred from a platform template. If a technical plan conflicts with an approved requirement, flag it rather than silently changing scope.

Agent-reported baseline at inspection: main HEAD `94d568c6fcc5feeabeb6742ab1b4373a5418ba3e` matched local origin/main reference; MySQL 8.4.0, V17, 44 base tables. Existing unrelated duplicate console.log in CollegeReviewDetailPage.tsx was left unchanged. No new repository execution or current remote/database verification in this document. Recheck before implementation. Six of thirteen MVP phases approved (46.2%, phase count only).

## 2. Launch scope and phase boundaries

| Capability | Phase 07 ownership | Later ownership |
|---|---|---|
| Authority, regulation, scoped identifiers, examination/publication context | Configuration and resolution | 08 detailed identity/equivalence review; 09 verified attempt attribution |
| Result policies | Guided setup, reusable profiles, grade/assessment/formula definitions, versioning, reviewed activation | 09 authoritative computation and eligible recalculation |
| Import | XLSX/CSV, standard long template, configured wide, bounded grouped headers, explicit worksheet selection, reliable mixed contexts, mapping profiles | 08 confirmed-candidate corrections, bulk remapping and corrected source comparison |
| Manual entry | Individual dynamic form, drafts, preliminary review, staging | 08 detailed correction and revalidation |
| Staging | Original evidence, normalized values, exact applicable references, preliminary issues, explicit confirmation | 08 validated revision and readiness; 09 atomic authoritative commit |
| Result history | Source and candidate history only | 09 attempts, authoritative revisions, cancellation, effective results |
| Downstream | Define compatible reference contracts only | 10 backlogs; 11 passport; 12 analytics; 13 integrated verification |

Phase 07 preview may write private temporary candidate metadata/bytes; “zero-write preview” means zero authoritative academic writes, no admissions, no allocation changes, no active policy change. Confirmed staging is not final validation, publication or processing. Pre-confirmation mapping edits and draft input edits are in scope; post-confirmation correction/reparse/reimport workflows and full dependency revalidation belong to Phase 08, consuming the shared contract. Phase 07 must not claim their implementation. Policy activation is a configuration operation, not publication of results. Impact preview may identify prospective recalculation candidates; execution is Phase 09. Before Phase 09 exists, do not report recalculation success or create fictional records.

Deferred: spreadsheet-style in-app bulk grid (RI-12), PDF/OCR ingestion, direct university portal integration, automated best-credit selection, grace/condonation engine, relative grading engine, arbitrary executable formulas (excluded), central verified policy library (separate scope approval). Capture official adjusted values with provenance where representable and valid; do not independently recreate unsupported calculations. Component carry-forward, continuing units, cancellation and equivalence require verified scheme semantics before execution; preserve source evidence without claiming unsupported automation.

## 3. Module dependency plan

Proposed decomposition, not yet a technical implementation plan. Each module has focused verification; one consolidated correction round and one consolidated owner acceptance after 7.8. UI design references should be approved before frontend implementation prompts. Backend contracts precede dependent UI; frontend work may be coordinated with each workflow but 7.7 owns consolidated integration. Do not assign migration numbers or create schema here.

| Module | Dependencies | Deliverable | Primary trace |
|---|---|---|---|
| 7.1 Result Domain Foundation | Phase 05–06 | Authority/regulation, external identifiers, exam/publication context references and resolution | BD01, BD03; RA01–05,08; RC06,12,18,30,32,35; RI03–06 |
| 7.2 Result System & Policy Configuration | 7.1 | Policy drafts, dynamic assessment/grade/metric definitions, bounded formula catalogue, validation | BD02; RC01–07,14–18,20–26; RI02,13 |
| 7.3 Policy Assignment & Governance | 7.1–7.2 | Inheritance, custom/retained assignments, comparison, impact, activation, audit | BD02,06; RC03–16,27–35 |
| 7.4 Common Result Staging Foundation | 7.1–7.3 | Source provenance, candidate revisions, lifecycle, shared preliminary validation and retention | BD03–06; RC01,12–13,16–17,19,26,35; RI14–26 |
| 7.5 Bulk Result Import | 7.4 | Safe XLSX/CSV adapters, long/wide, templates, profiles, preview and confirmation | BD04; RI01–10,14,16–19,21–25; RA10 |
| 7.6 Individual Manual Result Entry | 7.4 | Student-specific dynamic forms, drafts, evidence and common staging | BD04–06; RI01–06,10–11,13–20,24–26 |
| 7.7 Result Management Frontend | 7.1–7.6 | College Results navigation, configuration and ingestion workflows, consistent feedback | All relevant RC/RI/BD; RA11–12 |
| 7.8 Consolidated Verification & Closure | 7.1–7.7 | Focused regression, resource safeguards, owner acceptance and Phase 08 handoff | All Phase 07 requirements; RC19, RI26, DV-06-05/11 |

### 3.1 Module 7.1 — Result Domain Foundation

Reuse immutable Student IDs, College-unique enrollment Hall Tickets, published Curriculum pins, historical placement/allocation snapshots and tenant access guards. Model authority independently of affiliation and regulation independently of Curriculum and policy revision. Scope assignment by applicable authority, Course, regulation, Curriculum, cohort and academic context; historical binding remains stable. Support additional typed identifiers as strings, issuer and namespace, enrollment/exam scope, validity and evidence. Preserve existing Hall Ticket registration uniqueness and leading zeros; ambiguous or unavailable matches remain unresolved. Historical alias lifetime and exact identifier schema are technical choices informed by evidence.

Exam context contains relevant Semester/term, exam academic year/session, type and authority/regulation; publication has declared coverage and evidence distinct from actual sitting. Current placement/admission year alone cannot determine historical attempt. No auto-creation of Students, Subjects, admissions or attempts. Senior-entry gaps remain genuine gaps. Scoped directional Subject equivalence needs authorization/evidence; do not infer by names. Provide lookup and applicability contracts; Phase 08 handles detailed resolution and Phase 09 attempts.

### 3.2 Module 7.2 — Result System & Policy Configuration

Setup required before confirmed result ingestion for applicable scope only; other College operations unaffected. Guided wizard may save incomplete draft. One current Global Default per College, reusable alternative profiles. Define academic rules, enabled metrics and separate display preferences. Support Import Official, Calculate from Data and Import & Verify as proposed workflow modes, with actual mode readiness tied to supported rules; do not calculate final results in Phase 07. Official aggregate can be preserved independently of missing detailed inputs. Draft completeness and compatibility determine readiness to activate, not a wizard checkbox.

Configure grade codes, aliases, decimal points, scales and range/boundary rules; grade points may be shared by distinct grades; normalized code/alias conflicts rejected. Define assessment components, maxima, weights, required/optional fields, passing thresholds, credit eligibility, explicit outcomes and recognized exceptional statuses. Keep unit type separate from CORE/ELECTIVE/NON_CREDIT classification and component type. Marks/grades/points/credits/outcomes/publication state separate. Validate supported template parameters, ranges, divide-by-zero, conflicting boundaries, unsupported operations and contradictory evidence. Bounded formulas: marks percentage, weighted grade-point averages, weighted marks/WAM, additive and weighted components, linear/offset and validated conditional ranges, clearance-dependent eligibility. No arbitrary executable expressions, silent reverse conversions or universal grading table. Exact decimal representation throughout authoritative data path; precision, rounding and intermediate/official/display rules independent. Any configuration test preview is illustrative only, not authoritative calculation.

### 3.3 Module 7.3 — Policy Assignment & Governance

Resolve applicable authority/regulation and historical academic structure before selecting established historical binding, compatible explicit custom/retained assignment, or compatible inherited College default. Unknown/overlap blocked, not arbitrary precedence. New compatible Courses inherit; Course creation itself not blocked. Existing Courses adopt initial default after applicability review. Preserve custom policies and independent compatible metric/display preferences; excluded inheriting Courses retain previous version explicitly. Global update selected compatible Courses only. Custom replacement and restoration explicit Owner operations. Display-only changes no academic version/recalc; record authorized preference changes. Material academic change creates immutable revision, comparison and scope preview. Protect referenced versions from destructive deletion. Historical amendment separate authority, scope and impact; no silent rebind.

Activation sequence: draft → completeness and compatibility → semantic diff → select eligible Courses/context → mandatory impact (even zero candidates) → authorized SweetAlert2 confirmation → server stale/permission/compatibility recheck → atomic pointer/assignment change and audit. Count unique Students/enrollments, distinct result/metric candidates, retained/custom/incompatible scopes, pending staging and downstream dependencies separately. Preview and actual execution counts not interchangeable. In-flight candidate policy bindings rechecked only when relevant dependencies change; valid historical binding remains valid after unrelated default change. No authoritative recalculation in Phase 07.

### 3.4 Module 7.4 — Common Result Staging Foundation

File and manual adapters normalize to the same logical candidate contract. Keep original source and normalized values, separate candidate revision, context, resolved academic identity, policy/curriculum/allocation references, mapping version, preliminary issues, coverage and source coordinates/field identity. Store official metric separately from derived intent. Preview has no active academic effects. Staging confirmation explicit, server-enforced tenant/operation and academic gates. Preserve unresolved raw observations privately for review; affected rows with mandatory unresolved identity/policy cannot enter confirmed staging. Permitted parseable incomplete fields may be staged with issues and no processing readiness. If mixed contexts can be independently partitioned, confirm only valid authorized partitions; shared blocker prevents affected group. No false completeness for partial releases. Job/candidate/issue states independent; exact enums and transaction unit pending technical design.

Use source digest and source-job/row retry fences independently of academic duplicate identity. Provisional academic identity: tenant, enrollment, historical unit/period, verified sitting; aggregate metrics carry own scope. Preview/confirmation retries do not create duplicate staged submissions. Differing values for same academic identity flag conflict/revision candidate, never overwrite processed facts. Phase 09 owns authoritative attempt/receipt uniqueness. Bind confirmation to file/mapping/context/policy/candidate version and relevant dependencies; stale confirmation refused. Reuse deterministic lock discipline subject to technical verification; no reliance on frontend locks alone.

Retention: preview 7 days inactivity; manual draft 30 days inactivity; failed temporary parsing file 7 days; confirmed source minimum 365 days subject to academic/legal obligations and evidence needs. Preserve durable original values, policy bindings, historical lineage and necessary provenance throughout applicable record lifecycle; holds override cleanup. No automatic deletion of committed history or required evidence. Private authorized access, audit, no raw personal academic data in operational logs. Technical retention design must establish when clocks start, cleanup transaction/retry semantics and holds before destructive cleanup is enabled.

### 3.5 Module 7.5 — Bulk Result Import

Provide dynamic standard long template with instructions and applicable identifier/context/Subject/component fields. Support XLSX/CSV, configured long/wide layouts, bounded multi-header mapping, explicit supported worksheet selection; context supplied at job/sheet level or validated row override. Mixed contexts only independently resolved and securely partitioned. Preserve exact source tokens and coordinates, including leading zeros; unsafe numeric identifier conversion cannot reconstruct lost zeros. Do not rely on file name or row order as identity. Header/path mapping to applicable unit + field; distinct components same Subject valid, ambiguous conflicting targets flagged. Missing column vs unmapped vs missing cell vs missing Subject distinct. Required fields from authorized mode, policy, actual allocation and publication scope; optional or out-of-scope cells not automatically missing. Explicit ignored columns traceable. Unknown/unsupported formats actionable errors, no blind import. Profile save explicit after validated mapping; version and scope, revalidate actual headers/layout and context on reuse; one-time edit does not modify profile automatically. Pre-confirmation remapping creates new preview version; post-confirmation correction workflows Phase 08.

Parser guardrails: validate actual supported file content, no macros or formula evaluation; ambiguous formula-derived cells require trusted static value or review according to technical policy. Bound upload bytes, aggregate archive expansion, entry counts, sheets, rows/cells, memory, CPU/time and concurrent preview jobs. Safe handling of malformed inputs; sanitize spreadsheet exports against formula injection. DV-06-05 requires focused profiling, exact limits not guessed. Show actionable row/sheet/column diagnostics, unique affected Students distinct from issue counts. Never certify actual university export compatibility without representative sample verification.

### 3.6 Module 7.6 — Individual Manual Result Entry

Find authorized existing Student by scoped identifier; select applicable enrollment and historical examination context. Resolve applicable policy and expected allocated units/electives; dynamic component fields and official metrics, including grade-only/non-numeric outcomes. Distinguish original manually transcribed values from uploaded university file values and derived values. Evidence reference, actor, timestamp, source type. Draft save/resume incomplete inputs; preserve context, versions and entered values on failure; optimistic/concurrency check, relevant dependency revalidation and duplicate review before confirmation. Discard unconfirmed draft only within retention rules. Validated preliminary input preview and same staging confirmation as import; no direct authoritative creation or processed-result edit. Manual entry remains mandatory; in-app bulk grid deferred.

### 3.7 Module 7.7 — Frontend integration

Reuse current application layout, credentialed API, role-aware navigation, existing query/envelope and SweetAlert2 feedback patterns. Pages in §4 are proposed navigation/workflow boundaries, not final routes or approved visual assets. Server remains authority on permissions, readiness and compatibility. Forms preserve entries on error, show field-level errors, prevent double clicks and differentiate confirmed success from uncertain persistence. Clear loading/empty/error/forbidden/stale states; breadcrumbs and active navigation consistent. Read-only histories and explicit mutation actions, no hidden direct profile changes. Support accessible labels, keyboard navigation, readable dense tables, responsive layout and safe pagination/filtering. Use approved visual references when supplied; no image designs created here.

### 3.8 Module 7.8 — Consolidated verification

Use focused tests during modules; consolidated Phase 07 automated and representative manual acceptance at closure, full MVP regression deferred to Phase 13. Recheck baseline and migration safety before authorized work; no migration number reserved. Verify existing Phase 05–06 operations unaffected, tenant/CSRF/role gates, cross-job retries, stale confirmation, resource limits, original preservation and no authoritative outputs. Record evidence with PASS/FAIL/NOT_EXECUTED, exact commands and limitations. Owner manual acceptance and separate closure authorization required. Do not claim full university certification from synthetic fixtures or all tests from representative manual verification. Preserve DV-06-11 mandatory pre-deployment dependency remediation gate and prior deferred risk dispositions.

## 4. Page and workflow specification

Proposed College sidebar group “Results”; exact routes and page layout subject to frontend planning. No new Super Admin tenant result page. Central policy library not in launch scope. Setup readiness is shown inside Results, never a restriction on unrelated Academic or Student routes.

| Page / workspace | Entry and primary controls | Expected outcome / restrictions |
|---|---|---|
| Results Overview | Setup readiness per applicable scope; counts of draft, preview and staged jobs; actions Setup, Import, Manual Entry, History | No authoritative pass rate/backlog dashboard in Phase 07; show incomplete setup and actionable next step |
| Academic Context | Authority/regulation assignments, effective scope, exam context/publication references; scoped identifier mapping via authorized Student context | No repurpose of affiliation; no auto student/subject creation; unknown context review; material academic scope activation Owner-controlled |
| Result Setup Wizard | Select compatible authority/regulation; metric modes; grading; components; eligibility; formula/precision; review | Save incomplete draft; explicit unsupported calculation; activation proceeds through governance |
| Policy Library / Editor | List profiles and versions, draft/clone, grade/assessment/metric/formula tabs, preview supported definitions | Historical versions read-only; no destructive removal of referenced data |
| Course Policy Assignments | Course/Curriculum/regulation filter; inherited, retained, custom, unresolved; selected scope adoption | Compatible custom/display overrides protected; explicit Owner material replacement |
| Policy Comparison & Impact | Side-by-side semantic differences, impacted/retained/incompatible counts, pending candidates, scope selection | Owner confirms exact reviewed proposal; stale re-review; no recalculation execution |
| Examination Context / Publications | Session, academic year, academic period, exam type, authority, verified publication scope | Distinct from admission/placement; partial release evidence; no fabricated attempt |
| Import Wizard | File/worksheet, layout, academic context, profile, column mapping, preview and confirm | No authority write; unresolved identity/policy blocked for affected scope; issue summary and source coordinates |
| Mapping Profiles | Scoped list, clone/edit/archive, explicit reusable save, actual file revalidation | Previous candidate/profile versions traceable |
| Manual Result Entry | Student/enrollment, context, dynamic fields, official aggregates, evidence, Save Draft, Review, Confirm Staging | No fixed subject count, no current placement mutation, no direct result processing |
| Drafts & Import History | Search/filter by context/status/source; resume, inspect, authorized discard where eligible | No destructive deletion of confirmed history; safe retries and error feedback |
| Staged Candidate Detail | Read-only confirmed candidate, source values, bindings, preliminary issues, coverage, provenance, secure download where permitted | Phase 08 correction/readiness entry reserved for subsequent phase, not falsely available |
| Policy & Ingestion Audit | Filter authorized changes, source/mapping/candidate revisions and outcomes | No edit audit; permitted tenant access only |

### 4.1 First-time setup

College Owner/Admin opens Results → selects applicable academic context → drafts policy → defines supported metrics and grading/assessment/formula rules → verifies completeness and compatibility → selects compatible Courses/scope → reviews impact → Owner confirms activation. Admin may prepare proposal but cannot activate material policy. Cancel leaves current active state unchanged. Existing Courses with unresolved applicability show review required; unrelated Courses and all Phase 05–06 operations continue.

### 4.2 Subsequent global update

Clone/draft revision → compare → select compatible inheriting Courses → excluded Courses retain old version → custom policies protected unless explicit Owner replacement → independent compatible display preferences retained → impact preview → Owner confirms → atomic activation. Stale preview refresh required; no historical recalculation. Display-only edit uses independent lighter flow and audit.

### 4.3 Bulk import

Choose/upload supported file → explicitly select sheets and context/defaults → suggest layout/profile → review headers and unit+component mapping → resolve scoped Student/Subject identities → preview normalized candidate and issue scopes → explicitly confirm eligible staging scope → inspect receipt/history. Missing identity/policy remains raw review; allowed incomplete values may be staged with issues. Pre-confirmation edit/remap invalidates prior preview. Duplicate/conflicting academic identities reviewed, no overwrite. No auto processing. Template instructions distinguish text identifiers, source fields, required/optional and partial publication scope.

### 4.4 Manual entry and resume

Search Student → select enrollment, historical Semester and exam/publication context → resolve policy and allocated units → enter values/evidence → save draft or review → correct draft inputs → confirm through common staging. Resume restores entered values and historical binding, rechecks relevant dependencies and conflicts. Already confirmed candidate cannot be edited as ordinary draft. Later corrections route to Phase 08 when delivered.

### 4.5 Failure and recovery

Unsupported/malformed file: safe rejection and actionable issue, no academic effects. Network error: retain candidate/input, inspect operation receipt before retry. Stale proposal/candidate: refresh explicit preview; no hidden rebind. Unauthorized or cross-tenant access: server deny without leaking identifiers or source data. Partial publication: validate declared scope, retain remaining unknown coverage. No “process” button or authoritative result dashboard presented as available in Phase 07.

## 5. Logical information contracts and state invariants

| Contract | Required information and invariant |
|---|---|
| Authority/regulation assignment | Tenant, authority, scheme/version, applicable scope, validity, evidence; affiliation not authority |
| Identifier mapping | Issuer/type/raw string/validated normalized string, scope, validity, linked enrollment, evidence; no silent merge |
| Policy profile/revision | Immutable activated academic rules, metrics, assessment, grades, formulas, precision and provenance; mutable draft separate |
| Assignment | Applicable scope and inherited/retained/custom mode, selected revision and history; one College global pointer |
| Examination/publication | Authority, session/type/period, declared coverage and evidence; distinct from admission and attempt |
| Mapping profile | Versioned source layout, header path, unit and component targets, context scope |
| Source observation | Private file/digest/coordinates or manual source, original tokens, parser/mapping provenance |
| Candidate revision | Origin, context, resolved enrollment/unit, historical allocation, exact policy binding, normalized values, issues, version |
| Preliminary review evidence | Candidate/dependency version, issue kind and affected scope; not authoritative readiness |
| Future validation evidence | Phase 08 validated candidate/version, rule/dependency identity, scoped readiness; invalidated on relevant change |
| Future attempt/revision/metric | Phase 09 stable sitting identity and append-only revision lineage, official versus derived metrics, outcome and coverage |
| Future receipt/effective outcome | Phase 09 transactional authoritative result and receipt; deterministic replay and downstream reconciliation |

Conceptual lifecycle: draft or uploaded → preview → confirmed staging → Phase 08 validation/correction → scoped readiness → Phase 09 authorized processing → terminal outcomes. Draft, job, candidate, issue, publication and calculation states are independent. No final enum/table/API commitment. Preserve prior policy version on valid historical binding; never silently bind latest. Candidate revisions preserve source and previous mapping; changed identity invalidates relevant prior correction association. Phase 08/09 rules must support scoped partial processing only where academically independent; shared dependencies expand scope. An unknown policy prevents confirmed staging, not all source preservation. Invalid or missing mandatory fields may block a specific metric; official valid source data remains distinguishable.

## 6. Authorization and audit

| Operation | Owner | Admin | Super Admin |
|---|---|---|---|
| View own tenant results/configuration and permitted audit | Yes | Yes | No routine access |
| Draft policy, validate, compare, impact preview | Yes | Yes | No |
| Display preferences | Yes | Yes | No |
| Activate material policy/scope, replace custom, restore, retrospective amendment | Yes | No | No |
| Upload/manual entry/mapping/drafts/confirm staging | Yes | Yes | No |
| Phase 08 staged corrections | Yes | Yes | No |
| Phase 09 routine validated processing | Yes | Yes | No |
| Phase 09 processed revision/cancellation | Yes | No | No |
| Destructive original overwrite | No | No | No |
| Central reference policy management if separately implemented | No | No | Yes |

Application permissions and academic authorization both required; role cannot invent academic rules. Existing session, CSRF, College eligibility, private storage and audit mechanisms reused; enforce tenant and resource-level authorization at every API/read/download/mutation. No new roles or mandatory dual approval. Audit material action, tenant, actor, server time, reason, source/evidence, before/after version and affected scope, confirmation/revision reference and outcome. Do not expose sensitive raw marks or identifiers in operational logs. Retention and cleanup audit; preserve legal/academic holds. No cross-tenant resource access by guessing IDs. Recheck permission at confirmation, not just page entry.

## 7. Module-wise functional acceptance criteria

All below are proposed acceptance cases, **NOT EXECUTED**. Use synthetic fixtures for generic capabilities and separately redacted, verified real files for specific scheme certification. Focused module tests plus consolidated Phase 07 acceptance. P08/P09 downstream execution cases are not Phase 07 test passes.

### Module 7.1

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-71-01 | Affiliated autonomous programme | Authority resolves independently of affiliation; old assignment remains traceable | RA02–03, BD01 |
| AC-71-02 | Unknown or overlapping authority | Affected context unresolved; no automatic assignment | RC06,30,32 |
| AC-71-03 | Leading-zero or issuer-specific identifier | Text retained; only unambiguous authorized match accepted | RA01, BD01 |
| AC-71-04 | Unknown Student or ambiguous alias | Review; no automatic admission or merge | RI04,05, BD01 |
| AC-71-05 | Historical semester and later exam session | Pinned Curriculum/allocation and exam context distinct from current placement | RI05, BD03 |
| AC-71-06 | Unselected elective or missing Senior Entry history | No fabricated units or placement | RI01,04,05 |
| AC-71-07 | Partial publication reference | Declared scope recorded separately from exam sitting | RI25, BD03 |
| AC-71-08 | Existing registration Hall Ticket contract | Existing required/unique behavior remains unchanged | RA01, BD01 |

### Module 7.2

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-72-01 | Results setup absent | Academic and Student operations continue; affected staging blocked | RC01 |
| AC-72-02 | Incomplete policy wizard | Save/resume draft without activation | RC01,07 |
| AC-72-03 | Distinct grade codes same points | Allowed; conflicting normalized aliases rejected | RC20,25 |
| AC-72-04 | Overlapping or incomplete grade ranges | Require resolution before activation as applicable | RC24 |
| AC-72-05 | Decimal points and precision | No silent truncation; validate scale and unsupported precision | RC21,22 |
| AC-72-06 | Different components and zero-credit unit | Dynamic fields and independent eligibility | RC23, RI02,13 |
| AC-72-07 | Unsupported or contradictory conversion | Block affected calculation configuration; preserve valid source metrics | RC14,17, BD02 |
| AC-72-08 | Display-only preferences | No academic policy mutation or recalculation | RC15 |
| AC-72-09 | Grade-only or interim result definitions | No fabricated numerical value; explicit status semantics | RC26 |

### Module 7.3

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-73-01 | First global default adoption | Exactly one current College default; compatible assignments only | RC03,04, OBS01 |
| AC-73-02 | Global update excludes inherited Course | Retain previous pinned version | RC27,28 |
| AC-73-03 | Custom policy not selected | Preserve custom and compatible display preference | RC11,29 |
| AC-73-04 | Explicit custom replacement | Owner, compatibility, impact and confirmation required | RC29,35 |
| AC-73-05 | Historical policy and active draft | Referenced versions unchanged; draft has no active effect | RC07,12,16 |
| AC-73-06 | Material change with zero impact | Explicit current zero-impact review still required | RC09,33 |
| AC-73-07 | Proposal or scope changes after preview | Reject stale activation; regenerate preview | RC09,33 |
| AC-73-08 | Cancel confirmation or unauthorized Admin activation | No active change; server rejects unauthorized action | RC08,35, BD06 |
| AC-73-09 | New global pointer and historical valid binding | Do not silently rebind historical staged candidate | RC12,32 |
| AC-73-10 | Activation audit | Exact scope/version and actor recorded; no Phase09 recalculation claimed | RC16,34 |

### Module 7.4

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-74-01 | File/manual same academic inputs | Same logical candidate fields; source provenance distinct | RI14 |
| AC-74-02 | Preview generated | No authoritative result, enrollment, allocation or progression writes | RI14 |
| AC-74-03 | Unresolved mandatory identity/policy | Raw review retained; affected confirmed staging blocked | RC01,06, RI14 |
| AC-74-04 | Permitted incomplete numerical field | Stage with explicit unresolved issue; no ready/processed claim | RI18,26 |
| AC-74-05 | Concurrent or repeated staging confirmation | Idempotent operation; no duplicate staged submission | RI16 |
| AC-74-06 | Stale candidate after relevant change | Reject confirmation and re-review | RI14,23 |
| AC-74-07 | Same academic identity different values | Conflict/revision candidate; no overwrite | RI16,22 |
| AC-74-08 | Retention expiry and hold | Only eligible temporary data removed; hold and durable evidence protected | BD05, RI24 |
| AC-74-09 | Unauthorized source access | Deny server-side | RA11, BD06 |
| AC-74-10 | Mixed contexts and shared blocker | Only independently resolved permitted scope may confirm | BD04, RI26 |

### Module 7.5

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-75-01 | Dynamic standard long XLSX/CSV | Parse expected identifiers, context and applicable unit records | RI01,07 |
| AC-75-02 | Equivalent wide dataset | Equivalent normalized records with distinct provenance | RI07 |
| AC-75-03 | Grouped headers with repeated INT | Resolve unit+component targets within supported bounds | RI08 |
| AC-75-04 | Explicit worksheet selection | Only selected supported sheets imported; coordinates retained | RI07, BD04 |
| AC-75-05 | Saved profile with changed header | Revalidate; missing/unmapped distinguished | RI09,17 |
| AC-75-06 | Missing Subject, column and cell | Distinct diagnostics; elective/partial scope respected | RI10,17,18 |
| AC-75-07 | Blank, zero, recognized withheld and unknown token | Different typed interpretations; raw values retained | RI19 |
| AC-75-08 | Pre-confirmation mapping change | Successor preview; old confirmation stale | RI21 |
| AC-75-09 | One-time mapping change | Reusable profile unchanged absent explicit save | RI09 |
| AC-75-10 | Oversized archive or malformed file | Bounded safe rejection; no academic effects | DV-06-05 |
| AC-75-11 | Spreadsheet report with formula-like content | Safe literal export; no execution | DV-06-05 |
| AC-75-12 | Actual university format unavailable | No scheme certification claim; generic fixtures labeled | BD04-L |

### Module 7.6

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-76-01 | Select existing Student with multiple enrollments | Explicit applicable enrollment and historical exam scope | RI11, BD01 |
| AC-76-02 | Different elective and assessment requirements | Dynamic Student-specific fields | RI04,13 |
| AC-76-03 | Incomplete draft save and resume | Preserve values/context and recheck dependencies | RI15 |
| AC-76-04 | Grade-only official aggregate | Preserve source value; no fabricated marks | RI11, RC17 |
| AC-76-05 | Cross-source duplicate candidate | Review existing staging/history; no new authoritative result | RI16 |
| AC-76-06 | Concurrent draft edit | Stale edit rejected; input recoverable | RI15 |
| AC-76-07 | Manual confirmation with unresolved policy | Block affected staging | RI14 |
| AC-76-08 | Confirmed candidate opened as draft | No normal draft overwrite; later correction workflow | RI15,20 |

### Module 7.7

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-77-01 | Results setup missing | Actionable Results readiness only; unrelated navigation accessible | RC01 |
| AC-77-02 | Admin views policy governance | Draft/review available; Owner-only material actions not exposed | BD06 |
| AC-77-03 | Failed submission | Values retained and actionable server error shown | RA12 |
| AC-77-04 | Successful staging | Confirmed receipt/history and feedback, no processed-result label | RI14 |
| AC-77-05 | Stale or uncertain persistence | Refresh/reconcile before retry; no false success | RA07 |
| AC-77-06 | Result history and source detail | Read-only confirmed values, provenance and permission-aware access | RI24 |
| AC-77-07 | Loading/empty/forbidden states | Clear accessible feedback, consistent breadcrumb and navigation | RA12 |
| AC-77-08 | Deferred functionality | No active Phase08/09 processing or bulk-grid controls misrepresented | RC19, BD04 |

### Module 7.8

| ID | Scenario | Required observable result | Trace |
|---|---|---|---|
| AC-78-01 | Existing academic and student smoke paths | No regression in registration, allocation, curriculum or progression | RC19, RA12 |
| AC-78-02 | Role and tenant boundary negative tests | Cross-tenant/unauthorized policy, file and staging access denied | RA11 |
| AC-78-03 | Concurrent confirmation and retry | No duplicate staging, preserved original evidence | RA07 |
| AC-78-04 | Resource profiling | Bounded archive expansion, memory/time and concurrent preview usage demonstrated | DV-06-05 |
| AC-78-05 | Partial and historical fixture suite | Correct context and coverage; no invented history | RI05,25 |
| AC-78-06 | Focused test/build evidence | Backend/frontend targeted verification, TS/build recorded with failures/limitations | RA12 |
| AC-78-07 | Phase08 handoff | Versioned candidates and preliminary issues available; no authoritative result rows | RI14,26 |
| AC-78-08 | Deployment risk register | DV-06-11 retained as mandatory pre-deployment gate; no deployment authorization | RA12 |

**Total: 73 proposed Phase 07 acceptance scenarios.** These are specification cases, not executed tests.

## 8. Phase 08–13 handoff and integration acceptance (future)

Phase 08 owns detailed issue validation, inline correction, confirmed-stage remapping and corrected re-import comparison. Preserve previous corrections; review changed target identity; omissions do not delete previous results. Targeted revalidation includes old/new identity, shared policy and aggregate dependencies. Phase 09 owns stable attempt and revision identity, cancellation, effective outcome, authoritative calculation and atomic commit/receipt with retry; no latest upload or highest marks default. Commit-time authorization and current readiness mandatory. A correction to existing attempt differs from another sitting. Preserve previous revisions and independent imported/derived values.

| Future consumer | Contract and required acceptance |
|---|---|
| 08 | Candidate/source/mapping/policy revisions, preliminary issues; verified corrections preserve original and invalidate affected readiness |
| 09 | Validated scoped candidate; reject stale validation and unresolved blockers; atomic revision/receipt, exact decimal metrics, independent execution outcome |
| 10 | Effective academic outcome and chronology; pending/withheld not automatically fail; reconcile backlog clearance/reopening on authorized revision |
| 11 | Historical Student enrollment, allocations, attempts, revisions, authority and policy lineage; no fabricated history |
| 12 | Metric definitions, scale, coverage, eligible denominator and effective version; no blind cross-scale ranking or revision double counting |
| 13 | Full end-to-end regression, concurrent commit/retry, security, migration compatibility, projection rebuild and deployment hardening |

Version-aware downstream refresh must not allow older events to replace newer projections; durable reconciliation intent and retry design pending. Distinguish academic effective time from recorded revision time. Downstream consumes authoritative facts, never raw staging. These are future acceptance obligations, not delivered Phase 07 features.

## 9. Evidence limitations and release gates

R1 evidence register E01–E13 remains controlling; no new external research in this specification. Six universities researched, actual College XLSX/CSV exports inspected 0/6. Evidence A = directly inspected primary source, B = indexed extract, C = prior lead not reverified, X = missing. Do not upgrade evidence grade merely because R1 deliverable approved.

| Authority | Scope / limitation | Action |
|---|---|---|
| OU | E01 B, E02 C; PG CBCS and previous mixed-publication lead | Verify applicable UG regulations, identifiers and actual redacted result export |
| JNTUH | E03/E04 A, selected R22/R25 regulations | Verify actual export and exact scheme applicability, best-credit selection details before automation |
| DU | E05 C, E06 B | Reopen official guidelines and applicable amendments before executable preset |
| SPPU | E07 A; E08 C | Contradictory conversion formulas/examples remain blocked; verify applicable clarification and specimen scope |
| IGNOU | E09/E10 B, E11 C | Verify full programme guide, component and release semantics before scheme certification |
| Melbourne | E12 A, E13 C | Verify historical/interim grade rules and actual export, not all programmes certified |

E07 discrepancy examples: CGPA 9.00 formula 85% vs worked example 84%; CGPA 8.00 formula 75% vs example 72.5% (see approved R1/R2 report for source location). Do not choose one silently. Preserve valid official percentage and mark independent conversion unavailable. Do not hardcode OU mappings, universal Hall Ticket length, affiliation-as-authority or universal conversion formulas. No university-specific support claim until representative source and applicable rules are validated.

EF-01–08: best-credit automation deferred; bounded conditional formulas only verified; grace/condonation official values preserved, automation deferred; carried components retain provenance; clearance-dependent computation eligibility explicit; continuing-unit coverage distinct; historical exclusions versioned; official and derived metrics independent. Retain actual institution authority, alias validity, directed equivalence, attempt/revision and publication evidence gaps. Generic design can proceed under separate authorization without fabricating evidence; unsupported operation must remain blocked.

DV-06-05 resource assurance is Phase 07 engineering gate. DV-06-11 mandatory before production deployment. DBR-06-09/16, DV-06-10, ACE-REF-01 and existing unmapped endpoint behavior retain previous dispositions. Unrelated frontend change remains untouched. No new dependency audit or test execution performed.

## 10. Functional requirement traceability index

Each row maps requirements to Phase 07 modules and/or later execution. Refer to the approved baseline §5 for every numbered sub-decision; this index does not replace the full 899-row register.

| Requirement range | Phase 07 ownership | Later responsibility |
|---|---|---|
| RC01–07 | 7.1–7.3 setup, policy resolution, scope, draft and activation | 09 validated execution |
| RC08–09 | 7.3/7.7 confirmation and impact | 09 execution impact tracking |
| RC10 | 7.3 activation/recalculation intent and binding contract | 09 eligible recalculation |
| RC11–12 | 7.1/7.3 assignment and historical version preservation | 09 historical result bindings |
| RC13 | 7.4–7.6 source provenance | 08 correction audit, 09 original/derived/effective history |
| RC14–18 | 7.2/7.3 formula definitions, precision, display separation, missing-data rules | 08 validation, 09 calculation |
| RC19 | 7.4/7.8 handoff and compatibility | 08–13 shared contracts |
| RC20–26 | 7.2/7.4 grade, assessment, outcome and status definitions | 08 detailed verification, 09 computation |
| RC27–35 | 7.3/7.7 selective assignment, impact, audit, authorization | 09 revision/recalculation execution |
| RI01–06 | 7.1/7.5/7.6 context, identity and dynamic mapping | 08 detailed resolution/equivalence |
| RI07–10 | 7.5 file formats, mapping profiles and preliminary completeness | 08 full academic completeness |
| RI11 | 7.6 individual entry | 08/09 common pipeline |
| RI12 | Deferred in-app grid, approved feasibility only | Post-MVP |
| RI13–15 | 7.4–7.7 dynamic fields, common staging, draft/resume | 08/09 same contract |
| RI16 | 7.4–7.6 staging duplicates and revision candidates | 09 authoritative uniqueness/revisions |
| RI17–19 | 7.4–7.6 preliminary field issues and typed source values | 08 detailed validation |
| RI20–23 | 7.4–7.6 correction-capable contract, pre-confirmation mapping/draft edits | 08 staged inline correction, remapping, reimport, targeted revalidation |
| RI24–25 | 7.4 original provenance and partial publication scope | 08 correction audit, 09 effective revision and publication |
| RI26 | 7.4 staging gates and blocked issue contract | 08 scoped readiness, 09 authoritative gates |

RA01–12 remain conceptually reconciled, not all implemented: 7.1 (RA01–05,08); 7.2–7.3 (RA02–03,08–09); 7.4–7.6 (RA04–10); 7.7–7.8 (RA11–12); authoritative attempt/revision semantics RA04–07 remain Phase 09 work. Preserve existing architecture and approved scope.

## 11. Technical planning gate and owner handoff

Before implementation, obtain separate owner approval of this R5 document and authorize a consolidated Phase 07 technical/module plan. That plan must inspect current repository and approved references; resolve exact schema/API/DTO/enums, decimal scale, lock order, idempotency keys, transaction boundaries, policy validation, parser budgets, lifecycle and retention mechanisms, and migration compatibility. Do not prematurely implement Phase 08–13. No unnecessary repeat of approved functional decisions. If a genuine evidence-dependent operation remains unresolved, design it as explicitly unsupported or review-required; do not certify its scheme. Use one initial plan plus at most one consolidated correction unless material blocker remains. Focused tests during development; consolidated owner manual acceptance at 7.8; complete MVP verification at Phase 13.

| Tracker | State |
|---|---|
| Functional register | 61/61 approved; 899 documented sub-decisions in companion baseline |
| Architecture reports | Approved with OBS-07-01/02 |
| R1–R4 | Approved deliverables subject to documented evidence gaps |
| R5 business decision package | 6/6 groups, 64/64 decisions approved |
| R5 final specification | Ready for owner review, not yet approved |
| Phase 07 modules | 0/8 implemented or approved |
| Overall MVP | 6/13 phases approved (46.2%, phase count) |
| Actual bulk export verification | 0/6 |

Copy-ready handoff: Read the approved companion documents and this specification. Preserve all RC/RI and BD-R07 decisions and evidence gaps. Continue from R5 specification review; only after explicit owner authorization prepare the Phase 07 consolidated technical plan using the proposed 7.1–7.8 decomposition. Do not implement, modify Master Context, create migrations, change database data, install dependencies, or commit/push Git without separate approval.

## Appendix A — Approved R5 decision register (64 decisions)

The following concise English wording preserves the approved decision substance. The owner approved all six groups on 17 December 2026 with no remarks; technical design and evidence conditions remain.

### BD-R07-01

| ID | Approved decision |
|---|---|
| BD-R07-01-A | Separate affiliation and academic authority. |
| BD-R07-01-B | Support affiliated, autonomous and independent Colleges. |
| BD-R07-01-C | Resolve authority by Course, Regulation, Curriculum and academic context. |
| BD-R07-01-D | Preserve mandatory Hall Ticket and existing Student ID architecture. |
| BD-R07-01-E | Support configurable additional external identifiers. |
| BD-R07-01-F | Historical aliases authorized and auditable. |
| BD-R07-01-G | Ambiguous Student identity prevents automatic result matching. |
| BD-R07-01-H | No automatic Student registration from result import. |

### BD-R07-02

| ID | Approved decision |
|---|---|
| BD-R07-02-A | University-independent configurable academic calculations. |
| BD-R07-02-B | College-wide default with compatible Course and Regulation policies. |
| BD-R07-02-C | Maintain multiple metrics independently. |
| BD-R07-02-D | Configurable grade scales and points. |
| BD-R07-02-E | Dynamic assessment components beyond fixed Internal/External. |
| BD-R07-02-F | Configurable component and overall passing criteria. |
| BD-R07-02-G | Separate calculation and credit eligibility. |
| BD-R07-02-H | Bounded validated conversion formulas. |
| BD-R07-02-I | Exact decimal authoritative arithmetic. |
| BD-R07-02-J | Separate calculation and display precision. |
| BD-R07-02-K | Unsupported formulas block automatic calculation, not valid originals. |
| BD-R07-02-L | Advanced academic automation deferred until verified and authorized. |
| BD-R07-02-M | Contradictory regulations block affected activation or calculation. |

### BD-R07-03

| ID | Approved decision |
|---|---|
| BD-R07-03-A | Exam context independent of current Student Semester. |
| BD-R07-03-B | Use historical Curriculum and applicable policy. |
| BD-R07-03-C | Separate attempt and result revision identities. |
| BD-R07-03-D | Support regular, supplementary and improvement contexts. |
| BD-R07-03-E | Controlled revaluation, recounting and cancellation revision workflows. |
| BD-R07-03-F | Support partial publications. |
| BD-R07-03-G | Separate publication and academic completeness. |
| BD-R07-03-H | Effective result selected by policy, not automatic latest/highest marks. |
| BD-R07-03-I | Historical Subject equivalence requires explicit evidence. |
| BD-R07-03-J | Pending, absent and withheld not automatically fail. |
| BD-R07-03-K | Authorized revisions trigger downstream reconciliation. |

### BD-R07-04

| ID | Approved decision |
|---|---|
| BD-R07-04-A | XLSX and CSV launch formats. |
| BD-R07-04-B | Dynamic standard templates. |
| BD-R07-04-C | Long and wide layouts. |
| BD-R07-04-D | Custom mapping and reusable profiles. |
| BD-R07-04-E | Bounded multi-header and explicit worksheet selection. |
| BD-R07-04-F | Mixed contexts require reliable explicit resolution. |
| BD-R07-04-G | Individual entry and Save Draft mandatory. |
| BD-R07-04-H | Common staging for all ingestion. |
| BD-R07-04-I | Defer RI12 manual bulk grid post-MVP. |
| BD-R07-04-J | Exclude PDF/OCR/direct portal integration from MVP. |
| BD-R07-04-K | Mandatory workbook resource and parser security safeguards. |
| BD-R07-04-L | No actual university export compatibility claim without representative verification. |

### BD-R07-05

| ID | Approved decision |
|---|---|
| BD-R07-05-A | Private tenant-isolated source storage. |
| BD-R07-05-B | No destructive original academic value overwrite. |
| BD-R07-05-C | Separate temporary upload, draft and confirmed record retention classes. |
| BD-R07-05-D | Preview 7-day and draft 30-day defaults subject to technical design. |
| BD-R07-05-E | Confirmed source minimum 365 days subject to obligations/evidence. |
| BD-R07-05-F | Cleanup must not destroy authoritative history. |
| BD-R07-05-G | Material correction reason, actor, timestamp and applicable evidence. |
| BD-R07-05-H | No unnecessary sensitive academic data in operational logs. |
| BD-R07-05-I | Preservation obligations/holds override automatic cleanup. |
| BD-R07-05-J | Authorized auditable retention and archival. |

### BD-R07-06

| ID | Approved decision |
|---|---|
| BD-R07-06-A | Reuse SUPER_ADMIN, COLLEGE_OWNER and COLLEGE_ADMIN. |
| BD-R07-06-B | Admin routine import, manual entry, validation and authorized routine processing. |
| BD-R07-06-C | Owner material policy activation. |
| BD-R07-06-D | Owner custom replacement and restoration. |
| BD-R07-06-E | Owner authoritative historical revision and cancellation. |
| BD-R07-06-F | No routine Super Admin tenant academic result mutation. |
| BD-R07-06-G | Server-side operation authorization and tenant isolation. |
| BD-R07-06-H | Role permissions cannot bypass academic authority constraints. |
| BD-R07-06-I | No mandatory dual approval or new permission module in MVP. |
| BD-R07-06-J | Audit all material academic operations. |

Total: 64 approved R5 sub-decisions.
