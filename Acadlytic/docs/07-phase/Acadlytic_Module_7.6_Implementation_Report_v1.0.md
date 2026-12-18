# Acadlytic Module 7.6 Implementation Report v1.0

**MODULE 7.6 IMPLEMENTATION COMPLETE — PENDING OWNER TECHNICAL REVIEW & APPROVAL**

## 1. Inspected implementation baseline

- **Persistent Flyway target:** `V17` (44 base tables).
- **Isolated V22 baseline:** 76 base tables (`V18`–`V22`), 51/51 cumulative reported Phase 07 tests across Modules 7.1–7.5 (including `OBS-74-01`–`03` and `OBS-75-01`–`03` corrections).
- **Reused services:** `ResultStagingService`, `ResultStagingRepository`, `ResultPolicyRepository`, `PolicyAssignmentService`, `AcademicTenantSupport`, and `SecurityContextService`.

## 2. Changed files and schema disposition

- **Schema disposition:** **No new migration introduced** (`V22` remains the latest migration, 76 base tables). Manual drafts reuse `V21` `result_source` (`source_kind = 'MANUAL'`), `result_candidate`, `result_candidate_revision`, `result_observation`, `result_issue`, and `result_confirmation_receipt`.

| File | Action | Responsibility |
|---|---|---|
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Modified | Added `RESULT_MANUAL_DRAFT_CREATED`, `RESULT_MANUAL_DRAFT_UPDATED`, `RESULT_MANUAL_DRAFT_DISCARDED`, `RESULT_MANUAL_DRAFT_PREVIEWED` |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultStagingRepository.java` | Modified | Added `markCandidateDiscarded(...)`, `findAllocatedSubjectsWithDetails(...)`, and `listManualDrafts(...)` |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultManualEntryDtos.java` | Created | Lookup, dynamic field plan, manual observation entry, draft lifecycle, and resume DTOs |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultManualEntryService.java` | Created | Student/context lookup, dynamic field-plan builder, manual draft lifecycle, normalization, and resume revalidation |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultManualEntryController.java` | Created | Feature-gated (`app.results.manual.enabled=true`) REST endpoints under `/api/v1/college/results` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultManualEntryIntegrationTest.java` | Created | Isolated MySQL 8.4.0 integration suite covering `AC-76-01`–`08` |

## 3. Student and historical academic context resolution

- `ResultManualEntryService.lookupStudentEnrollments(...)` searches non-`DRAFT` `student_enrollments` by immutable `student_code`, leading-zero-preserving `hall_ticket_number`, or `result_external_identifier.normalized_value`, returning `hasHistoricalPlacement` for the selected `examContextId`.
- `buildFieldPlan(...)` checks `batch_id`/`curriculum_id` alignment, `student_semester_enrollments` historical placement (returning `MISSING_SEMESTER_PLACEMENT` for Senior Entry Students without placement), and `PolicyAssignmentService.resolveExam(...)` without ever fabricating Students, enrollments, placements, or allocations.

## 4. Dynamic Subject/component/metric field contracts

- `ManualFieldPlan` generates `SubjectFieldDef`s exclusively from `student_subject_allocations` (`status = 'ALLOCATED'`), preserving `unitType` (`THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR`), `requirementType` (`CORE`, `ELECTIVE`, `NON_CREDIT`), `assignedCredits`, `subjectMaxMarks`, and `subjectPassingMarks`.
- Unselected electives are excluded; Subjects outside a `PARTIAL` release's `SUBJECTS:...` declaration are marked `coveredByRelease = false` with `INAPPLICABLE` field requirements.
- `ComponentFieldDef`s match policy `Configuration.components()` to each Subject's `unitType` and `requirementType`; `AggregateFieldDef`s expose `officialReported` aggregate metrics; `allowedGradeCodes` and `allowedExceptionalStatusCodes` are derived from the resolved policy version.

## 5. Manual source and provenance

- `createDraft(...)` registers a `MANUAL` source (`RetentionClass.MANUAL_DRAFT`, 30-day inactivity expiry) with `evidenceReference` and `actorId` metadata, without fabricating file digests or spreadsheet coordinates.
- Each `ManualObservationEntry` records its `fieldPath` as `sourceCoordinate` in `result_observation`. Operational audit events log only IDs, revisions, and states — never raw marks or Student identifiers.

## 6. Draft lifecycle, revision and retention behavior

- Supports `createDraft` (`POST /manual-drafts`), `listDrafts` (`GET /manual-drafts`), `resumeDraft` (`GET /manual-drafts/{id}`), `updateDraft` (`PATCH /manual-drafts/{id}`), `previewDraft` (`POST /manual-drafts/{id}/previews`), and `discardDraft` (`DELETE /manual-drafts/{id}?expectedVersion=...`).
- Optimistic concurrency (`expectedVersion`) rejects stale draft updates (`409` `RESULT_CANDIDATE_STALE`) without overwriting newer revisions.
- Ordinary reads (`GET /manual-drafts/{id}`, `GET /manual-drafts`) do not extend the 30-day retention expiry. Confirmed candidates cannot be edited or discarded (`409` `RESULT_CANDIDATE_CONFIRMED_IMMUTABLE`).

## 7. Preliminary issues and cross-source duplicate review

- `normalizeEntries(...)` preserves exact `BigDecimal` (`DecimalText`), distinguishes `BLANK`, `ZERO`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE`, `GRADE_ONLY`, `EXPLICIT_OUTCOME`, `UNKNOWN_TOKEN`, and `UNSUPPORTED_DECIMAL_PRECISION` (`PHASE_08_VALIDATION` blocker without silent `0` coercion or truncation).
- Staging via `ResultStagingService.stageCandidate(...)` runs `detectDuplicates(...)` across both `FILE` and `MANUAL` candidates, surfacing `CONFLICTING_OBSERVATIONS` / `PROVISIONAL_DUPLICATE` without overwriting spreadsheet-origin evidence.

