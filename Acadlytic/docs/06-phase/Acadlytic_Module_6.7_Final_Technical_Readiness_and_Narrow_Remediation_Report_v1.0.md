# Acadlytic Module 6.7 — Final Technical Readiness and Narrow Remediation

13 December 2026 · HEAD `c7fa8ad` on `main` · original approved checkpoint `aafd274`

**FINAL TECHNICAL READINESS BLOCKED — CORRECTION REQUIRED**

The historical import fix passed its focused integration test, and BD-06-32 resolves the Student ID documentation discrepancy. Restricted local acceptance is blocked by existing wildcard listeners on ports 8080 and 5173, unverified backend startup settings and source identity, and HTTP 500 from live OpenAPI. One probing request created an anonymous JDBC session row. The sampled College data and historical import records stayed identical.

| ID | Status | Evidence |
| --- | --- | --- |
| FTR-01 | Resolved | Owner approved BD-06-32. Existing generator and historical reports preserved. |
| FTR-02 | Passed | Row-level fresh-preview guidance, existing error and rollback semantics verified in isolation. |
| FTR-03 | Restricted disposition | Production audit remediation remains mandatory. Wildcard listeners violate the local safeguards. |
| FTR-04 | Backend safety blocked | Application scheduler has a switch. Explicit Spring Session JDBC cleanup has its own scheduler. Existing runtime settings were unverified. |
| FTR-05 | Blocked | No agent-controlled backend startup against the persistent schema. A separate wildcard listener responded on 8080. |
| FTR-06 | Partial | Agent-started loopback Vite served current source and PDF worker. A separate wildcard listener was also present. |
| FTR-07 | Partial | Direct/proxied health passed. OpenAPI 500, no authenticated live contract evidence. |
| FTR-08 | Partial | Operational sample matched. One anonymous session row was added by the Section probe. |
| FTR-09 | Unresolved | Section probe was unauthenticated. Browser listener origin remains evidence-gated. |
| FTR-10 | Prepared | Same 19 NOT_RUN cases with readiness, contract and recovery guidance updates. |

## Narrow change and verification

- `backend/src/main/java/com/acadlytic/modules/students/service/StudentImportRowExecutor.java:319` retains `COURSE_OR_BATCH_MISSING` and tells the owner to upload the source file and create a fresh preview. This is an error-message change only.
- `backend/src/test/java/com/acadlytic/modules/students/BulkStudentImportIntegrationTest.java:663` asserts the existing classification, the new guidance, absent created Student/enrollment IDs, unchanged historical VALID status and unchanged stored payload. The same scenario verifies valid automatic allocation and rejection of changed placement, roll capacity and duplicate Hall Ticket.
- Focused Maven selector `-Dtest=BulkStudentImportIntegrationTest#historicalStagedRowsRevalidateCapacityPlacementHallTicketAndPayload` passed 1/1 on isolated MySQL Testcontainers. Compilation succeeded. The accepted consolidated baseline remains 35 backend and 125 frontend tests, 160 distinct total, plus TypeScript and production build. No broader suite or build was repeated.

BD-06-32 approves the pre-existing collision suffix `-C<courseId>Y<academicYearId>`, with a further numeric tie-break when required. The sequence key remains College, Course and admission Academic Year. Existing IDs are immutable. Drafts receive a final ID on finalization. Additional enrollments reuse it. Hall Ticket remains a separate user-supplied identifier. The Module 6.3 report's older course-only example is retained as history.

## Startup safety and runtime evidence

HEAD remained `c7fa8ad`; the index was empty. Existing unstaged tests, reports, and sibling-project files were preserved. Approved dev source defaults to MySQL `localhost:3306/acadlytic`, Hibernate `validate` and Flyway enabled. Read-only inspection independently confirmed MySQL 8.4.0, schema `acadlytic`, V17 and 44 base tables. The datasource and startup arguments of the already-running backend could not be attested from the health response.

For a controlled backend launch, Flyway and SQL initialization must be disabled, Hibernate must stay at `validate`, bootstrap must remain off, and `app.scheduling.enabled=false` must prevent the application outbox and College cleanup schedulers. The catalog importer is an explicit CLI. JDBC session schema initialization is already `never`. Separately, `SessionConfig.java` explicitly enables JDBC sessions. The installed Spring Session JDBC 3.3.2 reads the cleanup cron from the annotation. Its repository creates its own scheduler and can issue a database DELETE even when Acadlytic scheduling is off. I did not find an existing supported runtime override for that explicit cleanup setting. No controlled Maven startup against the persistent schema was attempted. The smallest proposed follow-up is an explicitly approved, configurable session-cleanup disable for readiness, or an isolated acceptance database with authorized session activity. A loopback bind is required in either case.

The actual frontend launch used its existing installed dependencies and this process-local proxy target:

```powershell
$env:VITE_PROXY_TARGET = 'http://127.0.0.1:8080'
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

Vite reported ready. Socket inspection observed the agent-started listener on `127.0.0.1:5173` (PID 13536), and separate wildcard listeners on `0.0.0.0:5173` (PID 18668) and `0.0.0.0:8080` (PID 13412). The independent listeners were untouched. The loopback frontend was responding at inspection; persistence beyond the session is unverified. The document preview module and same-origin PDF.js worker returned 200; the worker was served as JavaScript, 1,271,915 bytes. The live root and transformed Student adapter, registration and import modules returned 200 and contained the revised response contract, Senior Entry and candidate revision markers. This is dev source evidence and worker availability, while browser rendering and focus remain unexecuted.

Direct and proxied `GET /api/v1/health` returned 200, dev and database CONNECTED. `GET /v3/api-docs` returned 500 `INTERNAL_ERROR` with the generic support message. The existing listener's build identity, effective Flyway flag and JDBC target remain unverified. Source review confirms the Academic Year envelope, the Student registration/allocation, import metadata/preview/confirm, promotion and lifecycle bare DTO routes, and binary document retrieval. Live OpenAPI did not independently verify those registrations or shapes. The new historical-row message is verified in source, compilation and the isolated test; the listening backend has not been proven to serve it.

## Data preservation and remaining DBRs

Read-only snapshots confirmed the same active approved College and OU reconciliation, Published Curriculum 2, three Academic Years and their states, Batch `MSC26-M67` at 60, Sections A/B at 20 and their mentor ranges, three profiles, two ACTIVE and one ADMITTED enrollment, zero Drafts, two active Semester 1 placements, A rolls 1/2 and B roll 3, active PNG metadata, and all five staged job counts and hashes. Jobs 4 and 5 remain PREVIEWED at 0/15 and 7/8 valid/invalid with zero successful rows. V17 and 44 base tables matched.

The snapshot before the Section request had zero JDBC sessions. After `GET /api/v1/college/batches/1/sections` returned 401 `AUTH_UNAUTHENTICATED` (“Authentication is required”), the response issued a session cookie and the snapshot showed one nonexpired row. The likely cause is the unauthenticated request being saved through Spring Security's request cache and JDBC session repository. No authenticated session was created. Further live probes stopped. No session data or tokens are recorded here, and no record was restored or deleted by the agent.

DBR-06-09 remains unresolved. The 401 is an authentication response and provides no evidence about the historical GET conflict. No correlation ID or matching authenticated backend event was available. I01 retains the owner reproduction. The separate duplicate Hall Ticket POST conflict remains expected validation. DBR-06-16 retains I02 and requires normal versus Guest or extensions-disabled comparison with a redacted stack and source URL. Its source remains unknown.

## Security disposition

Reuse the owner-accepted audit, 16 affected entries with 3 critical, 3 high, 9 moderate and 1 low. Production-only has 2 high and 1 moderate. All affected versions existed at `aafd274`; SweetAlert2 and PDF.js did not introduce them. DV-06-11 remains mandatory before deployment for React Router, Zod and development-tool/transitive paths including Vitest, Vite, esbuild, tinypool and cross-spawn. React Router applies to client-side route matching; controlled local routes and inputs limit the authorized acceptance exposure. Zod remains a production concern when validating untrusted oversized collections. No advisory reviewed independently blocks a genuinely loopback-only, trusted-input acceptance run. The observed wildcard listeners fail that condition. [React Router advisory](https://github.com/advisories/GHSA-x8j4-g9rr-8j87) · [Zod advisory](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5)

Use trusted synthetic inputs and dependencies, with frontend, backend and tooling bound only to loopback. Existing PDF checks and cleanup remain in effect. Actual PDF/image rendering and keyboard focus are owner cases. No dependency changes, new audit, upgrade, exploit demonstration or deployment approval. DV-06-05 aggregate profiling, ACE-REF-01 and DV-06-10 remain deferred.

## Owner acceptance package and start instructions

| Earlier coverage | Consolidated cases |
| --- | --- |
| A01–A03 and C04 academic structure | A01/C01 inspect the published pin and operational protection. Earlier editing of an unused curriculum remains historical because current v1 is in use. |
| B01–B05 Academic Years | B01–B02 cover boundary, overlap, leap day, legacy, current and closure. |
| C01–C04 Batch, Section and Mentor | C01/C02 and G02 cover pin, capacity, mentors and owned-roll exhaustion. |
| D01–D05 admissions | D01–D04 and the G02 Semester 4 branch cover final registration, Draft, additional enrollment and Senior Entry. |
| E01–E04 imports | E01–E03 cover files, canonical/custom mapping, dates, stale previews, history, explicit execution, report and replay. Existing isolated tests cover recovery and resume. |
| F01–F04 Student Profile | F01/F02 and D03 cover directory, Hall Ticket, documents and electives. Pending-elective resolution remains supported by accepted focused verification. |
| G01–G08 lifecycle | G01/G02, D04 and H01 cover promotion, transfer, historical placement, status, capacity and representative role boundaries. Legacy second-Batch closure remains historical supplemental evidence. |
| Corrections and evidence-gated findings | H01 verifies shared feedback and routing. I01/I02 preserve the Section GET and listener comparisons. |

[Guide v2.0](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Acceptance_Guide_v2.0.md) · [Dataset v2.0](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Test_Data_v2.0.md) · [Tracker v2.0](manual-acceptance/Acadlytic_Module_6.7_Consolidated_Manual_Execution_Tracker_v2.0.md)

1. Arrange an authorized shutdown or rebind of the independent wildcard listeners. Resolve the session-cleanup safeguard before launching the current backend with dev profile, approved datasource, port 8080, and loopback address. Confirm Flyway, SQL initialization, bootstrap and background writers are disabled and Hibernate validates only. Leave both server ports inaccessible off-host.
2. Confirm backend source identity and obtain successful `/api/v1/health` and `/v3/api-docs` directly and health through the frontend proxy. Verify relevant schemas and only use authenticated read-only requests with an authorized owner session. Recheck the operational snapshot before approving acceptance writes.
3. Open `http://127.0.0.1:5173` and begin A01 in the v2.0 guide as the existing College Owner for AVCAS-TEST-001. Keep case results NOT_RUN until actually executed. Before later staging/writes, reconfirm the synthetic Hall Tickets, roll ownership and Section capacity. Use the fixture reconciliation in the dataset, since historic counts do not establish the outcomes of new previews. Keep jobs 4 and 5 as evidence. Perform the actual PDF/image, focus and error-evidence cases in the browser manually.
