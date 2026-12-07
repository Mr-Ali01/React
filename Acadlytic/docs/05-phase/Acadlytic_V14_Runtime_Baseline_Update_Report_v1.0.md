# Acadlytic — V14 Permanent Runtime Baseline Update Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-06  
**Approved Baseline:** `docs/05-phase/Acadlytic_V14_Controlled_Cutover_Execution_Report_v1.0.md` (7/7 PASS)  
**Final Status:** `V14 PERMANENT RUNTIME BASELINE UPDATE COMPLETE — READY FOR OWNER REVIEW`

---

## 1. Exact Configuration Diff

Modified only `backend/src/main/resources/application.yml` (`spring.flyway.target` default changed from `13` to `14`):

```diff
--- a/Acadlytic/backend/src/main/resources/application.yml
+++ b/Acadlytic/backend/src/main/resources/application.yml
@@ -10,7 +10,7 @@ spring:
   profiles:
     active: ${SPRING_PROFILES_ACTIVE:dev}
   flyway:
-    target: ${FLYWAY_TARGET:13}
+    target: ${FLYWAY_TARGET:14}
```

*(Note: `git diff` on `application.yml` also reflects the previously implemented Module 5.5 `app.flyway.v14.*` defaults; the sole change in this task is `${FLYWAY_TARGET:13}` -> `${FLYWAY_TARGET:14}`.)*

### Migration Authorization Safety Confirmation
- `app.flyway.v14.cutover-authorized`: `${ACADLYTIC_V14_CUTOVER_AUTHORIZED:false}` (disabled by default)
- `app.flyway.v14.authorized-jdbc-url`: `${ACADLYTIC_V14_AUTHORIZED_JDBC_URL:}` (blank by default)
- `app.flyway.v14.authorized-schema`: `${ACADLYTIC_V14_AUTHORIZED_SCHEMA:}` (blank by default)
- Hibernate `spring.jpa.hibernate.ddl-auto`: `validate` (preserved)
- `V1`–`V14` migration files: unchanged; verified V13 backup preserved.

---

## 2. Shared V14 Database Baseline (Pre-Startup)

Verified read-only on `127.0.0.1:3306/acadlytic` with no `FLYWAY_TARGET` or `ACADLYTIC_V14_*` overrides in the environment:
- **Current Flyway Version:** `14`
- **Successful Migrations:** `14` (`0` failed)
- **Applied V14 Checksum:** `2079933386`
- **Database Tables:** `28`

---

## 3. Normal Startup Verification (`mvn spring-boot:run`)

- **Command:** `mvn.cmd -f backend/pom.xml spring-boot:run -o` (normal `dev` profile, port `8080`, zero temporary migration overrides)
- **Flyway & Hibernate Evidence:**
  - `Successfully validated 14 migrations (execution time 00:00.066s)`
  - `Current version of schema acadlytic: 14`
  - `Schema acadlytic is up to date. No migration necessary.`
  - `Initialized JPA EntityManagerFactory for persistence unit 'default'` (`ddl-auto=validate` passed)
  - `Tomcat started on port 8080 (http) with context path '/'`
  - `Started AcadlyticApplication in 22.082 seconds`
- **Health Endpoints:**
  - `GET http://localhost:8080/actuator/health` -> `{"status":"UP"}`
  - `GET http://localhost:8080/api/v1/health` -> `{"success":true,"message":"Platform is operational","data":{"environment":"dev","database":"CONNECTED","application":"Acadlytic Academic Intelligence Platform","version":"0.0.1-SNAPSHOT","status":"UP",...}}`
- **Post-Startup Central Table Check:** All 8 new central academic tables (`universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`, `academic_deviation_authorizations`) remain at `0` rows.
- Verification backend process cleanly terminated after collecting evidence.

---

## 4. Warnings, Blockers & Authorization Boundary Compliance

- **Warnings:** Non-blocking Flyway 10 advisory notice (`MySQL 8.4 is newer than this version of Flyway`) and `spring.jpa.open-in-view` default warning; zero blockers.
- **Authorization Boundaries:** No additional migrations, no academic dataset seeding, no University/affiliation mutations, no frontend work, no Master Context/ADR/roadmap/tasks updates, no Stage B resumption, no Phase 05 closure, and no Module 5.6 work performed.
