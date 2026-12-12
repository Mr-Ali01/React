package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.importer.GenericAcademicDatasetImporter.VerifiedDbTarget;
import com.acadlytic.modules.academic.importer.SignedDirectoryExecutionPolicy.Grant;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import static com.acadlytic.modules.academic.importer.SyntheticDatasetFixtures.*;

/** Offline test-only checks. A signed fixture is not an academic certification or a real database authorization. */
final class SignedDirectoryPolicyChecks {
    private static final ObjectMapper JSON = new ObjectMapper();
    private int passed;
    private void check(boolean value, String label) { if (!value) throw new AssertionError(label); System.out.println("PASS " + (++passed) + " " + label); }
    @FunctionalInterface interface Checked { void run() throws Exception; }
    private void rejects(Checked c, String label) throws Exception { boolean denied=false; try { c.run(); } catch(Exception expected) { denied=true; } check(denied,label); }
    static KeyPair createAuthority(Path trust) throws Exception {
        Files.createDirectories(trust.resolve("authority")); Files.createDirectories(trust.resolve("receipts"));
        var gen = KeyPairGenerator.getInstance("RSA"); gen.initialize(2048); var key = gen.generateKeyPair();
        Files.writeString(trust.resolve("authority/operator-public.pem"), "-----BEGIN PUBLIC KEY-----\n" + Base64.getEncoder().encodeToString(key.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n");
        return key;
    }
    static Grant grant(String ref, DatasetBundle b, VerifiedDbTarget target, Path backup, ImportReport dry, Instant expiry) throws Exception {
        return new Grant(ref, "isolated-test-operator", b.manifest().datasetId(), b.manifest().releaseVersion(), b.datasetFingerprint(), target,
                backup.toAbsolutePath().toString(), DatasetContractReader.sha256Hex(Files.readAllBytes(backup)), "TEST-FIXTURE-NOT-RESTORE-EVIDENCE", SignedDirectoryExecutionPolicy.planFingerprint(dry.plannedOperations()), expiry.toString(), true);
    }
    static void sign(Path trust, Grant g, PrivateKey key) throws Exception {
        byte[] bytes = JSON.writeValueAsBytes(g); var sig = Signature.getInstance("SHA256withRSA"); sig.initSign(key); sig.update(bytes);
        Files.write(trust.resolve("authority").resolve(g.authorizationRef() + ".json"), bytes);
        Files.writeString(trust.resolve("authority").resolve(g.authorizationRef() + ".sig"), Base64.getEncoder().encodeToString(sig.sign()));
    }
    static DatasetBundle directoryFixture(String code) {
        var base = full(code);
        return withManifest(release(base,"DIRECTORY_ONLY",base.courses(),List.of(),List.of()),"CANONICAL_READY",false);
    }
    private static ImportReport dry(DatasetBundle b, VerifiedDbTarget t, List<OperationDetail> plan) {
        return new ImportReport(b.manifest().datasetId(), "1.0.0", b.university().code(), b.datasetFingerprint(), 1, b.manifest().academicCertificationRef(), false, t.description(), null, null, ImportMode.DRY_RUN, true, List.of(), Map.of(), List.of(), "DRY_RUN_NO_MUTATION", "DRY_RUN", plan, List.of(), List.of());
    }
    static int verify(Path root) throws Exception {
        return new SignedDirectoryPolicyChecks().run(root);
    }
    private int run(Path root) throws Exception {
        Path trust = root.resolve("trust"), backup = root.resolve("fixture-backup.sql");
        var key = createAuthority(trust); Files.writeString(backup,"-- Offline fixture only\n");
        DatasetBundle b = read(root.resolve("release"),directoryFixture("SIGNED_OFFLINE"));
        var target = new VerifiedDbTarget("acadlytic_test","fixture",3306,"8.0.36",UUID.randomUUID().toString(),"jdbc:mysql://localhost:33306/acadlytic_test","a".repeat(64));
        var other = new VerifiedDbTarget(target.schema(),target.hostname(),target.port(),target.version(),UUID.randomUUID().toString(),target.endpoint(),target.migrationFingerprint());
        var changedHistory = new VerifiedDbTarget(target.schema(),target.hostname(),target.port(),target.version(),target.serverUuid(),target.endpoint(),"b".repeat(64));
        var plan = List.of(new OperationDetail("University",b.university().code(),OperationType.CREATE,"CREATE"),new OperationDetail("CentralCourse",b.university().code()+"/CS101",OperationType.CREATE,"CREATE"));
        var changed = List.of(new OperationDetail("University",b.university().code(),OperationType.SKIP_IDENTICAL,"SKIP_IDENTICAL"),plan.get(1));
        var good = dry(b,target,plan); var g = grant("approved",b,target,backup,good,Instant.now().plusSeconds(600)); sign(trust,g,key.getPrivate());
        var policy = SignedDirectoryExecutionPolicy.load(trust,"approved");
        check(policy.matchesDryRun(b,target,good),"signed binding matches valid fixture plan");
        check(!policy.permits(b,target,policy.authorization()),"write denied before one-shot reservation");
        check(!policy.permitsSharedTarget(other),"different server UUID denied");
        check(!policy.permitsSharedTarget(changedHistory),"different Flyway checksum fingerprint denied");
        check(!policy.matchesDryRun(b,target,dry(b,target,changed)),"changed plan denied");
        check(!policy.matchesBundle(read(root.resolve("other"),directoryFixture("SIGNED_OTHER"))),"different release denied");
        check(!policy.matchesBundle(read(root.resolve("synthetic"),release(full("SYN"),"DIRECTORY_ONLY",full("SYN").courses(),List.of(),List.of()))),"synthetic release denied");
        check(!policy.matchesBundle(read(root.resolve("full"),withManifest(full("SIGNED_OFFLINE"),"CANONICAL_READY",false))),"FULL release denied");
        var subjBundle = read(root.resolve("subj"), withManifest(release(full("SIGNED_SUBJ"), "SUBJECT_CATALOG", List.of(), full("SIGNED_SUBJ").subjects(), List.of()), "CANONICAL_READY", false));
        var subjPlan = List.of(new OperationDetail("University", "SIGNED_SUBJ", OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL"), new OperationDetail("CentralSubject", "SIGNED_SUBJ/SUB1::CS", OperationType.CREATE, "CREATE"));
        var subjDry = dry(subjBundle, target, subjPlan);
        sign(trust, grant("subj-ok", subjBundle, target, backup, subjDry, Instant.now().plusSeconds(600)), key.getPrivate());
        var subjPolicy = SignedDirectoryExecutionPolicy.load(trust, "subj-ok");
        subjPolicy.reserveAttempt(subjBundle, target, subjDry);
        check(subjPolicy.permitsPlan(subjBundle, target, subjPolicy.authorization(), subjPlan), "SUBJECT_CATALOG authorized exact plan passes");
        var badSubjPlan = List.of(new OperationDetail("University", "SIGNED_SUBJ", OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL"), new OperationDetail("CentralCourse", "SIGNED_SUBJ/CS101", OperationType.CREATE, "CREATE"), subjPlan.get(1));
        check(!subjPolicy.permitsPlan(subjBundle, target, subjPolicy.authorization(), badSubjPlan), "SUBJECT_CATALOG rejects CentralCourse CREATE");

        var curBundle = read(root.resolve("cur"), withManifest(release(full("SIGNED_CUR"), "CURRICULUM_FULL", List.of(), full("SIGNED_CUR").subjects(), full("SIGNED_CUR").curricula()), "CANONICAL_READY", false));
        var curPlan = List.of(
                new OperationDetail("University", "SIGNED_CUR", OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL"),
                new OperationDetail("CentralSubject", "SIGNED_CUR/SUB1::CS", OperationType.CREATE, "CREATE"),
                new OperationDetail("CentralCurriculum", "SIGNED_CUR/CS101/v1", OperationType.CREATE, "CREATE"),
                new OperationDetail("CentralSemester", "SIGNED_CUR/CS101/v1/semester/1", OperationType.CREATE, "CREATE"),
                new OperationDetail("CentralElectiveGroup", "SIGNED_CUR/CS101/v1/semester/2/group/EG1", OperationType.CREATE, "CREATE"),
                new OperationDetail("CentralCurriculumSubject", "SIGNED_CUR/CS101/v1/semester/1/subject/SUB1::CS", OperationType.CREATE, "CREATE"));
        var curDry = dry(curBundle, target, curPlan);
        sign(trust, grant("cur-ok", curBundle, target, backup, curDry, Instant.now().plusSeconds(600)), key.getPrivate());
        var curPolicy = SignedDirectoryExecutionPolicy.load(trust, "cur-ok");
        curPolicy.reserveAttempt(curBundle, target, curDry);
        check(curPolicy.permitsPlan(curBundle, target, curPolicy.authorization(), curPlan), "CURRICULUM_FULL authorized exact plan passes");
        var badCurPlan = List.of(new OperationDetail("University", "SIGNED_CUR", OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL"), new OperationDetail("CentralCourse", "SIGNED_CUR/CS101", OperationType.CREATE, "CREATE"));
        check(!curPolicy.permitsPlan(curBundle, target, curPolicy.authorization(), badCurPlan), "CURRICULUM_FULL rejects CentralCourse CREATE");
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"../approved"),"authorization path traversal denied");
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"unknown"),"missing authorization denied");
        sign(trust,grant("expired",b,target,backup,good,Instant.now().minusSeconds(1)),key.getPrivate());
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"expired"),"expired signed grant denied");
        sign(trust,grant("long",b,target,backup,good,Instant.now().plusSeconds(7200)),key.getPrivate());
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"long"),"grant lifetime capped");
        Path json=trust.resolve("authority/approved.json"); byte[] original=Files.readAllBytes(json); Files.writeString(json,Files.readString(json)+" ");
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"approved"),"tampered signed bytes denied"); Files.write(json,original);
        var otherKey = KeyPairGenerator.getInstance("RSA"); otherKey.initialize(2048); sign(trust,g,otherKey.generateKeyPair().getPrivate());
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"approved"),"wrong signer denied"); sign(trust,g,key.getPrivate());
        Files.writeString(backup,"tampered"); rejects(()->SignedDirectoryExecutionPolicy.load(trust,"approved"),"changed backup denied at load");
        check(!policy.matchesDryRun(b,target,good),"changed backup denied at dry run binding"); Files.writeString(backup,"-- Offline fixture only\n");
        policy.reserveAttempt(b,target,good); check(Files.isRegularFile(trust.resolve("receipts/approved.attempt.json")),"durable attempt marker before write");
        check(policy.permitsPlan(b,target,policy.authorization(),plan),"authorized exact plan passes policy");
        check(!policy.permitsPlan(b,target,policy.authorization(),changed),"stale plan denied at write gate");
        var a=policy.authorization(); var clone=new TrustedExecutionAuthorization(a.operatorId(),a.authorizationRef(),a.expectedDatasetFingerprint(),a.expectedTargetSchema(),a.authorizedMode(),a.expiresAt(),a.backupEvidenceRef(),a.disposableTestEnvironment());
        check(!policy.permits(b,target,clone),"copied authorization object denied");
        check(!policy.permits(new DatasetContractReader().readAndVerify(root.resolve("release")),target,a),"different snapshot object denied after reservation");
        Files.writeString(backup,"tampered-after-reservation"); check(!policy.permits(b,target,a),"backup rechecked at execution gate"); Files.writeString(backup,"-- Offline fixture only\n");
        rejects(()->policy.reserveAttempt(b,target,good),"same policy cannot reserve twice");
        rejects(()->SignedDirectoryExecutionPolicy.load(trust,"approved"),"replayed grant denied after reservation");
        // A local synthetic report tests receipt persistence only, not any database commit.
        policy.recordOutcome(good); check(Files.isRegularFile(trust.resolve("receipts/approved.outcome.json")),"outcome receipt persisted");
        rejects(()->policy.recordOutcome(good),"outcome receipt cannot be overwritten");
        return passed;
    }
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("signed-directory-policy-offline-");
        try { System.out.println("OFFLINE CHECKS PASSED="+verify(root)); }
        finally { try(var walk=Files.walk(root)) { for (Path p:walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); } }
    }
}
