#!/usr/bin/env python3
"""
Acadlytic Shared Testing Dataset — Stage 1: Foundation Generator
Produces deterministic, university-independent synthetic fixtures and XLSX/CSV artifacts.
"""

from __future__ import annotations

import csv
import hashlib
import json
import os
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parent.parent
DATA_DIR = ROOT / "data"
FILES_DIR = ROOT / "files"

FIXED_ZIP_TIME = (1980, 1, 1, 0, 0, 0)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def canonical_json_bytes(obj: object) -> bytes:
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode("utf-8")


def write_json(path: Path, obj: object) -> str:
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(obj, indent=2, ensure_ascii=False) + "\n"
    raw = text.encode("utf-8")
    path.write_bytes(raw)
    return sha256_bytes(canonical_json_bytes(obj))


def col_letter(idx_zero: int) -> str:
    res = ""
    n = idx_zero + 1
    while n > 0:
        n, rem = divmod(n - 1, 26)
        res = chr(65 + rem) + res
    return res


def write_deterministic_xlsx(path: Path, sheets: list[tuple[str, list[list[object]], list[str]]]) -> None:
    """
    Writes a minimal, valid OOXML .xlsx workbook with fixed ZIP timestamps and
    inline strings/numeric cells so SHA-256 checksums are 100% deterministic.
    `sheets` is a list of (sheet_name, rows, merge_refs).
    """
    path.parent.mkdir(parents=True, exist_ok=True)

    content_types = [
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
        '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">',
        '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>',
        '<Default Extension="xml" ContentType="application/xml"/>',
        '<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>',
    ]
    workbook_sheets = []
    wb_rels = []

    sheet_xmls: list[tuple[str, bytes]] = []
    for idx, (name, rows, merges) in enumerate(sheets, start=1):
        content_types.append(
            f'<Override PartName="/xl/worksheets/sheet{idx}.xml" '
            'ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>'
        )
        workbook_sheets.append(
            f'<sheet name="{escape(name)}" sheetId="{idx}" r:id="rId{idx}"/>'
        )
        wb_rels.append(
            f'<Relationship Id="rId{idx}" '
            'Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" '
            f'Target="worksheets/sheet{idx}.xml"/>'
        )

        s_parts = [
            '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
            '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">',
            "<sheetData>",
        ]
        for r_idx, row in enumerate(rows, start=1):
            s_parts.append(f'<row r="{r_idx}">')
            for c_idx, val in enumerate(row):
                if val is None or val == "":
                    continue
                ref = f"{col_letter(c_idx)}{r_idx}"
                if isinstance(val, (int, float)) and not isinstance(val, bool):
                    s_parts.append(f'<c r="{ref}"><v>{val}</v></c>')
                else:
                    s_parts.append(
                        f'<c r="{ref}" t="inlineStr"><is><t xml:space="preserve">{escape(str(val))}</t></is></c>'
                    )
            s_parts.append("</row>")
        s_parts.append("</sheetData>")
        if merges:
            s_parts.append(f'<mergeCells count="{len(merges)}">')
            for m in merges:
                s_parts.append(f'<mergeCell ref="{m}"/>')
            s_parts.append("</mergeCells>")
        s_parts.append("</worksheet>")
        sheet_xmls.append((f"xl/worksheets/sheet{idx}.xml", "".join(s_parts).encode("utf-8")))

    content_types.append("</Types>")
    root_rels = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        '<Relationship Id="rId1" '
        'Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" '
        'Target="xl/workbook.xml"/>'
        "</Relationships>"
    ).encode("utf-8")
    workbook_xml = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" '
        'xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">'
        f'<sheets>{"".join(workbook_sheets)}</sheets>'
        "</workbook>"
    ).encode("utf-8")
    workbook_rels_xml = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        f'{"".join(wb_rels)}'
        "</Relationships>"
    ).encode("utf-8")

    entries = [
        ("[Content_Types].xml", "".join(content_types).encode("utf-8")),
        ("_rels/.rels", root_rels),
        ("xl/workbook.xml", workbook_xml),
        ("xl/_rels/workbook.xml.rels", workbook_rels_xml),
        *sheet_xmls,
    ]

    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        for arcname, payload in entries:
            zi = zipfile.ZipInfo(filename=arcname, date_time=FIXED_ZIP_TIME)
            zi.compress_type = zipfile.ZIP_DEFLATED
            zf.writestr(zi, payload)


