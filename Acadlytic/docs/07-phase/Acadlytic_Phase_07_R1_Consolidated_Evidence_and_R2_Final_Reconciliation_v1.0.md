# Acadlytic — R1 Consolidated Evidence Report & R2 Final Reconciliation

**Version:** 1.0 | **Date:** 17 December 2026  
**Status:** Prepared for owner review; functional baseline approved; evidence-limited reconciliation; implementation NOT_STARTED.  
**Destination recommendation:** `docs/07-phase/` (local repository not modified).

## 1. Executive verdict

Retain the 61 approved requirements (RC-01–35, RI-01–26). No reversal is proposed. The six-university evidence supports a configurable, authority-aware and versioned Results architecture, not six separate university engines. Exact scheme coverage must be demonstrated individually. No actual College bulk spreadsheet from any of the six universities has been verified. The report is a final R2 reconciliation *proposal*, not approval of R1 closure, R3 technical design, R5 specification or implementation.

Inputs: Consolidated Research and Functional Baseline v1.0; owner-approved Read-Only Architecture Compatibility Inspection and Consolidated Architecture and Functional Baseline Reconciliation v1.0; OBS-07-01 (one current Global Default per College), OBS-07-02 (security reuse requires Results-specific controls). Repository facts are agent-reported, not independently executed: HEAD `94d568c6fcc5feeabeb6742ab1b4373a5418ba3e`, MySQL 8.4.0, V17, 44 tables at inspection. The unrelated CollegeReviewDetailPage.tsx change remains untouched.

## 2. Evidence grading and scope

- A: official primary document/page directly reopened and relevant content inspected in this report's preparation.
- B: official-domain indexed extract inspected; full document not successfully reopened in this preparation. Provisional, not sufficient for executable scheme certification.
- C: previous research finding or source lead not independently reverified in this preparation. Do not activate a policy from C evidence alone.
- X: missing evidence. Public individual result pages, regulations and blank specimens are not bulk export samples.

All sources are scheme-specific. No claim is made that any document covers every programme, cohort or later amendment. No authenticated portal was accessed and no personal student results collected.

## 3. R1 source register

