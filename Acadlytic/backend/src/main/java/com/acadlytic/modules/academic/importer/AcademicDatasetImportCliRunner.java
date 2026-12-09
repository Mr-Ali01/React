package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlyticcli.ImporterReadOnlyConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import java.nio.file.Path;
import java.util.*;

/** Explicit CLI entry only; deliberately not an ApplicationRunner or a scanned bean. */
public final class AcademicDatasetImportCliRunner {
    private static final String PREFIX = "--acadlytic.importer.";
    private static final Set<String> KEYS = Set.of("enabled", "dataset-path", "mode", "target-schema", "target-endpoint", "target-server-uuid", "authorization-ref");
    private AcademicDatasetImportCliRunner() {}

    public static boolean isRequested(String[] args) {
        return Arrays.stream(args).anyMatch(a -> a.startsWith(PREFIX) && !a.equals(PREFIX + "enabled=false"))
                || Arrays.stream(args).anyMatch(a -> a.startsWith("--spring.profiles.active=") && Arrays.asList(a.substring(a.indexOf('=') + 1).split(",")).contains("importer"))
                || Arrays.asList(System.getenv().getOrDefault("SPRING_PROFILES_ACTIVE", "").split(",")).contains("importer");
    }

    public static int run(String[] args) {
        // No CLI argument or environment variable may choose a signing authority.
        Path trustRoot = System.getProperty("os.name", "").startsWith("Windows")
                ? Path.of("C:\\ProgramData\\Acadlytic\\import-trust") : Path.of("/etc/acadlytic/import-trust");
        return runWithTrustRoot(args, trustRoot);
    }

