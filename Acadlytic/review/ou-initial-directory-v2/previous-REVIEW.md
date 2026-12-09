# OU University master and Course directory — first review batch

Date: 2026-12-09. Status: PROPOSED, owner review required.

1 University record; 12 of the 64 existing Course candidates recommended; 52 held. Four additional commerce candidates remain separately held. No Subjects or Curricula included.

The evidence is programme-directory level, not a claim that each affiliated college has a current sanction, nor certification of a syllabus or admission batch. Where available, recent official listings/notices and duration evidence were cross-checked. Some PDF sources were accessible only via indexed text; page rendering could not be obtained. Current college-specific affiliation and exact curriculum applicability remain separate gates. The existing internal University/Course identifiers are preserved; courseFamily is normalized to uppercase as required by v1.3. ACTIVE is proposed catalog status, not an affiliation approval.

Both directories have exact v1.3 JSON fields and hashes, but deliberately use status PROPOSED and null academicCertificationRef. Do not change those fields merely to make validation pass. Following genuine independent approval, issue a new finalized manifest with the real approval reference and rehash as necessary. The supplied approved runtime importer cannot execute against a real database.

Extract to the project root without replacing datasets/osmania-university or research artifacts. Reports are outside release payload directories. Do not run an actual DB import.

## Recommended records

| Code | Programme | Semesters | Evidence refs |
|---|---|---:|---|
| OU-BSC-MPCS | Bachelor of Science (Mathematics, Physics, Computer Science) | 6 | OU-UG-LIST-15, OU-UG-ALMANAC, OU-UG-AFF-2026 |
| OU-BSC-BZC | Bachelor of Science (Botany, Zoology, Chemistry) | 6 | OU-UG-LIST-03, OU-UG-ALMANAC, OU-UG-AFF-2026 |
| OU-BCOM-GEN | Bachelor of Commerce (General) | 6 | OU-UG-SYLLABI, OU-UG-LIST-OLD, OU-UG-ALMANAC, OU-UG-AFF-2026 |
| OU-BCOM-CA | Bachelor of Commerce (Computer Applications) | 6 | OU-UG-SYLLABI, OU-UG-LIST-15, OU-UG-ALMANAC, OU-UG-AFF-2026 |
| OU-BCOM-BA | Bachelor of Commerce (Business Analytics) | 6 | OU-UG-SYLLABI, OU-BA-INTRO, OU-UG-ALMANAC |
| OU-BCA-REG | Bachelor of Computer Applications | 6 | OU-UG-ALMANAC, OU-UG-AFF-2026, OU-UG-CALENDAR |
| OU-MCA-REG | Master of Computer Applications | 4 | OU-MCA-AFF, OU-MCA-CALENDAR |
| OU-MBA-DAY | Master of Business Administration (Day) | 4 | OU-MBA-LIST, OU-MBA-EXAM |
| OU-LLB-3Y | Bachelor of Laws (3-Year LL.B.) | 6 | OU-LAW-AFF, OU-LAW-CALENDAR |
| OU-BALLB-5Y | Bachelor of Arts, Bachelor of Laws (5-Year Integrated) | 10 | OU-LAW-AFF, OU-LAW-CALENDAR |
| OU-BCOMLLB-5Y | Bachelor of Commerce, Bachelor of Laws (5-Year Integrated) | 10 | OU-LAW-AFF, OU-LAW-CALENDAR |
| OU-BBALLB-5Y | Bachelor of Business Administration, Bachelor of Laws (5-Year Integrated) | 10 | OU-LAW-AFF, OU-LAW-CALENDAR |

## Evidence registry

