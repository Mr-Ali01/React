# Acadlytic — Phase 05 Academic Structure Scope Inspection & Proposed Module Breakdown v1.0

**Document ID:** `Acadlytic_Phase_05_Scope_Inspection_and_Proposed_Module_Breakdown_v1.0.md`  
**Date:** `2026-12-04`  
**Phase:** Phase 05 — Academic Structure (Programs, Semesters, Subjects, Credits)  
**Current Phase Status:** Development hold `RELEASED` / Planning `READY_TO_START` / Implementation `NOT_STARTED`  
**Classification:** Read-only architectural scope, business-rule, and dependency inspection (no code, tests, or migrations modified)  

---

## 1. Executive Summary

Following formal closure of the Internal Application UI Refinement initiative (`APP-UI-01` through `APP-UI-05`) on `2026-12-03` and release of the Phase 05 development hold, this inspection establishes the authoritative MVP scope, existing repository readiness, architectural constraints, unresolved business decisions, and a proposed minimal module breakdown for **Phase 05 — Academic Structure (Programs, Semesters, Subjects, Credits)**.

Key findings:
1. **Greenfield Implementation:** Zero academic structure entities, Flyway tables (`V1`–`V12`), repositories, services, REST controllers, or frontend pages currently exist. Only navigation placeholders (`navigation.ts`) and dashboard stubs (`CollegeAdminDashboardPage.tsx`) are present.
2. **Strong Platform Foundation:** The V10 Tenant Ownership Architecture (`COLLEGE_OWNER` + optional `COLLEGE_ADMIN`), `CollegeAccessGuard`, `SecurityContextService`, `AuditEventService`, `@Version` optimistic locking, SPA CSRF/JDBC session security, `GlobalExceptionHandler`, `ApiResponse<T>`/`PageResponse<T>`, and frontend route/approval guards (`ProtectedRoute`, `RoleGuard`, `CollegeApprovalGuard`) are all production-ready for Phase 05 to build upon.
3. **Documentation Conflicts Require Owner Resolution:** Historical feature specs (`academic-structure.md`, `academic-structure-implementation.md`, `database-architecture.md`) predate the V10 Tenant Ownership Amendment and conflict with `roadmap.md`/`tasks.md` on domain naming (`programs` vs `courses`), subject cardinality/uniqueness, academic years, university master linkage, and role permissions. Eight material business decisions (`BD-05-01` through `BD-05-08`) are surfaced for owner approval before `V13` schema creation.
4. **Proposed Delivery:** A minimal, dependency-ordered **4-module breakdown** (`Module 5.1` Schema/Entities, `Module 5.2` Backend APIs, `Module 5.3` Frontend Management UI, `Module 5.4` Focused Verification) starting at Flyway `V13__...`, while preserving Phase 13 deferral for full-suite regression and legacy frontend test modernization.

---

## 2. Authoritative Phase 05 Scope

### 2.1 Authoritative vs. Provisional / Superseded Sources

| Source | Authority Status | Role in Phase 05 |
|---|---|---|
| `docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md` | **Authoritative** | Master status, ADR summaries (`§8`), V10 ownership, `V12` DB baseline, Phase 05 hold release |
| `docs/08-task-breakdown/roadmap.md` (`L254–268`) & `tasks.md` (`L258–299`) | **Authoritative (MVP Scope Baseline)** | Defines Phase 05 / EPIC-05 scope (`programs`, `semesters`, `subjects`, `credits`) and exit criteria |
| `docs/03-prd/functional-requirements.md` (`L269–322`) | **Authoritative (Functional Baseline)** | `FR-ACADEMIC-001` through `FR-ACADEMIC-004` |
| `docs/architecture-amendments/Acadlytic_Tenant_Ownership_Architecture_Impact_Inspection_and_Module_Breakdown_v1.1.md` | **Authoritative (Role & Ownership Override)** | Supersedes pre-V10 `COLLEGE_ADMIN`-only references (`ADR-20`, `ADR-21`, `BD-09`: `COLLEGE_OWNER` + `COLLEGE_ADMIN` share college operations) |
| `docs/ui-refinement/internal-application/Acadlytic_APP_UI_05_Final_Consolidated_Closure_and_Master_Context_Update_Report_v1.0.md` | **Authoritative (Closure & Baseline)** | Confirms `V11`/`V12` DB state and Phase 05 `READY_TO_START` |
| `docs/09-development/feature-specifications/academic-structure.md`, `academic-structure-implementation.md`, `database-architecture.md` | **Provisional / Partially Superseded** | Predate V10; contain conflicting `courses` vs `programs`, `university_id` vs `college_id`, `/app/academic/*` vs `/college/academic/*`, and `SUPER_ADMIN` inspection proposals that require explicit owner resolution |

