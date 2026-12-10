# Acadlytic — V16 Final Source Preservation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Git HEAD:** `2266441109458f512f3c950369429d41b99e9a4c` (`building phase 05 manual testing`)  

---

## 1. Git Status & Approved V16 Implementation Inventory

- Git HEAD (`2266441`) predates both the V15 Global Academic Catalog Refinement and the V16 Independent Subject Customization & Global Catalog Contribution implementations.
- The complete approved V16 implementation currently resides in the working tree across:
  - **Backend (`backend/src`, `backend/pom.xml`):**
    - Migrations: `V1`–`V16` (`V15__global_academic_catalog_and_flexible_college_crud.sql`, `V16__independent_subject_customization_and_global_requests.sql`)
    - Preflight callbacks: `V15GlobalAcademicCatalogPreflightCallback.java`, `V16SubjectCustomizationPreflightCallback.java`
    - Entities, DTOs, repositories, services, controllers, and tests for global catalog, independent college CRUD, assignment-level customization (`assignment_name`, `effective_name`), inline creation/replacement, and global subject contribution requests.
    - Configuration: `backend/src/main/resources/application.yml` (`spring.flyway.target: ${FLYWAY_TARGET:16}`, `app.flyway.v16.cutover-authorized: ${ACADLYTIC_V16_CUTOVER_AUTHORIZED:false}`).
  - **Frontend (`frontend/src`, build & lockfiles):**
    - `frontend/src/` (global catalog pages, College Curriculum Builder, `CurriculumSubjectAssignmentModal.tsx`, `CentralSubjectRequestsPage.tsx`, `Sidebar.tsx` pending count badge, routes, services, hooks, schemas, types, tests)
    - Build & lockfiles: `package.json`, `package-lock.json`, `index.html`, `tsconfig.json`, `tsconfig.node.json`, `vite.config.ts`, `vitest.config.ts`, `tailwind.config.js`, `postcss.config.js`, `.eslintrc.cjs`.
  - **Phase 05 Documentation (`docs/05-phase/`):** Implementation, correction, preparation, and execution reports.

---

## 2. Verified Source Preservation Archive

The earlier partial archive (`acadlytic_v16_source_snapshot_20261210.zip`, `1345197` bytes) omitted `frontend/package-lock.json` and frontend config files. A complete verified archive was created outside the repository:

- **Archive Path:** `C:\Users\91846\Documents\dumps\acadlytic_v16_source_snapshot_20261210.zip` *(superseded by)* **`C:\Users\91846\Documents\dumps\acadlytic_v16_complete_source_snapshot_20261210.zip`**
- **Included Paths:** `backend/src`, `backend/pom.xml`, `frontend/src`, `frontend/package.json`, `frontend/package-lock.json`, `frontend/index.html`, `frontend/tsconfig.json`, `frontend/tsconfig.node.json`, `frontend/vite.config.ts`, `frontend/vitest.config.ts`, `frontend/tailwind.config.js`, `frontend/postcss.config.js`, `frontend/.eslintrc.cjs`, `docs/05-phase`
- **File Size:** `1771652` bytes
- **SHA-256:** `9da5c35bb2e89821386541a006c61fe20112d0081da2e1ad0ed9cbc7073f07a8`

---

## 3. V15-Compatible Rollback Source Availability & Limitation

- **Git History:** `2266441` (`building phase 05 manual testing`) and earlier commits (`f671274`, `cd8825b`, `3ad3b10`, `070febb`) are **pre-V15** (V14 baseline). No V15 commit exists in Git history.
- **Previous Backups (`C:\Users\91846\Documents\dumps\`):** Only SQL database dumps (`Dump20261209.sql`, `Dump20261210.sql`, `Dump20261210 (1).sql`, `acadlytic_manual_verify_pre_v15.sql`, `acadlytic_manual_verify_pre_v16.sql`, `acadlytic_pre_v16.sql`) exist; `V15-Cutover` is empty. No standalone V15 source archive exists.
- **Explicit Rollback Limitation:** An exact standalone V15-compatible source snapshot is **unavailable** in Git history or prior backups, and deleting V16-specific files alone cannot reliably reconstruct V15 because shared files (`CurriculumSubject.java`, `AcademicCurriculumConfigService.java`, `AcademicCurriculumService.java`, `AcademicSubjectService.java`, `AcademicMapper.java`, `CentralSubjectRepository.java`, `CurriculumSubjectAssignmentModal.tsx`, `CurriculumBuilderPage.tsx`, etc.) were directly modified for V16. Any emergency V15 rollback would require restoring `acadlytic_pre_v16.sql` into a clean schema **and** reverting V16 edits from the shared source files (or restoring from IDE local history if available on the host).

---

## 4. Proposed Git Commit Scope & Message (NOT Executed)

**Do NOT commit or push without explicit owner authorization.**

### Proposed Scope (Include)
- `backend/src/` (all modified & untracked Phase 05 V15/V16 Java sources, resources, `V15` & `V16` migrations, and tests)
- `backend/pom.xml`
- `frontend/src/` (all modified & untracked Phase 05 V15/V16 components, pages, hooks, services, schemas, types, tests)
- `frontend/package.json`, `frontend/package-lock.json`, and frontend config files if modified
- `docs/05-phase/` (approved Phase 05 plans, implementation, correction, cutover, and verification reports)

### Excluded Paths (Never Stage)
- `.env`, any secrets/credentials
- `backend/target/`, `backend/storage/`, `frontend/dist/`, `frontend/node_modules/`
- Database dumps (`C:\Users\91846\Documents\dumps\`, `*.sql`)
- Logs, scratch scripts, and sibling workspace folders (`../bg-color/`, `../resultPoint/`, etc.)

### Proposed Commit Message
```text
feat(phase-05): implement global academic catalog (V15), independent subject customization & contribution requests (V16)
```