- [OU-PROFILE: Osmania University — University Profile](https://www.osmania.ac.in/universityprofile.php): Current university profile and public institutional identity.
- [UGC-AISHE: UGC list of universities (AISHE)](https://www.ugc.gov.in/pdfnews/5597699_List-of-UniversitiesAISHE.pdf#page=19): Indexed table row 335: Osmania University, Hyderabad, State Public University, U-0027. Historical classification, corroborated by current profile and Telangana government listing. Page image unavailable.
- [TG-CHANCELLOR: Universities for which the Governor is Chancellor](https://governor.telangana.gov.in/aschancellor.do): Current official list includes Osmania University in Hyderabad.
- [OU-UG-SYLLABI: OU UG Syllabus](https://osmania.ac.in/syllabus-ug.php): Lists full I–VI semester syllabi of B.Com General, CA, Honours, BA and four additional commerce streams. Not proof of each college affiliation.
- [OU-UG-CALENDAR: OU Academic Calendar](https://www.osmania.ac.in/academic-calender.php): UG all-combination almanacs; regular three-year UG cycle supported by IV and VI semester listings; MCA II year IV semester also listed on official calendar mirror.
- [OU-UG-ALMANAC: Revised Almanac of BA/BBA/BCA/B.Sc/B.Com (all combinations)/BSW IV and VI semesters](https://www.osmania.ac.in/Almanacs2025/1303UG%20Revised.pdf#page=1): Indexed notice addressed to constituent and affiliated colleges, confirms IV and VI semesters of named UG families. Page image not obtained.
- [OU-UG-AFF-2026: OU notice on introduction/conversion of UG courses](https://www.osmania.ac.in/AcademicInfo2026/419_new%20courses.pdf#page=1): Indexed notice addresses existing BA/B.Com/B.Sc/BBA/BCA offerings in affiliated and autonomous colleges. No proof of specific college sanctions.
- [OU-UG-LIST-15: OU 2025 UG college-wise course listing, page 15](https://www.osmania.ac.in/OU%20Courses%202025/UG%20College_Wise_Course.pdf#page=15): Indexed table has B.Sc Mathematics/Physics/Computer Science and B.Com Computer Application. Page image retrieval unavailable.
- [OU-UG-LIST-03: OU 2025 UG college-wise course listing, page 3](https://www.osmania.ac.in/OU%20Courses%202025/UG%20College_Wise_Course.pdf#page=3): Indexed table has B.Sc Botany/Zoology/Chemistry. Page image retrieval unavailable.
- [OU-UG-LIST-OLD: OU UG college-wise course combinations, page 4](https://osmania.ac.in/Courses%20collegewise/UG%20COURSES.pdf#page=4): Older indexed college-wise listing explicitly shows B.Com General. Current UG syllabus corroborates ongoing programme.
- [OU-BA-INTRO: OU Annual Report — introduction of B.Com Business Analytics](https://osmania.ac.in/Annual%20Reports/103nd%20Annual%20Report.pdf#page=220): Indexed annual report expressly records constituent and affiliated college introduction from 2020-21; current UG syllabus confirms six semesters.
- [OU-MCA-AFF: OU MCA affiliation inspection notice](https://www.osmania.ac.in/AcademicInfo2025/40_MCA%20course.pdf#page=1): Indexed official notice identifies existing MCA colleges for affiliation extension inspection; not a final grant to a particular college.
- [OU-MCA-CALENDAR: OU Academic Calendar (official library mirror)](https://library.osmania.ac.in/academic-calender.php): Revised almanac of MCA II Year IV Semester dated 03-08-2026 establishes four-semester cycle.
- [OU-MBA-LIST: OU 2025 other courses college-wise listing, page 1](https://www.osmania.ac.in/OU%20Courses%202025/Other%20courses%20College_Wise_Course.pdf#page=1): Indexed table names MBA(Day) at named non-campus colleges including Aurora PG College.
- [OU-MBA-EXAM: OU News Archives](https://www.osmania.ac.in/news-archives.php): June 2026 notice explicitly addresses affiliated MBA colleges and semesters I–IV.
- [OU-LAW-AFF: OU Academic Information — affiliation and examination notices](https://www.osmania.ac.in/academic-information.php): Indexed official notices identify LL.B 3YDC, BA LLB, BBA LLB, B.Com LLB 5YDC, including extension of provisional affiliation to affiliated colleges and 2026-27 first-semester examination.
- [OU-LAW-CALENDAR: OU Academic Calendar — law almanac](https://osmania.ac.in/academic-calender.php): Law almanac explicitly lists LL.B 3YDC through VI, integrated BA/B.Com/BBA LLB through X.
