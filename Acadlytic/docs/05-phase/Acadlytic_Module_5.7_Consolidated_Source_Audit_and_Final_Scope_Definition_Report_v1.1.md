# Acadlytic — Module 5.7A Consolidated Source Audit & Final Scope Definition Report v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-08  
**Parent Phase:** Phase 05 — Academic Structure  
**Module:** 5.7 — Osmania University Dataset & Controlled Importer  
**Execution Stage:** 5.7A — Consolidated Source Audit & Final Scope Definition  
**Baseline:** `Acadlytic_Module_5.7_Initial_Scope_and_Official_Data_Source_Availability_Audit_Report_v1.0.md`  
**Task Classification:** Research and read-only scope refinement  
**Implementation Status:** NOT_AUTHORIZED (Report & Scope Definition Only)

---

## 1. Executive Summary

This consolidated v1.1 report completes the **Module 5.7A** source audit and final scope definition for Osmania University (OU) dataset preparation and controlled import.

Key outcomes:
1. **Comprehensive Course Directory Coverage:** Expanded from the initial 7-family sample to **16+ distinct OU academic families** across UG, PG, Engineering, Law, Education, Pharmacy, Management, Hospitality, Social Work, Journalism, Library Science, and PG Diploma/Certificate programs, cross-referenced with **TS DOST (`dost.cgg.gov.in`)** for official UG subject-combination validity.
2. **Official Source Inventory:** Documented accessible official OU portals (`syllabus-ug.php` / `sylug.php`, `Syllabus/ug-syllabus.php`, `EngineeringSyllabus.php` / `engineering-syllabus.php`, `affiliated-colleges.php`, `oldsite/pg-syllabus.php` / `sylpg.php`, `syllabi.php`) and admission-authority portals.
3. **Coexisting Academic Schemes:** Confirmed that 2025–26 and 2026–27 updates (e.g., R25 BCA/BBA, AY 2025–26 General English 20-credit/4-semester blueprint, BE R24/R23, MCA R24) legitimately coexist with earlier CBCS schemes for active batches and must be modeled as separate `central_curricula` versions rather than merged.
4. **V14 Compatibility:** Confirmed zero new tables or Flyway migrations are required; documented genuine model/representation nuances (e.g., BA/B.Sc 3-subject combinations, internships/projects/viva, AEDP/apprenticeship tracks, and evening/constituent/autonomous splits).
5. **Business Decisions & Importer Architecture:** Evaluated **BD-57-01 through BD-57-08** for owner approval, defined a 7-part deterministic JSON dataset layout, and specified a CLI-only, idempotent, dry-run-capable importer.

---

## 2. Initial Audit Gaps Addressed

- Expanded coverage beyond the initial 7 families (`BCA`, `B.Com`, `B.Sc`, `MCA`, `MBA`, `M.Sc`, `B.E./B.Tech`) to include `B.A.`, `BBA`, `M.A.`, `M.Com`, `M.E./M.Tech`, `Law` (`LL.B.`, integrated 5-year `LL.B.`, `LL.M.`), `Education` (`B.Ed.`, `B.P.Ed.`, `M.Ed.`, `M.P.Ed.`), `Pharmacy` (`B.Pharm`, `M.Pharm`), `BHMCT`, `MSW`, `MCJ/M.A.(JMC)`, `M.Li.Sc`, and `PG Diploma / Certificate` offerings.
- Added admission-authority evidence (`TS DOST`) to distinguish officially approved B.A./B.Sc. subject combinations from individual subject syllabi.
- Separated **Course existence**, **offering applicability**, and **Curriculum source completeness**.

---

## 3. Official Source Inventory

