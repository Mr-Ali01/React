# Acadlytic — Stage B.4 signed directory execution safeguards v1.0

## Apply and test only (no execution approval)

Prerequisite: Module 5.7C Direct Remediation v1.3 already installed and approved. Back up the current source or create a Git checkpoint. Extract this ZIP into `C:\React\Acadlytic\` and replace matching files. Do not delete existing backend or datasets. No Flyway migration or database data is modified by extraction.

With Docker Desktop running, execute from the project root:

```powershell
mvn -f backend/pom.xml clean test "-Dtest=GenericAcademicDatasetImporterTest,GenericAcademicDatasetImporterIT,SignedDirectoryExecutionPolicyTest"
```

Expected selection: 5 existing unit tests (one may skip due to Windows symlink permissions), 6 integration tests (5 previous plus 1 new signed execution scenario), 1 new policy unit test comprising 26 offline assertions. Total 12 test methods. The new integration test uses the existing disposable MySQL 8.0.36 Testcontainers instance, not local port 3306. The signed child entrypoint exists in test sources only; it tests the same runner with an isolated trust directory. The suite and actual MySQL execution path have NOT been run here; provide actual Maven output before approval. No other commands or DB credentials are needed at this stage.

## Scope

Five production source files and four test source files. Additional derived directory release `datasets/canonical-releases/osmania-university/04-initial-directory-batch-v1` preserves all 52 approved Course payloads, the identical University payload, 31 exact unique source entries and all parent manifest hashes. Existing three releases remain untouched. The new batch is offline validated but operational execution remains pending. Do not run both the batch and the individual releases during the initial import.

## Trust model and limitations

The actual CLI uses fixed OS path `C:\ProgramData\Acadlytic\import-trust` on Windows or `/etc/acadlytic/import-trust` otherwise. Under it, `authority` holds the operator public key and signed grants; `receipts` holds one-shot attempt/outcome receipts. Administrator-provisioned OS access controls are mandatory: execution principal must not replace authority files or delete prior receipts. Signing private key must be independently held outside the execution tree, not committed or supplied to the runtime. This is a local operator-controlled maintenance tool, not an independent security boundary against an OS administrator or someone with unrestricted database write credentials. The grant and restore-evidence reference attest to a verified backup; the application rehashes the actual file, but does not itself run a restore or prove backup freshness. Stop all other database writers throughout controlled dry-run/execution. Named lock serializes cooperating importer executions, not unrelated application writers. Outcome receipts are local filesystem evidence, not database audit rows or tamper-proof storage. If process crashes after reservation or if commit/outcome is uncertain, reconcile database state and retain receipts; never reuse a grant. No grant or private key is included. Actual execution remains denied until trust provisioning, local integration verification, dry-run review and separate explicit operator authorization.

The two credential sets are `ACADLYTIC_IMPORT_DB_USER` / `ACADLYTIC_IMPORT_DB_PASSWORD` for read-only dry-run and `ACADLYTIC_IMPORT_WRITE_DB_USER` / `ACADLYTIC_IMPORT_WRITE_DB_PASSWORD` for restricted writes. Use SELECT on needed tables/history and INSERT only on `universities` and `central_courses`; no DDL/UPDATE/DELETE for the execution account. The runtime does not enforce DB privilege provisioning or filesystem ACLs automatically; those must be inspected before shared execution. `ACADLYTIC_IMPORT_JDBC_URL` must be the exact plain loopback endpoint. No automatic signing, no remote execution, no synthetic or curriculum-bearing shared writes. Normal application startup remains unchanged.

The signed JSON Grant schema is in `SignedDirectoryExecutionPolicy.Grant`. Sign raw UTF-8 JSON bytes with SHA256withRSA (2048-bit minimum); write base64 signature as `<authorizationRef>.sig`, JSON as `<authorizationRef>.json`, and X.509 public key PEM as `operator-public.pem` under `authority`. The grant is bound to exact target identity including checksum history, raw manifest fingerprint, dataset ID and releaseVersion, SHA-256 of the actual backup, a restore evidence reference, plan fingerprint from the reviewed dry-run, operator, unique ref, expiry <=1 hour and maintenance confirmation. No actual grant should be prepared until tests pass and the actual read-only plan is reviewed.

Current local database and backup were not connected to or modified by preparing this package. Backup itself, any credentials, signing keys and signed authorization grants are excluded from the ZIP.
