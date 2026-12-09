# Acadlytic — Module 5.7C Direct Source Remediation & Verification Report v1.3

**Date:** 2026-12-09  
**Baseline:** User-uploaded complete backend.zip, v1.2 importer source.  
**Status:** PATCH PREPARED; PRODUCTION JAVA COMPILATION PASS; STANDALONE CHECKS PASS; LOCAL MAVEN/TESTCONTAINERS VERIFICATION PENDING. NOT APPROVED.

## Repository inspection

The uploaded backend contains the actual V14 migration, academic entity/repository/service implementations, startup configuration, tests and an existing packaged Spring Boot JAR. V14 uniquely identifies Curricula by `(central_course_id, version_number)`, Subjects by `(university_id, official_code, context_key)`, and assignments by Semester/Subject and Semester/effective code. The actual scheduling switch is `app.scheduling.enabled`, not the v1.2 YAML's `spring.task.scheduling.enabled`. The shared base MySQL integration test also supports an explicitly selected local-MySQL fallback; the new importer test uses its own dedicated Testcontainers instance without that fallback.

## Corrected scope

| Finding | Source-level correction | Runtime status |
|---|---|---|
| CF-57C-01 authorization | Default-deny runtime policy; CLI denies all EXECUTE before connecting; test-only policy binds actual running container UUID/endpoint and issued immutable bundle/authorization identity | CLI denial process executed PASS; authorized MySQL write path pending |
| CF-57C-02 graph comparison | Version number, parent persisted fields including syllabus source, all Semesters, all Groups and rules, assignments including effective inputs, context and group membership; existing lifecycle untouched | Local MySQL tests pending |
| CF-57C-03 concurrency | Separate connection owns named lock before transaction/planning; TransactionTemplate completes before release; fresh conflict planning | Local MySQL tests pending |
| CF-57C-04 academic validation | V14 range/precision, effective-code and membership checks, parent duration/status and official name checks, existing dependency resolution, provenance and release shape, reused elective validator | Standalone structural checks PASS; DB-dependent checks pending |
| CF-57C-05 integrity | Strict closed release directory; checksum reconciliation, immutable single-read snapshots, strict UTF-8/JSON, no path alias or symlink, cross-file consistency | Standalone checks PASS |
| CF-57C-06 target verification | Actual MySQL 8.x metadata, server UUID, mapped endpoint vs internal port, exact successful V1–V14 history; pinned CLI target and test trust binding | Local MySQL tests pending |
| CF-57C-07 CLI/report | Dedicated non-Boot context outside normal scan, read-only data source and transaction, explicit main exit, structured record-level reports, actual operations only after confirmed commit | Unauthorized CLI process PASS; actual DB dry-run subprocess pending |

## Verification actually performed in sandbox

- All **304 production Java source files** compiled with Java 21 (`javac --release 21 -encoding UTF-8`), using the actual runtime dependency JARs extracted from the uploaded backend's packaged JAR. This is not a Maven build or a JUnit test compilation.
- Test-only `SyntheticDatasetFixtures.java` compiled against those production classes and dependencies.
- **27/27 standalone Java checks** executed successfully against the corrected reader/validator and fixture. Logs and the standalone harness are included under verification/5.7C-v1.3/.
- A separate Java process invoked the corrected main with `--acadlytic.importer.enabled=true --acadlytic.importer.mode=EXECUTE`: exit code 1; JSON report DENIED/NOT_EXECUTED, before any database connection.
- Maven, JUnit/Testcontainers runtime dependencies and Docker/MySQL are unavailable in this sandbox. The five JUnit unit methods and five MySQL integration methods have been authored but not compiled/run with Maven here. Do not reuse the earlier v1.2 Surefire PASS as evidence for this patch.

## Focused local verification traceability

