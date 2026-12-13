# Acadlytic Module 6.7 — Consolidated Technical Verification Report v1.0

13 December 2026 · Original approved checkpoint `aafd274` · Observed HEAD `c7fa8ad`

**CONSOLIDATED TECHNICAL VERIFICATION PARTIAL — ADDITIONAL EVIDENCE REQUIRED**

The acceptance package is prepared. No backend or frontend was listening on the expected ports, so served code, the live API and the browser viewer remain unverified. Two owner decisions remain material to readiness. The Module 6.3 report shows a course-only collision suffix while the original approved checkpoint already implements a course-and-year suffix. The npm registry also reports affected production Router and Zod versions. Production code was preserved during this verification.

## CTV status

| ID | Area | Status and evidence |
| --- | --- | --- |
| CTV-01 | Git | Reconciled to main at `c7fa8ad`, with index and pre-existing changes inspected. |
| CTV-02 | Task 01–06 source compliance | Reviewed with targeted test evidence below. Historical payload guidance and exact Student ID suffix still need review. |
| CTV-03 | Legacy Draft roll ownership | Added isolated persisted legacy reservation, rollback and race scenario. |
| CTV-04 | Historical import staging | Added authoritative revalidation scenario. Existing affected suite covers occupied explicit roll and expired job. Rows with obsolete payloads require clearer fresh-preview guidance. |
| CTV-05 | Mixed-roll resume | Added interrupted-job scenario on actual import execution and resume infrastructure. |
| CTV-06 | Student ID | Current generation is verified by its existing suites. Exact published suffix discrepancy remains for owner review. |
| CTV-07 | Security and resource limits | Registry audit complete. Dependency disposition, aggregate resource measurements and browser evidence remain open. |
| CTV-08 | Backend | Consolidated affected suites, results below. |
| CTV-09 | Frontend | Consolidated affected suites, results below. |
| CTV-10 | Build/static | TypeScript and Vite build passed. PDF worker emitted. |
| CTV-11 | DB/runtime | Database baseline matched. HTTP runtime not listening, so live identity and API compatibility are unverified. |
| CTV-12 | Manual acceptance | v2.0 guide, data and tracker prepared. All new cases remain NOT_RUN. |

## Consolidated test and build results

| Final invocation | Executed | Passed | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: | ---: |
| Backend, six affected suites on isolated MySQL 8.0.36 with Flyway V17 | 35 | 35 | 0 | 0 | 0 |
| Frontend, 14 affected Vitest files | 125 | 125 | 0 | 0 | 0 |

Backend totals by suite were Academic Year 12, Batch/Section/Mentor 3, Student Identity/Profile/Document 3, Enrollment/Subject Allocation 4, Bulk Import 11, and Promotion/Lifecycle 2. The new CTV-03–05 cases are within Bulk Import's 11. The frontend files covered the Student adapter, feedback and navigation, Academic Years, Batch/Section/Mentor, College Account/Profile, Super Admin Profile, central and college Academic Structure, registration, directory/profile, document preview, import and promotion/lifecycle. This is **160 distinct executed tests within the final suite boundary**. Original Task 01–06 totals and reruns are historical executions and are excluded from the unique total.

The initial backend run found a stale detached Section fixture version during the second update. The test now reloads the Section before changing status, leaving the authoritative revalidation assertions intact. Frontend diagnostics found the adopted-template fixture supplied mismatched official and snapshot codes while expecting the unchanged template badge. The fixture now represents an unchanged adoption, with the original badge and editability assertions intact. The PDF test now waits for the rendered page state before checking the draw mock. No production fixes were made.

TypeScript passed and Vite emitted `pdf.worker.min-CIqJB0yW.mjs` (1,271.92 kB). The production build warned about chunks over 500 kB, including the application and PDF JavaScript bundles. The backend compiled with an existing deprecation note in an academic test. The working-tree whitespace check passed. A checkpoint-wide check against `aafd274` reported existing Markdown hard line breaks and PDF cross-reference line padding in committed historical files; their bytes were preserved.

## Git checkpoint and scope

