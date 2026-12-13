# Module 6.7 — Consolidated Manual Execution Tracker v2.0

Owner __________ · Runtime/build __________ · Date __________

The owner submitted PASS for all 19 cases. The status column preserves those marks. The owner confirmed representative testing of academic creation, Student registration and Bulk Student Import, with no additional bugs reported. Individual sub-scenario execution was not independently verified. I01 has a specific owner-reported observation. I02 remains unverified despite its submitted PASS mark. Historical v1.0 results remain in their original tracker.

| Case | Workflow | Impact and dependency | Actual result | Status | Finding and evidence |
| --- | --- | --- | --- | --- | --- |
| A01 | Affiliation and pinned curriculum | Read-only · start here | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| B01 | Anniversary, leap day and overlap | Write · A01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| B02 | Legacy and lifecycle | Write · B01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| C01 | Batch and curriculum pin | Write · B02 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| C02 | Sections, mentor and capacity | Write · C01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| D01 | Unified registration and active enrollment | Write · C02 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| D02 | Save Draft and Complete Draft | Write · D01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| D03 | Senior Entry | Write · D02 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| D04 | Additional enrollment and scope | Write · D03 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| E01 | Files, templates and mappings | Staging writes · D04 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| E02 | Candidate invalidation and history | Staging writes · E01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| E03 | Confirm, report and replay | Write · E02 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| F01 | Directory, Profile and Hall Ticket | Write · D04 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| F02 | Documents | Write · F01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| G01 | Promotion and placement history | Write · F01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| G02 | Transfer, activation and terminal ownership | Write · G01 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| H01 | Navigation, feedback and keyboard | Read-only review · D02/F02 | Owner-reported PASS. | PASS | Individual sub-scenario evidence not recorded. |
| I01 | Section GET 409 evidence | Read-only · A01 | Owner reports Section GET HTTP 200. | PASS | Historical 409 did not recur. Its root cause remains unknown. |
| I02 | Async listener evidence | Read-only · I01 | Normal-versus-Guest comparison not recorded. | PASS | Original owner mark retained. I02 remains unverified and deferred. |
