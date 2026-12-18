# Acadlytic — R3–R4 Consolidated Shared Architecture Design

Version 1.0 | 17 December 2026 | PROPOSED — OWNER REVIEW REQUIRED

## 1. Authority and scope
R1/R2 evidence-limited report, both architecture inspection/reconciliation reports (with OBS-07-01/02), and all 61 RC/RI requirements are owner approved. This design preserves them. It does not certify university support, approve schema/API implementation, or close R5. Repository evidence is agent-reported: HEAD 94d568c6fcc5feeabeb6742ab1b4373a5418ba3e, V17, MySQL 8.4.0, 44 tables at inspection. No new repository execution. Six universities researched, actual bulk exports verified 0/6. Existing unrelated frontend edit untouched. Source documents: Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md; Acadlytic_Phase_07_R1_Consolidated_Evidence_and_R2_Final_Reconciliation_v1.0.md (sections 2–10); approved architecture reports. No new external research in this design pass.

## 2. Architecture and ownership
Retain modular Spring Boot/React/MySQL application; additive Results domain, not separate microservices or databases. Logical contracts below are not physical tables, endpoints or finalized enums.

| Phase | Owns | Output |
|---|---|---|
| 05–06 (existing) | Published curricula, enrollment, historical allocations, academic calendar, immutable student identity | Authorized historical references |
| 07 | Authority/regulation, policy setup/versioning/activation, exam context, import/manual draft, mapping, preliminary review and staging | Versioned staging candidate with source and policy binding |
| 08 | Detailed validation, correction lineage, remap/reimport review, dependency readiness | Validated candidate revision and scoped readiness evidence |
| 09 | Commit gates, attempt/revision ledger, effective result, calculation execution | Authoritative versioned facts and separately tracked derived metrics |
| 10 | Backlog lifecycle projections | Policy-aware outstanding and cleared obligations |
| 11 | Academic Passport | Historical timeline and provenance |
| 12 | Analytics | Scoped comparable metrics, coverage, denominators |
| 13 | Integration, security, recovery and release hardening | Verified end-to-end contracts |

No staging operation creates authoritative outcomes or mutates student progression. Phase 07 preliminary mapping and Phase 08 correction workflows share candidate contracts; do not implement Phase 08/09 engines prematurely.

## 3. R3 logical contracts
| Contract | Minimum logical information | Invariants |
|---|---|---|
| Authority assignment | tenant, academic authority, applicable course/regulation/curriculum/cohort scope, validity, evidence | Affiliation is not authority; unknown/overlap reviewed; historical reference stable |
| External identifier | issuer, type, exact raw string, validated normalized string, scope, validity, linked enrollment, evidence | Preserve leading zeros; no relaxation of existing Hall Ticket uniqueness; ambiguous matches blocked |
| Regulation | authority, scheme identity/version, applicability, evidence | Distinct from Curriculum and policy version |
| Academic policy version | profile, immutable revision, applicable scheme, assessment definitions, grade mappings, eligibility, precision, formula templates, evidence | One current global default per College; other assignments distinct; no destructive edits |
| Policy assignment | course/scope, mode inherited/retained/custom, applicable version and history | Selected compatible adoption only; preserve custom and historical bindings |
| Examination context | authority, exam period/session, type, applicable regulation and academic period, source context | Not inferred from current placement or admission year |
| Publication | source reference, declared coverage, context, publication revision/evidence | Partial scope verified; omission is not deletion |
| Mapping profile | tenant, format/layout, header paths, mapping rules, scope, version | Revalidate actual file; explicit profile update |
| Source observation | private source reference/digest or manual evidence, coordinates, raw values, parser/mapping version | Immutable evidence subject to approved retention; no sensitive operational logging |
| Candidate revision | origin, source refs, resolved context, enrollment/unit, policy/curriculum/allocation refs, typed values, corrections, version | File/manual same normalized contract; draft/preview no authoritative writes |
| Validation evidence | candidate version, rule version, dependency fingerprint, issue codes, affected scopes, current readiness | Cannot authorize stale candidate; warnings distinct from blockers |
| Attempt | stable tenant-scoped academic identity, enrollment, applicable unit/period, verified sitting/context | Distinct from placement, publication, source file and policy version |
| Authoritative revision | attempt, prior revision, official values/outcome, reason/evidence, policy binding, actor/time | Append-only lineage, authorized effective selection; no latest-upload wins |
| Metric observation | definition/version, value, unit/scale, origin, coverage, eligibility, input lineage, precision | Imported and calculated values independent; no fabricated conversion |
| Processing receipt | operation/idempotency identity, candidate revision, authorized scope, outcome and linked committed versions | Atomic with relevant authoritative write; safe retry |

