# Acadlytic — Academic Catalog Expansion: Stage 06 Academic Catalog Acceptance & Publication Readiness Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 06 — Consolidated Functional Acceptance & Publication Readiness Verification  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED` (Module 6.7 paused); Academic Catalog Expansion Stages 01–05B `APPROVED`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `DBR-06-01`–`03`, `DV-06-01`–`10`, `ACE-REF-01` preserved.

---

## 1. Runtime Verification (`Task A`)

- **Backend:** `http://localhost:8080/api/v1/health` → `HTTP 200` (`environment: "dev"`, `database: "CONNECTED"`, `status: "UP"`).
- **Frontend:** `http://localhost:5173/` → `HTTP 200`.
- **Flyway & Cutover Guard:** `spring.flyway.target: ${FLYWAY_TARGET:17}` and `app.flyway.v17.cutover-authorized: false` preserved in [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml).
- **Auth Boundary Note:** Authenticated `SUPER_ADMIN` API/UI calls were not executed in-session because `.env` leaves `SUPER_ADMIN_PASSWORD` empty; unauthenticated calls to `/api/v1/super-admin/central-catalog/courses` returned `HTTP 401 AUTH_UNAUTHENTICATED`, and runtime data/endpoints were verified via direct read-only MySQL inspection, OpenAPI (`/api-docs`), and source-level controller/service inspection ([SuperAdminCentralCatalogController.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/controller/SuperAdminCentralCatalogController.java), [CentralAcademicCatalogService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java)).

---

## 2. Central Course & Subject Catalog Acceptance (`Task A`)

- **Global Courses (`52`):** All `52` `central_courses` are `ACTIVE` (`university_id = NULL`) with `52` `university_central_courses` associations under `OU` (`Osmania University`, `ACTIVE`).
- **Central Subjects (`740`):**
  - Breakdown by `default_unit_type`: `THEORY = 631`, `LAB = 79`, `PROJECT = 16`, `PRACTICAL = 10`, `SEMINAR = 4` (`0` invalid enums).
  - **Additional Subject-Only Records:** `106` Subjects exist in `central_subjects` without `central_curriculum_subjects` assignments (`740 - 634 = 106`), ready for catalog search and College assignment.

---

## 3. All 14 Curriculum Validation & Publication Readiness Matrix (`Tasks B & C`)

All `14` Curricula (`72` Semesters, `94` Elective Groups, `634` assignments) were audited in `127.0.0.1:3306/acadlytic`:
- **Structural & Elective Feasibility (`14/14` PASS):** Every Curriculum has contiguous `1..duration_semesters` Semesters, non-empty assignments, valid `CentralSubject` FKs, and `100%` feasible Elective Groups (`min_select_count <= options.size()`, `max_select_count >= min_select_count`, `required_credits` achievable).
- **Current Lifecycle (`14/14`):** All `14` Curricula remain `status = DRAFT` and `verification_status = UNVERIFIED` (`0` published).

