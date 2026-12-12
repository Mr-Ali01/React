# Acadlytic — Official Osmania University Source Inventory & Unresolved Candidates

**Baseline Sources:**
- `datasets/canonical-releases/osmania-university/02-course-directory-v2/sources.json` (28 sources used for the 52 imported Courses)
- `datasets/osmania-university/reports/unresolved-sources.json` (9 unresolved candidate families)
- `datasets/research-correction/osmania-university/course-readiness.json`

---

## 1. Verified Official OU Portals & Primary Sources (From `02-course-directory-v2/sources.json`)

| `sourceId` | Authority | Title | URL | Academic Year |
|---|---|---|---|---|
| `OU-PROFILE` | Osmania University | Osmania University — University Profile | `https://www.osmania.ac.in/universityprofile.php` | — |
| `UGC-AISHE` | UGC | UGC list of universities (AISHE) | `https://www.ugc.gov.in/pdfnews/5597699_List-of-UniversitiesAISHE.pdf#page=19` | — |
| `TG-CHANCELLOR` | Govt. of Telangana | Universities for which the Governor is Chancellor | `https://governor.telangana.gov.in/aschancellor.do` | — |
| `OU-UG-SYLLABI` | Osmania University | OU UG Syllabus | `https://osmania.ac.in/syllabus-ug.php` | `2026-27` |
| `OU-UG-CALENDAR` | Osmania University | OU Academic Calendar | `https://www.osmania.ac.in/academic-calender.php` | `2025-26 / 2026-27` |
| `OU-UG-ALMANAC` | Osmania University | Revised Almanac of BA/BBA/BCA/B.Sc/B.Com/BSW IV & VI Semesters | `https://www.osmania.ac.in/Almanacs2025/1303UG%20Revised.pdf#page=1` | `2025-26` |
| `OU-UG-AFF-2026` | Osmania University | OU notice on introduction/conversion of UG courses | `https://www.osmania.ac.in/AcademicInfo2026/419_new%20courses.pdf#page=1` | `2026-27` |
| `OU-UG-LIST-15` | Osmania University | OU 2025 UG college-wise course listing, p.15 | `https://www.osmania.ac.in/OU%20Courses%202025/UG%20College_Wise_Course.pdf#page=15` | `2025` |
| `OU-UG-LIST-03` | Osmania University | OU 2025 UG college-wise course listing, p.3 | `https://www.osmania.ac.in/OU%20Courses%202025/UG%20College_Wise_Course.pdf#page=3` | `2025` |
| `OU-UG-LIST-OLD` | Osmania University | OU UG college-wise course combinations, p.4 | `https://osmania.ac.in/Courses%20collegewise/UG%20COURSES.pdf#page=4` | — |
| `OU-BA-INTRO` | Osmania University | OU Annual Report — B.Com Business Analytics | `https://osmania.ac.in/Annual%20Reports/103nd%20Annual%20Report.pdf#page=220` | `2020-21` |

*(Additional PG/Engineering/Law/Education source URLs from `03-directory-expansion-v2/sources.json`, `04-initial-directory-batch-v1/sources.json`, and `datasets/research-staging/Acadlytic_OU_Research_Part10/source-register.json` cover PG syllabus portal `https://www.osmania.ac.in/sylpg.php`, UG syllabus portal `https://www.osmania.ac.in/sylug.php`, Engineering syllabus portal `https://www.osmania.ac.in/engineering-syllabus.php`, and Affiliated Colleges directory `https://www.osmania.ac.in/affiliated-colleges.php`.)*

---

## 2. Prior Research Staging Candidates (Not Yet Canonical)

Under `datasets/research-correction/targeted-verification/`, four **research-only** curriculum candidates exist (not canonical, require verification & V17 importer compatibility):
1. `OU_BCA_R25_candidate/curriculum-candidate.json`
2. `OU_BCOM_GEN_2026_27_candidate/curriculum-candidate.json`
3. `OU_BCOM_CA_2026_27_candidate/curriculum-candidate.json`
4. `OU_MSC_CS_2025_26_candidate/curriculum-candidate.json`

---

## 3. Unresolved Course & Syllabus Candidates (`datasets/osmania-university/reports/unresolved-sources.json`)

1. **B.A. Restructured / AEDP combinations** (Animation & VFX, Tourism, Geography) — `UNRESOLVED_SUBJECT_COMBINATION`
2. **B.Sc. Health Care Management & remaining Life Science combinations** — `UNRESOLVED_SUBJECT_COMBINATION`
3. **M.A. Minor Languages** (Urdu, Arabic, Sanskrit, Tamil, Kannada, Marathi) — `UNCONFIRMED_AFFILIATED_COLLEGE_APPLICABILITY`
4. **MBA (Evening)** — `UNRESOLVED_STUDY_MODE_DISTINCTION` (no dedicated `studyMode` enum in schema)
5. **MBA (Technology Management)** — `UNCONFIRMED_AFFILIATED_COLLEGE_APPLICABILITY`
6. **Remaining M.E. specializations** (Water Resources, Geotechnical, Transportation, CSE, ECE) — `UNCONFIRMED_AFFILIATED_COLLEGE_APPLICABILITY`
7. **B.Ed. Special Education (HI, ID, LD)** — `UNCONFIRMED_AFFILIATED_COLLEGE_APPLICABILITY`
8. **PG Diplomas** (Arts, Science, Healthcare, Law, Management, Commerce, Education, Technology) — `UNCONFIRMED_AFFILIATED_COLLEGE_APPLICABILITY`
9. **Certificate of Proficiency in Arabic & Vocational Certificates** — `UNCONFIRMED_DURATION`