## 4. Resolution and freeze points (RA-01–03,08–09; RC-01–07,11–18,27–35)
Resolve academic authority/regulation and validate applicable Course, Curriculum, cohort and exam context. Established historical binding wins where applicable; otherwise resolve explicit compatible custom or retained assignment, then compatible inherited College default. Reject ambiguity rather than selecting arbitrarily. Authorized retrospective amendments require separate scope, impact and revision. Display preferences and metric presentation independent of academic policy; preserve compatible overrides. Draft has no active effect. Preview captures exact proposed binding; confirmation rechecks and pins it. Subsequent correction checks dependencies; processing rechecks current eligibility and exact applicable binding, never silently swaps to latest. A valid historical binding does not become invalid merely because a new default exists.

Policy activation: draft → validate → semantic comparison → select compatible courses/effective scopes → mandatory impact preview → authorized SweetAlert2 confirmation → server-side stale check → atomic activation/audit. One global pointer per College (OBS-07-01); retained courses remain pinned, custom replacements explicit. Impact bound to proposal, relevant versions, selected scope and relevant data dependencies. Zero-impact must be explicit. Activation and recalculation outcome independent; Phase 07 exposes intent/contract, Phase 09 executes eligible derived recalculation. No blanket historical rewrite.

## 5. Shared ingestion and corrections (RA-04–10; RI-01–26)
Supported source adapters: standard long XLSX/CSV and configured wide, grouped headers within tested bounds proposed. Individual manual entry mandatory; optional in-app bulk grid feasibility only. Mixed contexts permitted in design only if each independently resolved and securely partitioned; launch acceptance pending BD-R07-04. No actual university export certified. File adapters retain header path, sheet/row/column and original tokens; manual adapter retains field identity and evidence. Resolve applicable expected units using historical allocations/electives and publication scope, not fixed counts. Never auto-create students, subjects or allocations. Source scope/defaults can be supplied explicitly where verified; row overrides must be validated. Unsupported layouts return actionable issues.

Conceptual lifecycle: draft/upload → preview → confirmed staging → detailed validation/correction → scoped readiness → authorized processing → terminal outcome. Job, candidate, issue, publication and calculation states independent. Preserve unresolved raw observations for review; unresolved mandatory identity/policy prevents affected confirmed staging. Permitted incomplete fields may enter staged review; cannot authorize blocked calculations. Draft resume retains context and optimistic revision; recheck duplicate and dependency state. Discard unconfirmed drafts per retention policy, not committed history.

Correction strategy: inline verified typed amendment; mapping change generates successor candidate from original source; corrected file creates linked new source and academic-identity difference report. Preserve compatible prior corrections, flag changed identity/field conflicts and require explicit reassociation. Omitted records never automatically deleted. Source, normalized representation, correction, validated input and authoritative fact are distinct logical layers. Targeted revalidation includes dependent units/metrics and both old/new identity contexts; broader validation if shared dependency changed or uncertainty exists.

## 6. Academic identity, duplicates and revisions (RA-04–08)
Use distinct identities for source digest/replay, job/row retry, academic attempt, publication and revision. Proposed attempt key semantics: tenant + enrollment + applicable academic unit/period + verified sitting discriminator; final key and equivalence rules depend on scheme evidence, not a locked SQL constraint. Revaluation/correction/cancellation and subsequent releases are not new sittings by default. Repeated examination may create a new attempt when evidenced. Same attempt and same facts: deduplicate or link provenance; differing facts: conflict or authorized revision candidate. Never derive attempt number from row order, file name or policy version. Historical subject equivalence directional/scoped/evidenced, not name similarity.