| # | Course (`canonical_code` / `source_course_code`) | `central_curricula.id` | Status / Verif. | Sem | Subj | EG | Structural & EG Check | Documented Reference-Template Limitations (`README.md` / `mapping_review.csv`) | Publication Readiness Verdict |
|---:|---|---:|---|---:|---:|---:|---|---|---|
| 1 | `MSC-CS` / `OU-MSC-CS` | `1` | `DRAFT` / `UNVERIFIED` | `4/4` | `38` | `3` | `PASS` | `0` `REF-` codes; `8` technical option codes; `CS408` heading vs scheme note (scheme used) | **`READY_FOR_VERIFICATION_AND_PUBLICATION`** |
| 2 | `BBA-BA` / `OU-BBA-BA` | `2` | `DRAFT` / `UNVERIFIED` | `6/6` | `62` | `13` | `PASS` | `1` `REF-` (`REF-S6-16`), `44` technical codes, V/VI heading & cross-stream MDC review | **`REQUIRES_OWNER_REVIEW`** |
| 3 | `BBA-REG` / `OU-BBA-REG` | `3` | `DRAFT` / `UNVERIFIED` | `6/6` | `74` | `15` | `PASS` | `1` `REF-` (`REF-S6-22`), `38` technical codes, V/VI slot alternatives & MDC review | **`REQUIRES_OWNER_REVIEW`** |
| 4 | `BBA-RET` / `OU-BBA-RET` | `4` | `DRAFT` / `UNVERIFIED` | `6/6` | `26` | `0` | `PASS` | `2` `REF-` (`REF-S5-03`, `REF-S6-03` mapped `INTERNSHIP → PRACTICAL`), `2` tech codes, no marks on 14-cr apprenticeship | **`REQUIRES_OWNER_REVIEW`** |
| 5 | `BCA-REG` / `OU-BCA-REG` | `5` | `DRAFT` / `UNVERIFIED` | `6/6` | `59` | `6` | `PASS` | Mixed R25 (I–II), signed (III–IV), & 2024-25 proposed (V–VI); `10` tech codes; linked PEC/LEC | **`REQUIRES_OWNER_REVIEW`** |
| 6 | `BCOM-BA` / `OU-BCOM-BA` | `6` | `DRAFT` / `UNVERIFIED` | `6/6` | `49` | `11` | `PASS` | `28` tech codes; listed MDC alternatives & linked V–VI choices require manual oversight | **`REQUIRES_OWNER_REVIEW`** |
| 7 | `BCOM-CA` / `OU-BCOM-CA` | `7` | `DRAFT` / `UNVERIFIED` | `6/6` | `47` | `10` | `PASS` | `26` tech codes; outgoing `MDC503` excluded (-4 cr in Sem V); combined T/P retained | **`REQUIRES_OWNER_REVIEW`** |
| 8 | `BCOM-GEN` / `OU-BCOM-GEN` | `8` | `DRAFT` / `UNVERIFIED` | `6/6` | `47` | `10` | `PASS` | `26` tech codes; outgoing `MDC503` excluded (-4 cr in Sem V); combined T/P retained | **`REQUIRES_OWNER_REVIEW`** |
| 9 | `BCOM-HONS` / `OU-BCOM-HONS` | `9` | `DRAFT` / `UNVERIFIED` | `6/6` | `47` | `10` | `PASS` | `26` tech codes; outgoing `MDC503` excluded; row credits differ from printed totals | **`REQUIRES_OWNER_REVIEW`** |
| 10 | `MA-ENG` / `OU-MA-ENG` | `10` | `DRAFT` / `UNVERIFIED` | `4/4` | `33` | `3` | `PASS` | `4` `REF-` (`REF-S1-06`, `S2-06`, `S3-12`, `S4-09`), `16` tech codes, Value Ed non-credit | **`REQUIRES_OWNER_REVIEW`** |
| 11 | `MA-HIS` / `OU-MA-HIS` | `11` | `DRAFT` / `UNVERIFIED` | `4/4` | `25` | `2` | `PASS` | `3` `REF-` (`REF-S2-06`, `S3-08`, `S4-06`), `7` tech codes, signed 2025-27 scheme | **`REQUIRES_OWNER_REVIEW`** |
| 12 | `MBA-DAY` / `OU-MBA-DAY` | `12` | `DRAFT` / `UNVERIFIED` | `4/4` | `44` | `2` | `PASS` | Mixed 2025-26 & 2026-27 tables; `MB406` (`VIVA → PRACTICAL`); same-stream elective not enforced | **`REQUIRES_OWNER_REVIEW`** |
| 13 | `MCA-REG` / `OU-MCA-REG` | `13` | `DRAFT` / `UNVERIFIED` | `4/4` | `53` | `5` | `PASS` | Mixed R26 & R24; `SIP321` (`INTERNSHIP → PRACTICAL`) retained in Sem III | **`REQUIRES_OWNER_REVIEW`** |
| 14 | `MSC-DS` / `OU-MSC-DS` | `14` | `DRAFT` / `UNVERIFIED` | `4/4` | `30` | `4` | `PASS` | `12` tech codes; Sem IV row credits (14 vs 24 printed); Sem III DL Lab marks null | **`REQUIRES_OWNER_REVIEW`** |

---

## 4. Academic Governance & College Adoption Readiness (`Tasks C & D`)

