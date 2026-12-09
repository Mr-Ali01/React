# Acadlytic — Module 5.7C: Canonical Dataset Contract v1.1

**Date:** 2026-12-09  
**Schema Version:** `1.0.0`  

- **Required/Optional Files:** `manifest.json` (SHA-256 checksums), `university.json`, `courses.json`, `subjects.json`, `sources.json`, `curricula/<courseCode>/<schemeVersion>.json`.
- **Strict Parsing & Path Safety:** Rejects duplicate JSON keys, unknown properties, absolute paths, `..`, and symlink escapes.
- **Eligibility:** Rejects `RESEARCH_ONLY`, `UNVERIFIED`, `PROPOSED`, and `synthetic: true` on shared databases.
- **V14 Constraints:** `CentralCurriculumSubject.passingMarks` nullable; `DRAFT` + `UNVERIFIED` initial lifecycle.
