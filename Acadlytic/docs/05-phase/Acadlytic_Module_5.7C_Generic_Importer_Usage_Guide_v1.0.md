# Acadlytic — Module 5.7C: Generic Importer Usage Guide v1.0

**Date:** 2026-12-09  

## 1. CLI Syntax

- **Dry-Run (Default, Zero DB Writes):**
  ```bash
  java -jar acadlytic.jar \
    --acadlytic.importer.enabled=true \
    --acadlytic.importer.dataset-path=datasets/osmania-university \
    --acadlytic.importer.target-db=acadlytic \
    --acadlytic.importer.mode=DRY_RUN
  ```
- **Authorized Execution:**
  ```bash
  java -jar acadlytic.jar \
    --acadlytic.importer.enabled=true \
    --acadlytic.importer.dataset-path=datasets/osmania-university \
    --acadlytic.importer.target-db=acadlytic \
    --acadlytic.importer.mode=EXECUTE \
    --acadlytic.importer.shared-db=true \
    --acadlytic.importer.auth-token=<OWNER_AUTH_TOKEN> \
    --acadlytic.importer.backup-ref=<BACKUP_ID>
  ```

## 2. Safeguards

- `DRY_RUN` performs zero database writes.
- `EXECUTE` requires `auth-token` (and `backup-ref` when `shared-db=true`).
- Newly imported Curricula always start as `DRAFT` + `UNVERIFIED`.
- Normal `AcadlyticApplication` startup never triggers `AcademicDatasetImportCliRunner`.