- **Verification & Publication Guards (`CentralAcademicCatalogService`):**
  - `@PreAuthorize("hasRole('SUPER_ADMIN')")` on all central mutations.
  - Because `university_id = 1` (`OU`), `verifyCentralCurriculum` transitions `UNVERIFIED → VERIFIED_OFFICIAL` (`markAsPlatformDefault` is restricted to `university_id = NULL` global templates).
  - `publishCentralCurriculum` enforces `ACTIVE` University & Course, `DRAFT` status, optimistic `@Version`, non-`UNVERIFIED` verification status, `validateCentralStructureComplete` (contiguous semesters, non-empty assignments, `ElectiveFeasibilityValidator`), updates `university_central_courses.default_central_curriculum_id`, and records `AuditEventType.CENTRAL_CURRICULUM_PUBLISHED`.
- **College Adoption Guards ([CourseAdoptionService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/service/CourseAdoptionService.java)):**
  - `listAdoptableCentralCourses` and `previewCentralCurriculum` / `adoptCourse` strictly filter for `CurriculumStatus.PUBLISHED` and `verificationStatus IN (PLATFORM_DEFAULT, VERIFIED_OFFICIAL)`. All `14` current `DRAFT`/`UNVERIFIED` Curricula are **ineligible** for College adoption until verified and published.
  - University-associated (`OU`) Courses sort first (`BD-59-05`); duplicate adoption is blocked (`409 CENTRAL_COURSE_ALREADY_ADOPTED`); tenant isolation, local Subject/code/credit/marks customization (`V16`), and operational-usage protection (`V17`) remain active.

### Owner Manual Verification Checklist (Post-Publication, Deferred to Module 6.7)
1. **Super Admin Review & Publication:** Sign in as `SUPER_ADMIN` (`owner@acadlytic.com`), inspect `MSC-CS` (`id=1`) and desired reference Curricula under `/admin/central-catalog/courses`, verify (`VERIFIED_OFFICIAL`), and publish (`PUBLISHED`).
2. **College Discovery & Adoption:** Sign in as College Owner (e.g. `qa.acadlytic@example.com`), open Add Course / Central Catalog Discovery, confirm `OU`-mapped Courses appear first, confirm `DRAFT`/`UNVERIFIED` Curricula are hidden, preview and adopt a published Curriculum (`MSC-CS`), and verify atomic creation of Semesters, Subjects/Labs, and Elective Groups.
3. **Customization & Duplicate Guard:** Confirm local `DRAFT` customization (name/code/credits/marks) works without mutating Central Catalog records, and confirm re-adopting the same Course is rejected (`409`).

---

## 5. Findings, Preserved Limitations & Final Verdict (`Task E`)

- **New Findings:** None blocking publication or adoption. *(Informational note: OpenAPI exposes curriculum listing nested at `/api/v1/super-admin/central-catalog/courses/{courseId}/curricula` and detail at `/api/v1/super-admin/central-catalog/curricula/{id}`, with no un-scoped `/curricula` root endpoint.)*
- **Preserved Trackers:** `DBR-06-01`–`03`, `DV-06-01`–`10`, `ACE-REF-01`, `38` post-MVP Courses deferred, mixed-source reference caveats preserved.
- **Exact Current Database Counts (`127.0.0.1:3306/acadlytic`):** `universities=1`, `central_courses=52`, `university_central_courses=52`, `central_subjects=740`, `central_curricula=14` (`14` `DRAFT`/`UNVERIFIED`, `0` `PUBLISHED`), `central_semesters=72`, `central_elective_groups=94`, `central_curriculum_subjects=634`.

### Final Readiness Verdict
**READY FOR OWNER-AUTHORIZED CURRICULUM VERIFICATION & PUBLICATION.**  
All `14` Curricula, `72` Semesters, `94` Elective Groups, `634` assignments, and `740` Subjects pass structural and elective feasibility checks; `OU-MSC-CS` (`id=1`) is `READY_FOR_VERIFICATION_AND_PUBLICATION` immediately, and the remaining `13` Curricula are `REQUIRES_OWNER_REVIEW` for their documented reference-template caveats prior to Super Admin verification and publication.