    // Package-private for isolated test fixture entrypoint only; not a production CLI option.
    static int runWithTrustRoot(String[] args, Path trustRoot) {
        ObjectMapper mapper = new ObjectMapper();
        String stage = "CLI_OPTIONS";
        boolean executionAttempted = false;
        try {
            Map<String, String> options = new HashMap<>();
            for (String arg : args) {
                if ("--spring.profiles.active=importer".equals(arg)) continue; // legacy explicit invocation
                if (!arg.startsWith(PREFIX) || !arg.contains("=")) throw new IllegalArgumentException("Unsupported CLI argument");
                int eq = arg.indexOf('=');
                String key = arg.substring(PREFIX.length(), eq);
                if (!KEYS.contains(key) || options.putIfAbsent(key, arg.substring(eq + 1)) != null) throw new IllegalArgumentException("Unknown or duplicate CLI option");
            }
            if (!"true".equals(options.get("enabled"))) throw new IllegalArgumentException("Explicit --acadlytic.importer.enabled=true required");
            ImportMode mode = ImportMode.valueOf(options.getOrDefault("mode", "DRY_RUN"));
            SignedDirectoryExecutionPolicy policy = null;
            if (mode == ImportMode.EXECUTE) {
                stage = "AUTHORIZATION";
                if (!options.containsKey("authorization-ref")) {
                    System.out.println(mapper.writeValueAsString(Map.of("valid", false, "transactionOutcome", "NOT_EXECUTED", "authorizationOutcome", "DENIED", "reason", "Independent signed grant and trusted directory required")));
                    return 1;
                }
                policy = SignedDirectoryExecutionPolicy.load(trustRoot, required(options, "authorization-ref"));
            } else if (options.containsKey("authorization-ref")) throw new IllegalArgumentException("Authorization reference is EXECUTE-only");
            String schema = required(options, "target-schema");
            String endpoint = required(options, "target-endpoint");
            String uuid = required(options, "target-server-uuid");
            stage = "DATASET_READ";
            DatasetBundle bundle = new DatasetContractReader().readAndVerify(Path.of(required(options, "dataset-path")));
            if (policy != null && !policy.matchesBundle(bundle)) throw new SecurityException("Grant dataset mismatch");
            stage = "ISOLATED_READ_ONLY_CONTEXT";
            GenericAcademicDatasetImporter.VerifiedDbTarget target;
            ImportReport dry;
            try (var context = openContext(endpoint, true, null)) {
                GenericAcademicDatasetImporter importer = context.getBean(GenericAcademicDatasetImporter.class);
                stage = "TARGET_VERIFICATION";
                target = importer.verifyActualDatabaseTarget(schema);
                if (!endpoint.equals(target.endpoint()) || !uuid.equalsIgnoreCase(target.serverUuid())) throw new IllegalStateException("Target endpoint/server UUID mismatch");
                if (policy != null && !policy.permitsSharedTarget(target)) throw new SecurityException("Signed target mismatch");
                stage = "DRY_RUN";
                dry = importer.dryRunAgainst(bundle, target);
            }
            if (mode == ImportMode.DRY_RUN) {
                var output = mapper.valueToTree(dry);
                ((com.fasterxml.jackson.databind.node.ObjectNode) output).set("targetIdentity", mapper.valueToTree(target));
                ((com.fasterxml.jackson.databind.node.ObjectNode) output).put("planSha256", SignedDirectoryExecutionPolicy.planFingerprint(dry.plannedOperations()));
                System.out.println(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(output));
                return dry.valid() ? 0 : 1;
            }
            stage = "SIGNED_DRY_RUN_VERIFICATION";
            if (!policy.matchesDryRun(bundle, target, dry)) throw new SecurityException("Signed dry-run mismatch");
            // Reserve a one-shot receipt before opening any writable context. A failed attempt must not be retried with the same grant.
            policy.reserveAttempt(bundle, target, dry);
            executionAttempted = true;
            stage = "ISOLATED_EXECUTION";
            ImportReport executed;
            try (var context = openContext(endpoint, false, policy)) {
                GenericAcademicDatasetImporter importer = context.getBean(GenericAcademicDatasetImporter.class);
                executed = importer.executeAgainst(bundle, target, policy.authorization());
            }
            stage = "OUTCOME_RECEIPT";
            try { policy.recordOutcome(executed); }
            catch (Exception receiptFailure) {
                System.out.println(mapper.writeValueAsString(Map.of("valid", false, "transactionOutcome", executed.transactionOutcome(), "reason", "Outcome receipt failed; reconcile database and attempt marker before any further execution", "report", executed)));
                return 1;
            }
            System.out.println(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(executed));
            return executed.valid() && "COMMITTED".equals(executed.transactionOutcome()) ? 0 : 1;
        } catch (Exception ex) {
            // Do not include raw exceptions/JDBC URLs in CLI output (credentials can appear in them).
            try { System.out.println(mapper.writeValueAsString(Map.of("valid", false, "transactionOutcome", executionAttempted ? "ATTEMPT_OUTCOME_REQUIRES_RECONCILIATION" : "NOT_EXECUTED", "errorType", ex.getClass().getSimpleName(), "stage", stage, "reason", "CLI input, dataset, target or context initialization failed"))); }
            catch (Exception ignored) { System.err.println("Importer failed before execution"); }
            return 1;
        }
    }

    private static AnnotationConfigApplicationContext openContext(String endpoint, boolean readOnly, SignedDirectoryExecutionPolicy policy) {
        var context = new AnnotationConfigApplicationContext();
        try {
            context.registerBean(ImporterReadOnlyConfiguration.ConnectionSettings.class,
                    () -> ImporterReadOnlyConfiguration.ConnectionSettings.fromEnvironment(endpoint, readOnly));
            if (!readOnly) {
                if (policy == null) throw new SecurityException("Missing signed execution policy");
                context.registerBean(ImportExecutionPolicy.class, () -> policy);
            }
            context.register(ImporterReadOnlyConfiguration.class);
            context.refresh();
            return context;
        } catch (RuntimeException ex) { context.close(); throw ex; }
    }

    private static String required(Map<String, String> options, String key) {
        String value = options.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required CLI option: " + key);
        return value;
    }
}