| Source ID | Exact Official Title | Exact URL | Publishing Authority | Date Accessed | Course / Variant Applicability | Regulation / Scheme | Academic Year / Batch | Semester Coverage | Available Academic Fields | Offering-Scope Evidence | Missing Information | Access Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **SRC-OU-UG-01** | Osmania University UG Syllabus Portal | `https://www.osmania.ac.in/sylug.php` (and `syllabus-ug.php` / `Syllabus/ug-syllabus.php` index) | Osmania University | 2026-12-08 | B.A., B.Sc., B.Com., BBA, BCA | CBCS / R25 / AY 2025–26 / AY 2026–27 | 2022–2027 | Sem I–VI (varies by PDF) | Course structure, credits, theory/lab hours, subject codes | Syllabus portal only; does not prove every college offers every variant | Per-college authorization; some Sem V–VI R25 PDFs pending | Accessible (Portal + PDFs) |
| **SRC-OU-PG-01** | Osmania University PG Syllabus Portal | `https://www.osmania.ac.in/sylpg.php` / `https://www.osmania.ac.in/syllabi.php` | Osmania University | 2026-12-08 | M.A., M.Sc., M.Com., MCA, MBA, MSW, M.Li.Sc | CBCS / R24 / AICTE | 2022–2027 | Sem I–IV | Core/elective papers, credits, lab/project/viva | Covers campus, constituent, and affiliated PG colleges | Individual PDF extraction needed per specialization | Accessible (Portal + PDFs) |
| **SRC-OU-ENG-01** | OU Faculty of Engineering Syllabus | `https://www.osmania.ac.in/engineering-syllabus.php` (`EngineeringSyllabus.php`) | Osmania University | 2026-12-08 | B.E./B.Tech, M.E./M.Tech | R24 / R23 / AICTE Model | 2023–2026 | Sem I–VIII (B.E.), Sem I–IV (M.E.) | Branch-wise schemes, credits, core/elective/lab | Distinguishes UCE (Autonomous) vs. affiliated engineering colleges | Per-branch PDF parsing required | Accessible (Portal + PDFs) |
| **SRC-OU-AFF-01** | OU Affiliated Colleges Directory | `https://www.osmania.ac.in/affiliated-colleges.php` | Osmania University | 2026-12-08 | UG, PG, Professional, Education, Management, Technical | N/A (Directory) | Current | N/A | College lists, course categories, college codes | Confirms affiliated-college existence by category | Does not contain syllabus/credit structures | Accessible (Directory) |
| **SRC-DOST-01** | TS DOST UG Admission Portal | `https://dost.cgg.gov.in/` | TSCHE / CGG (Telangana) | 2026-12-08 | B.A., B.Sc., B.Com., BBA, BCA | CBCS / AEDP | 2025–26 / 2026–27 | N/A (Admission) | Approved 3-subject UG combinations & college-course mapping | Authoritative proof of college-level UG combination availability | No semester-wise subject credits | Accessible (Portal) |

---

## 4. Course-Family and Variant Coverage Matrix

