# Acadlytic — Phase 05 Controlled V15 Shared Database Cutover Execution Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Predecessor:** `Acadlytic_Phase_05_Controlled_V15_Database_Cutover_Preparation_Report_v1.1.md`  
**Cutover Verdict:** **SUCCESS — V15 SHARED CUTOVER COMPLETED & RUNTIME HEALTH VERIFIED**

---

## 1. Final Preflight Results

| Preflight Check | Observed Result | Status |
|---|---|---|
| Target Host / Port / Schema | `localhost` : `3306` / `acadlytic` | PASS |
| MySQL Engine Version | `8.4.0` | PASS |
| Backend Application & Writers Stopped | Port `8080` inactive; `PROCESSLIST` showed zero other writers on `acadlytic` | PASS |
| Flyway Baseline | `V14` (`14` successful migrations) | PASS |
| Rollback Revision Available | Git commit `2266441` (`building phase 05 manual testing`) + V14 backup | PASS |
| Pre-Migration Data Consistency | Matches backup baseline (`1` OU, `52` Central Courses, `0` Central Curricula/Subjects, `10` Colleges, `12` Users, `16` Registrations, `1` Course, `1` Curriculum) | PASS |

---

## 2. Backup SHA-256 Verification

- **Backup Path:** `C:\Users\91846\Documents\dumps\Dump20261210 (1).sql`
- **Expected Size / SHA-256:** `185032` bytes / `B81F51C57A75AFAE9AFDBD38F952B389D3248A7CA697FB7E9D0585214DA60BDB`
- **Observed SHA-256 (`certutil -hashfile`):** `b81f51c57a75afae9afdbd38f952b389d3248a7ca697fb7e9d0585214da60bdb`
- **Verification Status:** **PASS** (exact match)

---

## 3. Exact Authorized Database Identity

- **JDBC Metadata URL:** `jdbc:mysql://localhost:3306/acadlytic?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true`
- **Database Name (`DATABASE()`):** `acadlytic`
- **MySQL Version (`VERSION()`):** `8.4.0`
- **MySQL Server UUID (`@@server_uuid`):** `73861d76-f045-11ef-8a7a-00ff9913c941`

---

## 4. Pre-Migration Baseline (`acadlytic` at V14)

- **Tables:** `28`
- **Flyway History:** `14` successful migrations (`MAX(version) = 14`)
- **Triggers (`SHOW TRIGGERS`):** `trg_cdr_prevent_update` (`UPDATE` on `college_document_reviews`), `trg_cdr_prevent_delete` (`DELETE` on `college_document_reviews`)
- **Central Catalog:** `universities = 1` (`OU`), `central_courses = 52` (`UG = 29`, `PG = 23`, IDs `1..52`, all `OU-*` prefixed, all `ACTIVE`), `central_subjects = 0`, `central_curricula = 0`
- **College & Operational Data:** `colleges = 10`, `users = 12`, `college_registrations = 16`, `courses = 1` (`id=1`, `college_id=10`, `NISM-TEST-2026-01`, `bca`, `UG`, `6`, `ACTIVE`, `central_course_id=null`, `v0`), `curricula = 1` (`id=1`, `college_id=10`, `course_id=1`, `v1`, `2026`, `NISM-TEST-2026-01`, `bca`, `UG`, `6`, `DRAFT`, `source_central_curriculum_id=null`, `v1`)

---

## 5. Actual Flyway V15 Execution Evidence

