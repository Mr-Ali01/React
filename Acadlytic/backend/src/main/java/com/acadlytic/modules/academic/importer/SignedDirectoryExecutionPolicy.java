package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.importer.GenericAcademicDatasetImporter.VerifiedDbTarget;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** Explicit isolated CLI only. Trust directory and signing key are provisioned by the local operator, never by a dataset. */
public final class SignedDirectoryExecutionPolicy implements ImportExecutionPolicy {
    private static final Pattern REF = Pattern.compile("[A-Za-z0-9_-]{1,100}");
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private static final ObjectMapper JSON = JsonMapper.builder()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).build();
    public record Grant(String authorizationRef, String operatorId, String datasetId, int releaseVersion,
                        String datasetFingerprint, VerifiedDbTarget target, String backupPath, String backupSha256,
                        String restoreEvidenceRef, String dryRunPlanSha256, String expiresAt, boolean maintenanceConfirmed) {}
    private final Path root;
    private final Grant grant;
    private final TrustedExecutionAuthorization authorization;
    private final String grantHash;
    private boolean reserved;
    private DatasetBundle reservedBundle;

    private SignedDirectoryExecutionPolicy(Path root, Grant grant, String grantHash) {
        this.root = root; this.grant = grant; this.grantHash = grantHash;
        this.authorization = new TrustedExecutionAuthorization(grant.operatorId(), grant.authorizationRef(), grant.datasetFingerprint(), grant.target().schema(), ImportMode.EXECUTE, Instant.parse(grant.expiresAt()), grant.restoreEvidenceRef(), false);
    }
    public static SignedDirectoryExecutionPolicy load(Path trustedRoot, String ref) throws Exception {
        if (ref == null || !REF.matcher(ref).matches()) throw new IllegalArgumentException("Invalid authorization reference");
        Path root = trustedRoot.toRealPath();
        Path authority = safeDirectory(root, "authority");
        safeDirectory(root, "receipts");
        byte[] bytes = Files.readAllBytes(safeFile(authority, ref + ".json"));
        byte[] sig = Base64.getDecoder().decode(Files.readString(safeFile(authority, ref + ".sig")).strip());
        String key = Files.readString(safeFile(authority, "operator-public.pem")).replace("-----BEGIN PUBLIC KEY-----", "").replace("-----END PUBLIC KEY-----", "").replaceAll("\\s", "");
        PublicKey pub = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(key)));
        if (!(pub instanceof java.security.interfaces.RSAPublicKey rsa) || rsa.getModulus().bitLength() < 2048) throw new SecurityException("RSA key too small");
        Signature verifier = Signature.getInstance("SHA256withRSA"); verifier.initVerify(pub); verifier.update(bytes);
        if (!verifier.verify(sig)) throw new SecurityException("Invalid authorization signature");
        Grant g = JSON.readValue(bytes, Grant.class);
        if (!ref.equals(g.authorizationRef()) || !nonblank(g.operatorId()) || !nonblank(g.datasetId()) || g.releaseVersion() < 1
                || !hash(g.datasetFingerprint()) || !hash(g.backupSha256()) || !hash(g.dryRunPlanSha256()) || !nonblank(g.restoreEvidenceRef())
                || !g.maintenanceConfirmed() || g.target() == null || !hash(g.target().migrationFingerprint())
                || !nonblank(g.backupPath()) || !Path.of(g.backupPath()).isAbsolute()
                || !nonblank(g.target().schema()) || !nonblank(g.target().hostname()) || !nonblank(g.target().serverUuid()) || !nonblank(g.target().version())
                || g.target().port() < 1 || g.target().endpoint() == null || !g.target().endpoint().matches("jdbc:mysql://(?:localhost|127\\.0\\.0\\.1|\\[::1\\]):[0-9]+/[A-Za-z0-9_]+")) throw new SecurityException("Incomplete or unsupported local directory grant");
        Instant expires = Instant.parse(g.expiresAt());
        if (!expires.isAfter(Instant.now()) || expires.isAfter(Instant.now().plusSeconds(3600))) throw new SecurityException("Grant expired or exceeds one hour lifetime");
        var policy = new SignedDirectoryExecutionPolicy(root, g, DatasetContractReader.sha256Hex(bytes));
        if (!policy.backupMatches() || Files.exists(policy.attemptPath(), LinkOption.NOFOLLOW_LINKS)) throw new SecurityException("Backup mismatch or authorization already attempted");
        return policy;
    }
    private static Path safeDirectory(Path root, String name) throws Exception {
        Path p = root.resolve(name);
        if (Files.isSymbolicLink(p) || !Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) || !p.toRealPath().getParent().equals(root)) throw new SecurityException("Invalid trusted directory");
        return p.toRealPath();
    }
    private static Path safeFile(Path root, String name) throws Exception {
        Path p = root.resolve(name);
        if (Files.isSymbolicLink(p) || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) || !p.toRealPath().getParent().equals(root)) throw new SecurityException("Invalid trust file");
        return p;
    }
    private static boolean nonblank(String s) { return s != null && !s.isBlank(); }
    private static boolean hash(String s) { return s != null && HASH.matcher(s).matches(); }
    private boolean backupMatches() {
        try {
            Path p = Path.of(grant.backupPath());
            if (Files.isSymbolicLink(p) || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) || Files.size(p) == 0) return false;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(p)) { byte[] buf = new byte[65536]; int n; while ((n = in.read(buf)) != -1) md.update(buf, 0, n); }
            return grant.backupSha256().equals(HexFormat.of().formatHex(md.digest()));
        } catch (Exception ex) { return false; }
    }
    private static final Set<String> ALLOWED_RELEASE_TYPES = Set.of(
            "UNIVERSITY_ONLY", "DIRECTORY_ONLY", "SUBJECT_CATALOG", "CURRICULUM_FULL");
    private static final Set<String> CURRICULUM_ENTITIES = Set.of(
            "CentralSubject", "CentralCurriculum", "CentralSemester",
            "CentralElectiveGroup", "CentralCurriculumSubject");

    public boolean matchesBundle(DatasetBundle b) {
        String rt = b.manifest().releaseType();
        if (b.manifest().synthetic() || !"CANONICAL_READY".equals(b.manifest().status())
                || rt == null || !ALLOWED_RELEASE_TYPES.contains(rt)) {
            return false;
        }
        boolean shapeOk = switch (rt) {
            case "UNIVERSITY_ONLY" -> b.courses().isEmpty() && b.subjects().isEmpty() && b.curricula().isEmpty();
            case "DIRECTORY_ONLY" -> !b.courses().isEmpty() && b.subjects().isEmpty() && b.curricula().isEmpty();
            case "SUBJECT_CATALOG" -> !b.subjects().isEmpty() && b.curricula().isEmpty();
            case "CURRICULUM_FULL" -> !b.curricula().isEmpty();
            default -> false;
        };
        return shapeOk
                && grant.datasetId().equals(b.manifest().datasetId())
                && Objects.equals(grant.releaseVersion(), b.manifest().releaseVersion())
                && grant.datasetFingerprint().equals(b.datasetFingerprint());
    }
    public boolean matchesDryRun(DatasetBundle b, VerifiedDbTarget target, ImportReport report) {
        return matchesBundle(b) && permitsSharedTarget(target) && backupMatches() && report.valid() && report.mode() == ImportMode.DRY_RUN
                && "DRY_RUN_NO_MUTATION".equals(report.transactionOutcome()) && report.actualOperations().isEmpty()
                && report.datasetFingerprint().equals(b.datasetFingerprint()) && report.verifiedTargetDatabase().equals(target.description())
                && grant.dryRunPlanSha256().equals(planFingerprint(report.plannedOperations()));
    }
    public static String planFingerprint(List<OperationDetail> plan) {
        try {
            List<OperationDetail> sorted = plan.stream().sorted(Comparator.comparing(OperationDetail::entity).thenComparing(OperationDetail::identity).thenComparing(o -> o.operation().name()).thenComparing(OperationDetail::reason)).toList();
            return DatasetContractReader.sha256Hex(JSON.writeValueAsBytes(sorted));
        } catch (Exception ex) { throw new IllegalArgumentException("Plan cannot be fingerprinted", ex); }
    }
    public TrustedExecutionAuthorization authorization() { return authorization; }
    @Override public boolean permitsSharedTarget(VerifiedDbTarget target) { return grant.target().equals(target) && authorization.expiresAt().isAfter(Instant.now()); }
    @Override public boolean permits(DatasetBundle bundle, VerifiedDbTarget target, TrustedExecutionAuthorization auth) {
        return reserved && reservedBundle == bundle && auth == authorization && matchesBundle(bundle) && permitsSharedTarget(target) && backupMatches();
    }
    @Override public boolean permitsPlan(DatasetBundle bundle, VerifiedDbTarget target, TrustedExecutionAuthorization auth, List<OperationDetail> plan) {
        if (!permits(bundle, target, auth) || !grant.dryRunPlanSha256().equals(planFingerprint(plan))) {
            return false;
        }
        String rt = bundle.manifest().releaseType();
        return plan.stream().allMatch(o -> permitsOperation(rt, o));
    }

    private static boolean permitsOperation(String releaseType, OperationDetail o) {
        if (o.operation() == OperationType.REJECT_CONFLICT) {
            return false;
        }
        boolean createOrSkip = o.operation() == OperationType.CREATE || o.operation() == OperationType.SKIP_IDENTICAL;
        boolean skipOnly = o.operation() == OperationType.SKIP_IDENTICAL;
        return switch (releaseType) {
            case "UNIVERSITY_ONLY" -> "University".equals(o.entity()) && createOrSkip;
            case "DIRECTORY_ONLY" -> Set.of("University", "CentralCourse").contains(o.entity()) && createOrSkip;
            case "SUBJECT_CATALOG" -> switch (o.entity()) {
                case "University", "CentralCourse" -> skipOnly;
                case "CentralSubject" -> createOrSkip;
                default -> false;
            };
            case "CURRICULUM_FULL" -> switch (o.entity()) {
                case "University", "CentralCourse" -> skipOnly;
                default -> CURRICULUM_ENTITIES.contains(o.entity()) && createOrSkip;
            };
            default -> false;
        };
    }
    private Path attemptPath() { return root.resolve("receipts").resolve(grant.authorizationRef() + ".attempt.json"); }
    public synchronized void reserveAttempt(DatasetBundle b, VerifiedDbTarget target, ImportReport dry) throws Exception {
        if (reserved || !matchesDryRun(b, target, dry)) throw new SecurityException("Fresh authorized dry-run required");
        writeNew(attemptPath(), JSON.writeValueAsBytes(Map.of("authorizationRef", grant.authorizationRef(), "operatorId", grant.operatorId(), "grantSha256", grantHash, "target", target, "datasetFingerprint", b.datasetFingerprint(), "backupSha256", grant.backupSha256(), "dryRunPlanSha256", grant.dryRunPlanSha256(), "startedAt", Instant.now().toString(), "outcome", "ATTEMPT_RESERVED_NO_RETRY")));
        reservedBundle = b;
        reserved = true;
    }
    public void recordOutcome(ImportReport report) throws Exception {
        if (!reserved) throw new SecurityException("Attempt not reserved");
        writeNew(root.resolve("receipts").resolve(grant.authorizationRef() + ".outcome.json"), JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(Map.of("authorizationRef", grant.authorizationRef(), "grantSha256", grantHash, "finishedAt", Instant.now().toString(), "report", report)));
    }
    private static void writeNew(Path path, byte[] bytes) throws Exception {
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes); while (buffer.hasRemaining()) channel.write(buffer); channel.force(true);
        }
    }
}
