# Acadlytic — Phase 07 Consolidated Research & Functional Baseline

**Version:** 1.0 | **Date:** 17 December 2026  
**Status:** Functional requirement review CLOSED (61/61 approved); research reconciliation OPEN; implementation NOT_STARTED  
**Audience:** Project owner, architecture reviewer, coding agent, and future ChatGPT conversations  
**Repository:** `C:\React\Acadlytic` | Git root: `C:\React`  
**Suggested repository destination (not written):** `docs/07-phase/Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md`

> **Authority of this document:** Consolidated, traceable paraphrase of the approved RC/RI research discussions, not a verbatim transcript or an implementation specification. Every listed RC/RI decision is conditionally approved as a functional research baseline, subject to R1–R5 reconciliation and existing architecture compatibility. No new business rule is approved merely by appearing in an example or architectural recommendation. University-specific claims from earlier discussions are research leads, not verified official rules. The current read-only agent inspection report has not yet been received. This document is separate from Master Context; no repository, database, Git or Master Context changes were performed.

## 1. Executive summary / simple explanation

Acadlytic ka goal ek university-independent academic intelligence platform banana hai. College pehle applicable result rules configure karega; phir Excel/CSV ya manual entry se results receive karega. System actual Student, Enrollment, Curriculum, Subject, examination context aur academic policy identify karega. Missing data aur conflicts correction workspace mein resolve honge. Sirf validated eligible results authoritative processing mein jayenge. Original university data hamesha traceable rahega. Backlog, Academic Passport aur Analytics wahi effective academic results reuse karenge.

The intended approach is **one common, policy-driven academic result pipeline**, not separate result-processing applications for every university. Osmania University is the initial reference, not an architectural limitation. Configuration may cover supported academic patterns; genuinely unsupported algorithms require controlled extensions, not arbitrary executable formulas. The platform must accommodate affiliated, autonomous and independent institutions, multiple regulations, historical curricula and diverse grading schemes.

### Key design principles

- University affiliation and actual academic authority are distinct; institutional authorization does not permit overriding official rules.
- Global College default is an administrative convenience, not an unconditional academic rule. Course overrides, retained versions and historical examination applicability are protected.
- Separate original source, normalized values, corrections, validation, authoritative derived/effective results and presentation.
- Separate marks, grades, points, credits, outcomes, publication, validation and metric eligibility; never assume zero means fail or blank means zero.
- Reuse Phase 05–06 academic and Student structures. Never silently mutate published curricula, Student allocations, identifiers or placement through result import.
- Import and manual entry converge on shared staging. Phase 07 does not create authoritative results; Phase 08 validates/corrects; Phase 09 processes eligible results.
- Mandatory blockers fail closed for affected scope; unrelated independently valid records need not be blocked. Shared academic dependencies can expand the blocking scope.
- Minimize agent use: one consolidated plan plus at most one correction round; focused tests during development, full MVP verification in Phase 13. These are process constraints, not permission to skip essential security or correctness checks.

## 2. Current status and approval record

| Register / milestone | Approved | Status |
|---|---:|---|
| A — Result System Setup & Inheritance (RC-01–07) | 7/7 | CLOSED |
| B — Configuration Changes & Recalculation (RC-08–14) | 7/7 | CLOSED |
| C — Academic Policies & Compatibility (RC-15–19) | 5/5 | CLOSED |
| D — Configurable Grading System (RC-20–26) | 7/7 | CLOSED |
| E — Selective Global Configuration (RC-27–35) | 9/9 | CLOSED |
| F — Dynamic Subject Mapping (RI-01–10) | 10/10 | CLOSED |
| G — Manual Result Entry (RI-11–16) | 6/6 | CLOSED |
| H — Missing Data & Corrections (RI-17–26) | 10/10 | CLOSED |
| Result Configuration (RC) | 35/35 | 100% |
| Result Import & Entry (RI) | 26/26 | 100% |
| **Total functional requirements** | **61/61** | **100% conditionally approved** |
| Cross-cutting RA research | 0/12 formally reconciled | OPEN; many concepts already covered |
| R1–R5 research closure | Not complete | R1 in progress, R2–R5 pending formal reconciliation |
| Phase 07 implementation | 0 authorized | NOT_STARTED |
| Overall MVP approved phases | 6/13 | 46.2% by phase count, not engineering effort |

Final owner approval: RI-24-A–N, RI-25-A–O, RI-26-A–R, no additional remarks, 17 Dec 2026. The owner explicitly requested closure of the 61/61 register, consolidated R1–R5 research reconciliation including RA-01–12, and **no implementation or Master Context change yet**. Earlier approvals carry the same reconciliation condition. No additional individual requirement approval rounds are needed unless a material conflict is found.

## 3. Existing architecture baseline (historically reported; re-inspection pending)

| Area | Baseline |
|---|---|
| Backend | Java 21, Spring Boot 3.3.x, Spring Security 6, JPA/Hibernate, Flyway, MySQL 8.4.0, Testcontainers |
| Frontend | React 18, TypeScript 5, Vite 5, Tailwind, TanStack Query 5, Zustand, React Hook Form, Zod, Axios, Vitest; SweetAlert2 used for feedback/confirmation |
| Tenant roles | SUPER_ADMIN; COLLEGE_OWNER (exactly one); COLLEGE_ADMIN (maximum one active). Normal governance does not permit arbitrary tenant academic result/profile edits by Super Admin. Exact Phase 07 operation permissions pending inspection. |
| Security | HTTP-only ACADLYTIC_SID, idle 30m/absolute 12h, CSRF, BCrypt(12), lockout five attempts/15m, session rotation/revocation, CollegeAccessGuard; backend authorization is mandatory. |
| Phase 05 | Course catalog and associations, published/pinned Curriculum versions, semesters, Subjects, elective groups, requirement classification, decimal credits, optional maximum marks. Unit types THEORY/PRACTICAL/LAB/PROJECT/SEMINAR separate from CORE/ELECTIVE/NON_CREDIT. |
| Phase 06 | Academic Years, Batches/Sections, Student profiles, enrollments, pinned Curriculum/Subject allocations, electives, individual and bulk registration, promotions and lifecycle. |
| Student identity | Hall Ticket mandatory for final individual/bulk registration; preserve leading zeros/alphanumeric; immutable college-scoped Student ID; separate section roll; one profile may have several enrollments. Do not weaken Phase 06 rules during Phase 07. |
| Historical DB checkpoint | V17; last reported snapshot 44 schema-wide tables; verify current migration/runtime independently. |
| Last approved local checkpoint | `8783cd41b5980918e8cb01bf39576bd5008d5078` — Close Phase 06 student and enrollment management. Historical fact, not live verification. |
| Master Context | `docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md` — do not modify yet. |