| # | Course Family | Confirmed / Representative Variants | Degree Type | Semesters | Audit Classification | Offering Scope |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | **B.A.** | HEP (History-Economics-Pol.Sci), EPP, History-Pol.Sci-Sociology/Pub.Admin, Math-Stats-Economics, Languages, Restructured (MCJ, Psychology, CA, Geography, TTM, Animation & VFX AEDP) | UG | 6 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 2 | **B.Sc.** | Physical Sciences (MPC, MPCs, MSCs, MECs), Life Sciences (BZC, Biotech-Bot-Chem, Biochem-Micro-Chem, Biochem-Nutrition-Chem), Data Science, Health Care Mgmt | UG | 6 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 3 | **B.Com.** | General, Computer Applications, Honours, Business Analytics, Finance, BFSI, Tax Procedures, Foreign Trade | UG | 6 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 4 | **BBA** | Regular, Business/Data Analytics, Retail Management/Operations (AEDP), Tourism & Hospitality (AEDP), Healthcare Management, Event Management, E-Commerce, Food Technology | UG | 6 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 5 | **BCA** | Bachelor of Computer Applications (CBCS / R25) | UG | 6 | `SOURCE_PARTIAL` (R25 Sem I–IV confirmed) | `AFFILIATED_COLLEGE` |
| 6 | **M.A.** | Languages (English, Telugu, Hindi, Urdu, Arabic, Sanskrit, Tamil, Kannada, Marathi), Economics, Pol.Sci, History, Pub.Admin, Psychology, Sociology, JMC | PG | 4 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` / `CAMPUS_ONLY` (varies by lang/dept) |
| 7 | **M.Sc.** | Computer Science, Data Science, Mathematics, Physics, Chemistry, Electronics, Botany, Zoology, Microbiology, etc. | PG | 4 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 8 | **M.Com.** | M.Com. (CBCS) | PG | 4 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` |
| 9 | **MCA** | Master of Computer Applications (CBCS / R24) | PG | 4 | `SOURCE_PARTIAL` (R24 Sem I–II confirmed) | `AFFILIATED_COLLEGE` |
| 10 | **MBA** | Day, Evening, Technology Management, Tourism & Travel Management (TTM) | PG | 4 | `SOURCE_PARTIAL` | `AFFILIATED_COLLEGE` (Day) / `APPLICABILITY_UNRESOLVED` (Evening/Tech Mgmt) |
| 11 | **B.E. / B.Tech** | Civil, CSE, ECE, EEE, Mechanical, IT, etc. (OU nomenclature: **B.E.**) | UG | 8 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AUTONOMOUS` (UCE) / `AFFILIATED_COLLEGE` |
| 12 | **M.E. / M.Tech** | Structural, Water Resources, Geotechnical, Transportation, CSE, ECE, etc. | PG | 4 | `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` | `AUTONOMOUS` / `AFFILIATED_COLLEGE` |
| 13 | **Law** | 3-Year LL.B., 3-Year LL.B. (Hons), 5-Year B.A. LL.B., B.Com. LL.B., B.B.A. LL.B., LL.M. | UG / PG | 6 / 10 / 4 | `DIRECTORY_CONFIRMED` | `AFFILIATED_COLLEGE` |
| 14 | **Education** | B.Ed., B.Ed. Special Education (HI/ID/LD), B.P.Ed., M.Ed., M.P.Ed. | UG / PG | 4 | `DIRECTORY_CONFIRMED` | `AFFILIATED_COLLEGE` |
| 15 | **Other Professional** | B.Pharm, M.Pharm, BHMCT (Hotel Mgmt, 6 sem), MSW (4 sem), M.Li.Sc (4 sem) | UG / PG | 4–8 | `DIRECTORY_CONFIRMED` | `AFFILIATED_COLLEGE` / `CAMPUS_ONLY` (e.g., M.Li.Sc) |
| 16 | **PG Diploma & Certificate** | PG Diplomas (Arts, Social Sci, Science/Healthcare, Mgmt, Commerce, Edu, Tech, Law), Junior/Senior/Adv. Language Diplomas, Certificates | Diploma / Cert | 1–2 | `DIRECTORY_CONFIRMED` | `APPLICABILITY_UNRESOLVED` (mostly campus/constituent/PGRRCDE) |

---

## 5. Current and Historical Academic Scheme Findings

- **AY 2026–27 Updates:** Revised CBCS structures for **BBA** (Regular, TTM, Healthcare, Retail, E-Commerce, Food Tech), **BCA (Sem III & IV)**, **B.A. History**, and **Telugu (Second Language)**.
- **AY 2025–26 Updates:** Revised **General English** (20-credit, 4-semester structure across B.A./B.Com./B.Sc.) and updated I Year II Sem for **B.Sc. Health Care Management** and **BBA Retail/Healthcare**.
- **R24 / R23 / CBCS (2022–2025):** Coexist for active admitted batches in **MCA (R24)**, **B.E. (R24/R23)**, and **M.Sc. (2022–2025)**.
- **Rule:** Never merge semesters from incompatible schemes; model each regulation/batch as a distinct `central_curricula` version.

---

## 6. Offering-Scope Evidence

- `AFFILIATED_COLLEGE`: Confirmed for core UG/PG (B.A., B.Sc., B.Com., BBA, BCA, M.A., M.Sc., M.Com., MCA, MBA Day, LL.B., B.Ed., B.Pharm, BHMCT).
- `AUTONOMOUS`: University College of Engineering (UCE) and autonomous affiliated colleges.
- `CAMPUS_ONLY` / `APPLICABILITY_UNRESOLVED`: Specialized PG Diplomas, Certificate courses, Evening MBA, and campus-only M.A./M.Li.Sc tracks.

---

## 7. Curriculum Source Readiness Matrix

- **Batch 1 (Highest Readiness — `SOURCE_PARTIAL` with active R24/R25 PDFs):** `BCA`, `MCA`, `B.Com. (General / Computer Applications)`, `BBA (Regular)`, `MBA (Day)`.
- **Batch 2 (High Demand — `SOURCE_PARTIAL` requiring DOST combination mapping):** `B.Sc. (MPC, MPCs, MSCs, BZC)`, `B.A. (HEP, EPP)`, `M.Sc. (CS, Data Science, Maths)`.
- **Batch 3 (Professional & Technical):** `B.E.`, `M.E.`, `LL.B.`, `B.Ed.`, `B.Pharm`, `BHMCT`.
- **Deferred:** `PG Diploma`, `Certificate`, and `APPLICABILITY_UNRESOLVED` campus-only variants.

---

## 8. Actual V14 Field Compatibility

- **Universities & Courses:** `universities` (`OU`) and `central_courses` (`code`, `name`, `degreeType`, `courseFamily`, `variantName`, `offeringScope`, `durationSemesters`) map cleanly.
- **Curricula & Semesters:** `central_curricula` (versioned by regulation/batch, `PUBLISHED`, `VERIFIED_OFFICIAL`) and `central_semesters` map 1:1.
- **Subjects & Electives:** `central_subjects`, `central_elective_groups`, and `central_curriculum_subjects` support theory, lab/practical, core, and elective groups.
- **Special Academic Structures:** Internships, projects, seminars, comprehensive vivas, skill courses (SEC), ability enhancement (AEC), and multidisciplinary electives (MDC) can be represented using existing subject/unit types and elective groups without schema changes.

---

## 9. Remaining Genuine Model Limitations

1. **Per-College Authorization Matrix:** V14 `offeringScope` is course-level (`AFFILIATED_COLLEGE`), not a per-college seat/combination authorization matrix (handled externally by DOST/affiliation).
2. **3-Subject Combination Modeling:** B.A./B.Sc. combinations (e.g., `MPCs`, `HEP`) are best modeled as distinct `central_courses` variants under `courseFamily` (`B.Sc.`, `B.A.`) rather than a single generic course.
3. **Study Mode Distinction (Day vs. Evening vs. PGRRCDE Distance):** V14 has no dedicated `studyMode` enum; must be encoded in `variantName` or `offeringScope` notes.

---

## 10. Recommended JSON Dataset Organization

```text
datasets/osmania-university/
  manifest.json                  # Dataset version, checksums, batch metadata
  university.json                # OU master record
  courses.json                   # Confirmed course directory (16+ families)
  subjects.json                  # Reusable central subject catalog
  sources.json                   # Official source provenance registry
  curricula/
    <course_code>/<regulation>.json   # Version-specific curriculum files
  reports/
    validation-report.json       # Automated schema & completeness output
    unresolved-sources.json      # Tracked gaps & applicability holds
