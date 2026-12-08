# Acadlytic — Module 5.7 Initial Scope & Official Osmania University Data-Source Availability Audit Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Phase:** Phase 05 — Academic Structure  
**Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Execution Stage:** 5.7A — Initial Scope & Official Data-Source Availability Audit  
**Task Classification:** Research, read-only repository inspection, official source audit, and scope definition  
**Implementation Status:** NOT_AUTHORIZED (Report & Scope Definition Only)

---

## 1. Executive Summary

This report documents the **Module 5.7A** initial scope definition and official **Osmania University (OU)** data-source availability audit.

Key conclusions:
1. **Official OU Portal Availability:** Official Osmania University syllabus portals (`https://www.osmania.ac.in/sylug.php`, `https://www.osmania.ac.in/sylpg.php`, `https://www.osmania.ac.in/engineering-syllabus.php`, `https://www.osmania.ac.in/syllabi.php`, `https://www.osmania.ac.in/ug-syllabus.php`) and affiliated-college directories are publicly reachable and publish official PDF course structures, CBCS/AICTE/R24/R25 regulations, semester counts, subject codes, credits, and theory/lab classifications.
2. **Heterogeneous Official Formats:** Official OU syllabus documents are published as faculty-specific PDFs with varying layouts (CBCS UG, PG, AICTE Engineering, Professional), occasional regulation-year splits (e.g., R24, R25, 2022–2025), and separate affiliated-college vs. campus-only applicability.
3. **V14 Compatibility:** The existing V14 central academic schema (`universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`) and `CentralCourseOfferingScope` (`AFFILIATED_COLLEGE`, `CAMPUS_ONLY`, `AUTONOMOUS`, `ALL`) already support Osmania University's multi-variant courses, offering scopes, semester structures, and elective groups **without any new database tables or Flyway migrations**.
4. **Recommended Strategy:** Adopt a **versioned, curated, deterministic JSON/YAML seed-dataset + idempotent controlled importer** (Module 5.7B–5.7D) rather than live web scraping, ensuring every imported course/curriculum carries explicit `source_url`, regulation/edition metadata, verification status, and offering scope.

---

## 2. Audit Methodology & Evidence Rules

- **Repository Inspection:** Read-only inspection of `CentralAcademicCatalogService.java`, `CentralCourseOfferingScope.java`, and `CourseAdoptionService.java` (as established in baseline).
- **Official Source Verification:** Targeted web searches restricted to `osmania.ac.in` (`sylug.php`, `sylpg.php`, `engineering-syllabus.php`, `syllabi.php`, `ug-syllabus.php`, and affiliated-college pages).
- **Classification Taxonomy:**
  - `DIRECTORY_CONFIRMED`: Official OU portal/directory confirms the program exists under OU.
  - `SOURCE_COMPLETE`: Official OU PDF/structure confirms semesters, credits, subjects, and regulation.
  - `SOURCE_PARTIAL`: Official OU portal lists the program/regulation, but full semester-wise subject/credit breakdown requires individual PDF extraction.
  - `SOURCE_CONFLICT`: Multiple regulation versions (e.g., old CBCS vs. R24/R25) coexist without a single unified active tag.
  - `SOURCE_UNAVAILABLE`: Official OU source could not be located or accessed.
  - `APPLICABILITY_UNRESOLVED`: Campus-only vs. affiliated-college vs. autonomous applicability requires explicit confirmation before marking `AFFILIATED_COLLEGE`.

---

## 3. Official Osmania University Portal & Source Audit

| Portal / Resource | Official URL | Content Confirmed | Audit Status |
| :--- | :--- | :--- | :--- |
| **OU UG Syllabus Portal** | `https://www.osmania.ac.in/sylug.php` | CBCS/Regular UG course structures & semester-wise syllabi (Arts, Science, Commerce, Management, Social Sciences, Informatics) | `DIRECTORY_CONFIRMED` |
| **OU PG Syllabus Portal** | `https://www.osmania.ac.in/sylpg.php` | Master's / PG program syllabi & CBCS structures | `DIRECTORY_CONFIRMED` |
| **OU Engineering Syllabus** | `https://www.osmania.ac.in/engineering-syllabus.php` | B.E., M.E., AICTE model curriculum, department-wise engineering syllabi | `DIRECTORY_CONFIRMED` |
| **OU Syllabi Index** | `https://www.osmania.ac.in/syllabi.php` | Central syllabi index for PG (MBA, MCA, M.Sc) & other programs | `DIRECTORY_CONFIRMED` |
| **OU Affiliated Colleges** | `https://www.osmania.ac.in/` (Affiliated Colleges) | Listings of UG, PG, Professional, Education, Management, and Technical affiliated colleges | `DIRECTORY_CONFIRMED` |

---

## 4. Representative Program-Level Availability Classification