Phase 06 closure reported 160/160 focused automated scenarios (35 backend, 125 frontend), TypeScript/build PASS, 19/19 owner-reported manual acceptance of representative flows. Do not equate that with complete coverage: live bulk success was not independently demonstrated in the closure snapshot, historical GET 409 not reproduced, I02 listener comparison remained unverified. Production dependency remediation DV-06-11 remains mandatory before deployment; verify present status. No production deployment is authorized. Phase 05 reference dataset was published as PLATFORM_DEFAULT (not official university verification), with 14 reference curricula; catalog evidence is not proof of result-policy applicability.

## 4. University research scope and evidence ledger (R1)

The six institutions selected for comparative research are listed below. The conversation established the *questions and functional implications*, but did not retain independently inspectable official sources sufficient to certify specific grading formulas, regulations, or bulk spreadsheet structures. Earlier assistant statements about exact mappings/formulas should not be treated as verified facts. Do not cite invented URLs or promote these leads into production defaults. Prior OU curriculum PDFs/catalog packages belong primarily to Phase 05; they may be examined later as evidence for a specific academic scheme, but cannot establish a result export format by themselves.

| Institution | Research lead to verify | Architecture implication | Evidence status |
|---|---|---|---|
| Osmania University (OU) | Scheme-specific grading, marks/credits, Hall Ticket, regular and supplementary publications | Initial reference; versioned policies and dynamic Subjects | Official regulation/result evidence pending |
| JNTU Hyderabad (JNTUH) | Regulation-specific grades, credits, component minimums, attempts and conversions | Separate regulation and policy versions; explicit passing and repeat rules | Pending |
| University of Delhi (DU) | UGCF/other scheme scope, assessment structure, aggregation and conversions | Flexible assessment, metric scope, applicability | Pending |
| Savitribai Phule Pune University (SPPU) | Programme-specific grading, identifiers, credit and examination rules | Typed identifiers and configurable scales | Pending |
| IGNOU | Programme-specific assignment/exam weights, grade/marks structures and partial availability | Dynamic assessment components and weighted calculations | Pending |
| University of Melbourne | WAM/GPA applicability, credit weighting, exclusions and exceptional results | Alternative metric semantics and eligibility | Pending |

### Required evidence record for each scheme

Record: evidence ID, official issuing authority, institution, programme, regulation/version, effective date, exact URL or user-provided document filename, retrieval date, page/section, excerpt or accurate paraphrase, claims supported, applicability limits, artifact hash if retained, reviewer and verification status. Distinguish official regulation, official public result/marksheet sample, redacted actual college bulk export, unofficial reference and synthetic example. A public result portal or marksheet does **not** prove the institution distributes an XLSX/CSV bulk export or provides an API. Do not collect real Student identifiers unnecessarily. Redact samples before sharing.

R1 acceptance: obtain sufficient reliable scheme-specific evidence to verify representative supported policies, document gaps honestly, and reconcile each finding to RC/RI/RA. Coverage is representative, not an assertion of universal support for every university scheme.

## 5. Approved functional decision register — RC-01 to RC-35 and RI-01 to RI-26

The following ID-preserving summaries consolidate all decision ranges from the approved discussions. Wording is condensed and normalized for handoff; consult the original approval messages if exact original wording is needed. Every decision inherits the approval conditions in Section 2. Examples and technical recommendations elsewhere are not additional approved requirements.

