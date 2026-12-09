package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;

/** Test-only fixtures. No fixture is a certified academic release. */
final class SyntheticDatasetFixtures {
    private static final ObjectMapper JSON = new ObjectMapper();
    private SyntheticDatasetFixtures() {}
    static BigDecimal bd(String value) { return new BigDecimal(value); }

    static DatasetBundle full(String code) {
        var manifest = new Manifest("1.0.0", "synthetic-" + code, 1, null, code, "FULL", "CANONICAL_READY", true, List.of(), Map.of());
        var university = new UniversityPayload(code, "Synthetic " + code, code, "Test City", UniversityType.STATE, AcademicRecordStatus.ACTIVE, List.of("SRC-1"));
        var sources = List.of(new SourceEntry("SRC-1", "Synthetic Test Fixture", "Synthetic syllabus", "https://example.invalid/syllabus.pdf", "2026-27", "2026-12-09"));
        var courses = List.of(new CoursePayload("CS101", "Synthetic CS", CourseDegreeType.UG, "B.SC.", "CS", CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2, AcademicRecordStatus.ACTIVE, List.of("SRC-1")));
        var subjects = List.of(subject("SUB1", "Algorithms"), subject("SUB2", "Databases"), subject("SUB3", "AI"));
        var core = new AssignmentPayload("SUB1", "CS", "SUB1", "Algorithms", AcademicUnitType.THEORY, CurriculumRequirementType.CORE, true, bd("4.00"), bd("100.00"), bd("40.00"), null, 1);
        var option1 = new AssignmentPayload("SUB2", "CS", "SUB2", "Databases", AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE, false, bd("3.00"), bd("100.00"), null, "EG1", 1);
        var option2 = new AssignmentPayload("SUB3", "CS", "SUB3", "AI", AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE, false, bd("3.00"), bd("100.00"), null, "EG1", 2);
        var curriculum = new CurriculumFile("1.0.0", code, "CS101", 1, "2026-R1", "CBCS", "2026-27", 2, "Synthetic syllabus", "https://example.invalid/syllabus.pdf", List.of("SRC-1"),
                List.of(new SemesterPayload(1, "Semester 1", List.of(), List.of(core)), new SemesterPayload(2, "Semester 2", List.of(new ElectiveGroupPayload("EG1", "Elective", 1, 1, bd("3.00"))), List.of(option1, option2))));
        return new DatasetBundle("UNREAD-FIXTURE", manifest, university, sources, courses, subjects, List.of(curriculum));
    }

    private static SubjectPayload subject(String code, String name) { return new SubjectPayload(code, name, "CS", AcademicUnitType.THEORY, AcademicRecordStatus.ACTIVE, List.of("SRC-1")); }

    static DatasetBundle release(DatasetBundle base, String type, List<CoursePayload> courses, List<SubjectPayload> subjects, List<CurriculumFile> curricula) {
        var m = base.manifest();
        return new DatasetBundle("UNREAD-FIXTURE", new Manifest(m.schemaVersion(), m.datasetId() + "-" + type, m.releaseVersion(), m.academicCertificationRef(), m.universityCode(), type, m.status(), m.synthetic(), List.of(), Map.of()), base.university(), base.sources(), courses, subjects, curricula);
    }

    static DatasetBundle withManifest(DatasetBundle b, String status, boolean synthetic) {
        var m = b.manifest();
        return new DatasetBundle("UNREAD-FIXTURE", new Manifest(m.schemaVersion(), m.datasetId(), m.releaseVersion(), synthetic ? null : "UNTRUSTED-TEST-REFERENCE", m.universityCode(), m.releaseType(), status, synthetic, List.of(), Map.of()), b.university(), b.sources(), b.courses(), b.subjects(), b.curricula());
    }

    static DatasetBundle withCore(DatasetBundle base, AssignmentPayload core) {
        var c = base.curricula().get(0);
        return withSemesters(base, List.of(new SemesterPayload(1, c.semesters().get(0).name(), List.of(), List.of(core)), c.semesters().get(1)));
    }