def write_csv(path: Path, rows: list[list[object]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f, lineterminator="\n")
        for row in rows:
            writer.writerow(row)


def build_colleges_and_academics() -> dict:
    colleges = [
        {"collegeKey": "COL-AFF-01", "code": "SYN-AFF-01", "name": "Deccan Affiliated Arts & Science College", "model": "AFFILIATED"},
        {"collegeKey": "COL-AUT-01", "code": "SYN-AUT-01", "name": "Vindhya Autonomous Institute of Technology", "model": "AUTONOMOUS"},
        {"collegeKey": "COL-IND-01", "code": "SYN-IND-01", "name": "Kaveri Independent Polytechnic & Management", "model": "INDEPENDENT"},
    ]
    academic_years = [
        {"yearKey": "AY-2023-24", "code": "2023-2024", "startDate": "2023-07-01", "endDate": "2024-06-30"},
        {"yearKey": "AY-2024-25", "code": "2024-2025", "startDate": "2024-07-01", "endDate": "2025-06-30"},
        {"yearKey": "AY-2025-26", "code": "2025-2026", "startDate": "2025-07-01", "endDate": "2026-06-30"},
    ]
    courses = [
        {"courseKey": "CRS-BCA", "collegeKey": "COL-AFF-01", "code": "BCA", "name": "Bachelor of Computer Applications", "degreeType": "UG", "durationSemesters": 6},
        {"courseKey": "CRS-BCOM", "collegeKey": "COL-AFF-01", "code": "BCOM", "name": "Bachelor of Commerce", "degreeType": "UG", "durationSemesters": 6},
        {"courseKey": "CRS-BTECH-CS", "collegeKey": "COL-AUT-01", "code": "BTECH-CS", "name": "B.Tech Computer Science", "degreeType": "UG", "durationSemesters": 8},
        {"courseKey": "CRS-MSC-DS", "collegeKey": "COL-AUT-01", "code": "MSC-DS", "name": "M.Sc Data Science", "degreeType": "PG", "durationSemesters": 4},
        {"courseKey": "CRS-BBA", "collegeKey": "COL-IND-01", "code": "BBA", "name": "Bachelor of Business Administration", "degreeType": "UG", "durationSemesters": 6},
        {"courseKey": "CRS-PGDM", "collegeKey": "COL-IND-01", "code": "PGDM", "name": "Post Graduate Diploma in Management", "degreeType": "PG", "durationSemesters": 4},
    ]
    batches = [
        {"batchKey": f"BAT-{c['code']}-2024", "courseKey": c["courseKey"], "yearKey": "AY-2024-25", "code": f"{c['code']}-2024", "sectionCode": "A"}
        for c in courses
    ]
    subjects = [
        {"subjectCode": "CS101", "name": "Programming Fundamentals", "unitType": "THEORY", "requirementType": "CORE", "credits": "4"},
        {"subjectCode": "CS102L", "name": "Programming Lab", "unitType": "LAB", "requirementType": "CORE", "credits": "2"},
        {"subjectCode": "CS103P", "name": "Applied Computing Practical", "unitType": "PRACTICAL", "requirementType": "CORE", "credits": "2"},
        {"subjectCode": "CS104E", "name": "Discrete Mathematics Elective", "unitType": "THEORY", "requirementType": "ELECTIVE", "credits": "3"},
        {"subjectCode": "CS105E", "name": "Cloud Basics Elective", "unitType": "THEORY", "requirementType": "ELECTIVE", "credits": "3"},
        {"subjectCode": "CS106S", "name": "Technical Seminar", "unitType": "SEMINAR", "requirementType": "CORE", "credits": "1"},
        {"subjectCode": "CS107PR", "name": "Mini Project", "unitType": "PROJECT", "requirementType": "CORE", "credits": "4"},
        {"subjectCode": "ENV100", "name": "Environmental Studies", "unitType": "THEORY", "requirementType": "NON_CREDIT", "credits": "0"},
        {"subjectCode": "CM101", "name": "Financial Accounting", "unitType": "THEORY", "requirementType": "CORE", "credits": "4"},
        {"subjectCode": "MG101", "name": "Organizational Behavior", "unitType": "THEORY", "requirementType": "CORE", "credits": "4"},
    ]
    curricula = [
        {
            "curriculumKey": f"CUR-{c['code']}-V1",
            "courseKey": c["courseKey"],
            "versionNumber": 1,
            "status": "PUBLISHED",
            "subjectCodes": ["CS101", "CS102L", "CS103P", "CS104E", "CS105E", "CS106S", "CS107PR", "ENV100"]
            if c["code"] in ("BCA", "BTECH-CS", "MSC-DS")
            else ["CM101", "MG101", "CS106S", "ENV100"],
        }
        for c in courses
    ]
    return {
        "colleges": colleges,
        "academicYears": academic_years,
        "courses": courses,
        "batches": batches,
        "subjects": subjects,
        "curricula": curricula,
    }


def build_students_and_allocations(academics: dict) -> dict:
    students = []
    courses = academics["courses"]
    for idx in range(1, 61):
        course = courses[(idx - 1) % len(courses)]
        is_senior = idx in (57, 58, 59, 60)
        has_hist_placement = idx not in (59, 60)
        ht = f"0026{course['code'].replace('-', '')}{idx:03d}" if idx % 2 == 1 else f"24{course['code'].replace('-', '')}A{idx:03d}"
        selected_elective = "CS104E" if idx % 2 == 1 else "CS105E"
        students.append(
            {
                "studentKey": f"STU-{idx:03d}",
                "collegeKey": course["collegeKey"],
                "courseKey": course["courseKey"],
                "batchKey": f"BAT-{course['code']}-2024",
                "fullName": f"Synthetic Student {idx:03d}",
                "hallTicketNumber": ht,
                "entryType": "SENIOR_ENTRY" if is_senior else "REGULAR",
                "hasHistoricalPlacement": has_hist_placement,
                "semesterNumber": 3 if is_senior and has_hist_placement else 1,
                "selectedElective": selected_elective if course["code"] in ("BCA", "BTECH-CS", "MSC-DS") else None,
            }
        )

    external_identifiers = [
        {
            "authorityCode": "AUTH-AFF-STATE",
            "studentKey": "STU-001",
            "namespace": "UNIVERSITY_REG_NO",
            "originalValue": "0026BCA001",
            "validFrom": "2024-07-01",
        },
        {
            "authorityCode": "AUTH-AUT-INST",
            "studentKey": "STU-003",
            "namespace": "AUTONOMOUS_ROLL",
            "originalValue": "0026BTECHCS003",
            "validFrom": "2024-07-01",
        },
    ]
    subject_equivalences = [
        {
            "authorityScopeKey": "SCOPE-AFF-BCA",
            "sourceSubjectCode": "CS101",
            "targetSubjectCode": "CS101_OLD",
            "validFrom": "2024-07-01",
        }
    ]
    return {
        "students": students,
        "externalIdentifiers": external_identifiers,
        "subjectEquivalences": subject_equivalences,
    }


def build_result_configurations() -> dict:
    return {
        "authorities": [
            {"authorityCode": "AUTH-AFF-STATE", "name": "State Reference University", "kind": "AFFILIATED"},
            {"authorityCode": "AUTH-AUT-INST", "name": "Vindhya Autonomous Academic Council", "kind": "AUTONOMOUS"},
            {"authorityCode": "AUTH-IND-BOARD", "name": "Kaveri Independent Academic Board", "kind": "INDEPENDENT"},
        ],
        "regulations": [
            {"regulationCode": "REG-AFF-R24", "authorityCode": "AUTH-AFF-STATE", "revision": 1},
            {"regulationCode": "REG-AUT-R24", "authorityCode": "AUTH-AUT-INST", "revision": 1},
            {"regulationCode": "REG-IND-R24", "authorityCode": "AUTH-IND-BOARD", "revision": 1},
        ],
        "policies": [
            {
                "policyCode": "POL-OFFICIAL-10PT",
                "mode": "IMPORT_OFFICIAL",
                "metrics": ["SGPA", "CGPA", "PERCENTAGE", "GRADE"],
                "intermediatePrecision": 4,
                "outputPrecision": 2,
                "bindingScope": "GLOBAL_DEFAULT",
            },
            {
                "policyCode": "POL-CALC-CBCS",
                "mode": "CALCULATE_FROM_DATA",
                "metrics": ["SGPA", "CGPA", "GRADE"],
                "components": [{"code": "INT", "maxMarks": "30"}, {"code": "EXT", "maxMarks": "70"}],
                "intermediatePrecision": 4,
                "outputPrecision": 2,
                "bindingScope": "CUSTOM_COURSE",
            },
            {
                "policyCode": "POL-VERIFY-WAM",
                "mode": "IMPORT_AND_VERIFY",
                "metrics": ["WAM", "PERCENTAGE", "GRADE"],
                "intermediatePrecision": 4,
                "outputPrecision": 2,
                "bindingScope": "HISTORICAL",
            },
        ],
        "examContexts": [
            {"sessionCode": "NOV-2025-REG", "kind": "REGULAR", "examDate": "2025-11-15"},
            {"sessionCode": "JAN-2026-SUP", "kind": "SUPPLEMENTARY", "examDate": "2026-01-20"},
            {"sessionCode": "FEB-2026-BKL", "kind": "BACKLOG", "examDate": "2026-02-10"},
            {"sessionCode": "MAR-2026-IMP", "kind": "IMPROVEMENT", "examDate": "2026-03-05"},
        ],
        "publicationReleases": [
            {"releaseCode": "REL-NOV25-FULL", "sessionCode": "NOV-2025-REG", "coverageKind": "FULL", "publishedOn": "2025-12-20"},
            {"releaseCode": "REL-NOV25-PART1", "sessionCode": "NOV-2025-REG", "coverageKind": "PARTIAL", "publishedOn": "2025-12-10"},
            {"releaseCode": "REL-NOV25-AMEND", "sessionCode": "NOV-2025-REG", "coverageKind": "FULL", "previousReleaseCode": "REL-NOV25-PART1", "publishedOn": "2025-12-28"},
        ],
        "mappingProfiles": [
            {"profileCode": "MP-LONG-STD", "version": 1, "layoutKind": "LONG", "fileFormat": "CSV"},
            {"profileCode": "MP-LONG-STD", "version": 2, "layoutKind": "LONG", "fileFormat": "XLSX"},
            {"profileCode": "MP-WIDE-GROUPED", "version": 1, "layoutKind": "WIDE", "fileFormat": "XLSX"},
        ],
    }


def build_manual_and_expected() -> tuple[dict, dict, dict]:
    manual_fixtures = {
        "entries": [
            {
                "scenarioId": "DS-F07",
                "studentKey": "STU-001",
                "hallTicketNumber": "0026BCA001",
                "sessionCode": "NOV-2025-REG",
                "releaseCode": "REL-NOV25-FULL",
                "observations": [
                    {"subjectCode": "CS101", "rawValue": "85.50", "valueState": "PRESENT"},
                    {"subjectCode": "CS102L", "rawValue": "0", "valueState": "ZERO"},
                    {"subjectCode": "CS103P", "rawValue": "", "valueState": "BLANK"},
                    {"subjectCode": "CS104E", "rawValue": "AB", "valueState": "ABSENT"},
                    {"subjectCode": "CS106S", "rawValue": "WH", "valueState": "WITHHELD"},
                    {"subjectCode": "ENV100", "rawValue": "NA", "valueState": "NOT_APPLICABLE"},
                ],
            },
            {
                "scenarioId": "DS-F08",
                "studentKey": "STU-059",
                "hallTicketNumber": "0026BTECHCS059",
                "sessionCode": "NOV-2025-REG",
                "releaseCode": "REL-NOV25-FULL",
                "note": "Senior-entry without historical placement evidence; confirmation must block.",
                "observations": [{"subjectCode": "CS101", "rawValue": "72.00", "valueState": "PRESENT"}],
            },
        ]
    }
    expected_outcomes = {
        "scenarios": [
            {"scenarioId": "DS-F01", "artifact": "files/long_results.csv", "expectedCandidateState": "CONFIRMED", "eligiblePartitions": 3, "blockedPartitions": 0},
            {"scenarioId": "DS-F02", "artifact": "files/long_results.xlsx", "expectedCandidateState": "CONFIRMED", "eligiblePartitions": 3, "blockedPartitions": 0},
            {"scenarioId": "DS-F03", "artifact": "files/wide_results.xlsx", "expectedCandidateState": "CONFIRMED", "eligiblePartitions": 2, "blockedPartitions": 0},
            {"scenarioId": "DS-F04", "artifact": "files/grouped_headers_results.xlsx", "expectedCandidateState": "PREVIEWED", "eligiblePartitions": 2, "blockedPartitions": 0},
            {"scenarioId": "DS-F05", "artifact": "files/mixed_context_partial_release.xlsx", "expectedCandidateState": "PARTIALLY_CONFIRMED", "eligiblePartitions": 2, "blockedPartitions": 0},
            {"scenarioId": "DS-F06", "artifact": "files/corrected_reimport_v2.xlsx", "expectedCandidateState": "PREVIEWED", "comparisonDispositions": ["UNCHANGED", "CHANGED", "ADDED", "OMITTED"]},
            {"scenarioId": "DS-F07", "artifact": "data/manual_entry_fixtures.json", "expectedCandidateState": "PREVIEWED", "distinctValueStates": ["PRESENT", "ZERO", "BLANK", "ABSENT", "WITHHELD", "NOT_APPLICABLE"]},
            {"scenarioId": "DS-F08", "artifact": "data/manual_entry_fixtures.json", "expectedCandidateState": "PREVIEWED", "eligiblePartitions": 0, "blockedPartitions": 1, "blockingReason": "MISSING_HISTORICAL_PLACEMENT"},
        ]
    }
    scenario_matrix = {
        "DS-F01": ["AC-75-01", "AC-74-01"],
        "DS-F02": ["AC-75-01", "AC-74-01"],
        "DS-F03": ["AC-75-02", "AC-75-03"],
        "DS-F04": ["AC-75-02", "DV-06-05"],
        "DS-F05": ["OBS-74-03", "OBS-75-03"],
        "DS-F06": ["OBS-75-02"],
        "DS-F07": ["AC-76-02", "AC-74-04"],
        "DS-F08": ["AC-76-04", "AC-74-03"],
    }
    return manual_fixtures, expected_outcomes, scenario_matrix


def generate_files() -> dict[str, str]:
    FILES_DIR.mkdir(parents=True, exist_ok=True)
    checksums: dict[str, str] = {}

    long_rows = [
        ["HALL_TICKET", "EXAM_CONTEXT", "SUBJECT_CODE", "COMPONENT", "MARKS", "MAX_MARKS", "GRADE", "STATUS"],
        ["0026BCA001", "NOV-2025-REG", "CS101", "THEORY", "85.50", "100", "A+", ""],
        ["0026BCA001", "NOV-2025-REG", "CS102L", "LAB", "0", "50", "F", ""],
        ["0026BCA001", "NOV-2025-REG", "CS104E", "THEORY", "", "100", "", "AB"],
        ["24BCOMA002", "NOV-2025-REG", "CM101", "THEORY", "", "100", "", "WH"],
        ["0026BTECHCS003", "NOV-2025-REG", "CS106S", "SEMINAR", "44.25", "50", "O", ""],
    ]
    write_csv(FILES_DIR / "long_results.csv", long_rows)
    write_deterministic_xlsx(FILES_DIR / "long_results.xlsx", [("Results", long_rows, [])])

    wide_rows = [
        ["HALL_TICKET", "CS101_MARKS", "CS102L_MARKS", "CS104E_STATUS", "SGPA"],
        ["0026BCA001", "85.50", "42.00", "NA", "8.75"],
        ["24BCAA007", "74.25", "0", "AB", "7.10"],
    ]
    write_deterministic_xlsx(FILES_DIR / "wide_results.xlsx", [("WideResults", wide_rows, [])])

    grouped_rows = [
        ["Student", "CS101", "", "CS102L", ""],
        ["HALL_TICKET", "INT", "EXT", "LAB", "GRADE"],
        ["0026BCA001", "26.50", "59.00", "45.00", "A+"],
        ["24BCAA007", "22.00", "52.25", "40.00", "A"],
    ]
    write_deterministic_xlsx(
        FILES_DIR / "grouped_headers_results.xlsx",
        [("Grouped", grouped_rows, ["B1:C1", "D1:E1"])],
    )

    mixed_rows = [
        ["HALL_TICKET", "EXAM_CONTEXT", "RELEASE_CODE", "SUBJECT_CODE", "MARKS", "STATUS"],
        ["0026BCA001", "NOV-2025-REG", "REL-NOV25-PART1", "CS101", "85.50", ""],
        ["0026BCA001", "JAN-2026-SUP", "REL-NOV25-FULL", "CS102L", "38.00", ""],
    ]
    write_deterministic_xlsx(
        FILES_DIR / "mixed_context_partial_release.xlsx",
        [("MixedContexts", mixed_rows, [])],
    )

    corrected_v2_rows = [
        ["HALL_TICKET", "EXAM_CONTEXT", "SUBJECT_CODE", "COMPONENT", "MARKS", "MAX_MARKS", "GRADE", "STATUS"],
        ["0026BCA001", "NOV-2025-REG", "CS101", "THEORY", "85.50", "100", "A+", ""],
        ["0026BCA001", "NOV-2025-REG", "CS102L", "LAB", "35.00", "50", "B+", ""],
        ["0026BTECHCS003", "NOV-2025-REG", "CS106S", "SEMINAR", "44.25", "50", "O", ""],
        ["24BCAA007", "NOV-2025-REG", "CS101", "THEORY", "74.25", "100", "A", ""],
    ]
    write_deterministic_xlsx(
        FILES_DIR / "corrected_reimport_v2.xlsx",
        [("Results", corrected_v2_rows, [])],
    )

    for fpath in sorted(FILES_DIR.iterdir()):
        if fpath.is_file():
            checksums[f"files/{fpath.name}"] = sha256_bytes(fpath.read_bytes())

    return checksums


def main() -> None:
    academics = build_colleges_and_academics()
    students = build_students_and_allocations(academics)
    configs = build_result_configurations()
    manual, expected, matrix = build_manual_and_expected()

    canonical_fps = {
        "colleges_and_academics": write_json(DATA_DIR / "colleges_and_academics.json", academics),
        "students_and_allocations": write_json(DATA_DIR / "students_and_allocations.json", students),
        "result_configurations": write_json(DATA_DIR / "result_configurations.json", configs),
        "manual_entry_fixtures": write_json(DATA_DIR / "manual_entry_fixtures.json", manual),
        "expected_staging_outcomes": write_json(DATA_DIR / "expected_staging_outcomes.json", expected),
        "scenario_matrix": write_json(DATA_DIR / "scenario_matrix.json", matrix),
    }
    file_checksums = generate_files()

    manifest = {
        "datasetName": "acadlytic-shared-testing-dataset",
        "datasetVersion": "1.0.0",
        "stage": "STAGE_1_FOUNDATION",
        "schemaBaseline": "V22",
        "universityIndependent": True,
        "authoritativeCalculationsIncluded": False,
        "counts": {
            "colleges": len(academics["colleges"]),
            "academicYears": len(academics["academicYears"]),
            "courses": len(academics["courses"]),
            "batches": len(academics["batches"]),
            "subjects": len(academics["subjects"]),
            "curricula": len(academics["curricula"]),
            "students": len(students["students"]),
            "policies": len(configs["policies"]),
            "scenarios": len(expected["scenarios"]),
        },
        "canonicalFingerprints": canonical_fps,
        "artifactChecksumsSha256": file_checksums,
    }
    write_json(ROOT / "manifest.json", manifest)

    lines = [f"{digest}  {rel}" for rel, digest in sorted(file_checksums.items())]
    (ROOT / "checksums.sha256").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("Generated Stage 1 dataset successfully:", json.dumps(manifest["counts"]))


if __name__ == "__main__":
    main()
