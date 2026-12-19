# Acadlytic — Combined Phase 07–09 Owner Manual Acceptance Guide v1.0

**Repository:** `C:\React\Acadlytic`  
**Scope:** Combined Phase 07 (Result Management), Phase 08 (Validation & Correction), Phase 09 (Result Processing & Historical Recalculation), and Authorization / Negative Controls  
**Overall Owner Acceptance Status:** **PENDING (`NOT_EXECUTED` — 0/21 Executed)**  
**Isolated UAT Database:** `127.0.0.1:33371/acadlytic_stage4_uat` (`MySQL 8.4.0`, `V24`, `98` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`)

---

## 1. Morning Restart & Isolated UAT Startup Instructions

Use this procedure to resume Stage 4 UAT cleanly after a machine reboot **without touching persistent `127.0.0.1:3306/acadlytic`**:

1. **Check whether disposable MySQL port `33371` is listening:**
   ```powershell
   netstat -ano | findstr :33371
   ```
2. **Verify MySQL version and temporary datadir (fail closed if wrong):**
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -h 127.0.0.1 -P 33371 -u root -e "SELECT VERSION(), @@port, @@datadir;"
   ```
   Expected: `8.4.0`, `33371`, `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
3. **If `33371` is NOT listening, restart the existing disposable instance WITHOUT reinitializing its datadir (`--initialize` must NOT be run):**
   ```powershell
   Start-Process -FilePath "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe" -ArgumentList "--port=33371","--datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data","--bind-address=127.0.0.1","--skip-grant-tables"
   ```
   *(If `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data` was purged by Windows temp cleanup, reconstruct `acadlytic_stage4_uat` by running step 4's `SharedDatasetStage4PreparationTest`.)*
4. **Verify `acadlytic_stage4_uat` exists (or reseed safely with your runtime password env var):**
   ```powershell
   node C:\React\Acadlytic\testing\shared-dataset\stage4_uat_loader.mjs
   ```
   To reconstruct/reseed if missing (set `STAGE4_UAT_PASSWORD` in your shell first, never commit it):
   ```powershell
   $env:STAGE4_UAT_PASSWORD = "<your-uat-session-password>"
   mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=SharedDatasetStage4PreparationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"
   ```
5. **Start Isolated UAT Backend (Port `8081`, isolated datasource, Phase 07–09 gates enabled, auto-worker disabled unless explicitly testing automatic validation):**
   ```powershell
   mvn -f C:\React\Acadlytic\backend\pom.xml -B spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081 --spring.datasource.url=jdbc:mysql://127.0.0.1:33371/acadlytic_stage4_uat?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true --spring.datasource.username=root --spring.datasource.password= --spring.flyway.target=24 --app.results.references.enabled=true --app.results.policies.enabled=true --app.results.governance.enabled=true --app.results.staging.enabled=true --app.results.validation.enabled=true --app.results.import.enabled=true --app.results.manual.enabled=true --app.results.processing.enabled=true --app.results.records.enabled=true --app.results.validation.auto-worker.enabled=false --app.results.staging.retention-cleanup.enabled=false"
   ```
   - **Validation Worker Note:** By default `auto-worker.enabled=false`. In Phase 08 UAT, use the **Revalidate** action in the UI (which calls the authorized manual revalidation endpoint) or, if testing automatic background polling in isolated UAT only, pass `--app.results.validation.auto-worker.enabled=true` **only** with the `127.0.0.1:33371/acadlytic_stage4_uat` datasource above. Never enable `auto-worker` against `3306/acadlytic`.
6. **Start Isolated UAT Frontend (Port `5174`, pointing exclusively to `http://localhost:8081`):**
   ```powershell
   cd C:\React\Acadlytic\frontend
   $env:VITE_API_BASE_URL = "http://localhost:8081/api/v1"
   npx vite --port 5174
   ```
7. **UAT Browser URL & Safe Login Procedure:**
   - Open `http://localhost:5174` in your browser.
   - Sign in with `uat_owner@syn-aff-01.test` (and the `STAGE4_UAT_PASSWORD` you set in step 4; no plaintext credentials are stored in repository files).
   - Start with Scenario `UAT-07-01`.

---

## 2. Independent Expected Academic Outcomes Reference

- **Weighted Cumulative Example (`UAT-09-05` / `DS-P19`):**
  - Semester 1 (`CS101`, `4.00` credits): Marks `82.00` -> Grade `O` -> Grade Points `10.00` -> Weighted contribution `4.00 × 10.00 = 40.00`.
  - Semester 2 Regular (`CS201`, `2.00` credits): Marks `65.00` -> Grade `B` -> Grade Points `7.00`.
  - Semester 2 Supplementary (`CS201`, `2.00` credits): Marks `75.00` -> Grade `A` -> Grade Points `9.00`.
  - Effective attempt (`BEST_ELIGIBLE`): Supplementary (`9.00`) retained over Regular (`7.00`); weighted contribution `2.00 × 9.00 = 18.00`; Sem 2 `SGPA = 9.00`.
  - Cumulative `CGPA`: `(40.00 + 18.00) / (4.00 + 2.00) = 58 / 6 = 9.6666666667` -> **`9.67`** (`HALF_UP`, scale `2`), **not** unweighted `9.50`.
- **Component Failure & Credit Distinction (`DS-P09`):**
  - Mandatory component fail -> Subject Outcome `FAIL`, `Assigned = 4.00`, `Eligible = 4.00`, `Earned = 0.00`.
- **Exceptional Statuses (`DS-P10`):**
  - `ZERO` (`0`) vs `BLANK` vs `ABSENT` (`AB`) vs `WITHHELD` (`WH`) vs `NOT_APPLICABLE` (`NA`) remain distinct; `NON_CREDIT` (`ENV100`, `0.00` credits) excluded from GPA denominator.

---

## 3. Combined Owner Manual Acceptance Checklist (`NOT_EXECUTED`)

### Phase 07 — Result Management

| Scenario ID & Prerequisite | Exact Navigation Path | Input / Fixture | Step-by-Step Owner Actions | Independently Expected Outcome | Expected UI & Persisted State | Evidence to Capture | Actual Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `UAT-07-01` (Logged in as `uat_owner@syn-aff-01.test`) | `Examination Management -> Result Management -> Policies` | `UAT_CALC` / New Draft Policy | 1. Open Policies.<br>2. Create/clone a draft policy, validate grade bands (`0-100` full coverage) and seal it. | Draft validates only with complete coverage and seals immutably. | Sealed badge shown; edit controls disabled; `result_policy_version.state='SEALED'`. | Screenshot of sealed policy | _Pending_ | `NOT_EXECUTED` |
| `UAT-07-02` (`UAT-07-01`) | `Result Management -> Policy Assignments` | Course `BCA`, Policy `UAT_CALC` | 1. Assign `UAT_CALC` to `BCA`.<br>2. Preview impact & confirm activation. | Scope assignment binds `UAT_CALC` without mutating sealed history. | Active assignment visible; `result_policy_assignment` row persisted. | Assignment screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-07-03` (`UAT-07-02`) | `Result Management -> Examination Contexts` | `NOV-2025-REG`, `REL-NOV25-FULL` | 1. Inspect/create examination context & `FULL`/`PARTIAL`/`AMENDED` publication release. | Coverage kind (`FULL`/`PARTIAL`/`AMENDED`) stored cleanly. | Context & release listed with coverage badge. | Release list screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-07-04` (`UAT-07-03`) | `Result Management -> Bulk Import` | `testing/shared-dataset/files/long_results.csv` & `long_results.xlsx` | 1. Upload `long_results.csv`.<br>2. Map Hall Ticket, Subject, Marks, Max, Grade, Status.<br>3. Preview & Confirm. | Leading-zero `0026BCA001` preserved; exact decimals (`85.50`, `44.25`); `AB`/`WH` preserved. | Confirmation receipt generated; `result_candidate` `CONFIRMED`. | Receipt ID & preview screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-07-05` (`UAT-07-03`) | `Result Management -> Manual Entry` | Student `0026BCA002`, `CS101=82` | 1. Select `NOV-2025-REG` / `REL-NOV25-FULL`.<br>2. Enter `0026BCA002`, `CS101=82`.<br>3. Save draft, preview & confirm. | Draft saved, preview matches `82`, confirmation freezes revision `1`. | Candidate confirmed; receipt shown; `result_observation` rows persisted. | Manual confirmation screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-07-06` (`UAT-07-04`) | `Result Management -> Staging Candidates` | Candidate from `UAT-07-04` | 1. Open candidate detail.<br>2. Inspect revision history, receipts & observations. | Confirmed revision is immutable; receipt matches selection. | Read-only revision badge & receipt digest displayed. | Candidate detail screenshot | _Pending_ | `NOT_EXECUTED` |

### Phase 08 — Validation & Correction

| Scenario ID & Prerequisite | Exact Navigation Path | Input / Fixture | Step-by-Step Owner Actions | Independently Expected Outcome | Expected UI & Persisted State | Evidence to Capture | Actual Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `UAT-08-01` (`UAT-07-04`) | `Validation & Correction -> Dashboard` | Confirmed partitions | 1. Open Validation Dashboard & Issue Queue.<br>2. Verify confirmed partitions appear. | Only `CONFIRMED` partitions appear; unconfirmed/blocked excluded. | Dashboard counts & queue rows match staged confirmed partitions. | Dashboard screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-08-02` (`UAT-07-03`) | `Result Management -> Bulk Import` -> `Validation -> Issues` | `testing/shared-dataset/files/stage4_invalid_conflicting.csv` | 1. Import & confirm valid/conflicting partition.<br>2. Inspect Validation Issues. | Out-of-range `150>100`, negative `-5`, duplicate conflict, unknown HT flagged as `BLOCKING`. | Partition marked `NOT_READY`; blocking issues listed. | Issue queue screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-08-03` (`UAT-08-02`) | `Validation & Correction -> Corrections` | Candidate from `UAT-08-02` | 1. Apply individual `REPLACE` (`150` -> `82`) or bulk correction preview + confirm. | Correction revision incremented; original evidence preserved. | Correction revision listed; old observation untouched. | Correction receipt screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-08-04` (`UAT-08-02`) | `Validation & Correction -> Reimport Reconciliation` | `testing/shared-dataset/files/corrected_reimport_v2.xlsx` | 1. Upload `corrected_reimport_v2.xlsx`.<br>2. Review diff & confirm selected operations. | Omitted evidence preserved; selected fixes applied atomically. | Reconciliation summary & new correction revision created. | Reconciliation diff screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-08-05` (`UAT-08-03`) | `Validation & Correction -> Partition Detail` | Corrected partition | 1. Acknowledge policy-permitted warnings (test revocation too).<br>2. Click Revalidate. | Acknowledgment + clean revalidation transitions partition to `READY_FOR_PROCESSING`. | Readiness badge `READY_FOR_PROCESSING`; `result_partition_readiness` updated. | Readiness badge screenshot | _Pending_ | `NOT_EXECUTED` |

### Phase 09 — Result Processing & Historical Recalculation

| Scenario ID & Prerequisite | Exact Navigation Path | Input / Fixture | Step-by-Step Owner Actions | Independently Expected Outcome | Expected UI & Persisted State | Evidence to Capture | Actual Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `UAT-09-01` (`UAT-08-05`) | `Result Processing -> Dashboard` & `Queue` | Ready partitions | 1. Open Processing Dashboard -> Queue.<br>2. Filter by `2025-26`, `BCA`, search `0026BCA`. | Only `READY_FOR_PROCESSING` partitions selectable; leading zeros preserved. | Queue displays ready rows with checkboxes. | Processing Queue screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-02` (`UAT-09-01`) | `Result Processing -> Queue -> Preview` | Selected ready partition | 1. Select partition.<br>2. Click Preview Processing.<br>3. Verify digest & Confirm Processing. | Server-derived preview digest bound to confirmation; status `COMPLETED`. | Receipt view shows `COMPLETED` & processed count. | Preview & Receipt screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-03` (`UAT-09-02`) | `Result Processing -> History -> Receipt` | Failed/Partial request | 1. Open a `PARTIAL`/`FAILED` receipt.<br>2. Retry failed scope (verify `COMPLETED` cannot retry). | Only failed partitions retried; already `PROCESSED` skipped. | Updated receipt without duplicate outcomes. | Receipt retry screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-04` (`UAT-07-03`) | `Result Processing -> Queue` | `UAT_OFFICIAL` partition (`SGPA=8.75`, no `CGPA`) | 1. Process `IMPORT_OFFICIAL` partition.<br>2. Open Result Records for student. | Official `SGPA=8.75` shown; `calculatedValue=null`; no forced `CGPA`. | UI shows `—` for Calculated and omits `CGPA`. | Student Detail (`IMPORT_OFFICIAL`) screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-05` (`UAT-07-03`) | `Result Processing -> Queue` -> `Result Records` | `0026BCA002`: Sem 1 `82` (4cr), Sem 2 Reg `65` (2cr), Sem 2 Supp `75` (2cr) under `UAT_CALC` | 1. Process Sem 1 (`82 -> O/10`).<br>2. Process Sem 2 Reg (`65 -> B/7`).<br>3. Process Sem 2 Supp (`75 -> A/9`).<br>4. Open Result Records for `0026BCA002` Sem 2. | `BEST_ELIGIBLE` selects Supp (`9.00`); weighted `CGPA = (40+18)/6 = 9.67` persisted automatically. | Student Detail shows `SGPA 9.00` and `CGPA 9.67` (no separate aggregate trigger). | Student Detail (`9.67`) screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-06` (`UAT-07-03`) | `Result Processing -> Discrepancy Management` | `UAT_VERIFY` discrepancy revision | 1. Open `REVIEW_REQUIRED` discrepancy.<br>2. Select `Approve Calculated Result`, enter reason, confirm.<br>3. Open Result Records. | Effective contribution & `SGPA`/`CGPA` refresh immediately in Result Records. | Discrepancy `RESOLVED`; Result Records displays updated values. | Discrepancy & refreshed Result Records screenshots | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-07` (`UAT-09-05`) | `Result Records -> Students` / `Semesters` / `Attempts` | `0026BCA002` | 1. Check Student Directory, Detail, Semester Directory (with Publication filter), and Attempt History. | `0026BCA002` shows Regular (`Historical`) vs Supplementary (`Effective`), 1 effective contribution. | Read-only badges; no edit/override buttons on Result Records. | Attempt History screenshot | _Pending_ | `NOT_EXECUTED` |
| `UAT-09-08` (`UAT-09-05`) | `Historical Recalculation -> Intents` & `History` | Seeded `DEFERRED` intent (`UAT_CALC -> UAT_CALC_V2`) | 1. Click `Preview Impact`.<br>2. Inspect Before/After table.<br>3. Enter mandatory reason, check scope box & Confirm.<br>4. Open Run Detail. | Immutable `R1 -> R2` created; Before/After subject, SGPA & CGPA deltas shown. | Run `CONFIRMED`; `result_authoritative_revision` R1 preserved + R2 active. | Impact Preview & Run Detail screenshots | _Pending_ | `NOT_EXECUTED` |

### Authorization & Negative Scenarios

| Scenario ID & Prerequisite | Exact Navigation Path | Input / Fixture | Step-by-Step Owner Actions | Independently Expected Outcome | Expected UI & Persisted State | Evidence to Capture | Actual Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `UAT-AUTH-01` (Multiple UAT roles) | `Historical Recalculation`, `Result Processing` | `uat_admin@syn-aff-01.test`, `uat_superadmin@acadlytic.test` | 1. Log in as College Admin -> verify Processing works, Historical Recalculation preview/confirm hidden/denied.<br>2. Log in as Super Admin -> verify `403`/excluded from tenant result operations. | Owner-only historical recalculation enforced; Super Admin excluded (`403`). | Admin sees read-only Intents; Super Admin blocked. | Role restriction screenshots | _Pending_ | `NOT_EXECUTED` |
| `UAT-NEG-01` (`UAT-09-02`, `UAT-09-06`) | Cross-tenant URL / Stale preview / Mixed `BLOCKING` discrepancy | `uat_owner@syn-aut-01.test` (Col B), stale digest, mixed `BLOCKING` revision | 1. Col B Owner requests Col A student detail -> `404`/denied.<br>2. Submit stale preview or duplicate idempotency payload -> rejected.<br>3. Attempt to review mixed `BLOCKING` discrepancy -> disabled/rejected. | Zero cross-tenant leakage; stale/duplicate/blocking mutations rejected cleanly. | Error banners shown; zero DB mutations. | Negative control screenshots | _Pending_ | `NOT_EXECUTED` |