### 2.2 Approved Phase 05 Scope by Domain Area

- **Academic Programs:**
  - College-scoped degree/academic program definitions (`college_id` FK to `colleges`) enabling institutions to configure their offered programs (`FR-ACADEMIC-001`, `tasks.md` `TASK-05.01`).
  - Core attributes documented across `tasks.md` and `FR-ACADEMIC-001`: `name`, `code`, `degree_type` (degree level), `duration_semesters`, `status` (`ACTIVE` / `INACTIVE`).
  - Lifecycle: Soft status management (`ACTIVE` / `INACTIVE`); physical deletion prohibited when dependent semesters/subjects or future academic records exist (`FR-ACADEMIC-004`).
- **Semesters:**
  - Linked to a parent Program (`program_id` FK), representing ordered curriculum terms (`semester_number`) within the program (`FR-ACADEMIC-002`, `FR-ACADEMIC-004`, `tasks.md` `TASK-05.01`).
  - Curriculum semester ordering (`1..N`) is distinct from operational academic calendar/sessions (resolved via `BD-05-03`).
- **Subjects:**
  - Core academic unit with `code`, `name` (title), `credits`, `type` (e.g., Theory/Practical per `FR-ACADEMIC-003`), and passing/maximum marks configuration (`max_marks`, `passing_marks` per `roadmap.md` & `tasks.md`) (`FR-ACADEMIC-003`).
  - Indexed by subject code for fast result file matching in Phases 07–09 (`roadmap.md` `L262, L267`).
  - Subject-to-Program/Semester ownership and reuse model requires owner decision (`BD-05-02`).
- **Credits:**
  - Subject-level credit configuration (`credits` per `FR-ACADEMIC-003`, `tasks.md` `TASK-05.01`).
  - Semester and program credit totals are derived/aggregatable from assigned subjects; exact numeric type (`INT` vs `DECIMAL`) and validation bounds require owner confirmation (`BD-05-05`).
  - University-specific credit/grading formulas must **not** be hardcoded (`ACADLYTIC_MASTER_CONTEXT.md` `L554–560`).

---

## 3. Existing Implementation Inventory

### 3.1 Database & Flyway Migrations (`backend/src/main/resources/db/migration`)
- **Applied Baseline (`V1`–`V12`):** `V1__init_schema.sql` through `V12__structured_correction_v1_1_schema.sql`.
- **Academic Tables Present:** **None.** No `programs`, `courses`, `semesters`, `subjects`, `credits`, `academic_years`, or `universities` tables exist. Next available migration is **`V13__...`**.