The inspection began with `main` at `c7fa8ad`, equal to the locally recorded `origin/main` (0 ahead, 0 behind). Its immediate parent is `aafd274`. The index was empty. The committed delta covers 102 Acadlytic files. It includes the Student API/UI, shared modal feedback and navigation, academic-year rules, Section roll logic, secure document preview, and interrupted Task 06 mapping and candidate work. The Task 01–05 reports and tests are committed there. The Task 06 preview HTTP 201 test correction, v1 guide and manifest addendum, and Task 06 report were already unstaged or untracked at intake. Commit presence establishes provenance only; approval comes from the owner's instructions.

The commit also contains a Central Catalog importer change, DBR-06-04 adoption test, substantive plus formatting changes in the College V6 migration test, and the manual-acceptance and academic research archives. These are outside this verification's affected suites. The Git root contains two pre-existing untracked sibling `resultPoint` files, including one under generated `target/classes`. No applied migration or application runtime config change was observed in the reviewed delta. No tracked frontend dist artifact was introduced. All material was preserved. This verification adds only isolated scenarios, test-fixture adjustments and v2.0/report documents.

## Task 01–06 compliance

| Task | Source and cross-workflow evidence |
| --- | --- |
| 01 | `frontend/src/services/studentService.ts` validates bare DTOs and collections, separately reads wrapped data, and uses Blob responses for downloads. Contract errors preserve reconciliation behavior. `hooks/useStudents.ts` holds College-scoped keys and affected Student/Batch/import invalidations. |
| 02 | `hooks/useFormFeedback.ts`, `lib/formNotifications.ts` and `components/ui/Modal.tsx` distinguish confirmed writes from uncertain feedback. Representative forms keep values, lock duplicate submissions and close on acknowledgement. Sidebar/navigation and page breadcrumbs distinguish sibling Student routes and Profile. |
| 03 | `AcademicYearService.java` uses `LocalDate.plusYears(1)` for create and changed dates. `AcademicYearsPage.tsx` handles date-only limits and leap-day fallback while allowing otherwise eligible unchanged legacy dates. Existing overlap and Closed-year rules are covered by the affected suites. |
| 04 | `SectionRollAllocator.java` filters by tenant/Section, checks all owners, and allocates the first valid gap. Admission and transfer hold the College/Section lock protocol. V17 unique `uq_se_section_roll(section_id,section_roll_number)` remains the database backstop. Admission, import and transfer contention, terminal ownership, and capacity protection are covered in the affected suites. |
| 05 | `StudentRegistrationPage.tsx` coordinates one form with explicit modes, persists first and navigates after acknowledgement. `StudentProfilePage.tsx` and `StudentDocumentPreviewModal.tsx` cover persisted document access. Enrollment integration tests exercise Semester 3 mandatory/elective snapshots and no earlier history. |
| 06 | `BulkStudentImportPage.tsx` separates candidate revision and job history and locks confirmation. `CollegeStudentImportController.java:126` validates strict mapping JSON. `StudentImportSpreadsheetHelper.java:430` resolves canonical and explicit headers without overwriting, and shares strict date diagnostics with execution. Original byte fixtures remain preserved. |

### Additional isolated evidence

- Legacy Draft fixture seeds an actual persisted roll and confirms a different enrollment skips it. Authorized resave clears the reservation. A separate legacy reservation is preserved when allocation fails after the finalization flow; the Draft, version, roll and unset Student code are checked. The same Draft is finalized concurrently, one attempt wins, the identities are unchanged, and it takes its own excluded roll 1 while roll 2 remains owned.
- Historical fixtures preserve staged VALID status and row order. A duplicate Hall Ticket, lower Section capacity, inactivated placement and incomplete stored payload are checked during authoritative execution. A blank roll uses live occupancy. Existing tests also cover an intervening explicit conflict and expiry with payload scrubbing. In `StudentImportRowExecutor.java:319`, a stale valid row with absent Course/Batch keys produces `COURSE_OR_BATCH_MISSING` and no write. The error names missing fields but offers no re-preview instruction. Proposed narrow correction is to append fresh-preview guidance for unusable historical payloads, preserving stored validation states and error classification.
- Mixed resume starts with one successfully committed explicit row. An intervening registration takes roll 2. A pending explicit row reserves 3 before an earlier worksheet automatic row gets 4. The pending explicit roll-2 conflict creates no Student or placement. The completed row keeps its old enrollment and roll, original worksheet order remains, and repeat resume/row execution is rejected or fenced.
- Student code is College-scoped with immutable sequence key `college_id/course_id/admission_academic_year_id`, a sanitized Course and Academic Year start year prefix, and a zero-padded sequence. Drafts have no code until finalized; additional enrollments retain the existing identity. Hall Ticket is separate, supplied by the owner and preserves leading zeros. The approved plan references batch year/code and the 6.3 implementation report specifies `-C<courseId>`. The byte-visible generator at both `aafd274` and HEAD uses `-C<courseId>Y<academicYearId>` with a further numeric tie-break. Task 03 changed the assertion to match this pre-existing source. It did not change generation or establish approval for the precise suffix. Confirm the documented format or approve the existing format explicitly before treating the discrepancy as closed. No renumbering is proposed.