Executed using process-scoped authorization (`FLYWAY_TARGET=15`, `ACADLYTIC_V15_CUTOVER_AUTHORIZED=true`, `ACADLYTIC_V15_AUTHORIZED_JDBC_URL=jdbc:mysql://localhost:3306/acadlytic`, `ACADLYTIC_V15_AUTHORIZED_SCHEMA=acadlytic`, `SPRING_MAIN_WEB_APPLICATION_TYPE=none`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`):

- `DbValidate`: `Successfully validated 15 migrations (execution time 00:00.053s)`
- `DbMigrate`: `Current version of schema 'acadlytic': 14`
- `V15GlobalAcademicCatalogPreflightCallback`: `V15 Global Academic Catalog preflight validation passed for schema 'acadlytic'.`
- `DbMigrate`: `Migrating schema 'acadlytic' to version "15 - global academic catalog and flexible college crud"`
- `DbMigrate`: `Successfully applied 1 migration to schema 'acadlytic', now at version v15 (execution time 00:01.469s)`
- Hibernate Schema Validation: `Initialized JPA EntityManagerFactory for persistence unit 'default'` — **PASS** (`Started AcadlyticApplication in 16.172 seconds`)

---

## 6. Post-Migration Data-Preservation Matrix

| Invariant | Observed Post-V15 Result | Status |
|---|---|---|
| Flyway History | `15` successful migrations; `V14` and `V15` both `success=true` | PASS |
| Total Tables | `29` (`university_central_courses` added) | PASS |
| Document-Review Triggers | `trg_cdr_prevent_update`, `trg_cdr_prevent_delete` both present | PASS |
| Universities / Central Courses / Associations | `universities=1`, `central_courses=52`, `university_central_courses=52` (`JOINED_PAIRS=52`, `MISMATCHES=0`) | PASS |
| Central Subjects / Central Curricula | `0` / `0` | PASS |
| Lifecycle Statuses | All `52` `central_courses` and `52` `university_central_courses` remain `ACTIVE` | PASS |
| Colleges / Users / Registrations | `10` / `12` / `16` | PASS |
| College Course (`id=1`) | `1\|10\|NISM-TEST-2026-01\|bca\|UG\|6\|ACTIVE\|null\|null\|v0` (unchanged) | PASS |
| College Curriculum (`id=1`) | `1\|10\|1\|1\|2026\|NISM-TEST-2026-01\|bca\|UG\|6\|DRAFT\|null\|v1` (unchanged) | PASS |
| FK Orphans | `orphan_ucc=0`, `orphan_courses=0` | PASS |
| Hibernate Schema Validation | `validate` passed on startup | PASS |

---

## 7. Exact Course Identity and Source-Code Comparison (`52/52` Exact Match)

All 52 `central_courses` rows retained their exact pre-migration `id` (`1..52`), `degree_type` (`29 UG`, `23 PG`), and `ACTIVE` status, with `central_courses.university_id = NULL`, canonical global `central_courses.code`, and exact original `OU-*` `source_course_code` in `university_central_courses`:

`1: BSC-MPCS / OU-BSC-MPCS`, `2: BSC-BZC / OU-BSC-BZC`, `3: BCOM-GEN / OU-BCOM-GEN`, `4: BCOM-CA / OU-BCOM-CA`, `5: BCOM-BA / OU-BCOM-BA`, `6: BCA-REG / OU-BCA-REG`, `7: MCA-REG / OU-MCA-REG`, `8: MBA-DAY / OU-MBA-DAY`, `9: LLB-3Y / OU-LLB-3Y`, `10: BALLB-5Y / OU-BALLB-5Y`, `11: BCOMLLB-5Y / OU-BCOMLLB-5Y`, `12: BBALLB-5Y / OU-BBALLB-5Y`, `13: BA-HEP / OU-BA-HEP`, `14: BA-EPP / OU-BA-EPP`, `15: BSC-MPC / OU-BSC-MPC`, `16: BSC-MSCS / OU-BSC-MSCS`, `17: BSC-BBC / OU-BSC-BBC`, `18: BCOM-HONS / OU-BCOM-HONS`, `19: BBA-REG / OU-BBA-REG`, `20: BBA-BA / OU-BBA-BA`, `21: BBA-RET / OU-BBA-RET`, `22: MA-ENG / OU-MA-ENG`, `23: MA-ECO / OU-MA-ECO`, `24: MA-HIS / OU-MA-HIS`, `25: MA-POL / OU-MA-POL`, `26: MSC-CS / OU-MSC-CS`, `27: MSC-DS / OU-MSC-DS`, `28: MSC-MATH / OU-MSC-MATH`, `29: MSC-PHY / OU-MSC-PHY`, `30: MSC-CHEM / OU-MSC-CHEM`, `31: MCOM-REG / OU-MCOM-REG`, `32: BE-CSE / OU-BE-CSE`, `33: BE-ECE / OU-BE-ECE`, `34: BE-EEE / OU-BE-EEE`, `35: BE-MECH / OU-BE-MECH`, `36: BE-CIVIL / OU-BE-CIVIL`, `37: BED-REG / OU-BED-REG`, `38: BPHARM-REG / OU-BPHARM-REG`, `39: BHMCT-REG / OU-BHMCT-REG`, `40: MSW-REG / OU-MSW-REG`, `41: MA-TEL / OU-MA-TEL`, `42: MA-PSY / OU-MA-PSY`, `43: MSC-BOT / OU-MSC-BOT`, `44: MSC-ZOO / OU-MSC-ZOO`, `45: MSC-MIC / OU-MSC-MIC`, `46: MSC-ELE / OU-MSC-ELE`, `47: BE-IT / OU-BE-IT`, `48: LLM-REG / OU-LLM-REG`, `49: MED-REG / OU-MED-REG`, `50: BPED-REG / OU-BPED-REG`, `51: MPED-REG / OU-MPED-REG`, `52: MPHARM-REG / OU-MPHARM-REG`.

---

## 8. Runtime Flyway Target Transition

- Updated `backend/src/main/resources/application.yml`: `spring.flyway.target: ${FLYWAY_TARGET:15}`.
- Retained `app.flyway.v15.cutover-authorized: ${ACADLYTIC_V15_CUTOVER_AUTHORIZED:false}` (fail-closed default preserved).

---

## 9. Temporary Authorization Cleanup

- Stopped temporary authorized migration process (`task-5619`) after V15 migration and validation completed.
- Started normal runtime backend (`mvn -f backend/pom.xml spring-boot:run`) in a clean environment with **no** `FLYWAY_TARGET`, **no** `ACADLYTIC_V15_CUTOVER_AUTHORIZED=true`, and **no** temporary JDBC/schema overrides.

---

## 10. Application Startup and Health Verification

- **Flyway Status on Normal Startup:** `Current version of schema 'acadlytic': 15` → `Schema 'acadlytic' is up to date. No migration necessary.`
- **Hibernate Validation:** `Initialized JPA EntityManagerFactory for persistence unit 'default'` — **PASS**
- **Application Startup:** `Tomcat started on port 8080 (http) with context path '/'` (`Started AcadlyticApplication in 19.143 seconds`)
- **Health Endpoint (`GET http://localhost:8080/actuator/health`):** `HTTP/1.1 200` `{"status":"UP"}`

---

## 11. Failures, Discrepancies, or Remaining Limitations

- **None** for database cutover or application startup.
- Manual UI and business workflow acceptance remains pending project-owner execution.

---

## 12. Final Cutover Execution Verdict

**CUTOVER_SUCCEEDED** — `localhost:3306/acadlytic` is cleanly migrated to **V15** with 100% data and invariant preservation, runtime baseline updated to `FLYWAY_TARGET:15`, and the backend application is running and healthy (`{"status":"UP"}`) on port `8080`.
