package com.acadlytic.modules.results;

import com.acadlytic.modules.results.importing.ResultParserProperties;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SharedDatasetStage1VerificationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static Path datasetRoot() {
        Path p = Path.of("..", "testing", "shared-dataset").toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            p = Path.of("testing", "shared-dataset").toAbsolutePath().normalize();
        }
        return p;
    }

    /**
     * Fail-closed isolation guard: rejects persistent port 3306, schema 'acadlytic',
     * or non-temporary datadirs before any fixture load.
     */
    static void assertDisposableDatabaseTarget(String jdbcUrl, String schema, Path datadir) {
        if (jdbcUrl == null || schema == null || datadir == null) {
            throw new IllegalArgumentException("Database target metadata is required.");
        }
        String normalizedUrl = jdbcUrl.toLowerCase();
        if (!normalizedUrl.startsWith("jdbc:mysql://127.0.0.1:") && !normalizedUrl.startsWith("jdbc:mysql://localhost:")) {
            throw new SecurityException("Refusing non-loopback target: " + jdbcUrl);
        }
        if (normalizedUrl.contains(":3306/") || normalizedUrl.endsWith(":3306")) {
            throw new SecurityException("Refusing persistent MySQL port 3306: " + jdbcUrl);
        }
        if ("acadlytic".equalsIgnoreCase(schema.trim())) {
            throw new SecurityException("Refusing persistent schema name 'acadlytic'.");
        }
        Path tmp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
        if (!datadir.toAbsolutePath().normalize().startsWith(tmp)) {
            throw new SecurityException("Refusing non-temporary datadir: " + datadir);
        }
    }

    @Test
    void manifestReferentialIntegrityAndArtifactChecksumsMatch() throws Exception {
        Path root = datasetRoot();
        JsonNode manifest = JSON.readTree(Files.readString(root.resolve("manifest.json")));

        assertThat(manifest.get("datasetVersion").asText()).isEqualTo("1.0.0");
        assertThat(manifest.get("schemaBaseline").asText()).isEqualTo("V22");
        assertThat(manifest.get("authoritativeCalculationsIncluded").asBoolean()).isFalse();

        JsonNode academics = JSON.readTree(Files.readString(root.resolve("data/colleges_and_academics.json")));
        JsonNode students = JSON.readTree(Files.readString(root.resolve("data/students_and_allocations.json")));

        Set<String> collegeKeys = new HashSet<>();
        academics.get("colleges").forEach(c -> collegeKeys.add(c.get("collegeKey").asText()));
        assertThat(collegeKeys).hasSize(3);

        Set<String> courseKeys = new HashSet<>();
        academics.get("courses").forEach(c -> {
            assertThat(collegeKeys).contains(c.get("collegeKey").asText());
            courseKeys.add(c.get("courseKey").asText());
        });
        assertThat(courseKeys).hasSize(6);

        assertThat(students.get("students")).hasSize(60);
        students.get("students").forEach(s -> {
            assertThat(collegeKeys).contains(s.get("collegeKey").asText());
            assertThat(courseKeys).contains(s.get("courseKey").asText());
        });

        JsonNode checksums = manifest.get("artifactChecksumsSha256");
        assertThat(checksums.size()).isEqualTo(6);
        var fields = checksums.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            byte[] bytes = Files.readAllBytes(root.resolve(entry.getKey()));
            assertThat(ResultSpreadsheetParser.sha256Hex(bytes)).isEqualTo(entry.getValue().asText());
        }
    }

    @Test
    void allGeneratedCsvAndXlsxArtifactsParseWithResultSpreadsheetParser() throws Exception {
        Path root = datasetRoot();
        ResultSpreadsheetParser parser = new ResultSpreadsheetParser(new ResultParserProperties());

        List<String> files = List.of(
                "files/long_results.csv",
                "files/long_results.xlsx",
                "files/wide_results.xlsx",
                "files/grouped_headers_results.xlsx",
                "files/mixed_context_partial_release.xlsx",
                "files/corrected_reimport_v2.xlsx");

        for (String rel : files) {
            byte[] bytes = Files.readAllBytes(root.resolve(rel));
            String filename = Path.of(rel).getFileName().toString();
            var inspection = parser.inspect(bytes, filename);
            assertThat(inspection.sheets()).isNotEmpty();
            var sheetName = inspection.sheets().getFirst().name();
            int headerDepth = rel.contains("grouped_headers") ? 2 : 1;
            var workbook = parser.parseForMapping(bytes, filename, List.of(sheetName), 1, headerDepth);
            assertThat(workbook.parsedSheets()).hasSize(1);
            assertThat(workbook.parsedSheets().getFirst().rows()).isNotEmpty();
        }
    }

    @Test
    void failClosedIsolationGuardRejectsPersistentDatabaseTarget() {
        Path validTmpDir = Path.of(System.getProperty("java.io.tmpdir"), "acadlytic-ds-test", "data");
        Path persistentDir = Path.of("C:", "ProgramData", "MySQL", "MySQL Server 8.4", "Data");

        assertThatThrownBy(() -> assertDisposableDatabaseTarget(
                "jdbc:mysql://127.0.0.1:3306/acadlytic", "acadlytic_ds", validTmpDir))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("3306");

        assertThatThrownBy(() -> assertDisposableDatabaseTarget(
                "jdbc:mysql://127.0.0.1:33375/acadlytic", "acadlytic", validTmpDir))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("acadlytic");

        assertThatThrownBy(() -> assertDisposableDatabaseTarget(
                "jdbc:mysql://127.0.0.1:33375/acadlytic_ds", "acadlytic_ds", persistentDir))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("non-temporary");

        assertDisposableDatabaseTarget("jdbc:mysql://127.0.0.1:33375/acadlytic_ds", "acadlytic_ds", validTmpDir);
    }
}