## Dependency security and resource safeguards

The manifest and lockfile root match, and installed SweetAlert2 11.26.26 and PDF.js 6.5.438 match the lock. The live `npm audit` returned 16 affected package entries (3 critical, 3 high, 9 moderate and 1 low). The production-only audit returned three (2 high, 1 moderate). All 16 affected package versions already appear at `aafd274`, before SweetAlert2 or PDF.js was added. This establishes dependency attribution, while advisories may have been published later.

| Classification | Affected package paths and owner disposition |
| --- | --- |
| Deferred pending remediation decision · production | Direct `react-router-dom@6.30.6 → react-router@6.30.6`. GHSA-wrjc-x8rr-h8h6 concerns untrusted navigation targets; Student destinations use internal paths and IDs. GHSA-337j-9hxr-rhxg needs SSR hydration and GHSA-7m2v-44vx-v55w concerns loader/action redirects. Current Vite SPA uses `createBrowserRouter` and client rendering; no affected SSR/loader path was established. GHSA-x8j4-g9rr-8j87 includes browser route matching, so development-only mitigation does not cover it. Audit proposes Router DOM 7.18.7, a major upgrade requiring routing and client-path regression before deployment sign-off. [Router advisory index](https://github.com/remix-run/react-router/security/advisories) |
| Non-blocking for isolated acceptance with mitigation · production review remains | Direct `zod@3.25.76`, GHSA-mrhx-c7xc-m3w5. The affected Student adapters parse authenticated backend data and bounded import rows. Other consumers still need exposure review. Keep tests on controlled inputs. Audit proposes Zod 4.6.7; compatibility with existing schemas and field errors must be verified. [Zod advisory](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5) |
| Non-blocking with restricted local tooling | Direct `vitest → @vitest/mocker, tinypool, vite-node, vite`; direct `vite → esbuild`; direct `eslint → file-entry-cache → flat-cache → rimraf → glob`; dev transitive `cross-spawn` and `minimatch`. Critical package entries are Vitest, tinypool and cross-spawn. Relevant advisories include GHSA-5xrq-8626-4rwp, GHSA-82fw-gwwq-j7x9, GHSA-qxg6-89mg-rqv8, GHSA-5gmw-xhrv-c9v3, GHSA-85c8-ppgw-ccpr, GHSA-ghv9-86vm-4v8m, GHSA-m6qr-m48x-3xhh and GHSA-w3gc-668g-rf8f. Run CLI tests locally, keep tooling endpoints loopback-only and accept only trusted project commands during acceptance. Audit offers constrained transitive updates for cross-spawn/minimatch and major upgrades for Vitest, Vite and ESLint. Validate exact resolved versions and toolchain compatibility before approval. [Vitest UI advisory](https://github.com/advisories/GHSA-5xrq-8626-4rwp) |
| Non-blocking with existing PDF controls · browser evidence pending | Same-origin built worker, authenticated Blob retrieval, MIME/signature/10 MiB checks, display canvas capped at 1600 pixels on its longest side, image pixel limit and resource cleanup on close/switch. Annotation rendering is disabled, XFA and WASM are off, the interactive viewer/scripting layer is unused, and there is no external preview provider. PDF.js 6.5.438 is above the affected published ranges for GHSA-wgrm-67xf-hhpq and GHSA-hq66-cqwq-w95j. Invalid/encrypted failures use authorized Download fallback. Worker parsing can still consume CPU/memory on complex content, and a runtime CSP and real browser render were not observed. [PDF.js advisories](https://github.com/mozilla/pdf.js/security/advisories) |
| Deferred aggregate profiling · DV-06-05 | The existing importer enforces 5 MiB and 2,000 data rows. XLSX guards include 1% minimum inflate ratio, 5 MiB per entry/text bounds and 100 archive files. Malformed workbook failures are caught. CSV reads all rows from a size-bounded file before enforcing the data-row cap and export sanitizes formula-leading cells. The row cap does not bound total ZIP expansion, workbook materialization, all concurrent preview memory, or retention growth. Existing resolved per-entry guards stand. Aggregate stress and quota analysis remain deferred. |

No dependency changes, exploit execution or resource exhaustion probes were performed. Do not expose the development or test server beyond loopback. Production dependency disposition remains separate from the isolated owner acceptance round.

## Runtime and persistent data

MySQL 8.4.0 accepted read-only queries on port 3306. Flyway V17, 44 base tables, active College Owner, active approved College and reconciled OU all matched. Batch `MSC26-M67` stays active with capacity 60, Published Curriculum 2, `M67-OLD` and optional Sections. A and B each have capacity 20 with active mentor ranges 1–20. Three profiles hold two ACTIVE and one ADMITTED enrollments, zero Drafts, two ACTIVE Semester 1 placements, A rolls 1/2 and B roll 3, and one active image document on Profile 3. Current year `2026-2027` and the two other listed years were preserved. Jobs 4/5 retain 0/15 and 7/8 valid/invalid respectively and zero successful rows. No staging or execution occurred on this database.

TCP connections to 8080 and 5173 were refused; no listener for either port was found. Health, live OpenAPI, served code identity, active DB target and browser worker serving could therefore not be established. Once separately authorized, use the existing approved local datasource configuration and confirm MySQL 8.4.0/V17 before starting the applications. From `backend`, start the approved checkout with `mvn.cmd spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dspring-boot.run.arguments=--spring.flyway.enabled=false"` using existing datasource credentials. From `frontend`, run `npm.cmd run dev -- --host 127.0.0.1` using the existing installed dependencies. Verify the application health path and frontend proxy target, rendered worker asset from the build or Vite module, served Student adapters, and version evidence before authorizing mutations in acceptance. Do not run import/migration/seed commands as part of readiness.

## DBR-06-01–16 disposition

| Finding | Consolidated disposition |
| --- | --- |
| 01 | Anniversary rule and feedback technically covered. Owner B01/B02 pending. |
| 02 | Bulk responses covered. E01–E03 pending. |
| 03 | Lifecycle responses covered. G02 pending. |
| 04 | Resolved affiliation confirmed read-only. A01 confirms the UI. |
| 05 | Shared feedback covered through representative routes. Owner H01 pending. |
| 06 | Sidebar and breadcrumbs covered. H01 pending. |
| 07 | Allocation preview covered. D01/D03 pending. |
| 08 | Registration and Draft completion covered. D01/D02 pending. |
| 09 | Duplicate Hall Ticket POST is expected; independent Section GET 409 remains unresolved. No correlated GET in available evidence and no live runtime to retest. Use I01. |
| 10 | Automatic rolls covered, including isolated legacy and mixed execution cases. G02 pending. |
| 11 | Private preview and authorization tests cover supported media. F02 actual rendering pending. |
| 12 | Senior Entry verified in isolation. D03 pending. |
| 13 | Unified registration verified. D01 pending. |
| 14 | Drop/Browse and candidate UI verified. E01/E02 pending. |
| 15 | Required-column failure without mapping is expected. Strict mappings and dates verified. E01 pending. |
| 16 | Listener origin unresolved. No matching application messaging listener or correlated browser trace. I02 compares normal and extensions-disabled profiles without assuming source. |

ACE-REF-01 and DV-06-10 remain deferred. Manual acceptance readiness requires runtime evidence and owner review of the remaining format, historical-guidance and audit dispositions.
