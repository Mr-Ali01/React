package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MvpAcademicDefaultsValidationTest {

    private static final Path REPO_ROOT = Path.of("").toAbsolutePath().getFileName().toString().equals("backend")
            ? Path.of("").toAbsolutePath().getParent()
            : Path.of("").toAbsolutePath();
    private static final Path PACKAGE_DIR = REPO_ROOT.resolve("datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1");
    private static final Path HANDOFF_52 = REPO_ROOT.resolve("docs/academic-catalog-expansion/research-handoff/existing_52_courses.json");

    private final DatasetContractReader reader = new DatasetContractReader();
    private final DatasetContractValidator validator = new DatasetContractValidator();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void validatesAll14CurriculaSubjectOnlyAndMergedV11ReleaseAgainst52Courses(@TempDir Path tempDir) throws Exception {
        Set<String> existing52SourceCodes = load52CourseCodes();
        assertEquals(104, existing52SourceCodes.size());

        JsonNode summary = mapper.readTree(PACKAGE_DIR.resolve("summary.json").toFile());
        assertEquals(14, summary.get("completeSemesterCandidates").asInt());

        int idx = 0;
        for (JsonNode courseNode : summary.get("completeCourses")) {
            String courseCode = courseNode.asText();
            Path outDir = tempDir.resolve("single-" + (idx++) + "-" + courseCode);
            runPrepareRelease(outDir, List.of("--course", courseCode, "--dataset-id", "TEST-" + courseCode));

            DatasetBundle bundle = reader.readAndVerify(outDir);
            List<String> errors = validator.validate(bundle, true, existing52SourceCodes, Set.of());
            assertTrue(errors.isEmpty(), () -> "Validation errors for " + courseCode + ": " + errors);
            assertEquals("CURRICULUM_FULL", bundle.manifest().releaseType());
            assertEquals(1, bundle.curricula().size());
        }

        Path subjectOnlyDir = tempDir.resolve("subject-only");
        runPrepareRelease(subjectOnlyDir, List.of("--include-subject-only", "--dataset-id", "TEST-SUBJECT-ONLY"));
        DatasetBundle subjBundle = reader.readAndVerify(subjectOnlyDir);
        List<String> subjErrors = validator.validate(subjBundle, true, existing52SourceCodes, Set.of());
        assertTrue(subjErrors.isEmpty(), () -> "Subject-only validation errors: " + subjErrors);
        assertEquals("SUBJECT_CATALOG", subjBundle.manifest().releaseType());
        assertEquals(106, subjBundle.subjects().size());
        assertTrue(subjBundle.curricula().isEmpty());

        Path mergedDir = tempDir.resolve("merged-all");
        runPrepareRelease(mergedDir, List.of("--all-courses", "--include-subject-only", "--dataset-id", "TEST-MERGED-ALL"));
        DatasetBundle mergedBundle = reader.readAndVerify(mergedDir);
        List<String> mergedErrors = validator.validate(mergedBundle, true, existing52SourceCodes, Set.of());
        assertTrue(mergedErrors.isEmpty(), () -> "Merged release validation errors: " + mergedErrors);
        assertEquals(14, mergedBundle.curricula().size());
        assertEquals(740, mergedBundle.subjects().size());
        int totalSemesters = mergedBundle.curricula().stream().mapToInt(c -> c.semesters().size()).sum();
        int totalAssignments = mergedBundle.curricula().stream()
                .flatMap(c -> c.semesters().stream())
                .mapToInt(s -> s.assignments().size())
                .sum();
        assertEquals(72, totalSemesters);
        assertEquals(634, totalAssignments);
    }

    private Set<String> load52CourseCodes() throws Exception {
        JsonNode root = mapper.readTree(HANDOFF_52.toFile());
        Set<String> codes = new HashSet<>();
        for (JsonNode c : root.get("courses")) {
            codes.add(c.get("source_course_code").asText().toUpperCase());
            codes.add(c.get("canonical_code").asText().toUpperCase());
        }
        return codes;
    }

    private void runPrepareRelease(Path outDir, List<String> extraArgs) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add("python");
        cmd.add(PACKAGE_DIR.resolve("prepare_release.py").toString());
        cmd.addAll(extraArgs);
        cmd.add("--certification-ref");
        cmd.add("LOCAL-TEST-VALIDATION-ONLY");
        cmd.add("--reviewed-reference-defaults");
        cmd.add("--out");
        cmd.add(outDir.toString());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(PACKAGE_DIR.toFile());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes());
        int exit = p.waitFor();
        assertEquals(0, exit, () -> "prepare_release.py failed: " + output);
        assertTrue(Files.exists(outDir.resolve("manifest.json")));
    }
}