### 3.2 Backend Java Codebase (`backend/src/main/java/com/acadlytic`)
- **Academic Classes Present:** **None.** Searches for `Program`, `Semester`, `Subject`, `Credit`, `Academic`, and `Department` yielded zero academic domain entities, repositories, services, DTOs, or controllers.
- **Reusable Existing Platform Infrastructure:**
  - **Tenant Entity:** `modules/colleges/entity/College.java` (`@Table(name = "colleges")`, `@Version Long version`, `CollegeApprovalStatus`, `CollegeStatus`, `permanentlyRejected`, `archivedAt`, `isManagementUnlocked()`).
  - **User & Roles:** `modules/auth/entity/User.java` (`Long collegeId`), `modules/auth/entity/Role.java` (`SUPER_ADMIN`, `COLLEGE_OWNER`, `COLLEGE_ADMIN`, `ACADEMIC_STAFF`, `STUDENT`; `isActiveInMvp()` returns `true` only for `SUPER_ADMIN`, `COLLEGE_OWNER`, `COLLEGE_ADMIN`).
  - **Security & Guards:** `config/SecurityConfig.java` (JDBC sessions, SPA CSRF `CookieCsrfTokenRepository` + `SpaCsrfTokenRequestHandler`, `SessionValidationFilter`, `@EnableMethodSecurity`), `security/SecurityContextService.java` (`requireCurrentCollegeId()`, `requireCurrentUserId()`, `requireCurrentRole()`), `security/CollegeAccessGuard.java` (`requireApprovedAndActiveCurrentCollege()`, `requireSameTenant()`).
  - **Controller / DTO / Error / Audit Patterns:** `modules/colleges/controller/CollegeProfileController.java` (`/api/v1/...`, `@PreAuthorize`, `@Valid`, `ApiResponse<T>`), `common/dto/PageResponse.java`, `common/exception/GlobalExceptionHandler.java` (`AppException`, `400 VALIDATION_ERROR`, `409 DATA_CONFLICT` / `ObjectOptimisticLockingFailureException`), `modules/auth/service/AuditEventService.java` & `AuditEventType.java`.

### 3.3 Frontend Codebase (`frontend/src`)
- **Academic Pages/Services/Types Present:** **None.** `services/queryKeys.ts` only tracks `auth`, `system`, `colleges`, `onboarding`, and `reviews`.
- **Routes & Guards (`routes/index.tsx`):**
  - `/college/*` portal routes use `ProtectedRoute` -> `RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']}` -> `CollegeApprovalGuard` (requires `APPROVED` + `ACTIVE` + `managementUnlocked === true`) -> `AppLayout`.
  - No `/college/academic/*` or `/admin/academic-catalog/*` routes exist yet.
- **Navigation & Dashboard Placeholders:**
  - `config/navigation.ts` (`COLLEGE_ADMIN_APPROVED_NAV_GROUPS` -> `academic-management` -> `ca-academic-structure`) defines disabled (`available: false`, `Soon` badge in `Sidebar.tsx`) child links:
    - `Programs` -> `/college/academic/programs`
    - `Regulations` -> `/college/academic/regulations`
    - `Semesters` -> `/college/academic/semesters`
    - `Subjects & Credits` -> `/college/academic/subjects`
  - `pages/dashboard/CollegeAdminDashboardPage.tsx` includes `Active Programs` KPI (`value={null}`, `unavailableText="Not yet available"`), `Institution Summary` (`Active Programs`), and `Quick Actions` (`Manage Programs`, `Soon`).
- **Shared UI Primitives:** `components/layout/PageContainer.tsx`, `components/ui/` (`Alert`, `Button`, `Card`, `ErrorState`, `Input`, `LoadingSpinner`, `Modal`, `Select`, `Table`, `Textarea`), and `components/dashboard/` (`PageHeader`, `DashboardCard`, `KpiCard`, `StatusBadge`, `EmptyState`, `UnavailableState`). *(No generic `ui/Badge` or `Toast` primitive exists.)*

---

## 4. Architecture & Dependency Findings