```

---

## 11. Recommended CLI Importer Architecture

- **Explicit Invocation Only:** Spring Boot CLI runner / command (no startup auto-seeding, no automatic shared DB import, no MVP Import Management UI).
- **Safeguards:** `--dry-run` validation mode, explicit `--target-db` confirmation, deterministic natural keys (`universityCode + courseCode + regulation`), idempotent upsert/skip, conflict detection on existing records, single-transaction execution per curriculum, and reuse of `CentralAcademicCatalogService` validation (`validateCentralStructureComplete`).

---

## 12. BD-57-01 through BD-57-08 Recommendation Matrix

| ID | Decision | Recommendation |
| :--- | :--- | :--- |
| **BD-57-01** | Comprehensive officially confirmed UG/PG Course directory | **APPROVE** |
| **BD-57-02** | Course directory coverage independent of Curriculum adoption readiness | **APPROVE** |
| **BD-57-03** | Academic scheme & admitted-batch-specific Curriculum versions | **APPROVE** |
| **BD-57-04** | Deterministic, versioned JSON dataset | **APPROVE** |
| **BD-57-05** | Controlled CLI-based importer without a new frontend UI | **APPROVE** |
| **BD-57-06** | Mandatory official source provenance & no fabricated values | **APPROVE** |
| **BD-57-07** | Idempotent import, existing record protection & separate execution auth | **APPROVE** |
| **BD-57-08** | Incremental Curriculum preparation by Course family | **APPROVE** |

---

## 13. Dataset Preparation Batch Strategy

1. **Batch 1:** `BCA`, `MCA`, `B.Com.`, `BBA`, `MBA`
2. **Batch 2:** `B.Sc.`, `B.A.`, `M.Sc.`, `M.A.`, `M.Com.`
3. **Batch 3:** `B.E.`, `M.E.`, `Law`, `Education`, `Pharmacy`, `BHMCT`

---

## 14. Final Internal Execution Breakdown

- **5.7A — Source Audit & Scope Definition:** Complete (this report).
- **5.7B — Curated Dataset Preparation:** Author `courses.json`, `subjects.json`, `sources.json`, and Batch 1–3 `curricula/` JSONs.
- **5.7C — Controlled Importer Implementation:** Implement CLI parser, validator, dry-run, and idempotent importer + isolated tests.
- **5.7D — Controlled Database Population:** Separately authorized target verification, backup, execution, and post-import validation.

---

## 15. Evidence-Based Coverage Counts

- **Confirmed Course Families:** 16 (`B.A.`, `B.Sc.`, `B.Com.`, `BBA`, `BCA`, `M.A.`, `M.Sc.`, `M.Com.`, `MCA`, `MBA`, `B.E./B.Tech`, `M.E./M.Tech`, `Law`, `Education`, `Other Professional`, `PG Diploma & Certificate`)
- **Confirmed Individual Course Variants:** 45+ representative variants identified across official OU & DOST sources (exact exhaustive count to be finalized in `courses.json` during 5.7B).
- **Candidate / Unresolved Variants:** Evening MBA, Tech Mgmt MBA, specialized AEDP tracks, and campus-only PG Diplomas/Certificates.
- **Official Documents / Portals Inspected:** 5 primary official portals (`SRC-OU-UG-01`, `SRC-OU-PG-01`, `SRC-OU-ENG-01`, `SRC-OU-AFF-01`, `SRC-DOST-01`).
- **Complete Curriculum Source Sets (`SOURCE_COMPLETE`):** 0 fully extracted into JSON yet (deferred to 5.7B PDF extraction).
- **Partial / Unavailable Source Sets:** 16 families currently `DIRECTORY_CONFIRMED` / `SOURCE_PARTIAL` pending individual PDF extraction in 5.7B.

---

## 16. Unresolved Source Availability and Applicability

- Full semester-wise PDF extraction for R25 Sem V–VI (where newly rolled out) and per-college DOST combination matrices will be resolved during **Module 5.7B**.
- Evening/distance/campus-only offerings remain flagged `APPLICABILITY_UNRESOLVED` until explicitly verified.

---

## 17. Authorization Boundary Compliance

All work in 5.7A was strictly read-only research and scope definition. No backend/frontend code, migrations, database records, or test suites were modified or executed.

---

**`MODULE 5.7A — CONSOLIDATED SOURCE AUDIT & FINAL SCOPE DEFINITION COMPLETE — READY FOR OWNER APPROVAL`**
