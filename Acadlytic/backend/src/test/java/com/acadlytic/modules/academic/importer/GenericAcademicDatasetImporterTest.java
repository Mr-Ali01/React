package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.acadlytic.modules.academic.importer.SyntheticDatasetFixtures.*;

class GenericAcademicDatasetImporterTest {
    @TempDir Path tempDir;
    private final DatasetContractReader reader = new DatasetContractReader();
    private final DatasetContractValidator validator = new DatasetContractValidator();

    @Test void canonicalSnapshotAndIntegrityChecks() throws Exception {
        Path valid = write(tempDir.resolve("valid"), full("SYN"));
        DatasetBundle bundle = reader.readAndVerify(valid);
        assertEquals(1, bundle.curricula().get(0).versionNumber());
        assertTrue(validator.validate(bundle, false, Set.of(), Set.of()).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> bundle.curricula().clear());
        assertThrows(UnsupportedOperationException.class, () -> bundle.curricula().get(0).semesters().get(0).assignments().clear());
        Files.writeString(valid.resolve("university.json"), "{}", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(valid));

        Path missing = write(tempDir.resolve("missing"), full("SYN"));
        Files.delete(missing.resolve("subjects.json"));
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(missing));
        Path extra = write(tempDir.resolve("extra"), full("SYN"));
        Files.writeString(extra.resolve("extra.json"), "{}", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(extra));
        replacePayloadAndRehash(extra, "extra.json", "{}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(extra));
        Path mismatch = write(tempDir.resolve("mismatch"), full("SYN"));
        String manifest = Files.readString(mismatch.resolve("manifest.json"));
        Files.writeString(mismatch.resolve("manifest.json"), manifest.replace("\"includedFiles\":[\"university.json\",", "\"includedFiles\":["));
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(mismatch));
    }

    @Test void strictJsonCrossFileIdentityAndUnsafePathChecks() throws Exception {
        Path root = write(tempDir.resolve("strict"), full("SYN"));
        String original = Files.readString(root.resolve("university.json"));
        replacePayloadAndRehash(root, "university.json", ("{\"schemaVersion\":\"1.0.0\"," + original.substring(1)).getBytes(StandardCharsets.UTF_8));
        assertThrows(Exception.class, () -> reader.readAndVerify(root));
        replacePayloadAndRehash(root, "university.json", (original + " {}").getBytes(StandardCharsets.UTF_8));
        assertThrows(Exception.class, () -> reader.readAndVerify(root));
        replacePayloadAndRehash(root, "university.json", ("{\"unexpected\":1," + original.substring(1)).getBytes(StandardCharsets.UTF_8));
        assertThrows(Exception.class, () -> reader.readAndVerify(root));
        replacePayloadAndRehash(root, "university.json", new byte[]{(byte) 0xC3, (byte) 0x28});
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(root));
        replacePayloadAndRehash(root, "university.json", original.replace("\"code\":\"SYN\"", "\"code\":\"OTHER\"").getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(root));
        assertThrows(IllegalArgumentException.class, () -> DatasetContractReader.resolveSafe(root.toRealPath(), "../outside.json"));
        assertThrows(IllegalArgumentException.class, () -> DatasetContractReader.resolveSafe(root.toRealPath(), root.resolve("university.json").toAbsolutePath().toString()));
    }

    @Test void rejectsIntermediateSymlinkWhenFilesystemSupportsIt() throws Exception {
        Path root = write(tempDir.resolve("link"), full("SYN"));
        Path outside = tempDir.resolve("outside");
        Files.move(root.resolve("curricula"), outside);
        try { Files.createSymbolicLink(root.resolve("curricula"), outside.toAbsolutePath()); }
        catch (Exception ex) { Assumptions.assumeTrue(false, "Local filesystem does not permit symbolic-link creation"); }
        assertThrows(IllegalArgumentException.class, () -> reader.readAndVerify(root));
    }

    @Test void rejectsUnreadyReleasesAndUnresolvedDependencies() {
        DatasetBundle b = full("SYN");
        assertTrue(errors(withManifest(b, "RESEARCH_ONLY", true)).stream().anyMatch(e -> e.contains("readiness")));
        assertTrue(errors(withManifest(b, "UNKNOWN", true)).stream().anyMatch(e -> e.contains("readiness")));
        assertFalse(validator.validate(b, true, Set.of(), Set.of()).isEmpty());
        assertFalse(errors(release(b, "UNIVERSITY_ONLY", b.courses(), b.subjects(), b.curricula())).isEmpty());
        DatasetBundle inc = release(b, "CURRICULUM_FULL", List.of(), List.of(), b.curricula());
        assertFalse(errors(inc).isEmpty());
        assertTrue(validator.validate(inc, false, Set.of("CS101"), Set.of("SUB1::CS", "SUB2::CS", "SUB3::CS")).isEmpty());
        DatasetBundle noSources = new DatasetBundle("UNREAD", b.manifest(), b.university(), List.of(), b.courses(), b.subjects(), b.curricula());
        assertFalse(errors(noSources).isEmpty());
        DatasetBundle duplicateCourse = new DatasetBundle("UNREAD", b.manifest(), b.university(), b.sources(), List.of(b.courses().get(0), b.courses().get(0)), b.subjects(), b.curricula());
        assertTrue(errors(duplicateCourse).stream().anyMatch(e -> e.contains("duplicate course")));
    }

    @Test void validatesExactV14CreditsMarksAssignmentsAndElectives() {
        DatasetBundle b = full("SYN");
        assertTrue(errors(b).isEmpty());
        assertTrue(errors(withCore(b, coreWith(b, "100.00", "100.00", null))).stream().anyMatch(e -> e.contains("Invalid credits")));
        assertTrue(errors(withCore(b, coreWith(b, "4.001", "100.00", null))).stream().anyMatch(e -> e.contains("Invalid credits")));
        assertTrue(errors(withCore(b, coreWith(b, "4.00", "10000.00", null))).stream().anyMatch(e -> e.contains("maxMarks")));
        assertTrue(errors(withCore(b, coreWith(b, "4.00", null, "40.00"))).stream().anyMatch(e -> e.contains("passingMarks")));
        assertTrue(errors(withCore(b, coreWith(b, "4.00", "100.00", "101.00"))).stream().anyMatch(e -> e.contains("passingMarks")));
        assertTrue(errors(withCore(b, coreWith(b, "4.00", "100.00", null))).isEmpty());
        var sems = b.curricula().get(0).semesters();
        var s2 = sems.get(1);
        var infeasible = new SemesterPayload(2, s2.name(), List.of(new ElectiveGroupPayload("EG1", "Elective", 1, 1, bd("4.00"))), s2.assignments());
        assertTrue(errors(withSemesters(b, List.of(sems.get(0), infeasible))).stream().anyMatch(e -> e.contains("Elective feasibility failed")));
        assertFalse(errors(withSemesters(b, List.of(sems.get(0)))).isEmpty());
        var duplicate = new SemesterPayload(2, s2.name(), s2.electiveGroups(), List.of(s2.assignments().get(0), s2.assignments().get(0)));
        assertTrue(errors(withSemesters(b, List.of(sems.get(0), duplicate))).stream().anyMatch(e -> e.contains("Duplicate assignment")));
    }

    private List<String> errors(DatasetBundle b) { return validator.validate(b, false, Set.of(), Set.of()); }
}