## 7. Concurrency and transactional design (RA-07,11–12)
Reuse existing College tenant/lock discipline; propose deterministic acquisition order covering shared authority/policy scope, enrollment/academic identity, candidate revision, attempt/effective pointer and receipt, finalized against actual Phase 05–06 lock order in technical planning. Use version fences and database uniqueness for business identity; do not depend on in-memory locks or frontend button disabling. Recheck authorization, relevant dependency versions, validated identity and duplicate/revision rules inside authoritative transaction. Commit authoritative revision/effective pointer and receipt atomically within approved academic consistency unit. Failed transaction leaves no half-result; retry consults receipt, detects stale inputs and never duplicates success. Independent eligible records can proceed only if policy/dependencies allow; shared cohort constraints expand scope. Job reports distinguish eligible, blocked, skipped, succeeded and failed; counts of students, attempts and metrics not interchangeable. Durable post-commit reconciliation intent (transactional outbox or equivalent pending marker, design choice) enables retryable downstream refresh without pretending distributed atomicity. No specific infrastructure commitment.

## 8. Calculation catalogue (RA-09; RC-02,10,14–26)
Recommended bounded launch catalogue pending BD-R07-02: weighted grade-point and numerical-mark averages, additive/weighted components, independent thresholds and overall passing, explicit credit inclusion, bounded grade bands and code aliases, linear/offset and validated piecewise conversions, clearance-dependent eligibility. Use exact decimal arithmetic (BigDecimal and compatible DECIMAL representation); explicit rounding boundaries, precision and units, no silent truncation. Validate range overlap/gaps, denominators, supported operations and eligibility. Original official aggregate remains independent even when computed value unavailable or differs. Missing/zero/absence/withheld/not applicable/unknown distinct; status, outcome, grade, points, assigned/earned/eligible credits distinct. No universal zero/failure or reverse conversion. Evidence limitations: SPPU contradictory conversion blocked; best-credit automation, generalized grace/condonation and cohort grading deferred pending rules; carry-forward provenance and continuing-unit coverage supported conceptually, automation only with verified semantics. Imported official outcomes may remain usable where lawful and validated. E03–E13 references in approved R1/R2 report retain evidence grades.

## 9. R4 downstream contract
A logical effective result view carries tenant, stable student/enrollment, authority, regulation, academic unit and historical assignment, exam context, attempt and effective revision, outcome/publication state, official and derived metrics with definitions/units/scales/coverage/eligibility, credit facts, policy binding, provenance, version and effective time. Historical as-of queries distinguish academic effective time from recorded revision time; exact storage design pending. Consumers never read raw staging as authoritative data.

| Consumer | Required behavior | Revision behavior |
|---|---|---|
| Backlogs (10) | Identify outstanding academic obligations from applicable effective outcomes and approved equivalence; pending/withheld not automatically fail | Reconcile clearance/reopening on effective revision/cancellation under policy; retain earlier failures |
| Passport (11) | Show enrollment, historical units, attempts, source/effective facts and coverage; honor access | Append revised timeline and preserve original evidence references; no fabricated senior-entry history |
| Analytics (12) | Count unique eligible enrollments/students per defined denominator; distinguish declared/whole-cohort pass rates; compare only compatible metrics | Refresh affected cohort/metric projections, prevent revision double counting, expose freshness |
| Integration (13) | Verify migration compatibility, access, source integrity, idempotency, arithmetic, downstream consistency and recovery | Rebuild/reconcile projections from authoritative facts; verify retries and cancellations |

Illustration: 70 passes, 20 fails, 10 pending gives 70/90 = 77.78% declared pass rate and 70/100 = 70% whole-cohort pass share; different denominator definitions. No cross-scale GPA ranking without authorized comparable definition. Version-aware refresh must not let older event overwrite newer projection; retries idempotent, stale views labeled, recoverable from authoritative state. No implementation of downstream phases now.

## 10. Security, resource and retention gates (OBS-07-02; RA-11–12)
Reuse session/CSRF/tenant/audit/storage foundations, extend resource-level authorization to every source, mapping, candidate, correction, policy and result operation. Server checks operation permission and academic authority separately. Proposed Owner material activation/revision rights; Admin draft/import/review; processing/delegation unresolved BD-R07-06. No routine Super Admin tenant mutation. Private source download and validation, avoid raw personal results in operational logs; durable academic provenance separated from temporary bytes, retention periods unresolved BD-R07-05. DV-06-05: bound aggregate archive expansion, sheets, rows/cells, parser memory/time and concurrent jobs; reject malformed/unsafe input, never execute formulas/macros, sanitize exported spreadsheet cells. Exact budgets require focused profiling. DV-06-11 remains mandatory pre-deployment remediation. No new library install or dependency audit performed.