| ID | Authority and source | Scope / locator | Evidence |
|---|---|---|---|
| E01 | [OU Commerce and Business Management examination regulations](https://www.osmania.ac.in/uccbm/Examinations.php) | PG CBCS, indexed examination rules | B |
| E02 | [OU result directory](https://www.osmania.ac.in/examination-results.php) | Earlier research: regular/backlog publication lead | C |
| E03 | [JNTUH R22 B.Tech regulations](https://www.jntuh.ac.in/uploads/academics/R22B.Tech.RevisedAcademicRegulations.pdf) | 2022–23, non-autonomous constituent/affiliated colleges; printed pp. 13, 15; §§9.3–9.9, 9.11, 11.2 | A, PDF pages visually inspected |
| E04 | [JNTUH R25 B.Tech regulations](https://www.jntuh.ac.in/uploads/bulletins/R25B.Tech.AcademicRegulationsV2.pdf) | 2025–26, non-autonomous affiliated colleges; printed p. 9 §§10.3–10.11; degree credits §3.1 | A, PDF page visually inspected |
| E05 | [DU March 2023 UGCF guidelines](https://academicaffairs.du.ac.in/wp-content/uploads/2025/09/3_06032023_Final-Guidelines-NEP-UGCF-2022-S.pdf) | Previous research document; inaccessible on re-open | C |
| E06 | [DU affiliated college UGCF assessment guidance](https://sbs.du.ac.in/internal-continuous-assessment-ugcf-2022/) | Indexed extract: internal/continuous assessment and repeat rules | B |
| E07 | [SPPU BCA Science online 2024 pattern](https://unipune.ac.in/cdoe/SYLLABUS/BCA%20Science%20OL%20Mode%202024%20Pattern%20Syllabus.pdf) | Effective July–August 2026; printed pp. 11–12, conversion and revision rules | A, PDF pages visually inspected |
| E08 | [SPPU examination ordinances](https://exam.unipune.ac.in/Pages/Ordinances.html) and [2019 marksheet specimen](https://exam.unipune.ac.in/Docs/marksheet/Format%208_01072022.pdf) | Earlier grace/condonation and identifier evidence; not re-opened here | C |
| E09 | [IGNOU BCA Online July 2025 guide](https://www.ignou.ac.in/viewFile/SOCIS/programmeguide/BCA-NEWOL-Programme-Guide-July-2025.pdf#page=55) | Indexed project BCSP-165 evaluation table; full document inaccessible on re-open | B |
| E10 | [IGNOU BCA May 2026 guide](https://www.ignou.ac.in/viewFile/SOCIS/programmeguide/BCA_NEW-May-2026.pdf#page=63) | Indexed evaluation methodology; distinct programme guide | B |
| E11 | [IGNOU grade card](https://gradecard.ignou.ac.in/) and [term-end results](https://termendresult.ignou.ac.in/) | Earlier result-service leads | C |
| E12 | [Melbourne WAM](https://students.unimelb.edu.au/course-admin/wam) | Official guidance updated 6 August 2026; formula and continuing subjects | A |
| E13 | [Melbourne result codes](https://students.unimelb.edu.au/course-admin/results) and [historical schemes](https://students.unimelb.edu.au/course-admin/results/previous-grading-schemes) | Earlier interim/historical rule leads | C |

## 4. Six-university findings

### OU — initial reference, not a default authority
E01 supports multiple assessment inputs and SGPA/CGPA for PG CBCS. E02 is a prior lead for mixed regular/backlog publications; actual row-level layout, identifiers, UG scheme versions and amendments remain to be validated. Do not activate an OU-wide grading table or assume all Hall Tickets have the same length. RC-06, RC-18, RI-05, RI-07–08, RA-01–04, RA-09–10.

### JNTUH — regulation-specific behavior
E03: registered-credit weighted metrics, GP threshold 5, two-decimal rounding, absence/failure treated under explicit rules, internal marks retained for relevant repeat examinations. §9.11 distinguishes publication from computation; §11.2 defines final equivalent percentage as `(CGPA - 0.5) × 10`. E04: 160 of 164 credits for completion, best-160 credit selection for degree CGPA and clearance condition before SGPA calculation. Retain exact attempt/component provenance and distinguish metric eligibility from display. Best-credit selection needs explicit tie/whole-course/eligibility rules before automation. RC-02, RC-06, RC-12–18, RC-20–26, RI-05, RI-16, RI-26.

### DU — provisional scheme evidence
E06 supports UGCF-specific assessment and repeat rules. Previous research identified a 10-point scale, D as passing grade and final CGPA × 10 conversion; E05 could not be reopened and those details are not certified in this report. Verify original guidance and applicable amendments before publishing a preset or executable formula. RC-06, RC-14, RC-22–24, RI-05.

### SPPU — explicit source inconsistency
E07 demonstrates conditional conversion, degree classification and revaluation/improvement rules. The conversion rule block on printed p. 11 gives A+ and A as `10 × CGPA − 5`, while worked examples on pp. 11–12 use `12 × CGPA − 24` for 9.00 and `10 × CGPA − 7.5` for 8.00; the example classification ranges also differ from the table. At 9.00 the rule block yields 85 but example yields 84. At 8.00 the rule block yields 75 but example yields 72.5. Do not choose a formula by inference. **Block certification and automatic conversion for this scheme until authority clarification.** Preserve any supplied official percentage. E08 grace/condonation and specimen are source leads, not implemented semantics. RC-14, RC-17–18, RC-23–24, RC-30, RI-26.

### IGNOU — dynamic assessment
E09/E10 support independent project report and viva components: maxima 150/50, minima 60/20, weights 75/25. E10 also describes selected courses with differing assessment weights, including three-component assessment. Scope each rule to the actual programme/course; do not treat the 2026 guide as an amendment to the online 2025 guide without evidence. E11 is a prior service lead. RC-06, RC-23, RI-02, RI-08, RI-13, RA-09.

### Melbourne — weighted marks and continuing subjects
E12 supports credit-weighted numerical marks, three-decimal WAM, inclusion of failed numeric marks and delayed inclusion of continuing subjects until final numeric results are confirmed. A course can span periods; current semester alone is not sufficient context. Further eligibility exceptions require exact applicable policy. WAM is not a GPA or inferred marks conversion. RC-02, RC-12, RC-15, RC-17–18, RC-21, RC-32, RI-05, RI-25.

## 5. Format and publication evidence gaps

| University | Regulation evidence this pass | Actual bulk XLSX/CSV |
|---|---|---|
| OU | B | X |
| JNTUH | A | X |
| DU | B/C | X |
| SPPU | A (conversion conflict) | X |
| IGNOU | B | X |
| Melbourne | A | X |

Six authorities researched; three have directly re-opened primary rule sources in this pass; three rely on indexed extracts or prior leads. Zero actual bulk samples. Standard Acadlytic long-format CSV/XLSX and configured wide layouts remain proposed launch capabilities, not confirmed institution export compatibility. Request one authorized redacted OU sample with sheet/header hierarchy, representative rows, identifier text formatting, exam scope, missing and exceptional codes, grade/marks fields and publication reference. Never request portal passwords or identifiable student data. Use synthetic fixtures until genuine samples are supplied. Mixed publication evidence alone does not establish a mixed-context workbook format.

## 6. R2 reconciliation — all eight approved categories

| Approved group | Disposition | Evidence / implementation constraint |
|---|---|---|
| RC-01–07 | Retain | One College global default, compatible course assignments and historical regulation bindings; academic authority independent of affiliation. |
| RC-08–14 | Retain | Impact and authorization gates; eligible recalculation only; original preservation; bounded formulas, including conditional template capability. |
| RC-15–19 | Retain | Separate academic rules/display, historical versions, missing inputs and downstream semantics; E03–E12 support diversity. |
| RC-20–26 | Retain | Decimal values, distinct grades/outcomes/status, band validation and component thresholds. Do not infer marks from grades. |
| RC-27–35 | Retain | Selective adoption, retained versions, custom protection, scope, impact, authorization and audit; OBS-07-01/02 binding. |
| RI-01–10 | Retain | Historical allocated units and contextual coverage, flexible mapping, scoped aliases; actual source layout support pending samples. |
| RI-11–16 | Retain | Manual entry and file import common staging, drafts, duplicate/attempt/revision safety; RI-12 remains feasibility only. |
| RI-17–26 | Retain | Contextual required inputs, correction/remap/reimport, provenance, partial publications and dependency-scoped processing gates. |

No new requirement approval round is needed. Evidence gaps do not erase approved functional capabilities; they constrain which schemes can be certified and which execution rules can be supported at launch. Unsupported calculations remain explicitly unavailable while validated official values can be retained.

## 7. RA-01–12 consolidated reconciliation register

| Area | Resolution from approved baseline and inspection | Remaining gate |
|---|---|---|
| RA-01 identifiers | Preserve immutable Student ID and existing Hall Ticket registration contract; typed external identifier resolution | Verified namespace/issuer/scope and historical alias lifetime |
| RA-02 authority | Separate authority from affiliation, with effective applicability | Evidence for exact authority assignments |
| RA-03 institution types | Tenant remains College; autonomous/independent policy authority explicitly configured | Representative institutional authority evidence |
| RA-04 exam context | Exam period/session/type independent of admission and placement | Scheme-specific categories and mixed file boundaries |
| RA-05 attempts | Stable attempt identity; distinct from revisions, historical allocations | Business identity and repeat/credit rules |
| RA-06 revisions | Audited corrections, cancellation and effective selection | Scheme-specific authority and revision rules |
| RA-07 idempotency | Source digest plus academic identity, receipt and transactional fences | R3 keys/lock order/recovery design |
| RA-08 equivalence | Pinned Curriculum, historical allocation, explicit approved equivalence | Equivalence direction/scope evidence |
| RA-09 assessment | Dynamic components, decimal rules, thresholds and metric eligibility | Supported template catalogue; contradictory rules blocked |
| RA-10 layouts | File/manual adapters to common staging, mapping versions | Actual exports, parser bounds, mixed-context decision |
| RA-11 security | Reuse existing tenant/session/audit; extend permissions/private source handling | Exact action rights, retention, DV-06-05/11 |
| RA-12 compatibility | Additive Results architecture, no Phase 05–06 side effects | R3 contracts and focused regression criteria |

All 12 reconciled conceptually; none claimed implemented merely by this report.

## 8. Evidence-driven advanced cases and launch recommendation

| Finding | Suggested handling, pending owner approval |
|---|---|
| EF-01 best-credit selection | Preserve official metric and policy metadata; defer execution until selection algorithm fully evidenced |
| EF-02 conditional conversion | Bounded piecewise templates candidate; block inconsistent source rules |
| EF-03 grace/condonation | Preserve authoritative adjusted outcome and evidence; defer automated exception engine |
| EF-04 component carry-forward | Model provenance of carried components from earlier attempt; execute only verified rules |
| EF-05 clearance-dependent metrics | Include explicit eligibility gate; distinguish computation from publication |
| EF-06 continuing units | Represent period coverage and final result dependency; no fabricated intermediate result |
| EF-07 period exclusions | Version applicable eligibility filters; do not apply present rules retrospectively |
| EF-08 official reporting vs calculation | Store official and derived values independently, with verification status and coverage |

Minimum recommended calculation catalogue for R3 design: exact-decimal weighted grade points, weighted numerical marks, additive/weighted component totals, component and overall thresholds, bounded grade bands, explicit credit inclusion, linear/offset and validated piecewise conversion. No arbitrary executable formulas, relative/cohort grading engine, generalized grace engine or best-credit solver commitment until approved and evidenced. Preserve import-only operation for unsupported calculation cases.

## 9. Consolidated outstanding owner decision groups

These are recommendations, not newly approved decisions. Bring them together in one R5 decision package; do not reopen all 61 requirements.

| ID | Proposed decision | Open input |
|---|---|---|
| BD-R07-01 | Typed scoped external identifiers and independent effective authority; preserve existing registration uniqueness | Actual identifier and authority evidence |
| BD-R07-02 | Minimum bounded formula/assessment catalogue above; unsupported/ambiguous rules non-computable; exact decimals | Academic rounding/tie rules and verified source amendments |
| BD-R07-03 | Separate exam context, attempt, release and revision; explicit partial coverage and effective selection | Scheme-specific revision/cancellation and repeat semantics |
| BD-R07-04 | XLSX/CSV long standard and configured wide; grouped headers within tested bounds; mixed contexts only independently resolved; defer optional grid unless justified | Redacted real sample and parser limits |
| BD-R07-05 | Private sources, minimal durable provenance, retention and controlled discard separate from result history | Owner retention periods and legal/institutional constraints |
| BD-R07-06 | Owner material activation/revision authorization; Admin draft/import/review; exact processing rights explicitly approved; no routine Super Admin tenant mutation | Owner choice of delegated permissions |

## 10. R3–R5 handoff and verification gates

Phase 07: authority/policy setup and versioned ingestion candidates; Phase 08: detailed validation, corrections and version-bound readiness; Phase 09: authoritative attempts/revisions and separately tracked eligible calculations. Phase 10 consumes effective outcomes and chronology; Phase 11 consumes historical provenance; Phase 12 consumes comparable metric definitions and coverage; Phase 13 verifies integrated contracts. This is conceptual, not schema/API approval.

R3 must define policy resolution/freeze points, academic identity, source and candidate versions, commit-time authorization, concurrency and receipts, correction lineage and retention boundaries. R4 must define reproducible effective-result projections with invalidation after authorized revisions. R5 must finalize scope, permissions, retention, workflow/pages, module breakdown and executable acceptance criteria. Preserve DV-06-05 workbook expansion/memory/concurrency safeguards and DV-06-11 mandatory pre-deployment dependency remediation. No regression suite run in this research pass.

## 11. Acceptance scenarios for the next design review (not executed)

| Case | Required outcome |
|---|---|
| Same CGPA, different applicable schemes | Only verified applicable conversion used |
| SPPU inconsistent conversion evidence | Conversion unavailable; source value preserved |
| JNTUH repeat retains earlier internal marks | Trace original component and distinct attempt |
| IGNOU project component below threshold | Aggregate alone cannot establish pass |
| Melbourne failed numeric marks | Include where applicable policy requires |
| Continuing unit without final numeric mark | No fabricated complete metric |
| Identical result through manual and file ingestion | Academic duplicate review, no duplicate authoritative result |
| Partial publication | Preserve supplied scope; no invented fail/zero |
| Unresolved identifier or policy | Block affected staging/processing as applicable |
| Source file missing previous record | No automatic deletion |
| Policy change after preview | Revalidate exact binding; reject stale work |
| Cross-tenant source access | Deny server-side |

## 12. Tracker and handoff

| Item | State |
|---|---|
| Functional register | 61/61 approved, 8/8 categories |
| Architecture inspection and reconciliation | Owner approved with OBS-07-01/02 |
| R1 | Six authorities researched; partial verified scope; actual exports 0/6; evidence closure pending |
| R2 | Consolidated reconciliation prepared for owner review; no reversal proposed |
| R3 | Compatibility foundation approved; shared technical contracts pending |
| R4 | Conceptual downstream contracts available; final reconciliation pending |
| R5 | Final functional specification and six decision groups pending |
| MVP phases | 6/13 approved (46.2%, phase count only) |
| Phase 07 | NOT_STARTED |

Next: accept this report as an evidence-limited research deliverable, obtain redacted OU source evidence if available, resolve scheme-specific blockers, and proceed with one consolidated R3/R4 design and R5 decision package. Do not imply verified support for all six universities. Do not modify Master Context, source code, schema, database, or Git without separate owner authorization.
