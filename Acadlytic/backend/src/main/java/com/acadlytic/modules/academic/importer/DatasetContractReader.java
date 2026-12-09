package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

public class DatasetContractReader {

    private static final Pattern SHA256_HEX = Pattern.compile("^[0-9a-fA-F]{64}$");
    private final ObjectMapper strictMapper;

    public DatasetContractReader() {
        this.strictMapper = JsonMapper.builder()
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .build();
    }

    public DatasetBundle readAndVerify(Path datasetRoot) throws IOException {
        Path realRoot = datasetRoot.toRealPath();
        Path manifestPath = resolveSafe(realRoot, "manifest.json");
        byte[] manifestBytes = Files.readAllBytes(manifestPath);
        Manifest manifest = parseStrict(manifestBytes, Manifest.class);
        if (manifest == null || !"1.0.0".equals(manifest.schemaVersion())) throw new IllegalArgumentException("Unsupported manifest schema version");

        if (manifest.includedFiles() == null || manifest.includedFiles().isEmpty()) {
            throw new IllegalArgumentException("Manifest includedFiles is required.");
        }
        if (manifest.checksums() == null || manifest.checksums().isEmpty()) {
            throw new IllegalArgumentException("Manifest checksums are required.");
        }

        Set<String> includedSet = new LinkedHashSet<>(manifest.includedFiles());
        for (String rel : includedSet) {
            if (!isPayload(rel)) throw new IllegalArgumentException("Unexpected manifest payload: " + rel);
        }
        try (var paths = Files.walk(realRoot)) {
            for (Path file : paths.toList()) {
                if (Files.isSymbolicLink(file)) throw new IllegalArgumentException("Symbolic link in dataset tree");
                if (Files.isDirectory(file)) continue;
                String rel = realRoot.relativize(file).toString().replace('\\', '/');
                if (!rel.equals("manifest.json") && !includedSet.contains(rel)) {
                    throw new IllegalArgumentException("Unlisted file in release: " + rel);
                }
            }
        }
        if (includedSet.size() != manifest.includedFiles().size()) {
            throw new IllegalArgumentException("Duplicate entries in manifest includedFiles.");
        }
        if (!includedSet.equals(manifest.checksums().keySet())) {
            throw new IllegalArgumentException("Manifest includedFiles and checksums keys must match 1:1.");
        }

        Map<String, byte[]> snapshots = new LinkedHashMap<>();
        Set<Path> realPaths = new HashSet<>();
        for (String rel : includedSet) {
            String expectedHash = manifest.checksums().get(rel);
            if (expectedHash == null || !SHA256_HEX.matcher(expectedHash).matches()) {
                throw new IllegalArgumentException("Invalid SHA-256 format for " + rel);
            }
            Path p = resolveSafe(realRoot, rel);
            if (!realPaths.add(p.toRealPath())) throw new IllegalArgumentException("Duplicate real payload path: " + rel);
            byte[] bytes = Files.readAllBytes(p);
            String actual = sha256Hex(bytes);
            if (!actual.equalsIgnoreCase(expectedHash)) {
                throw new IllegalArgumentException("SHA-256 mismatch for " + rel);
            }
            snapshots.put(rel, bytes);
        }

        if (!snapshots.containsKey("university.json") || !snapshots.containsKey("sources.json")) {
            throw new IllegalArgumentException("university.json and sources.json are required in manifest.");
        }
        UniversityFile uFile = parseStrict(snapshots.get("university.json"), UniversityFile.class);
        verifySchemaAndUniv(manifest.schemaVersion(), manifest.universityCode(), uFile.schemaVersion(),
                uFile.v14Fields() != null ? uFile.v14Fields().code() : null, "university.json");

        List<SourceEntry> sources = List.of();
        if (snapshots.containsKey("sources.json")) {
            SourcesFile sf = parseStrict(snapshots.get("sources.json"), SourcesFile.class);
            verifySchemaAndUniv(manifest.schemaVersion(), manifest.universityCode(), sf.schemaVersion(), sf.universityCode(), "sources.json");
            sources = requireRecords(sf.sources(), "sources.json");
        }

        List<CoursePayload> courses = List.of();
        if (snapshots.containsKey("courses.json")) {
            CoursesFile cf = parseStrict(snapshots.get("courses.json"), CoursesFile.class);
            verifySchemaAndUniv(manifest.schemaVersion(), manifest.universityCode(), cf.schemaVersion(), cf.universityCode(), "courses.json");
            courses = requireRecords(cf.courses(), "courses.json");
        }

        List<SubjectPayload> subjects = List.of();
        if (snapshots.containsKey("subjects.json")) {
            SubjectsFile sf = parseStrict(snapshots.get("subjects.json"), SubjectsFile.class);
            verifySchemaAndUniv(manifest.schemaVersion(), manifest.universityCode(), sf.schemaVersion(), sf.universityCode(), "subjects.json");
            subjects = requireRecords(sf.subjects(), "subjects.json");
        }

        List<CurriculumFile> curricula = new ArrayList<>();
        for (Map.Entry<String, byte[]> entry : snapshots.entrySet()) {
            String rel = entry.getKey();
            if (rel.startsWith("curricula/") && rel.endsWith(".json")) {
                CurriculumFile cur = parseStrict(entry.getValue(), CurriculumFile.class);
                if (!Objects.equals(rel.split("/")[1], cur.courseCode())) throw new IllegalArgumentException("Curriculum path/course mismatch: " + rel);
                verifySchemaAndUniv(manifest.schemaVersion(), manifest.universityCode(), cur.schemaVersion(), cur.universityCode(), rel);
                curricula.add(cur);
            }
        }

        return new DatasetBundle(sha256Hex(manifestBytes), manifest, uFile.v14Fields(), sources, courses, subjects, curricula);
    }

