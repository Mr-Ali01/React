# Acadlytic — Generic Importer Usage Guide v1.3

**Pending local verification. Do not execute against the shared database during remediation.**

## Local focused verification

From `C:\React\Acadlytic`, with Docker Desktop running:

```powershell
mvn -f backend/pom.xml clean test "-Dtest=GenericAcademicDatasetImporterTest,GenericAcademicDatasetImporterIT"
```

The test class creates its own MySQL 8.0.36 container, uses established V13/V14 cutover configuration, and never falls back to local MySQL. Five unit test methods and five integration methods are supplied. The symlink test may explicitly skip on Windows when the OS denies symlink creation; report that skip rather than calling it PASS. The integration test includes actual child JVM CLI dry-run/denial, checksums of all base tables, trusted synthetic execution, graph comparison, adoption preservation, incremental releases, collation collision, stale planning, concurrent import and a disposable-DB-only rollback trigger. The trigger is created/dropped solely inside the test; it is not a Flyway migration or a runtime schema change.

## Runtime CLI contract (read-only, future authorized dry-run only)

The explicit `--acadlytic.importer.enabled=true` flag routes the main class to a separate, manually configured Spring/JPA context, not the normal application. It does not load Boot profiles, web/security controllers, Flyway, session initialization, seeders or scheduled workers. The CLI context is outside `com.acadlytic` component scanning and is closed before the process returns its status. Normal startup remains separate. The legacy `--spring.profiles.active=importer` argument is optional with the explicit CLI flag, not a security control.

The operator must separately establish the target identity using a read-only administrative inspection (`SELECT DATABASE(), @@hostname, @@port, @@server_uuid, VERSION()`), and use an account with only SELECT access to the intended schema. The CLI also sets its JDBC pool read-only and the planning transaction read-only. Its plain JDBC URL and expected endpoint must match; no query parameters or embedded credentials are accepted. Local loopback may use MySQL public-key retrieval; remote connections require verified TLS. Connection secrets are environment variables, never CLI arguments or report fields.

Example shape, for an independently approved **dry-run** only (do not run this against shared Acadlytic now):

```powershell
# Values must be the separately verified intended endpoint and read-only account.
$env:ACADLYTIC_IMPORT_JDBC_URL = 'jdbc:mysql://localhost:<mapped-port>/<schema>'
$env:ACADLYTIC_IMPORT_DB_USER = '<read-only-user>'
# Set ACADLYTIC_IMPORT_DB_PASSWORD securely in your environment; do not paste it into reports.
java -jar backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar `
  --acadlytic.importer.enabled=true `
  --acadlytic.importer.mode=DRY_RUN `
  --acadlytic.importer.dataset-path='<dedicated-release-directory>' `
  --acadlytic.importer.target-schema='<schema>' `
  --acadlytic.importer.target-endpoint='jdbc:mysql://localhost:<mapped-port>/<schema>' `
  --acadlytic.importer.target-server-uuid='<independently-verified-server-uuid>'
```

The report includes actual server UUID, schema, endpoint, internal MySQL port, hostname and version, with successful V1–V14 history required. The endpoint port and internal port are not conflated. A matching migration history is not a checksum attestation of every existing database object. The CLI rejects EXECUTE before connecting to a database; there is no runtime authorization flag or token workaround. Normal application service invocation has a deny-by-default execution policy. Only the test source-set supplies a policy that independently identifies a live disposable container and recognizes issued synthetic authorizations.

## Report semantics

`operationsByEntity` and `plannedOperations` are planning results. `actualOperations` is empty for dry-run, validation/authorization failure, conflict, or rolled-back execution. Test-only successful execution reports COMMITTED after transaction completion and lists actual CREATE/SKIP operations. A lost/uncertain commit is not represented as success. The named lock is held on a dedicated connection until the transaction returns or rolls back; lock release/connection warnings are explicit. Administrative writes outside the importer are not covered by this named lock. Before any future shared execution, require an independently trusted production authorization/backup mechanism, certified dataset fingerprint, exclusive maintenance window, and separate owner review.
