# Acadlytic Module 6.7 — Final Technical Readiness and Narrow Remediation v1.1

13 December 2026 · Runtime readiness closure · Working tree at `c7fa8ad`

**FINAL TECHNICAL READINESS PASSED — READY FOR RESTRICTED LOCAL OWNER MANUAL ACCEPTANCE**

The backend and frontend were verified on loopback, with direct and proxied health checks returning 200 and the existing operational snapshot preserved. The configured OpenAPI endpoint works. This closes the runtime blockers from v1.0. Owner browser acceptance and production security remediation remain separate.

| Check | Observed result |
| --- | --- |
| Initial ports | 8080 was free. Port 5173 held PID 13536, the loopback Vite instance started during v1.0. It served this working tree and was reused. No wildcard or unrelated listener was observed on either port. |
| Backend | Started Maven offline from `backend` with `mvn.cmd -o spring-boot:run`, profile `dev`, and the verified local datasource. Tomcat and Hikari started successfully. The latest compiled row executor contains the fresh-preview guidance marker. |
| Bindings at verification | Java PID 21476 on `127.0.0.1:8080`. Vite PID 13536 on `127.0.0.1:5173`. Both were responding at handoff. |
| Database and startup safeguards | `127.0.0.1:3306/acadlytic`, MySQL 8.4.0, Flyway history V17, 44 base tables. Runtime overrides disabled Flyway, SQL initialization, JDBC schema initialization, Super Admin bootstrap and application scheduling. Hibernate stayed at `validate`. The owner-authorized JDBC session lifecycle remained enabled. |
| Live HTTP | `/api/v1/health` returned 200 directly and through Vite's `/api` proxy, with `dev`, database `CONNECTED` and status `UP`. The Vite root, Student adapter, registration page and Bulk Import page returned 200 and exposed current implementation markers. The local PDF worker returned 200 as JavaScript (1,271,915 bytes). Actual rendering and focus remain owner tests. |
| OpenAPI | `/api-docs` returned 200 and OpenAPI 3.0.1. It describes wrapped Academic Year and Section responses, bare Student registration/import/lifecycle/promotion responses, and the document download route. These are live schema observations. The accepted integration tests remain the evidence for authenticated response bodies and actual mutation statuses. |
| Persistent data | Pre/post read-only query output matched exactly, including schema version/table count, College affiliation, curriculum, years, Batch, Sections, mentor ranges, three Students, enrollments, Semester placements, roll ownership, document metadata, and import job counts and hashes. The JDBC session count also matched. |

## Why the conventional OpenAPI path returned 500

`GET /v3/api-docs` reproduced HTTP 500. The backend logged `NoResourceFoundException: No static resource v3/api-docs.` The application explicitly configures Springdoc at `/api-docs` in `backend/src/main/resources/application.yml:37`. The generic exception handler converts the unmapped resource request into a 500. Use the configured path for readiness. If the incorrect 500 warrants a separate correction, handle `NoResourceFoundException` as HTTP 404 in `GlobalExceptionHandler.java` and test an unmapped resource. No fallback route or exception handling change was applied. The configured endpoint's successful response clears the OpenAPI readiness blocker.

## Acceptance handoff

- Use `http://127.0.0.1:5173` and begin A01 as the existing College Owner, following the [v2.0 guide](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Acceptance_Guide_v2.0.md), [dataset](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Test_Data_v2.0.md), and [tracker](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Execution_Tracker_v2.0.md). All 19 cases remain NOT_RUN. Recheck candidate Hall Tickets and roll ownership before writing. Keep historical jobs 4 and 5 as evidence.
- DBR-06-09 and DBR-06-16 remain evidence-gated in I01 and I02. This closure made no authenticated Section request and generated no browser evidence.
- Keep both services and tooling loopback-only and use trusted fixtures. DV-06-11 remains mandatory before deployment. DV-06-05 aggregate profiling, ACE-REF-01 and DV-06-10 remain deferred.
- Accepted evidence reused without repeating tests or builds: backend 35/35, frontend 125/125, historical import guidance 1/1, TypeScript and production build passed. The v1.0 report is preserved as historical evidence and contains the earlier narrow remediation and BD-06-32 details.
