# Acadlytic — V17 Controlled Database Cutover & Runtime Baseline Update Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Approved Baseline:** Local Git checkpoint `ba4e891` (current `HEAD`: `f965de4`), MySQL `8.4.0`, Flyway `V16` (`30` tables)  
**Target Achieved:** Flyway `V17`, `44` tables, normal runtime baseline updated to `FLYWAY_TARGET: 17`  

---

## 1. Stage A — Final Preflight

- **Git & Migration Integrity:** Confirmed `HEAD` (`f965de4`) includes `ba4e891` with `0` diffs in `backend/src/main/resources/db/migration` since `ba4e891` (`V1`–`V17` intact).
- **Writers Stopped:** Port `8080` was free and `SHOW PROCESSLIST` on `localhost:3306` showed no active application writers.
- **Original Database Baseline (`localhost:3306/acadlytic`):** `30` tables, `16` successful Flyway migrations, `0` failed migrations.
- **V16 Backup Verified:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v17.sql` (`193,115` bytes) matched SHA-256 `0760f5fce7ca0b3bc6726a4b2275a6e97c2d00afad43b0ae2a1ab83d3d543278`; table counts matched the pre-backup snapshot (`universities=1`, `central_courses=52`, `university_central_courses=52`, `colleges=10`, `users=12`, `courses=1`, `curricula=1`), so no fresh re-dump was required.
- **`acadlytic_manual_verify`:** Preserved untouched.

---

## 2. Stage B — Isolated V17 Rehearsal

- Restored `acadlytic_pre_v17.sql` into disposable MySQL `8.4.0` (`acadlytic_v17_rehearsal` on `localhost:3309`).
- Executed Spring Boot (`SERVER_PORT=18081`, `FLYWAY_TARGET=17`, `ACADLYTIC_V17_CUTOVER_AUTHORIZED=true`, schema-specific JDBC/schema match).
- **Verified Results:**
  - `Started AcadlyticApplication in 23.119 seconds` (Hibernate `ddl-auto: validate` PASS).
  - `GET /api/v1/health` → `200 OK` (`database: CONNECTED`, `status: UP`).
  - `total_tables = 44`, `flyway_ok = 17`, `flyway_failed = 0`.
  - Existing data preserved (`universities=1`, `central_courses=52`, `university_central_courses=52`, `colleges=10`, `users=12`, `courses=1`, `curricula=1`).
- Stopped rehearsal backend and removed disposable container `acadlytic-v17-rehearsal-mysql`.

---

## 3. Stage C — Authorized Original Database Cutover (`localhost:3306/acadlytic`)

- Executed Spring Boot with temporary `FLYWAY_TARGET=17`, `ACADLYTIC_V17_CUTOVER_AUTHORIZED=true`, `ACADLYTIC_V17_AUTHORIZED_JDBC_URL=jdbc:mysql://localhost:3306/acadlytic`, `ACADLYTIC_V17_AUTHORIZED_SCHEMA=acadlytic`.
- **Startup & Migration Evidence:** `Started AcadlyticApplication in 15.587 seconds`; Flyway applied `V17__student_records_and_enrollment_schema.sql` (`17 | student records and enrollment schema | 1`).
- **Pre/Post-Cutover Counts (`acadlytic`):**

| Metric / Table | Pre-Cutover (V16) | Post-Cutover (V17) | Delta |
|---|---:|---:|---:|
| Total tables | 30 | 44 | +14 |
| Flyway successful migrations | 16 | 17 | +1 |
| Flyway failed migrations | 0 | 0 | 0 |
| `universities` | 1 | 1 | 0 |
| `central_courses` | 52 | 52 | 0 |
| `university_central_courses` | 52 | 52 | 0 |
| `central_subjects` | 0 | 0 | 0 |
| `central_curricula` | 0 | 0 | 0 |
| `colleges` | 10 | 10 | 0 |
| `users` | 12 | 12 | 0 |
| `courses` | 1 | 1 | 0 |
| `curricula` | 1 | 1 | 0 |
| `subjects` | 0 | 0 | 0 |
| All 14 new Phase 06 tables (combined rows) | N/A | 0 | 0 |

---

## 4. Stage D — Runtime Baseline Update & Startup Verification

- Updated [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml): `spring.flyway.target` changed from `${FLYWAY_TARGET:16}` to `${FLYWAY_TARGET:17}`; `app.flyway.v17.cutover-authorized` remains `false` by default (`${ACADLYTIC_V17_CUTOVER_AUTHORIZED:false}`).
- Stopped the temporary cutover backend and restarted the backend using **normal runtime configuration** (zero temporary overrides).
- **Normal Runtime Verification:**
  - `Started AcadlyticApplication in 18.708 seconds` (Hibernate `ddl-auto: validate` PASS).
  - `GET http://localhost:8080/api/v1/health` → `HTTP/1.1 200` (`"database":"CONNECTED"`, `"status":"UP"`).
  - `GET http://localhost:8080/api/v1/college/academic-years` → `HTTP/1.1 401` (`"errorCode":"AUTH_UNAUTHENTICATED"`, confirming endpoint and security filter wiring).
  - `flyway_schema_history`: `17` successful migrations, `0` failed, `0` pending.

---

## 5. Final Readiness Verdict

**APPROVED & OPERATIONAL AT V17.**  
The original `acadlytic` database (`localhost:3306/acadlytic`) and normal Spring Boot runtime are now running on **Flyway V17** (`44` tables, Hibernate `validate` passing, V16 data preserved, and fail-closed `cutover-authorized: false` restored). Ready for Module 6.1 manual UI acceptance and subsequent Module 6.2 authorization.
