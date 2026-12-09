# Acadlytic — Module 5.7C: Generic Importer Usage Guide v1.2

**Date:** 2026-12-09  

## 1. CLI Profile & Isolation (`application-importer.yml`)
- Activate `--spring.profiles.active=importer` (`web-application-type: none`, `flyway.enabled: false`, `task.scheduling.enabled: false`).
- `AcademicDatasetImportCliRunner` is gated behind `acadlytic.importer.enabled=true` and exits via `SpringApplication.exit(context, () -> exitCode)` (`0` on valid dry-run/commit, `1` on validation/auth/conflict error).

## 2. Database Target Verification & Authorization (`GenericAcademicDatasetImporter`)
- `verifyActualDatabaseTarget(expectedSchema)` queries `SELECT DATABASE(), @@hostname, @@port, VERSION()` and `flyway_schema_history WHERE version = '14' AND success = 1`.
- `EXECUTE` requires `TrustedExecutionAuthorization` bound to `operatorId`, `authorizationRef`, `expectedDatasetFingerprint`, `expectedTargetSchema`, `ImportMode.EXECUTE`, `expiresAt`, and `disposableTestEnvironment`.
- **Shared Database Safety:** Execution against non-test schemas (`targetIsSharedDb = !schema.equalsIgnoreCase("acadlytic_test")`) is **fail-closed** until independent production authorization & backup verification are provisioned.
- Concurrency protected via MySQL `GET_LOCK('acadlytic_dataset_import', 5)` / `RELEASE_LOCK`.
