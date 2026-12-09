# Acadlytic — Module 5.7C: Canonical Dataset Contract v1.0

**Date:** 2026-12-09  
**Schema Version:** `1.0.0`  

## 1. Directory Structure

```text
datasets/<university-slug>/
  manifest.json
  university.json
  courses.json
  subjects.json
  curricula/<courseCode>/<schemeVersion>.json
```

## 2. Core Rules (`DatasetContractReader` & `DatasetContractValidator`)

- **Strict JSON & UTF-8:** Duplicate JSON keys and unknown properties are rejected.
- **SHA-256 Checksums:** Every payload file in `manifest.json` must match its SHA-256 checksum.
- **Path Safety:** Absolute paths, `..`, and symlink escapes outside the dataset root are rejected.
- **Eligibility:** `RESEARCH_ONLY`, `UNVERIFIED`, and `PROPOSED` statuses are rejected; `synthetic: true` is rejected on shared databases.
- **Nullable Passing Marks:** `CentralCurriculumSubject.passingMarks` is nullable per V14.

## 3. Synthetic Example (`manifest.json`)

```json
{
  "schemaVersion": "1.0.0",
  "datasetId": "syn-univ-001",
  "universityCode": "SYN",
  "releaseType": "UNIVERSITY_ONLY",
  "status": "CANONICAL_READY",
  "synthetic": true,
  "includedFiles": ["university.json"],
  "checksums": { "university.json": "<sha256>" }
}
```