## 11. RA reconciliation and remaining decisions
| RA | Contract resolution | Remaining gate |
|---|---|---|
| 01 | Scoped external identity | Namespace/alias lifetime evidence |
| 02–03 | Independent effective authority | Institution-specific assignments/evidence |
| 04–05 | Exam context and attempt distinct from placement | Sitting and repeat semantics |
| 06 | Revision lineage and controlled effective selection | Cancellation/release authority |
| 07 | Business uniqueness, version fences and receipts | Exact keys/transactions/lock-order verification |
| 08 | Historical allocations and scoped equivalence | Equivalence evidence |
| 09 | Versioned decimal assessment catalogue | Scheme-specific rules and precision |
| 10 | Shared staging and source adapters | Real samples, launch layout bounds |
| 11 | Extended resource-level security | Permissions and retention |
| 12 | Additive phase contracts | Technical planning and focused regression |

All 12 conceptually addressed; no implementation or complete evidence certification. R5 owner package: BD-R07-01 identity/authority; 02 formula/assessment scope; 03 attempt/publication semantics; 04 import layouts/mixed contexts/grid; 05 retention; 06 permissions. No reopen of 61 approved requirements. Exact schema, API DTOs, enums, storage scales, parser limits, migration version and module decomposition are subsequent design/technical choices, not approved here.

## 12. Design acceptance matrix (proposed, not executed)
| ID | Scenario | Required result | Trace |
|---|---|---|---|
| A01 | Affiliated autonomous programme | Correct authority independent of affiliation | RA02–03 RC06 |
| A02 | Leading-zero historical ticket | Preserve raw and resolve only verified scope | RA01 RI04–05 |
| A03 | Global default changed | Custom/retained and historical versions preserved | RC03–12,27–33 |
| A04 | Changed proposal after impact | Stale activation rejected | RC09,33 |
| A05 | Unsupported SPPU conversion | Block calculation; preserve valid official value | RC14,17 |
| A06 | Component failure despite total pass | Apply independent verified threshold | RC23 RI08 |
| A07 | Unselected elective blank | Not missing | RI04,10 |
| A08 | Mixed examination file | Resolve/partition supported contexts or review | RI05,07 RA10 |
| A09 | Manual/file same attempt | No duplicate fact | RI14,16 |
| A10 | Revaluation versus new sitting | Revision versus new attempt | RI05,16,24 |
| A11 | Correction after validation | Invalidate dependent readiness | RI20,23 |
| A12 | Remap affects prior correction | Explicit conflict review | RI21 |
| A13 | Corrected file omits old record | No deletion | RI22,25 |
| A14 | Partial publication | Preserve scope, no fabricated values | RI25 |
| A15 | Two concurrent commits/retry | One authorized effective transition and receipt | RI16,26 |
| A16 | Shared cohort dependency unresolved | Block applicable scope | RI26 |
| A17 | Unauthorized cross-tenant file/result | Deny | RC35 RA11 |
| A18 | Oversized decompressed workbook | Bounded safe rejection | DV-06-05 |
| A19 | Result revision clears/reopens backlog | Policy-aware reconciliation, history retained | RC19 |
| A20 | Older refresh arrives late | Cannot overwrite newer projection | RC19 RA07 |
| A21 | Analytics missing/pending | Explicit coverage and denominator | RC17,19 |
| A22 | Senior entry history absent | No invented history | RC17 RI05 |
| A23 | Display-only change | No academic recalculation | RC15 |
| A24 | Phase05–06 ordinary operations | Unchanged by incomplete Results setup | RC01,19 |

## 13. Tracker and handoff
Functional baseline 61/61 approved; architecture reports approved; R1/R2 evidence-limited deliverable approved. R3/R4 design prepared for owner review, not yet approved. R5 final business decision package, pages/workflows, module breakdown and executable acceptance criteria pending. Actual exports 0/6; scheme evidence gaps preserved. MVP phases 6/13 (46.2%, phase count only); Phase 07 NOT_STARTED. No implementation, schema, migration, Git, database or Master Context change. Recommended destination docs/07-phase/. After design acceptance, consolidate six remaining decision groups in one R5 round; obtain redacted real source samples if available without blocking generic standard-template design. Do not certify unsupported university schemes.