### RC-01 — Mandatory Result System Setup

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-01-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-02 — Multiple Result Metrics

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-02-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-03 — College Global Configuration

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-03-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-04 — Automatic Course Inheritance

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-04-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-05 — Course-Level Override

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-05-A–T (20 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-06 — Regulation-Level Configuration

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-06-A–V (22 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-07 — Editable Global Configuration

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-07-A–V (22 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-08 — SweetAlert2 Confirmation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-08-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-09 — Configuration Impact Preview

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-09-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-10 — Automatic Eligible Recalculation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-10-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-11 — Course Override Protection

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-11-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-12 — Historical Policy Preservation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-12-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-13 — Original Result Preservation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-13-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-14 — Configurable Conversion Formulas

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-14-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-15 — Calculation and Display Separation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-15-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-16 — Configuration Versioning & Audit

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-16-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-17 — Missing Calculation Data Handling

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-17-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-18 — University-Independent Calculations

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-18-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-19 — Downstream Phase Compatibility

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-19-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-20 — Configurable Grade-to-Point Mapping

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-20-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-21 — Decimal Grade Points

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-21-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-22 — Configurable Grade Scale & Codes

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-22-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-23 — Separate Academic Outcomes

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-23-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-24 — Marks-to-Grade Mapping

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-24-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-25 — Grade Alias & Duplicate Validation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-25-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-26 — Non-Numeric & Interim Results

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-26-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-27 — Selective Course Application

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-27-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-28 — Retain Previous Global Version

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-28-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-29 — Explicit Custom Policy Replacement

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-29-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-30 — Regulation & Curriculum Validation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-30-A–M (13 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-31 — Configuration Version Comparison

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-31-A–K (11 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-32 — Effective Academic Scope

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-32-A–M (13 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-33 — Mandatory Impact Analysis

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-33-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-34 — Auditable Changes & Recalculation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-34-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RC-35 — Academic Policy Authorization

**Status:** APPROVED (conditional research baseline) · **Decision range:** RC-35-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-01 — Dynamic Semester-wise Subject Count

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-01-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-02 — Theory, Lab, Practical, Project & Seminar Support

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-02-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-03 — Curriculum-Based Subject Matching

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-03-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-04 — Student-Specific Subject & Elective Matching

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-04-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-05 — Historical Semester & Examination Context Matching

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-05-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-06 — Subject Code Aliases & Controlled Manual Mapping

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-06-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-07 — Flexible Subject-wise & Student-wise File Layouts

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-07-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-08 — Multi-Header & Assessment Component Mapping

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-08-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-09 — Reusable Result Mapping Profiles

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-09-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-10 — Context-Aware Missing Subject Detection

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-10-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-11 — Individual Manual Result Entry

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-11-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-12 — Spreadsheet-Style Manual Bulk Entry

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-12-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-13 — Dynamic Subject Fields Based on Curriculum

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-13-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-14 — Common Staging Pipeline

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-14-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-15 — Save Draft & Resume Incomplete Manual Entry

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-15-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-16 — Manual Entry Duplicate Prevention & Revision Safeguards

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-16-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-17 — Missing Column Detection

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-17-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-18 — Missing Cell Value Detection

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-18-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-19 — Missing, Zero, Absent & Withheld Differentiation

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-19-A–L (12 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-20 — Inline Manual Result Correction

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-20-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-21 — Bulk Column Remapping & Re-parsing

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-21-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-22 — Corrected Source File Re-import

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-22-A–P (16 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-23 — Targeted Revalidation After Corrections

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-23-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-24 — Original Value Preservation & Correction Audit

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-24-A–N (14 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-25 — Partial Examination Result Publication Support

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-25-A–O (15 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

### RI-26 — Unresolved Issue Restrictions Before Authoritative Processing

**Status:** APPROVED (conditional research baseline) · **Decision range:** RI-26-A–R (18 summarized decisions).

| Decision ID | Approved functional intent (condensed) |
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

## 6. Consolidated architecture and functional workflows

### 6.1 End-to-end responsibility boundaries

```mermaid
flowchart TD
  A[Phase 05: Academic Structure] --> C[Applicable Academic Policy and Context]
  B[Phase 06: Students and Enrollment] --> C
  C --> D[Phase 07: Configuration and Ingestion]
  D --> E[Common Staging: file or manual entry]
  E --> F[Phase 08: Validation and Correction]
  F --> G{Eligible academic scope?}
  G -->|Unresolved| F
  G -->|Validated| H[Phase 09: Authoritative Processing]
  H --> I[Phase 10: Backlog Management]
  H --> J[Phase 11: Academic Passport]
  H --> K[Phase 12: College Analytics]
  I --> L[Phase 13: Integration and MVP Verification]
  J --> L
  K --> L
```

The flowchart is a logical responsibility map, not a database schema or final module plan. Phase 07 must supply compatible inputs and traceability; Phase 08 handles detailed validation/correction; Phase 09 performs authoritative processing and controlled revisions. Do not implement downstream pages or speculative infrastructure in Phase 07. Preliminary ingestion checks are essential in Phase 07; exact allocation of correction features across phases remains R3–R5 work.

### 6.2 Policy configuration and applicability

| Concept | Responsibility |
|---|---|
| Academic authority | Issuer of applicable academic rules; may differ from affiliation |
| Academic regulation | Academic scheme and applicability; not the same as Curriculum version |
| Curriculum version | Published structure and allocated units, credits, elective choices |
| Policy profile/version | Versioned grading, assessment, passing, credit, formula, precision and scope rules |
| College Global Default | Current compatible administrative default pointer |
| Course policy assignment | Inherited global, retained prior global, or custom policy; not an unconditional historical rule |
| Metric configuration | What is imported, calculated, verified and presented |
| Display preferences | Independent presentation choices; no mutation of academic values |
| Mapping profile | Interprets source layout and fields; not the academic calculation policy |
| Historical binding | Exact applicable policy and Curriculum context used for an exam/result |

**First setup:** guided wizard → choose compatible reference or authorized custom draft → define metrics, scale, grade mapping, assessment components, passing/credit rules, formulas, precision and scope as applicable → validate compatibility → show impact → authorized confirmation → activate. Existing academic and Student registration functions continue even when result setup incomplete. File header inspection and template download can precede setup, but confirmed staging requires an applicable valid policy.

**Policy resolution (conceptual):** resolve tenant, authority, enrollment, relevant Curriculum, regulation, academic period, examination session/type and any historical binding. Reuse exact valid historical binding where applicable. Determine compatible Course assignment, retained version or global fallback. If ambiguous, missing or incompatible, stop the affected operation for review. Never simply choose the latest policy based on upload date. A supplementary exam in 2027 for a 2024 cohort may remain under its earlier scheme. A policy amendment may apply retrospectively only through authorized scope, evidence and controlled revision.

**Policy changes:** classify administrative/display versus material academic/applicability changes → prepare draft → compare versions → resolve compatible Course selection → define effective academic scope → generate mandatory RC-09/33 impact analysis → explicit acknowledgement for custom replacement → SweetAlert2 confirmation → server recheck authorization, relevant data and preview validity → atomic activation → separate tracked eligible recalculation. Cancel leaves active state unchanged. A stale proposal or invalidated impact is rejected, not silently re-evaluated and committed. Restore means an authorized forward transition to compatible historical rules, not destructive rollback.

| Course case | Default proposal after Global v1 → v2 |
|---|---|
| BCA, compatible inherited v1, selected | Adopt v2 for authorized scope |
| BBA, inherited v1, excluded | Explicitly retain v1 independently of new global pointer |
| MBA, custom policy | Preserve custom; replace only by explicit compatible authorized action |
| MCA, retained older v0 | Remains v0 unless explicitly selected |
| B.Com, incompatible scheme | Do not adopt; require separate compatible policy |
| New compatible Course | May inherit current v2; creation does not depend on policy setup |

Impact counts must distinguish unique Students, enrollments, Courses, Batches, staged records, processed results and calculation candidates. Preview candidates are not execution successes. Separate activation success from recalculation completion; preserve prior derived values and identify stale/failed dependents. Do not recalculate unrelated retained/custom policies or historical results without authorization.

### 6.3 Calculation design and worked examples

Conceptual engine: typed metric inputs + validated policy/version + applicable eligible units and attempts + explicit precision → deterministic derived value and provenance. Use supported, validated formula templates; controlled extension for genuinely new primitives. Proposed implementation direction is Java BigDecimal and MySQL DECIMAL with a precision-safe API representation, exact bounds/scale and rounding sequence pending inspection. No arbitrary executable expressions, circular formulas, division by zero, silent clamping, implicit rounding or fabricated inputs. Academic calculation and display precision separate. Grade-point, intermediate, official result and display precision can differ.

**Synthetic grade mapping (not official):** O=10, A+=10, S=10, A=9, B=8, C=7, D=6, E=5, F=0. Distinct grades may share points. Given points 10 alone, the original grade cannot be inferred. Other policies may use A=9.25 or 4-point GPA. Grade scale and authorized academic meaning are contextual. Letter-only and pass/fail-only policies need not carry numerical points. A raw code `O` is not digit `0`.

**Synthetic marks bands:** [90,100] → O; [80,90) → A+; [70,80) → A; [60,70) → B; [50,60) → C; [40,50) → D; [0,40) → F. Explicit inclusive/exclusive boundaries and policy rounding required; no overlap/unintended gaps. 79.99 and 80 may differ. Overall grade band does not settle component-wise passing. Relative grading requires separate cohort-dependent capability assessment.

**Calculation examples (illustrative only; apply only when policy authorizes):**

| Metric | Formula / inputs | Example result |
|---|---|---:|
| Marks percentage | 272 obtained / 350 maximum × 100 | 77.71% (rounded) |
| Credit-weighted SGPA | Sum(eligible credits × grade points) / sum(eligible credits) | 86/10 = 8.60 |
| CGPA | Applicable cumulative credit points / applicable cumulative credits | 642/78 ≈ 8.23 |
| Credit-weighted WAM | Sum(eligible normalized marks × credits) / sum(credits), if scheme permits | 808/10 = 80.8 |
| Decimal SGPA | 4×9.25 + 3×8.50 + 4×7.25 + 2×9.75 + 1×8.00 = 119; credits 14 | 8.50 |
| Incorrect integer truncation | 4×9 + 3×8 + 4×7 + 2×9 + 1×8 = 114; credits 14 | 8.14 (incorrect) |

The last row explicitly corrects an earlier illustrative arithmetic slip (113/14 was stated in discussion); the approved requirement remains unchanged. Do not average SGPAs unless policy and weighting justify it. Do not derive individual Semester SGPA from a cumulative CGPA. CGPA×10, ×9.5, offset formulas, linear transformations and lookup tables are *possible templates*, not universal conversions. Equivalent percentage is not original obtained-marks percentage. No automatic reverse conversion from a non-injective mapping. Do not compare 4-point GPA, 10-point CGPA and WAM without a valid comparable definition.

**Component failure:** 25/30 internal + 23/70 external = 48/100. Under a synthetic rule requiring 12 internal, 28 external and 40 total, outcome is FAIL despite total ≥40. Official failure-grade points, attempted credits and earned credits depend on policy. Positive grade-band points do not by themselves determine PASS. A pass-only non-credit unit can have PASS and no numerical grade points. Assigned, earned and calculation-eligible credits are separate.

### 6.4 Student and Subject context

The academic identity is not a Hall Ticket alone, a name, or the source column position. Resolve a tenant-scoped existing Student Enrollment, academic unit/allocation, relevant period, examination identity/attempt and publication/revision. Academic policy version or filename alone does not create an attempt. Exact uniqueness key and source identifiers are pending inspection. Extend typed external identifiers if needed (Hall Ticket, Roll, PRN, Seat, Enrollment Number) with issuing authority, identity scope and context; these are not universally interchangeable. Preserve Phase 06 mandatory Hall Ticket and immutable Student ID; never renumber or create unknown Students automatically.

- Match published applicable Curriculum and actual Student allocations. Exact applicable code is a strong candidate; authorized aliases are scoped; names are assisted suggestions; ambiguous matches need review.
- Unselected elective alternatives are not missing Subjects. If four core units and three elective alternatives exist, a Student choosing one has five applicable units, not seven. Import mismatch must not silently alter allocation.
- Current Semester 5 is distinct from Semester 2 supplementary examination. Admission academic year differs from examination academic year. Historical Curriculum and allocations are retained; senior-entry Students do not acquire fabricated earlier results.
- Separate academic units from components: Programming THEORY 4 credits and Programming LAB 2 credits are two units; one Computer Applications unit with internal/theory/practical assessments has several components but one unit identity. CORE/ELECTIVE/NON_CREDIT are requirement classifications, not unit types.
- Code aliases may differ across academic contexts. Preserve `00125` as text; do not equate `125` without authorization. One-time job mapping, reusable mapping profile and persistent academic alias are distinct.

### 6.5 Bulk file ingestion and reusable profiles

Primary candidates: XLSX and CSV. Standard long format is recommended. Wide format supported in baseline; exact multi-sheet, subject-specific sheets, grouped/merged headers, header depth, formula-cell behavior, file/row limits and parser feasibility to be resolved. PDF/screenshot extraction and direct university portal/API integration are not authorized MVP scope merely because they are useful evidence. Never execute spreadsheet macros or arbitrary formulas. Treat files as untrusted; inspect parser security, resource limits, private storage and retention.

**Long-format sample (synthetic):**

| Hall Ticket | Semester | Subject Code | INT | EXT | Total | Grade |
|---|---:|---|---:|---:|---:|---|
| 001001 | 1 | CS101 | 24 | 61 | 85 | A+ |
| 001001 | 1 | CS102 | 22 | 58 | 80 | A+ |
| 001001 | 1 | CSL01 | 18 | 27 | 45 | O |
| 001002 | 1 | CS101 | 20 | 55 | 75 | A |

**Wide-format sample (same first Student):**

| Hall Ticket | CS101 Marks | CS101 Grade | CS102 Marks | CS102 Grade | CSL01 Marks | CSL01 Grade |
|---|---:|---|---:|---|---:|---|
| 001001 | 85 | A+ | 80 | A+ | 45 | O |

**Grouped header example:** row 1 has Subject groups CS101, CS102, CSL01; row 2 repeats INT/EXT/Total, INT/EXT/Total, Practical/Grade. Map each source column by header path + applicable unit + target component/field. Two INT columns across different Subjects are valid. Multiple columns targeting the same unit/field require conflict review. Imported total 86 versus derived 24+61=85 is a discrepancy; preserve both, do not auto overwrite.

**Workflow:** upload privately → inspect headers/layout → select applicable academic scope → suggest compatible profile → resolve Student identifiers, units and assessment fields → normalize long/wide into common representation → preliminary checks → preview → authorized confirm staging. Preserve raw identifiers, headers, sheet, row, column, source file reference and mapping version. Source columns can be explicitly ignored with traceability. No authoritative write on preview. Profile reuse checks structure and academic applicability (fingerprint may help); filename alone is insufficient. Save successful mapping explicitly, version changes, preserve previous jobs, and never auto-promote one-time correction to profile/alias. Where required context is provided at job level (e.g. examination session), duplicate spreadsheet columns need not be mandatory.

### 6.6 Manual entry and staging

Individual entry: find existing Student → select Enrollment → select actual exam context → resolve applicable policy → dynamically generate allocated units and applicable assessment fields → enter verified available data, optional official aggregate, exceptional outcome and evidence reference → save draft or review → confirm common staging. Missing numeric values do not become zero. Do not fabricate source as a university import. No direct processed-result editing. Drafts retain exact values/context, detect stale/concurrent edits, revalidate on resume, permit controlled discard and cannot silently substitute latest policy.

In-app spreadsheet-style bulk grid remains **feasibility only (RI-12)**. Primary required methods are individual manual entry and spreadsheet import. If approved later, prefer lightweight Subject-wise/Student-wise grid, contextual columns, keyboard navigation/paste feasibility, draft/resume and same validation/staging. No full Excel editor or executable formulas.

Common staging logical contract: tenant + source/submission ID + source type + raw/normalized data + Student Enrollment + applicable unit + exam context + Curriculum/policy version + mapping provenance + issue details + potential duplicate/revision link. Suggested lifecycle: DRAFT/UPLOADED → PREVIEW READY → CONFIRMED STAGING → VALIDATION REQUIRED → READY FOR PROCESSING → PROCESSED. These are conceptual, not locked enums; job, record, validation and publication status may require separate dimensions. Retain parseable incomplete source for review where permitted. Mandatory staging identity and valid applicable policy are gates. Never confuse a draft, preview or staged record with an authoritative academic result.

### 6.7 Missing data and corrections

| Source state | Meaning | Treatment |
|---|---|---|
| Expected unit absent | Missing Subject | Check actual Student/exam/publication scope |
| Required field unavailable across layout | Missing column | Remap or verified supplementary source |
| Existing column not mapped | Mapping issue | Resolve target field |
| Blank required cell | Missing value | Verified correction; not zero |
| 0 / 0.00 | Actual numerical zero if valid | Preserve; outcome policy-specific |
| AB | Example absence code if recognized | Policy controls numerical/calculation treatment |
| WH | Example withheld code if recognized | Pending/unknown final outcome; not fail |
| N/A | Applicable authorized exclusion | Do not require irrelevant input |
| XYZ or marks over max | Unknown/invalid | Review; not missing |
| Optional metric absent | Optional omission | Do not block unrelated eligible operations |

**Three correction methods:** inline verified value correction for individual issues; bulk column remapping and re-parsing preserved original for repeated mapping errors; corrected source file re-import for official/new widespread changes. All use one common correction workspace. Record actor, reason/evidence, server timestamp, source coordinates, previous/corrected values and validation/revision links. Corrected Student/Subject mappings cannot silently alter Student profile, Curriculum, or enrollment allocations. Processed results require controlled revision, not normal inline edit.

**Remapping example:** INT and EXT accidentally reversed for 500 Students. Re-parse original with corrected mapping, preview affected records, retain compatible prior manual corrections; conflict-review any correction whose target field/Student/unit changed. Do not silently discard corrections or mutate reusable profile. Reject stale confirmations.

**Re-import example:** original marks 75 unchanged; 68→78 revised candidate; blank→82 supplied; prior 55 omitted from new file (no deletion); new 80 added. Compare by academic identity, not row order; preserve both source versions, classify differences, review authorized scope and previous corrections. File hash assists exact duplicate detection but is insufficient for academic duplicate identity.

**Targeted revalidation:** one corrected component affects range, completeness, total, grade/outcome consistency, relevant duplicate checks and dependent semester/cumulative eligibility. Revalidate both old/new identity if mapping changes. Shared policy/layout/cohort dependencies can require broader revalidation. Retain unaffected valid checks only where inputs and dependencies still match. Revalidation is not authoritative recalculation. Stale validation cannot authorize processing.

### 6.8 Attempts, revisions and partial publications

| Incoming event | Conceptual handling |
|---|---|
| Original regular examination | Attempt candidate |
| Subsequent supplementary/improvement examination | Separate attempt when established by source and policy |
| Revaluation/recounting | Existing attempt revision when no new examination occurred |
| Withheld result later declared | Subsequent publication of applicable attempt |
| Corrected file with conflicting marks | Revision/conflict review; evidence required |
| Identical result submitted manually after import | Duplicate candidate; no second authoritative record |
| Cancellation | Authorized applicable invalidation/revision; preserve history |

Original source values → normalized interpretation → correction history → validated input → authoritative effective result. Logical separation does not imply five physical tables. A corrected publication is not automatically the effective result just because it is latest. Use authorized applicable policy to choose effective attempt/outcome (best/latest/capped rules are not universal). Preserve all attempts and previous effective revisions.

Example: regular FAIL 28, supplementary FAIL 35, later supplementary PASS 67. If policy recognizes third attempt, effective outcome PASS and backlog cleared; earlier attempts remain FAIL. A revaluation of Attempt 1 must not become another examination attempt.

Partial publication example: five Theory units of seven declared; two Labs pending. First source can be complete *within verified scope*, while Semester and independent full-SGPA calculation remain incomplete. Later Lab publication adds missing information without deleting earlier Theory results. Official published SGPA may be preserved even if independent recalculation unavailable. Separate source completeness, publication completeness, Student academic completeness, metric input coverage and programme history. Do not designate an incomplete file as partial just to bypass validation. Missing earlier history not invented.

### 6.9 Backend authorization and processing gates

Proposed roles: Super Admin manages central reference policies within approved governance scope; no routine direct tenant result mutation. College Owner authorizes high-impact material changes, subject to academic authority and compatibility. College Admin can prepare drafts, import, map and review within authorized operations; exact activation/revision permissions pending repository inspection. No unnecessary roles or mandatory dual approval without justification. Backend guards, not hidden UI controls, enforce tenant, role, operation and scope.

| Issue scope | Example | Gate |
|---|---|---|
| Job | Unsupported format, unresolved required job context | Block affected job |
| Student | Ambiguous identity | Block affected Student records |
| Unit | Unresolved Subject | Block unit and dependent results |
| Metric | Missing required inputs | Block dependent derived metric; preserve valid source aggregate |
| Shared cohort | Relative-grading input unresolved | Block dependent cohort scope |
| Warning/information | Optional omitted metric / valid non-credit exclusion | Permit unrelated eligible operation if policy allows |

Before Phase 09 authoritative processing: verify tenant and operation authorization, applicable identity/context/policy/Curriculum, current validation, mandatory issue resolution, duplicate/revision status and exact approved scope. Recheck within concurrency-safe execution boundary. No arbitrary warning acknowledgement overrides a mandatory gate. Report successful, failed, skipped, blocked and ineligible outcomes separately. Preserve blocked records for recovery. 980 independently eligible Students out of 1,000 may proceed only if policy/transaction/dependency scope permits; the remaining 20 stay unresolved. Partial processing is not license to split academically indivisible calculations.

### 6.10 Downstream contract

Phase 10 consumes effective outcome, original backlog origin, applicable attempt history and authorized clearance/revision; no direct rewriting of authoritative result. Phase 11 consumes immutable enrollment context, grade/credit history, exams, revisions, provenance and historical policy. Phase 12 consumes metric definitions, scale/unit, coverage, eligible denominators, effective results and authorized revisions; no blind ranking across incomparable grading systems. For 70 PASS, 20 FAIL, 10 pending out of 100, declared pass rate 70/90=77.78%, passed share of cohort 70/100=70%; different labels and denominators. Pending not FAIL. Cached/projection information must remain traceable, refreshable and consistent with effective source. Event/refresh architecture is open, not preselected. Phase 13 verifies end-to-end integrity, integration, tenant security, calculations, performance, recovery and full regression.

## 7. Cross-cutting reconciliation register — RA-01–12

All entries remain OPEN for formal evidence/repository reconciliation. The proposed minimum directions below summarize approved principles; do not treat them as approved migrations or APIs. Classify each after inspection as REUSABLE, EXTENSION_REQUIRED, NEW_CAPABILITY_REQUIRED, CONFLICT or UNVERIFIED.

| RA | Topic and related baseline | Required reconciliation / evidence | Proposed minimum direction |
|---|---|---|---|
| RA-01 | Universal Student Identifier; RI-03–06,16 | Inspect Hall Ticket normalization, uniqueness scope, enrollment FK, historical identifiers and actual university identifier examples | Reuse enrollment identity; typed external identifiers if justified; preserve mandatory Hall Ticket and existing Student ID |
| RA-02 | Affiliation vs academic authority; RC-03,06,18,30,35 | Inspect university/course association and College affiliation model; verify authority for autonomous cases | Resolve actual authority separately; no OU hardcoding |
| RA-03 | Affiliated/autonomous/independent Colleges; RC-18,30,35 | Inspect independent College flows and legal/academic scope evidence | Compatible policies without mandatory affiliation where valid |
| RA-04 | Examination types; RI-05,25, RC-06 | Verify session/type variations and historical/supplementary scheme rules | Configurable context; distinguish event from revision |
| RA-05 | Attempts/history; RC-12–13,23, RI-05,16,25 | Inspect semester placement/history, enrollment/Curriculum links and possible attempt uniqueness | Distinct attempt and publication revision; preserve original allocation and effective outcome |
| RA-06 | Revaluation/recounting/correction/cancellation; RC-13, RI-20–25 | Verify official revision evidence and reversal/cancellation semantics | Controlled revision with evidence and immutable source chain |
| RA-07 | Duplicates/idempotency; RI-14,16,21–23,26 | Inspect import jobs, transaction isolation, lock order, unique indexes and retry behavior | Reuse safe patterns; academic identity-based cross-source checks and revision fences |
| RA-08 | Equivalence/historical Curriculum; RI-03–06 | Inspect official/effective codes, aliases, versions, allocated units and electives; verify equivalence evidence | Scoped explicit mappings, no guessed equivalence, protect historical Curriculum |
| RA-09 | Components/credit rules; RC-02,14,20–26, RI-02,08,13 | Inspect marks and credit precision, requirement types; verify component structures and calculation rules | Shared typed field resolver and policy-driven eligible units, precision-safe calculation |
| RA-10 | Mixed context files; RI-05,07–09,14,17 | Inspect parser and sample exports; verify mixed Course/semester/session/attempt metadata and ambiguity | Decide whether supported mixed rows are partitioned or restricted to one context in MVP; no silent assumptions |
| RA-11 | Tenant security/auth/audit; RC-16,34–35, RI-14,20,24,26 | Inspect CollegeAccessGuard, filters, roles, audit, document/file storage, CSRF, limits and dependencies | Server-enforced scope, private immutable provenance subject to retention, operation authorization |
| RA-12 | Phase 05–06 compatibility; RC-19,30, RI-01–03 | Inspect current repo, migrations, DTOs, services, UI, pinned Curriculum/allocations, import behavior and open technical debt | Reuse existing foundations; only justified extensions; no regressions |

## 8. R1–R5 research roadmap and 42-activity tracker

The counts below preserve the agreed research work breakdown. They are not implementation percentages. Requirement review is finished, but formal evidence/architecture reconciliation of the activities is not certified. Read-only architecture inspection is already running with the coding agent as reported by owner; report not yet received.

| Stage | Activities | Current status | Exit condition |
|---|---:|---|---|
| R1 — University Academic Regulations & Result Evidence | 10 | IN_PROGRESS; verification pending | Official scheme evidence and actual available layout evidence with gaps explicitly documented |
| R2 — Universal Academic Result Requirements | 9 | Functional RC/RI baseline approved; formal reconciliation pending | 61 decisions and 12 RA areas mapped to evidence and resolved material conflicts |
| R3 — Phase 07–09 Shared Architecture | 9 | Read-only inspection running; pending report and review | Reusable components, minimum extensions, boundaries, data contracts, security and integrity agreed |
| R4 — Phase 10–13 Dependency Requirements | 6 | Conceptual directions prepared; formal reconciliation pending | Downstream dependency contract and revision/coverage consistency agreed |
| R5 — Phase 07 Final Functional Specification | 8 | PENDING | Final scope, business decisions, workflows/pages, module dependencies and acceptance approved by owner |
| Total | 42 | No formal stage closure asserted | Explicit owner authorization before implementation |

| Activity ID | Work item |
|---|---|
| R1-01 | OU official applicable schemes and evidence |
| R1-02 | JNTUH official applicable schemes and evidence |
| R1-03 | DU official applicable schemes and evidence |
| R1-04 | SPPU official applicable schemes and evidence |
| R1-05 | IGNOU official applicable schemes and evidence |
| R1-06 | Melbourne official applicable schemes and evidence |
| R1-07 | Actual available result/marksheet/bulk export layout evidence |
| R1-08 | Grading, metrics, conversion and outcome evidence |
| R1-09 | Examination attempts, revisions and exceptional results |
| R1-10 | Consolidated evidence matrix and limitations |
| R2-01 | Student and academic identity |
| R2-02 | Required/optional result fields |
| R2-03 | Layout and source normalization |
| R2-04 | Assessment and academic rule representation |
| R2-05 | RC review — 35/35 functional approval achieved, reconcile evidence |
| R2-06 | RI review — 26/26 functional approval achieved, reconcile evidence |
| R2-07 | RA-01–12 gap reconciliation |
| R2-08 | Manual entry and correction consistency |
| R2-09 | Final universal functional specification |
| R3-01 | Authority, regulation and policy resolver |
| R3-02 | Global/Course assignment and override model |
| R3-03 | Policy versioning and historical bindings |
| R3-04 | Common ingestion, profile and staging contracts |
| R3-05 | Validation and correction contracts |
| R3-06 | Authoritative processing/calculation boundaries |
| R3-07 | Attempts, revisions and effective result identity |
| R3-08 | Recalculation, correction impact and recovery |
| R3-09 | Existing Phase 05–06 repository compatibility inspection |
| R4-01 | Phase 10 backlog requirements |
| R4-02 | Phase 11 Academic Passport requirements |
| R4-03 | Phase 12 Analytics metric and coverage requirements |
| R4-04 | Phase 13 integration/verification requirements |
| R4-05 | Configuration and revision impacts across phases |
| R4-06 | Consolidated downstream dependency reconciliation |
| R5-01 | First-time Result System Setup workflow |
| R5-02 | Grade, Global/Course/regulation configuration workflow |
| R5-03 | Dynamic Subject/assessment mapping workflow |
| R5-04 | Bulk result import and preview workflow |
| R5-05 | Individual manual entry and draft workflow |
| R5-06 | Correction and downstream validation handoff |
| R5-07 | Pages, final business decisions, module boundaries and dependencies |
| R5-08 | Final acceptance criteria and explicit owner approval |

## 9. Material open decisions / risk register

| ID | Decision or risk | Status / minimum resolution |
|---|---|---|
| GAP-01 | Official source evidence and bulk export availability | R1: verify exact scheme, official source and redacted representative exports. Do not infer API/export availability from portal screenshots. |
| GAP-02 | Identifier scope and authority model | RA-01–03/R3: inspect existing model; no relaxation of registration rules without separate decision. |
| GAP-03 | Regulation/Curriculum/policy relationship and effective precedence | R3: explicit resolver and conflict behavior; no final schema yet. |
| GAP-04 | Exact supported formula templates, nonnumeric/relative grading and exceptional codes | R1/R3/R5: verify representative rules and select minimum MVP capabilities; no arbitrary code execution. |
| GAP-05 | Decimal precision, rounding and API representation | R3: inspect existing schema and implement only after authorization. |
| GAP-06 | Mixed-context, multi-sheet, grouped headers, parser security and file limits | R1/R3/R5: prove supported layouts and reject unsupported; no fixed subject count. |
| GAP-07 | Academic attempt/revision/duplicate identity | RA-04–07/R3: define keys and conflict/idempotency behavior from evidence. |
| GAP-08 | Manual bulk grid (RI-12) | Feasibility only; decide explicitly in R5, prioritize individual and file import. |
| GAP-09 | Staging/correction transaction scope and status model | R3: separate job/record/validation/publication states, retry and stale fences. |
| GAP-10 | Raw file, draft, correction and audit retention/privacy | R3/R5: controlled policy, private storage, retention and archival, avoid excessive personal data. |
| GAP-11 | Admin activation/revision privileges and tenant restrictions | RC-35/RA-11: exact operation matrix after inspection; no speculative permission subsystem. |
| GAP-12 | Phase 08–09 correction/processing boundaries and downstream consistency | R3/R4: stable shared logical contract; no duplicated calculation engines. |
| GAP-13 | Existing technical debt and current runtime/migration state | Agent read-only report required; historical V17/HEAD not live evidence; DV-06-11 deployment remediation remains relevant. |
| GAP-14 | PDF ingestion, portal integration, central policy verification library | Separate scope and evidence review; do not automatically commit to MVP. |

## 10. Consolidated acceptance checklist (proposed, not executed)

This is a deduplicated high-level coverage checklist, not a verbatim archive of every illustrative AC table. Exact executable test plans follow R5. Use focused module tests, essential regression checks and final Phase 13 full verification.

| ID | Area | Expected behavior |
|---|---|---|
| AT-01 | Setup and existing operations | Applicable setup required for confirmed staging; academic/Student registration unaffected. |
| AT-02 | Policy inheritance | Compatible new/existing Courses inherit only authorized scope; unresolved/incompatible contexts blocked. |
| AT-03 | Override protection | Custom/retained policies unchanged by unrelated global updates; explicit replacement reviewed. |
| AT-04 | Versioning | Historical policy and result values remain traceable after new activation or restoration. |
| AT-05 | Impact and stale confirmation | No material activation without current valid scope-bound analysis and authorization; cancel no active change. |
| AT-06 | Precision and grading | Custom codes, shared point values, decimal points, boundary validation and independent precision; ambiguous reverse mapping rejected. |
| AT-07 | Formula safety | Unsupported/missing/unsafe formula blocked; no arbitrary conversions or divide-by-zero. |
| AT-08 | Outcomes and credits | PASS without points supported; component failure respected; assigned/earned/eligible credits separate. |
| AT-09 | Missing and exceptional states | Blank, zero, absent, withheld, optional, invalid and N/A differentiated by policy. |
| AT-10 | Imported vs derived | Discrepancy flagged without overwriting official values; incomplete independent calculation does not erase valid imported aggregate. |
| AT-11 | Dynamic units | Different Semester counts and mixed academic unit types; independent assessment component mappings. |
| AT-12 | Student allocation | Core/elective actual allocations used; mismatch reviewed; no automatic allocation or Catalog mutation. |
| AT-13 | Historical exams | Current placement independent of historical Semester; applicable historical policy and Curriculum resolved. |
| AT-14 | Identifier/alias | Leading zeros preserved; ambiguous mappings reviewed; no guessed equivalence. |
| AT-15 | File layout | Long/wide normalize to equivalent records; supported grouped headers distinguish unit/component; unsupported layout handled safely. |
| AT-16 | Mapping reuse | Structure revalidated, profile version recorded, one-time mapping does not silently update library. |
| AT-17 | Manual entry | Dynamic field requirements; source evidence, drafts, resume and common staging. |
| AT-18 | Preview/staging | Preview no authoritative writes; confirm explicit, valid policy/identity gate, permitted incomplete source preserved. |
| AT-19 | Duplicate race | Import/manual concurrent identical submission cannot create duplicate authoritative results; controlled retry. |
| AT-20 | Attempts/revisions | Genuine repeat distinct from revaluation; conflicting source does not overwrite processed results. |
| AT-21 | Missing detection | Missing Subject, column, unmapped column and missing cell separate, scoped to verified context. |
| AT-22 | Inline correction | Reason/evidence, original values, actor, source coordinates and stale edit safeguard. |
| AT-23 | Bulk remap | Re-parse original, compare preview, preserve compatible corrections and review conflicts. |
| AT-24 | Corrected reimport | Academic identity comparison; omitted records not deleted; old file retained per policy. |
| AT-25 | Targeted validation | Affected dependencies revalidated; stale validation blocked; broader scope if necessary. |
| AT-26 | Partial publication | Subsequent release linked to correct context; scope evidence; no fabricated full metric. |
| AT-27 | Processing gates | Mandatory unresolved issues cannot be bypassed; independent valid scope may proceed. |
| AT-28 | Recalculation recovery | Activation separate from execution; success/failure/skipped/ineligible tracked; no duplicate or stale retries. |
| AT-29 | Downstream consistency | Backlog effective outcome, Passport history, Analytics definitions/coverage reflect authorized revisions without history loss. |
| AT-30 | Tenant security | Cross-tenant access/mutation rejected at backend; authorized role alone cannot bypass academic rules. |
| AT-31 | Source integrity/privacy | Source and audit private, traceable, protected; controlled retention; untrusted input parsing safe. |
| AT-32 | Existing regression | Phase 05 published Curriculum and Phase 06 Student/enrollment workflows unchanged; essential tests then Phase 13 comprehensive verification. |

## 11. Current coding-agent task and next action

The owner is running **Acadlytic — Phase 07 Read-Only Architecture Compatibility Inspection**. The previous prompt requested exact file/class/method/migration references, RA-01–12 status, reusable backend/frontend components, conflicts, minimum extensions, current read-only Git HEAD/working-tree/migration baseline, and material blockers. Expected report path:

`docs/07-phase/Acadlytic_Phase_07_Read_Only_Architecture_Compatibility_Inspection_Report_v1.0.md`

Do not assume the report exists or that the agent has completed it. Review it when supplied, with the following one-round checklist:

1. Verify report evidence and actual baseline versus historically reported V17/HEAD. Check precise source references and whether status claims are evidenced.
2. Map RA-01–12 and GAP-01–14; identify reusable functionality vs material new capability/conflict. Do not demand unnecessary cosmetic revisions.
3. Reconcile outstanding official university evidence and representative layouts, keeping unverified claims pending. Do not reopen all 61 approvals unless a material evidence or architecture conflict exists.
4. Produce one consolidated R1–R5 reconciliation and final functional specification candidate; request owner approval of only material unresolved decisions. Preserve existing 13-phase roadmap.
5. Only after separate owner authorization: prepare phase/module plan with one consolidated correction round maximum, implementation and focused tests; update Master Context or Git only if explicitly authorized.

Strict restrictions until approval: no source changes, schema/data migrations, dependency installation, commits/push/reset, production deployment, Master Context modification or unnecessary automated tests. Read-only report writing is the only requested exception in the current agent task.

## 12. Copy-ready new-chat / coding-agent handoff

> You are assisting with Acadlytic Phase 07. Read this entire consolidated baseline document and the latest actual Master Context and read-only compatibility inspection report if provided. Repository `C:\React\Acadlytic`; Phase 01–06 approved, last historically reported DB V17 and local checkpoint `8783cd41b5980918e8cb01bf39576bd5008d5078`. Verify current state rather than assuming. RC-01–35 and RI-01–26 (61/61) are approved as a conditional functional research baseline on 17 Dec 2026. Do not repeat individual approval reviews. Phase 07 implementation NOT_STARTED. R1 official university/result evidence and RA-01–12/R2–R5 formal reconciliation remain open. OU is initial reference, not a hardcoded dependency. Preserve original data, historical policy/Curriculum and Student allocations, use common staging and policy-driven processing. Phase 07 ingestion/configuration, Phase 08 validation/correction, Phase 09 authoritative processing, Phase 10 backlog, Phase 11 passport, Phase 12 analytics, Phase 13 integration. Exact schema, APIs, formula catalog, authorization and scope remain pending inspection and final approval. Treat synthetic examples as examples and earlier unverified university-specific statements as research leads only. Minimize planning/agent usage; one consolidated plan plus at most one correction round, focused tests during implementation, full regression after MVP. Do not implement, change source/DB/Git or modify Master Context unless the owner separately authorizes it. First review the current read-only inspection report and return a concise evidence-backed gap/compatibility summary and next consolidated research step.

### Owner quick glossary

| Term | Simple meaning |
|---|---|
| Policy | Applicable result calculation and academic rules |
| Regulation | Authority's academic scheme for a particular context |
| Curriculum | Published Course/semester/Subject structure |
| Staging | Temporary confirmed result information awaiting validation, not authoritative result |
| Attempt | Actual examination occurrence; repeated exam may be a new attempt |
| Revision | Correction/publication change to applicable existing attempt |
| Effective result | Currently authorized academic outcome under applicable rules |
| Provenance | Evidence of where a value came from and how it was interpreted |
| Revalidation | Check corrected inputs and dependencies again |
| Recalculation | Produce eligible derived metrics using valid applicable rules |
| Partial publication | Officially verified subset of results, not a fabricated complete Semester |

**End of baseline.** Maintain subsequent reconciliation as versioned amendments or a separate report; preserve the approved requirement IDs and original closure conditions.
