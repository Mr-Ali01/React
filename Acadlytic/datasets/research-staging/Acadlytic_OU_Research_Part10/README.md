# Acadlytic — Part 10: Consolidated research handover

Date: 2026-12-08. Classification: RESEARCH_ONLY. Not an import dataset.

## Verified locally
- Nine original ZIP archives opened and CRC checks passed; 88 manifest-listed research payload hashes and 13 baseline payload hashes matched.
- 824 primary research rows in 43 evidence sets; separate option excerpts are not included in this count. Rows are not unique official Subjects.
- 64 baseline Course records: 32 with direct or shared row evidence, 10 with discipline component candidates only, 22 without linked rows. Shared evidence does not establish applicability.
- 61 research source records, 56 distinct URL strings after removing fragments. Source records include portal/index-only references. All explicitly inspected set/row source IDs resolve in the research registry; this does not validate URLs or original documents.
- 270 null code candidates (explicit nulls preserved rather than falling back to printed labels), 95 null Credits, 824 null Passing Marks. Non-null code candidates may still be generic labels or elective slots. Missing passing marks are not in themselves invalid under the optional field contract; official requirements must be established before publication.
- Three repeated non-null code-candidate groups within individual evidence files; not an exhaustive collision audit across option lists, aliases or curricula.
- Zero import-ready Curricula. No DB operation or application change performed.

## Package guide
- validation-summary.json: computed metrics and limits.
- package-integrity.json: original archive digests and per-payload verification.
- course-readiness.json: all baseline records, evidence pointers, semester-number gaps (union only, never a cohort approval).
- evidence-index.json: evidence sets, repeated code candidates.
- research-row-index.json: raw rows preserved with stable research pointers, not canonical database IDs.
- source-register.json: all original source records, namespaced by package. Not independently re-fetched.
- findings-register.json: original 31 findings plus source research/action reports and unresolved baseline candidates. Preserve original findings as open until verified closure. Additional directory candidates are proposals only.
- source-acquisition-backlog.json: baseline backlog, source registry, course gaps. For component-only courses the semester gap is a direct-evidence gap, not an assertion that all discipline papers are absent.
- agent-handover-plan.md: controlled sequential review and acceptance gates.
- agent-first-task.md: initial agent prompt.

## Placement
Extract this ZIP into `C:\React\Acadlytic\datasets\research-staging`. Keep Parts 01–09 and original `osmania-university` directory unchanged. The indexes do not replace the original evidence packages; refer to the package number and relative file path in them.

## Limitations
No original PDFs were visually checked in consolidation; no fresh web research was performed in this round. Source assertions and page references are inherited from earlier packages. Only seven Java entities were available, not services, full migrations, enums or actual repository runtime. Field-level model observations are not service-level compatibility results. Do not mark a Curriculum verified, complete or published from this package. No new Course, migration, business rule, importer, database operation or Master Context edit is authorized.