| Required scenario | Test method (prepared, not yet executed locally) |
|---|---|
| Reader/integrity, strict parsing, symlink, duplicate and invalid payload | canonicalSnapshotAndIntegrityChecks; strictJsonCrossFileIdentityAndUnsafePathChecks; rejectsIntermediateSymlinkWhenFilesystemSupportsIt |
| Readiness, provenance, invalid references, precision, elective feasibility | rejectsUnreadyReleasesAndUnresolvedDependencies; validatesExactV14CreditsMarksAssignmentsAndElectives |
| Complete graph, true authorization rejection, idempotency, published/adopted preservation, child conflict | trustedAuthorizationFullGraphIdempotencyAndPublishedAdoptedPreservation |
| Actual CLI dry-run, no mutations, default startup isolation, wrong target/exit codes | realCliDryRunAndNormalStartupHaveNoDatabaseMutations |
| University-only/directory-only/subject catalog/Curriculum incremental, version 2, scoped multi-University, collation, stale dry-run | incrementalReleasesMultiUniversityIsolationAndStaleDryRun |
| Actual MySQL late persistence failure and rollback | actualPartialWritesRollbackOnInjectedPersistenceFailure |
| Independent concurrent import calls, lock release and revalidation | concurrentImportsSerializeAcrossTransactionCompletion |

Local command:

```powershell
mvn -f backend/pom.xml clean test "-Dtest=GenericAcademicDatasetImporterTest,GenericAcademicDatasetImporterIT"
```

## Limitations and owner decisions still required

1. Runtime execution is deliberately fail-closed, including schemas called `acadlytic_test`. A real production trust provider, externally certified release fingerprint, verified backup evidence and an exclusive maintenance window must be designed/provisioned and separately authorized before actual shared import. There is no real-data execution path in this patch. Do not describe this as a fully operational shared-database importer.
2. V14 does not persist the complete external provenance registry or per-record sourceRefs. Persisted graph equality includes the stored primary syllabus source; full external provenance equality requires retained release evidence. No V15 migration has been introduced.
3. Dry-run is not academic certification. The corrected draft canonical contract is stricter than v1.2: explicit releaseVersion, sourceRefs for University/Subject, sources registry even for University-only, and dedicated payload-only release root. Existing OU research/candidate files are unchanged and not automatically compatible. Real dataset population remains separate.
4. Database collation queries, actual standalone JPA context, JDBC read-only behavior, concurrency and rollback require real MySQL verification. The named lock coordinates importer executions, not independent HTTP administration. No assurance of shared administrative concurrency is claimed.
5. The symlink test may be skipped if the local Windows filesystem denies link creation; the sandbox standalone symlink check passed. Trusted local staging must not be concurrently manipulated; the reader does not claim OS-level race-proof filesystem sandboxing.

## Exact backend file changes

- MODIFY: `backend/src/main/java/com/acadlytic/AcadlyticApplication.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/importer/AcademicDatasetImportCliRunner.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/importer/CanonicalDatasetModels.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/importer/DatasetContractReader.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/importer/DatasetContractValidator.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java`
- ADD: `backend/src/main/java/com/acadlytic/modules/academic/importer/ImportExecutionPolicy.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralCourseRepository.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRepository.java`
- MODIFY: `backend/src/main/java/com/acadlytic/modules/academic/repository/UniversityRepository.java`
- ADD: `backend/src/main/java/com/acadlyticcli/ImporterReadOnlyConfiguration.java`
- MODIFY: `backend/src/main/resources/application-importer.yml`
- MODIFY: `backend/src/test/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporterIT.java`
- MODIFY: `backend/src/test/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporterTest.java`
- ADD: `backend/src/test/java/com/acadlytic/modules/academic/importer/SyntheticDatasetFixtures.java`

## Non-mutation

Diff against the supplied ZIP confirms no existing migration or pom.xml change. No backend files are deleted. Only the listed source/config/test files are included in the patch; original target/ binaries, storage, unrelated configuration and credentials are excluded. No user database was contacted, no real University data imported, and no canonical/research dataset, Master Context, ADR or roadmap modified. The patch is not final approval. Apply to a backup/working copy, execute focused tests, and review the actual results before proceeding.