1. **V10 Tenant Ownership Model:** Under `ADR-20` / `ADR-21` / `BD-09`, both `COLLEGE_OWNER` and `COLLEGE_ADMIN` (for an `APPROVED` and `ACTIVE` college) must have full operational access to Phase 05 academic structure APIs and UI. `SUPER_ADMIN` must not perform tenant academic CRUD.
2. **Server-Derived Tenant Isolation:** All Phase 05 services must resolve `collegeId` via `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` (calling `SecurityContextService.requireCurrentCollegeId()`), never trusting client-supplied `collegeId` in request bodies or query parameters.
3. **Concurrency & Auditability:** Mutable academic entities should follow `College.java` / `CollegeProfileService.java` conventions: `@Version` optimistic locking (`409 Conflict` on stale version) and transactional `AuditEventService.record(...)` logging for structural mutations. *(Note: Adding new `AuditEventType` enum values requires verifying whether `audit_events` has a DB `CHECK` constraint in `V1`/`V3` before `V13`.)*
4. **Migration Baseline & Safety:** Current local DB baseline is `V12` (`checksum = 857720661`, applied `2026-12-02 20:32:30`). All Phase 05 schema changes must be forward-only starting at `V13__...`, paired with Testcontainers MySQL `8.0.36` verification and Flyway preflight checks where appropriate. `V1`–`V12` must remain untouched.

---

## 5. Material Unresolved Business Decisions

The following material decisions cannot be finalized without project owner approval:

