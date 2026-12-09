# Acadlytic — Module 5.7C: Generic Importer Usage Guide v1.1

**Date:** 2026-12-09  

- **Isolated Profile:** `--spring.profiles.active=importer` (`application-importer.yml` sets `spring.main.web-application-type: none`, `spring.flyway.enabled: false`, `spring.task.scheduling.enabled: false`).
- **Dry-Run (Default):** Zero database writes.
- **Execution:** Requires `--acadlytic.importer.mode=EXECUTE`, `--acadlytic.importer.auth-token=<TOKEN>`, and `--acadlytic.importer.backup-ref=<BACKUP_ID>` for shared DB.