## 8. Historical policy binding and stale dependency protection

- `resumeDraft(...)` re-evaluates live `ManualFieldPlan` and compares live `policyBinding` against the draft's stored `policyBinding`, setting `dependencyChanged = true` and emitting `resumeWarnings` while preserving the stored binding and entered values.

## 9. Common staging confirmation integration

- Manual candidates confirm through Module 7.4 `POST /api/v1/college/results/candidates/{id}/confirmations` (`ResultStagingService.confirmCandidate`), preserving `OBS-74-01`–`03` whole-request idempotency, concurrent confirmation fencing, confirmed partition immutability, and unresolved-policy blocking.

## 10. Actual API routes and authorization

Under `/api/v1/college/results` (gated by `app.results.manual.enabled=true`, `COLLEGE_OWNER` / `COLLEGE_ADMIN`, session + CSRF):

- `GET /manual-entry/students?search=&examContextId=&page=&size=`
- `GET /manual-entry/field-plan?enrollmentId=&examContextId=&publicationReleaseId=`
- `GET /manual-drafts?state=&page=&size=`
- `POST /manual-drafts` -> `201 Created` (`ManualDraftResumeView`)
- `GET /manual-drafts/{id}` -> `200 OK` (`ManualDraftResumeView`)
- `PATCH /manual-drafts/{id}` -> `200 OK` (`ManualDraftResumeView`)
- `POST /manual-drafts/{id}/previews` -> `200 OK` (`ManualDraftResumeView`)
- `DELETE /manual-drafts/{id}?expectedVersion=` -> `200 OK` (`CandidateSummary`)

### Request/Response Contract Summary for Module 7.7 Frontend