| Decision ID | Topic | Existing Documented Requirement | Available Practical Options | Recommended MVP Option | Short Rationale | Impact on Future Phases |
|---|---|---|---|---|---|---|
| **`BD-05-01`** | **Domain & API Naming (`programs` vs `courses`)** | `roadmap.md`, `tasks.md`, `navigation.ts` use `programs` (`/api/v1/academic/programs`, `/college/academic/programs`); `academic-structure.md` & `database-architecture.md` use `courses`. | **A:** Standardize on `Program` / `programs` across DB, Java, API, and UI.<br>**B:** Standardize on `Course` / `courses`. | **Option A (`programs`)** | Matches `roadmap.md`, `tasks.md`, `CollegeAdminDashboardPage`, and `navigation.ts` routes. | Phases 06–12 (`student_enrollments`, result matching, analytics) will bind to this entity/table name. |
| **`BD-05-02`** | **Subject Ownership, Reuse & Uniqueness Boundary** | `tasks.md` defines `subjects(college_id, program_id, semester_id, code)` with `UNIQUE(college_id, program_id, code)` (`1:N`). `academic-structure.md` defines college-scoped `subjects` with `UNIQUE(college_id, code)` + `semester_subjects` (`M:N`). | **A:** Program/Semester-owned `subjects` (`UNIQUE(college_id, program_id, code)`).<br>**B:** College-scoped `subjects` (`UNIQUE(college_id, code)`) mapped via `semester_subjects` (`M:N`). | **Option A** for strictest MVP simplicity, or **Option B** if common subjects (e.g., Mathematics I) are shared across programs with identical credits/marks. | Option A avoids join-table indirection when credits/passing marks vary per program; Option B avoids duplicating identical subject rows across programs. | Result matching (Phases 07–09) and backlog tracking (Phase 10) depend directly on whether `subject_id` is 1:1 with a program-semester or shared. |
| **`BD-05-03`** | **Curriculum Semester vs. Academic Year / Session** | `tasks.md` places `academic_year` as a column on `semesters`; `academic-structure.md` defines a separate `academic_years` table; `academic-structure-implementation.md` omits `academic_years`. | **A:** Curriculum-only `semesters` (`program_id`, `semester_number`, `name`, `status`) with no `academic_years` table in Phase 05.<br>**B:** Include `academic_years` master table + FK in Phase 05. | **Option A (Curriculum-only `semesters` in Phase 05)** | Separates static curriculum structure (Phase 05) from operational enrollment/exam cohorts (Phases 06–07). | Keeps Phase 05 clean; operational `academic_year` / session belongs cleanly in Phase 06 (`student_enrollments`) and Phase 07 (`result_import_jobs`). |
| **`BD-05-04`** | **Affiliated University Reference** | `FR-ACADEMIC-001` references affiliated university; Phase 04 `V7` stored `colleges.affiliated_university` as a string without a `universities` table. | **A:** Inherit `colleges.affiliated_university` from the tenant `College` in Phase 05 (no `universities` table).<br>**B:** Introduce `universities` master table in `V13`. | **Option A** | Avoids unrequested `SUPER_ADMIN` university catalog CRUD in Phase 05. | University connectors/sync are explicitly Phase 18.1 (post-MVP). |
| **`BD-05-05`** | **Subject Type Enum, Credits Data Type & Marks Fields** | `FR-ACADEMIC-003` specifies `Theory`/`Practical` and credits; `tasks.md` adds `max_marks`, `passing_marks`; `academic-structure-implementation.md` flags subject-type enum approval. | **A:** `type` enum (`THEORY`, `PRACTICAL`, `PROJECT`, `ELECTIVE`), `credits` as `DECIMAL(4,2)` (`>= 0`), optional/nullable `max_marks` & `passing_marks`.<br>**B:** Integer `credits` (`>= 1`), `THEORY`/`PRACTICAL` only, mandatory marks. | **Option A** | `DECIMAL(4,2)` supports fractional credits (e.g., `1.5`, `2.5`) without breaking integer credits; nullable marks prevent blocking colleges that use grade-only/credit-only schemes. | Phase 08–09 result validation and SGPA/CGPA engines rely on `credits` and passing thresholds. |
| **`BD-05-06`** | **Curriculum Versioning & Regulations** | `navigation.ts` has a `Regulations` placeholder (`SOON`); `roadmap.md` assigns Regulation & Credit Eligibility Engine to Phase 18.2. | **A:** Defer `regulations` / curriculum versioning to Phase 18.2 (keep `Regulations` nav item `SOON`).<br>**B:** Add a minimal `regulation_code` string on `programs` or `subjects`. | **Option A (or lightweight optional `regulation_code` string only if needed for Phase 07 matching)** | Full regulation/syllabus versioning is explicitly post-MVP (`Phase 18.2`). | Prevents over-engineering Phase 05 while preserving clean extension points. |
| **`BD-05-07`** | **Lifecycle, Code Mutability & Deletion Rules** | `FR-ACADEMIC-004` & `tasks.md` prohibit deleting records with dependent data and require `ACTIVE`/`INACTIVE` status; `academic-structure-implementation.md` flags subject code immutability. | **A:** Allow `code` edit only when no dependent children/records exist; block `DELETE` if children exist (enforce `INACTIVE` deactivation instead).<br>**B:** Codes immutable after creation. | **Option A** | Protects downstream referential integrity while allowing typo fixes before students/results reference the record. | Protects Phases 06–10 foreign keys and result-matching auditability. |
| **`BD-05-08`** | **`SUPER_ADMIN` Read-Only Inspection** | `V10` restricts `SUPER_ADMIN` from tenant operational mutations; `academic-structure.md` (`L1006–1008`) mentions `SUPER_ADMIN` inspect/read. | **A:** Strict tenant-only (`COLLEGE_OWNER` + `COLLEGE_ADMIN` only; `403` for `SUPER_ADMIN`).<br>**B:** Allow `SUPER_ADMIN` read-only `GET` on `/admin/...` routes. | **Option A** | Aligns strictly with V10 tenant boundaries and `navigation.ts` (`sa-academic-catalog` is `SOON`). | Can be added read-only later in Phase 11/12 or `SUPER_ADMIN` catalog expansion without schema impact. |

---

## 6. Proposed Academic Domain Relationships

Pending owner resolution of `BD-05-01`, `BD-05-02`, and `BD-05-03`, the recommended minimal MVP domain hierarchy is:

```mermaid
erDiagram
    COLLEGES ||--o{ PROGRAMS : "owns (college_id)"
    PROGRAMS ||--o{ SEMESTERS : "contains (program_id)"
    SEMESTERS ||--o{ SUBJECTS : "defines (semester_id)"
    COLLEGES ||--o{ SUBJECTS : "tenant-scoped (college_id)"
```