    static AssignmentPayload coreWith(DatasetBundle base, String credits, String max, String pass) {
        var a = base.curricula().get(0).semesters().get(0).assignments().get(0);
        return new AssignmentPayload(a.officialSubjectCode(), a.contextKey(), a.officialAssignmentCode(), a.officialSubjectName(), a.unitType(), a.requirementType(), a.isMandatoryOfficial(), bd(credits), max == null ? null : bd(max), pass == null ? null : bd(pass), a.electiveGroupCode(), a.displayOrder());
    }

    static DatasetBundle withSemesters(DatasetBundle b, List<SemesterPayload> sems) {
        var c = b.curricula().get(0);
        var updated = new CurriculumFile(c.schemaVersion(), c.universityCode(), c.courseCode(), c.versionNumber(), c.versionLabel(), c.schemeLabel(), c.academicYearRef(), c.durationSemesters(), c.syllabusSourceTitle(), c.syllabusSourceUrl(), c.sourceRefs(), sems);
        return new DatasetBundle("UNREAD-FIXTURE", b.manifest(), b.university(), b.sources(), b.courses(), b.subjects(), List.of(updated));
    }

    static DatasetBundle withGroupName(DatasetBundle b, String name) {
        var sems = b.curricula().get(0).semesters();
        var s = sems.get(1);
        var g = s.electiveGroups().get(0);
        return withSemesters(b, List.of(sems.get(0), new SemesterPayload(s.semesterNumber(), s.name(), List.of(new ElectiveGroupPayload(g.code(), name, g.minSelectCount(), g.maxSelectCount(), g.requiredCredits())), s.assignments())));
    }

    static Path write(Path root, DatasetBundle b) throws Exception {
        Files.createDirectories(root);
        Map<String, String> hashes = new LinkedHashMap<>();
        writeFile(root, "university.json", new UniversityFile("1.0.0", b.university()), hashes);
        writeFile(root, "sources.json", new SourcesFile("1.0.0", b.university().code(), b.sources()), hashes);
        if (!b.courses().isEmpty()) writeFile(root, "courses.json", new CoursesFile("1.0.0", b.university().code(), b.courses()), hashes);
        if (!b.subjects().isEmpty()) writeFile(root, "subjects.json", new SubjectsFile("1.0.0", b.university().code(), b.subjects()), hashes);
        for (CurriculumFile cur : b.curricula()) writeFile(root, "curricula/" + cur.courseCode() + "/v" + cur.versionNumber() + ".json", cur, hashes);
        var m = b.manifest();
        JSON.writeValue(root.resolve("manifest.json").toFile(), new Manifest(m.schemaVersion(), m.datasetId(), m.releaseVersion(), m.academicCertificationRef(), m.universityCode(), m.releaseType(), m.status(), m.synthetic(), List.copyOf(hashes.keySet()), hashes));
        return root;
    }

    static DatasetBundle read(Path root, DatasetBundle b) throws Exception { return new DatasetContractReader().readAndVerify(write(root, b)); }

    private static void writeFile(Path root, String rel, Object payload, Map<String, String> hashes) throws Exception {
        Path file = root.resolve(rel); Files.createDirectories(file.getParent());
        byte[] bytes = JSON.writeValueAsBytes(payload); Files.write(file, bytes); hashes.put(rel, DatasetContractReader.sha256Hex(bytes));
    }

    static void replacePayloadAndRehash(Path root, String rel, byte[] bytes) throws Exception {
        Files.write(root.resolve(rel), bytes);
        var m = JSON.readValue(root.resolve("manifest.json").toFile(), Manifest.class);
        Map<String, String> hashes = new LinkedHashMap<>(m.checksums()); hashes.put(rel, DatasetContractReader.sha256Hex(bytes));
        List<String> included = new ArrayList<>(m.includedFiles()); if (!included.contains(rel)) included.add(rel);
        JSON.writeValue(root.resolve("manifest.json").toFile(), new Manifest(m.schemaVersion(), m.datasetId(), m.releaseVersion(), m.academicCertificationRef(), m.universityCode(), m.releaseType(), m.status(), m.synthetic(), included, hashes));
    }
}