| Program / Family | Degree Type | Semesters | Official OU Source Evidence | Classification | Offering Scope Note |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **BCA** (Faculty of Informatics) | UG | 6 | Official CBCS & R25 regulations (Semesters I–IV+ detailed credits, theory/practical hours, core/elective tracks) | `SOURCE_PARTIAL` (R25 Sem I–IV confirmed; full 6-sem PDFs on portal) | `AFFILIATED_COLLEGE` |
| **B.Com** (General / Computers / BFSI / Honours) | UG | 6 | Official Faculty of Commerce CBCS structures (Major, Minor, SEC, MDC, AEC credit summaries) | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| **B.Sc** (CS, Maths, Data Science, Microbiology, etc.) | UG | 6 | Official Faculty of Science semester-wise syllabi & credit schemes | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| **MCA** | PG | 4 | Official CBCS & R24 regulations (PCC, PEC, LCC, seminars, internship, project; ~28–30 credits/sem) | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| **MBA** (Day / Evening / Tech Mgmt / TTM) | PG | 4 | Official CBCS / AICTE structures (core, electives, practical records, viva, Sem III–IV project) | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` (Day) / `APPLICABILITY_UNRESOLVED` (Evening/specialized) |
| **M.Sc** (CS, Data Science, Maths, Physics, Chemistry, Electronics) | PG | 4 | Official PG syllabi (2022–2025 batch revisions, core theory, lab, project) | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| **B.E. / B.Tech** | UG | 8 | Official Engineering syllabus portal (AICTE model curriculum, University College of Engineering Autonomous + affiliated engineering colleges) | `SOURCE_PARTIAL` | `AUTONOMOUS` / `AFFILIATED_COLLEGE` (requires per-college/regulation split) |

---

## 5. V14 Schema Compatibility & Mapping Analysis

The existing Module 5.5 / V14 central academic catalog supports OU data natively:
- **`universities`**: `Osmania University` (`OU`), official website, country/state metadata.
- **`central_courses`**: Supports `code`, `name`, `degreeType` (`UG`, `PG`, etc.), `courseFamily` (e.g., `B.Com`, `B.Sc`, `MBA`), `variantName` (e.g., `Computer Applications`, `General`, `Data Science`), `offeringScope` (`AFFILIATED_COLLEGE`, `CAMPUS_ONLY`, `AUTONOMOUS`, `ALL`), and `durationSemesters`.
- **`central_curricula`**: Supports regulation/edition versioning (e.g., `R24`, `R25`, `CBCS-2022`), `PUBLISHED` + `VERIFIED_OFFICIAL` status, and source attribution.
- **`central_semesters`**, **`central_elective_groups`**, **`central_curriculum_subjects`**, **`central_subjects`**: Map 1:1 to OU semester-wise theory, lab/practical, core, and elective group structures.
- **Adoption Gate (`CourseAdoptionService.validateEligibleCentralTemplate`)**: Enforces `PUBLISHED` + `VERIFIED_OFFICIAL` + `validateCentralStructureComplete(centralCurriculum)` + `isCollegeAdoptable()` (`AFFILIATED_COLLEGE` or `ALL`).

**Schema Verdict:** **Zero new tables or Flyway migrations required.**

---

## 6. Recommended Dataset & Controlled Importer Architecture (5.7B–5.7D)

1. **Dataset Format (Module 5.7B):**
   - Versioned, deterministic JSON (or YAML) files under `backend/src/main/resources/datasets/osmania-university/` (or `docs/` + `resources/`), organized by university -> course -> curriculum version.
   - Every curriculum record must include `sourceUrl`, `regulationCode` (e.g., `R25`, `R24`, `CBCS`), `offeringScope`, and `verificationStatus`.
2. **Controlled Importer (Module 5.7C):**
   - Idempotent Java/Spring CLI or Super Admin-triggered import service (no live web scraping at runtime).
   - Dry-run validation mode checking V14 constraints, duplicate codes, credit sums, and `validateCentralStructureComplete` before committing.
   - Preserves existing adopted college courses/curricula (never overwrites or mutates college-adopted copies).
3. **Verification & Rollout (Module 5.7D):**
   - Focused backend integration tests verifying idempotent re-import, `CourseAdoptionService` eligibility, and Super Admin / College adoption end-to-end compatibility.

---

## 7. Phased Module 5.7 Roadmap

| Stage | Scope | Status |
| :--- | :--- | :--- |
| **5.7A** | Initial Scope & Official OU Data-Source Availability Audit | **COMPLETE (This Report)** |
| **5.7B** | Curated OU Dataset Authoring (Priority `AFFILIATED_COLLEGE` UG/PG programs: BCA, B.Com, B.Sc, MCA, MBA, M.Sc) | Pending Authorization |
| **5.7C** | Controlled Idempotent Importer & Dry-Run Validator | Pending Authorization |
| **5.7D** | Integration Verification & Adoption Compatibility Testing | Pending Authorization |