- **Integrity Rules:**
  - Every `program`, `semester`, and `subject` carries tenant ownership (`college_id` directly on `programs` and `subjects`, and derived/validated or denormalized on `semesters` with composite FK or service-level parent-tenant verification).
  - `UNIQUE(college_id, code)` on `programs`.
  - `UNIQUE(program_id, semester_number)` on `semesters`.
  - `UNIQUE(college_id, program_id, code)` on `subjects` (under recommended Option A of `BD-05-02`, or `UNIQUE(college_id, code)` + `semester_subjects(semester_id, subject_id)` if Option B is chosen).
  - `ON DELETE RESTRICT` across all academic FKs; deactivation uses `status = 'INACTIVE'`.

---

## 7. Proposed Module Breakdown & Dependency Order

*(Proposed for owner approval — not yet formally locked.)*

| Module ID | Title | Classification | Dependencies | Scope & Deliverables | Essential Acceptance Criteria |
|---|---|---|---|---|---|
| **Module 5.1** | **Academic Structure Schema & Entity Foundation** | Backend + Database | Owner approval of `BD-05-01`–`BD-05-07`; existing `V12` baseline | Forward-only Flyway `V13__academic_structure_schema.sql` (+ preflight callback if needed); JPA entities (`Program`, `Semester`, `Subject`), `@Version`, `status` enums, repositories, `AuditEventType` additions. | `V13` applies cleanly on Testcontainers MySQL `8.0.36`; all FKs, `UNIQUE` constraints, and indexes verified; `V1`–`V12` untouched. |
| **Module 5.2** | **Academic Structure Backend Services & REST APIs** | Backend | Module 5.1, `CollegeAccessGuard`, `AuditEventService` | CRUD + status toggle APIs under `/api/v1/academic/programs`, `/api/v1/academic/semesters`, `/api/v1/academic/subjects`; `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` enforcement; `@Version` `409` handling; delete/deactivation guards; audit logging. | `COLLEGE_OWNER` & `COLLEGE_ADMIN` can manage own college's programs, semesters, subjects & credits; cross-tenant, unapproved/suspended/inactive college, and `SUPER_ADMIN` requests return `403`; duplicate codes & stale versions return `409`; referenced deletions blocked. |
| **Module 5.3** | **Academic Structure Frontend Management UI** | Frontend | Module 5.2, `CollegeApprovalGuard`, `PageContainer`, `ui/*` | Enable `/college/academic/programs`, `/college/academic/semesters`, `/college/academic/subjects` routes and `navigation.ts` items (keep `Regulations` `SOON` if deferred); API client/hooks/queryKeys; CRUD modals/tables; wire `Active Programs` KPI & `Manage Programs` quick action on `CollegeAdminDashboardPage`. | Approved & active `COLLEGE_OWNER`/`COLLEGE_ADMIN` can create, edit, filter, and activate/deactivate programs, semesters, and subjects/credits; `tsc -b` & `npm run build` clean; unapproved/suspended colleges blocked by `CollegeApprovalGuard`. |
| **Module 5.4** | **Focused Phase 05 Verification** | Cross-Cutting QA | Modules 5.1–5.3 | Focused Testcontainers MySQL `8.0.36` migration + integration tests (tenant isolation, uniqueness, FK/delete guards, `@Version` 409) + focused Vitest tests for new academic UI/services. | All new Phase 05 backend and frontend focused tests pass; full regression & legacy 59 frontend tests remain deferred to Phase 13. |

---

## 8. Phase Boundaries & Excluded Functionality

To prevent scope creep, the following capabilities are explicitly **excluded** from Phase 05:

