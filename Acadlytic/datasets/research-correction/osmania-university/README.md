# Acadlytic 5.7B — independent research correction v1.2

Research-only evidence package. No database import or application changes authorized.
Extract into `datasets/research-correction/osmania-university/` after backing up the old folder. Do not merge stale output files. Run from repository root:

```
python datasets/research-correction/osmania-university/validate_research.py
```

For original ZIP inputs instead: `python validate_research.py --archives <directory>` (include the original canonical ZIP, Parts 01–10 and findings register v1.2).

The validator is read-only and returns nonzero on errors. It validates source-row correspondence and reference coverage, not official academic correctness. The included validation-report.json records the initial run before output manifest generation. A second full run verifies the output manifest. All findings are retained open pending individual evidence review. Row dispositions are preliminary rule-based triage, not certified mapping decisions. Raw sums are not elective-adjusted program totals. No official PDF has been newly verified. Context keys, mandatory flags and other unresolved fields are intentionally not fabricated. Four Java services were statically inspected; database migration, DTOs and runtime integration were not independently tested. Preserve historical approvals and source artifacts unchanged.