    private static <T> List<T> requireRecords(List<T> records, String file) {
        if (records == null || records.isEmpty()) throw new IllegalArgumentException("Empty or missing records in " + file);
        return List.copyOf(records);
    }

    private static boolean isPayload(String path) {
        return path != null && (Set.of("university.json", "sources.json", "courses.json", "subjects.json").contains(path)
                || path.matches("curricula/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+\\.json"));
    }

    private <T> T parseStrict(byte[] bytes, Class<T> type) throws IOException {
        try {
            String utf8 = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            T result = strictMapper.readValue(utf8, type);
            if (result == null) throw new IllegalArgumentException("Null JSON root");
            return result;
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Malformed UTF-8 in dataset payload", e);
        }
    }

    private static void verifySchemaAndUniv(String mSchema, String mUniv, String fSchema, String fUniv, String file) {
        if (!Objects.equals(mSchema, fSchema)) {
            throw new IllegalArgumentException("Schema version mismatch in " + file + ": " + fSchema);
        }
        if (!Objects.equals(mUniv, fUniv)) {
            throw new IllegalArgumentException("University code mismatch in " + file + ": " + fUniv);
        }
    }

    public static Path resolveSafe(Path realRoot, String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank() || Path.of(relativePath).isAbsolute()
                || relativePath.contains("..") || relativePath.contains("\\")) {
            throw new IllegalArgumentException("Unsafe dataset path: " + relativePath);
        }
        Path current = realRoot;
        for (Path part : Path.of(relativePath)) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) {
                throw new IllegalArgumentException("Symbolic link not permitted in dataset path: " + relativePath);
            }
        }
        Path resolved = current.normalize();
        if (!resolved.startsWith(realRoot) || !Files.exists(resolved) || !Files.isRegularFile(resolved)) {
            throw new IllegalArgumentException("Invalid or missing dataset file: " + relativePath);
        }
        if (!resolved.toRealPath().startsWith(realRoot)) {
            throw new IllegalArgumentException("Real path escapes dataset root: " + relativePath);
        }
        return resolved;
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