| Capability | Target Phase / Status | Reason |
|---|---|---|
| **Academic Years & Operational Sessions** | Phase 06 / Phase 07 (subject to `BD-05-03`) | Operational term instances belong with student enrollment and result imports, not static curriculum definitions. |
| **Departments, Batches & Sections** | Post-MVP / Future Expansion | Not part of `roadmap.md` / `tasks.md` Phase 05 scope (`Program -> Semester -> Subject`). |
| **Student Enrollment** | **Phase 06** (Student Records Management) | `data-ownership.md` assigns `students` and `student_enrollments` to Phase 06. |
| **Faculty Management & Faculty-Subject Assignment** | **Phase 15** (`ACADEMIC_STAFF` Portal) | `ACADEMIC_STAFF` is inactive in MVP (`Role.isActiveInMvp()`). |
| **Timetable & Attendance** | Out of Scope / Post-MVP | Explicitly excluded from Acadlytic MVP (`academic-structure.md`). |
| **Internal Assessments, Examinations, Results & Analytics** | **Phases 07–12** | Result import, validation, SGPA/CGPA processing, backlogs, academic passport, and analytics consume Phase 05 read-only. |
| **Regulations, Syllabus Versioning & Grading Systems** | **Phase 18.2** / Phases 08–09 | `navigation.ts` `Regulations` and `Grading Systems` remain `SOON` unless owner overrides via `BD-05-06`. |

---

## 9. Security & Data-Integrity Considerations

- **Authoritative V10 Access Control:** Every Phase 05 endpoint must use `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` and invoke `collegeAccessGuard.requireApprovedAndActiveCurrentCollege()` so `PERMANENTLY_REJECTED`, `SUSPENDED`, `INACTIVE`, or unapproved colleges receive `403`, and `SUPER_ADMIN` cannot mutate tenant academic data.
- **Session & CSRF Protection:** All state-changing `POST`/`PUT`/`PATCH`/`DELETE` endpoints inherit `SecurityConfig` stateful JDBC session validation (`SessionValidationFilter`) and SPA CSRF token enforcement (`X-XSRF-TOKEN`).
- **Strict Tenant Isolation:** Never accept `collegeId` from client payloads; always derive from `SecurityContextService.requireCurrentCollegeId()` and verify parent-child ownership (`program.collegeId == currentCollegeId`, `semester.program.collegeId == currentCollegeId`) on nested creates/updates.
- **Database Integrity & Concurrency:** Enforce `NOT NULL` FKs with `ON DELETE RESTRICT`, tenant-scoped `UNIQUE` constraints, `CHECK` constraints for non-negative credits/semester numbers, and `@Version` optimistic locking (`409` on concurrent edit).

---

## 10. Minimal Verification Strategy

- **Database & Backend:**
  - `V13` Flyway migration test on **Testcontainers MySQL `8.0.36`** verifying table creation, FKs, unique indexes, and constraints.
  - Focused integration tests covering CRUD, `COLLEGE_OWNER` + `COLLEGE_ADMIN` shared access, `SUPER_ADMIN` `403` rejection, cross-tenant `403` rejection, inactive/suspended college `403` rejection, duplicate code `409`, stale `@Version` `409`, and referenced-record deletion prevention.
- **Frontend:**
  - Focused Vitest component/hook tests for new Phase 05 pages and `CollegeApprovalGuard` routing, plus `tsc -b` and `npm run build`.
- **Phase 13 Deferral Preserved:** Full-project regression suite execution and modernization of the 59 legacy frontend tests (`onboarding-dashboard.test.tsx`, `super-admin-review.test.tsx`) remain formally deferred to **Phase 13**.

---

## 11. Genuine Blockers

- **Technical Blockers:** **None.** The existing V10 ownership architecture, security guards, Spring Session/CSRF stack, MySQL `V12` baseline, and frontend layout primitives fully support Phase 05 implementation.
- **Planning Gate:** Owner sign-off on decisions **`BD-05-01` through `BD-05-08`** (in particular `BD-05-01` naming, `BD-05-02` subject ownership/uniqueness, and `BD-05-03` semester vs academic year) is required before authoring `V13` or starting Module 5.1.
