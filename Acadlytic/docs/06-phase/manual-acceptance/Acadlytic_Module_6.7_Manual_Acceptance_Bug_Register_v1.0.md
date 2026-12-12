# Acadlytic Module 6.7 — Manual Acceptance Bug Register v1.0

## Existing findings and retest mapping

| ID | Existing evidence or scope | Manual test or disposition | State |
| --- | --- | --- | --- |
| DBR-06-01 | Academic Year functional behavior and data handling/presentation. Original granular reproduction pending. Task 03 adds the approved anniversary, legacy and leap-year requirements. | B01–B05, C04 | Open for consolidated owner retest |
| DBR-06-02 | Bulk registration retest requested. Exact original symptom unavailable in tracked preparation reports. | E01–E04 | Open for owner retest |
| DBR-06-03 | Promotion/lifecycle retest requested. Exact original symptom unavailable in tracked preparation reports. | G01–G07 | Open for owner retest |
| DBR-06-04 | Resolved by structured affiliation reconciliation. Owner reported local adoption and customization retest 9/9 PASS. | Historical evidence only, baseline for A01 | Resolved |
| DV-06-01 | 6.2 Batches, Sections and Mentors manual acceptance. | C01–C04, D04, G04 and G06 | Open |
| DV-06-02 | 6.3 Student identity, directory and profile manual acceptance. | D01–D02, F01–F03, G07 | Open |
| DV-06-03 | 6.4 Individual registration, subject allocation and electives manual acceptance. | D01–D05, F04 | Open |
| DV-06-04 | 6.5 Bulk import manual acceptance. | E01–E04 | Open |
| DV-06-05 | Dependency vulnerability scan and XLSX aggregate resource-limit verification. | E02/E04 cover ordinary file/row validation and state only. Scan and aggregate stress remain separate. | Deferred technical verification |
| DV-06-06 | 6.6 Promotion and lifecycle manual acceptance. | G01–G07 | Open |
| DV-06-07 | Historical academic placement and senior entry. | D03, D05, G01, G03, G06 | Open |
| DV-06-08 | Multiple enrollment status consistency. | G02, G05, G07 | Open |
| DV-06-09 | Terminal integrity and capacity release. | G04 and G06 | Open |
| DV-06-10 | IDE save conflicts in GenericAcademicDatasetImporter.java and V6DocumentLevelReviewMigrationTest.java. Stage A recorded formatting-only findings. | Existing IDE review, separate from browser acceptance | Deferred owner review |
| ACE-REF-01 | Deferred academic catalog importer display issue. | Academic Catalog Expansion closure evidence | Outside functional manual acceptance |

## Potential coverage findings to verify

| Reference | Observation from source | Case | Owner disposition |
| --- | --- | --- | --- |
| OBS-01 | Directory offers Course, Batch, Section and Lifecycle Status filters. There is no Semester selector. | F01 |  |
| OBS-02 | Approved plan describes unused Student Draft deletion. Inspected student screens expose Complete Draft but no delete action. | G07 |  |
| OBS-03 | Import workflow summary says zero DB writes. Preview persists job and row staging, while leaving operational student records untouched. Inspect whether page wording makes this distinction clear. | E02 |  |
| OBS-04 | A previously promoted row must retain its semester-level year and section. Compare Profile card context against the Semester Subjects modal before filing a placement defect. | G01, G03 |  |

## New defects

| Bug ID | Case | Severity | Role and route | Exact actions and input | Expected | Actual | Evidence / record ID | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
|  |  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |  |
