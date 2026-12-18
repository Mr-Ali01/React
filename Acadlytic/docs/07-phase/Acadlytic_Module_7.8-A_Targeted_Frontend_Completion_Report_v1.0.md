# Acadlytic — Module 7.8-A Targeted Frontend Functional Completion Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Verdict:** **MODULE 7.8-A COMPLETE — MODULE 7.7 READY FOR FULL OWNER APPROVAL**

---

## 1. `FG-77-01`–`FG-77-07` Completion Matrix

| ID | Gap | Implemented Behavior | Status |
|---|---|---|---|
| `FG-77-01` | Regulations | Owner-gated creation form (`authorityId`, `code`, `revision`, `name`, `evidence`) wired to `POST /regulations` in `ExaminationContextsPage.tsx`. | **PASS** |
| `FG-77-02` | Authority scopes | Owner-gated creation form (`regulationId`, `courseId`, optional `curriculumId`/`batchId`/`academicYearId`, `validFrom`, `validTo`, `evidence`) wired to `POST /authority-scopes` in `ExaminationContextsPage.tsx`. | **PASS** |
| `FG-77-03` | Issuer-scoped external identifiers | Owner-gated creation form preserving leading-zero strings (`originalValue`, `namespace`, `authorityId`, `enrollmentId`, optional `examContextId`, `historicalAlias`, `validFrom`, `evidence`) wired to `POST /external-identifiers`. | **PASS** |
| `FG-77-04` | Directional Subject equivalences | Owner-gated creation form (`authorityScopeId`, `sourceAssignmentId`, `targetAssignmentId`, `validFrom`, `evidence`) wired to `POST /subject-equivalences`. | **PASS** |
| `FG-77-05` | Publication releases & declared coverage | Owner-gated creation form under selected sitting (`releaseCode`, `publishedOn`, `coverageKind`, `previousReleaseId`, JSON `declaredCoverage`, `evidence`) wired to `POST /exam-contexts/{id}/releases`. | **PASS** |
| `FG-77-06` | Mapping profile versioning | `MappingProfilesPage.tsx` wired with `GET /mapping-profiles/{id}` (`useMappingProfileDetail`), version inspection, header path & worksheet/header-row editor, `POST /mapping-profiles/{id}/versions` (`createMappingProfileVersion`), and immutable prior-version preservation. | **PASS** |
| `FG-77-07` | Course display preferences | `PolicyAssignmentsPage.tsx` wired with `PATCH /display-preferences/{id}` modal supporting metric selection (`SGPA`, `CGPA`, `PERCENTAGE`, `TOTAL_MARKS`, `WAM`), precision (`0`–`10`), override removal, and `Restore Inherited Display` (`preferences: []`) clearly separated from policy activation. | **PASS** |

---

## 2. Actual API Endpoints & Integrated UI Operations
- `POST /api/v1/college/results/regulations` (`ExaminationContextsPage`)
- `POST /api/v1/college/results/authority-scopes` (`ExaminationContextsPage`)
- `POST /api/v1/college/results/external-identifiers` (`ExaminationContextsPage`)
- `POST /api/v1/college/results/subject-equivalences` (`ExaminationContextsPage`)
- `POST /api/v1/college/results/exam-contexts/{id}/releases` (`ExaminationContextsPage`)
- `GET /api/v1/college/results/mapping-profiles/{id}` & `POST /api/v1/college/results/mapping-profiles/{id}/versions` (`MappingProfilesPage`)
- `PATCH /api/v1/college/results/display-preferences/{id}` (`PolicyAssignmentsPage`)

---

## 3. Changed Files
- `frontend/src/types/results.ts` — Added `DisplayPreferenceItem`, `ProfileVersionView`, and aligned `MappingProfileSummary` / `MappingProfileDetail`.
- `frontend/src/services/resultService.ts` — Typed `updateDisplayPreferences` with `DisplayPreferenceItem[]` matching `ResultGovernanceDtos.DisplayCommand`.
- `frontend/src/hooks/useResults.ts` — Added `useMappingProfileDetail(profileId)`.
- `frontend/src/pages/college/results/ExaminationContextsPage.tsx` — Implemented `FG-77-01`–`05` Owner-gated creation forms and read-only Admin notice.
- `frontend/src/pages/college/results/MappingProfilesPage.tsx` — Implemented `FG-77-06` profile detail & versioning workflow.
- `frontend/src/pages/college/results/PolicyAssignmentsPage.tsx` — Implemented `FG-77-07` Course Display Preferences modal.
- `frontend/src/test/results-setup-governance.test.tsx` — Added `FG-77-01`–`05` and `FG-77-07` tests.
- `frontend/src/test/results-staging-workflows.test.tsx` — Added `FG-77-06` test.

---

## 4. Permission & Data-Integrity Safeguards
- **Owner/Admin boundary:** Academic reference creation (`FG-77-01`–`05`) and material policy activations remain gated to `COLLEGE_OWNER` in UI (`isOwner`), while `COLLEGE_ADMIN` retains read-only reference inspection; backend authorization remains authoritative.
- **Leading-zero & JSON validation:** External identifier values pass as raw strings without numeric coercion; publication release `declaredCoverage` validates JSON before dispatch.
- **Optimistic concurrency & version preservation:** `createMappingProfileVersion` and `updateDisplayPreferences` pass `expectedVersion` and handle `409` stale version conflicts without silent overwrites; prior mapping profile versions remain immutable.
- **Display-only separation:** `PATCH /display-preferences/{id}` cannot activate a policy, alter calculation rules, or trigger recalculation (verified by assertion `expect(resultService.activatePolicyImpact).not.toHaveBeenCalled()`).

---

## 5. Exact Focused Test Commands & Outcomes
Executed in `C:\React\Acadlytic\frontend` after final edits:
- `npx tsc -b` → **PASS** (exit code `0`)
- `npx vitest run src/test/results-setup-governance.test.tsx src/test/results-staging-workflows.test.tsx` → **PASS** (`2 passed (2)`, `11 passed (11)`, duration `14.91s`)
- `npm run build` (`tsc && vite build`) → **PASS** (`✓ 2516 modules transformed`, `✓ built in 10.10s`)
- Consolidated browser acceptance / full-project suite: **NOT_EXECUTED** (deferred to Module 7.8-B per authorization boundary).

---

## 6. Remaining Limitations & Approval Readiness
- Live end-to-end browser verification against a running Spring Boot + disposable MySQL 8.4.0 V22 backend remains for **Module 7.8-B**.
- Preserved guardrails: persistent DB remains **V17**, V1–V22 unchanged, no V23, no Master Context edit, no Git commit/push, `0/6` university export verification, SPPU conversion blocker, `DV-06-05`, `DV-06-11`, and `IG-07-01`–`10`.
- All seven functional gaps (`FG-77-01`–`07`) are complete and verified: **Module 7.7 is ready for full Owner approval**.