- `ManualDraftCreateCommand`: `{ enrollmentId?, examContextId?, publicationReleaseId?, sittingCode?, evidenceReference (required), declaredCoverage?, entries: [{ partitionKey?, scope ('SUBJECT'|'COMPONENT'|'AGGREGATE'), curriculumSubjectId?, subjectCode?, componentCode?, metricCode?, fieldPath (required), rawValue?, maxMarks?, assignedCredits?, earnedCredits?, eligibleCredits?, explicitlyOmitted }] }`
- `ManualDraftUpdateCommand`: `{ expectedVersion (required), enrollmentId?, examContextId?, publicationReleaseId?, sittingCode?, evidenceReference?, declaredCoverage?, entries }`
- `ManualDraftPreviewCommand`: `{ expectedVersion (required) }`
- `ManualDraftResumeView`: `{ candidateDetail, fieldPlan, dependencyChanged, resumeWarnings }`

## 11. Approved acceptance criteria verification matrix

| ID | Description | Status | Evidence |
|---|---|---|---|
| AC-76-01 | Multiple enrollments & explicit historical scope | PASS | `ac76_01And02_multipleEnrollmentsHistoricalElectivesAndDynamicFieldPlan` |
| AC-76-02 | Dynamic Student-specific elective & assessment fields | PASS | `ac76_01And02_multipleEnrollmentsHistoricalElectivesAndDynamicFieldPlan` |
| AC-76-03 | Incomplete draft save & resume without extending retention | PASS | `ac76_03And06And08_draftLifecycleResumeStaleEditDiscardAndConfirmedImmutability` |
| AC-76-04 | Grade-only official aggregate & exact decimals | PASS | `ac76_04And07_gradeOnlyAggregateExactDecimalsAndHistoricalBindingPreservation` |
| AC-76-05 | Cross-source duplicate review (FILE vs MANUAL) | PASS | `ac76_05_crossSourceDuplicateBetweenSpreadsheetAndManualAndTenantSecurity` |
| AC-76-06 | Concurrent/stale draft edit rejected without overwrite | PASS | `ac76_03And06And08_draftLifecycleResumeStaleEditDiscardAndConfirmedImmutability` |
| AC-76-07 | Manual confirmation with unresolved policy blocked | PASS | `ac76_04And07_gradeOnlyAggregateExactDecimalsAndHistoricalBindingPreservation` |
| AC-76-08 | Confirmed candidate immutable against draft edit/discard | PASS | `ac76_03And06And08_draftLifecycleResumeStaleEditDiscardAndConfirmedImmutability` |

## 12. Exact focused test commands and observed outcomes

Executed against a disposable isolated MySQL 8.4.0 daemon (`127.0.0.1:33371`, `--datadir=%TEMP%\acadlytic-71-8je4qyl3\data`, stopped after verification):

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultManualEntryIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```
- **Result:** **5/5 passed** (`Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`, 71.66 s, `BUILD SUCCESS`).

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultStagingIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```
- **Result:** **10/10 passed** (`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, 78.16 s, `BUILD SUCCESS`).

Full backend/frontend suites and browser automation: `NOT_EXECUTED` (outside Module 7.6 scope).

## 13. V22 and V17 compatibility evidence

- Both fresh and V17-upgraded schemas at V22 retained **76 base tables**, passed `--spring.jpa.hibernate.ddl-auto=validate`, and preserved `'0007'` Hall Ticket and `PUBLISHED` Curriculum.
- On V17 with `--app.results.manual.enabled=false`, `resultManualEntryController` was not loaded and `/api/v1/college/academic-years` and `/api/v1/college/students` returned `200 OK`.

## 14. IG-07-01–10 compliance

- University-independent design preserved; no calculations, promotions, or backlog writes; persistent Flyway target remains `V17`; Master Context untouched; no unauthorized Git commit/push performed.

## 15. Remaining limitations and Module 7.7 frontend dependency readiness

- Actual university export compatibility remains **0/6**; SPPU conversion blocker, DV-06-05 production/distributed profiling, and DV-06-11 deployment remediation remain unchanged.
- All Phase 07 backend APIs (`7.1`–`7.6`) are implemented, feature-gated, and ready for **Module 7.7 (Result Management Frontend)**.
