package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.repository.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.ConnectionCallback;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class GenericAcademicDatasetImporter {

    private static final Set<Integer> SUPPORTED_FLYWAY_VERSIONS = Set.of(15, 16, 17);
    private static final List<String> REQUIRED_CENTRAL_TABLES = List.of(
            "universities", "central_courses", "university_central_courses",
            "central_subjects", "central_curricula", "central_semesters",
            "central_elective_groups", "central_curriculum_subjects");

    private final UniversityRepository universityRepository;
    private final CentralCourseRepository centralCourseRepository;
    private final UniversityCentralCourseRepository universityCentralCourseRepository;
    private final CentralSubjectRepository centralSubjectRepository;
    private final CentralCurriculumRepository centralCurriculumRepository;
    private final CentralSemesterRepository centralSemesterRepository;
    private final CentralElectiveGroupRepository centralElectiveGroupRepository;
    private final CentralCurriculumSubjectRepository centralCurriculumSubjectRepository;
    private final JdbcTemplate jdbcTemplate;
    private final PlatformTransactionManager transactionManager;
    private final ImportExecutionPolicy executionPolicy;
    private final DatasetContractValidator validator = new DatasetContractValidator();

    public GenericAcademicDatasetImporter(
            UniversityRepository universityRepository,
            CentralCourseRepository centralCourseRepository,
            UniversityCentralCourseRepository universityCentralCourseRepository,
            CentralSubjectRepository centralSubjectRepository,
            CentralCurriculumRepository centralCurriculumRepository,
            CentralSemesterRepository centralSemesterRepository,
            CentralElectiveGroupRepository centralElectiveGroupRepository,
            CentralCurriculumSubjectRepository centralCurriculumSubjectRepository,
            JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager,
            ObjectProvider<ImportExecutionPolicy> policies) {
        this.universityRepository = universityRepository;
        this.centralCourseRepository = centralCourseRepository;
        this.universityCentralCourseRepository = universityCentralCourseRepository;
        this.centralSubjectRepository = centralSubjectRepository;
        this.centralCurriculumRepository = centralCurriculumRepository;
        this.centralSemesterRepository = centralSemesterRepository;
        this.centralElectiveGroupRepository = centralElectiveGroupRepository;
        this.centralCurriculumSubjectRepository = centralCurriculumSubjectRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionManager = transactionManager;
        this.executionPolicy = policies.getIfAvailable(() -> (bundle, target, auth) -> false);
    }

    public record VerifiedDbTarget(String schema, String hostname, int port, String version, String serverUuid,
            String endpoint, String migrationFingerprint) {
        public String description() {
            return schema + " @ " + endpoint + " [server=" + serverUuid + ", host=" + hostname + ", internalPort="
                    + port + ", MySQL=" + version + ", Flyway=15, historySha256=" + migrationFingerprint + "]";
        }
    }

    public VerifiedDbTarget verifyActualDatabaseTarget(String expectedSchema) {
        return jdbcTemplate.execute((ConnectionCallback<VerifiedDbTarget>) c -> verifyConnection(c, expectedSchema));
    }

    private VerifiedDbTarget verifyConnection(Connection c, String expectedSchema) throws SQLException {
        if (!"MySQL".equalsIgnoreCase(c.getMetaData().getDatabaseProductName()))
            throw new TargetGuardException("MySQL required");
        // Only retain endpoint, not URL query parameters (which may contain
        // credentials).
        String url = c.getMetaData().getURL();
        String endpoint = url.split("\\?", 2)[0];
        if (!endpoint.matches("jdbc:mysql://[A-Za-z0-9.\\-:\\[\\]]+/[A-Za-z0-9_]+"))
            throw new TargetGuardException("Unsupported JDBC endpoint");
        try (var st = c.createStatement();
                var rs = st.executeQuery("SELECT DATABASE(), @@hostname, @@port, VERSION(), @@server_uuid")) {
            if (!rs.next())
                throw new TargetGuardException("Missing database identity");
            String schema = rs.getString(1);
            if (!Objects.equals(schema, expectedSchema))
                throw new TargetGuardException("Target schema mismatch");
            String hostname = rs.getString(2), version = rs.getString(4), uuid = rs.getString(5);
            int port = rs.getInt(3);
            if (version == null || !version.startsWith("8.") || uuid == null || uuid.isBlank())
                throw new TargetGuardException("MySQL 8.x and server UUID required");
            StringBuilder fingerprint = new StringBuilder();
            final int appliedVersion;
            try (var history = c.createStatement();
                    var rows = history.executeQuery(
                            "SELECT version, success, checksum FROM flyway_schema_history ORDER BY installed_rank")) {
                int next = 1;
                while (rows.next()) {
                    if (!rows.getBoolean(2) || !Integer.toString(next).equals(rows.getString(1)))
                        throw new TargetGuardException("Unexpected or failed Flyway migration");
                    int checksum = rows.getInt(3);
                    if (rows.wasNull())
                        throw new TargetGuardException("Migration checksum missing");
                    fingerprint.append(next).append(':').append(checksum).append('\n');
                    next++;
                }
                appliedVersion = next - 1;
                if (!SUPPORTED_FLYWAY_VERSIONS.contains(appliedVersion))
                    throw new TargetGuardException(
                            "Unsupported Flyway baseline V" + appliedVersion + "; supported: V15, V16, V17");
            }
            Set<String> presentTables = new HashSet<>();
            try (var tables = c.prepareStatement(
                    "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = ?")) {
                tables.setString(1, schema);
                try (var trs = tables.executeQuery()) {
                    while (trs.next()) {
                        presentTables.add(trs.getString(1).toLowerCase(Locale.ROOT));
                    }
                }
            }
            for (String required : REQUIRED_CENTRAL_TABLES) {
                if (!presentTables.contains(required))
                    throw new TargetGuardException("Missing required central academic table: " + required);
            }
            if (appliedVersion >= 16 && !presentTables.contains("central_subject_requests"))
                throw new TargetGuardException("Missing required V16 table: central_subject_requests");
            if (appliedVersion == 17 && !presentTables.contains("academic_years"))
                throw new TargetGuardException("Missing required V17 table: academic_years");
            return new VerifiedDbTarget(schema, hostname, port, version, uuid, endpoint, DatasetContractReader
                    .sha256Hex(fingerprint.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
    }

    public ImportReport importBundle(DatasetBundle bundle, ImportMode mode, String expectedTargetSchema,
            TrustedExecutionAuthorization auth) {
        return runImport(bundle, mode, expectedTargetSchema, null, auth);
    }

    /**
     * Exact endpoint and server identity are pinned for the isolated CLI dry-run.
     */
    public ImportReport dryRunAgainst(DatasetBundle bundle, VerifiedDbTarget expected) {
        return runImport(bundle, ImportMode.DRY_RUN, expected.schema(), expected, null);
    }

    public ImportReport executeAgainst(DatasetBundle bundle, VerifiedDbTarget expected,
            TrustedExecutionAuthorization auth) {
        return runImport(bundle, ImportMode.EXECUTE, expected.schema(), expected, auth);
    }

    private ImportReport runImport(DatasetBundle bundle, ImportMode mode, String expectedTargetSchema,
            VerifiedDbTarget pinnedTarget, TrustedExecutionAuthorization auth) {
        ImportPlan plan = new ImportPlan();
        AtomicInteger completion = new AtomicInteger(-1);
        VerifiedDbTarget target = null;
        Connection lockConnection = null;
        boolean locked = false;
        boolean lockAttemptUncertain = false;
        ImportReport result;
        List<String> warnings = new ArrayList<>();
        try {
            if (TransactionSynchronizationManager.isActualTransactionActive())
                throw new IllegalStateException("Importer must own its transaction");
            target = verifyActualDatabaseTarget(expectedTargetSchema);
            if (pinnedTarget != null && !pinnedTarget.equals(target))
                throw new TargetGuardException("Pinned target changed");
            if (mode == null)
                throw new IllegalArgumentException("Import mode required");
            if (mode == ImportMode.EXECUTE) {
                String denied = validateTrustedAuthorization(auth, bundle, target);
                if (denied != null)
                    return report(bundle, mode, target, auth, plan, false, List.of(denied), List.of(), "NOT_EXECUTED",
                            "DENIED");
                // This connection owns the server session lock across the complete transaction.
                DataSource ds = Objects.requireNonNull(jdbcTemplate.getDataSource());
                lockConnection = ds.getConnection();
                if (!target.equals(verifyConnection(lockConnection, expectedTargetSchema)))
                    throw new TargetGuardException("Lock connection target mismatch");
                lockAttemptUncertain = true;
                try (var st = lockConnection.createStatement();
                        var rs = st.executeQuery("SELECT GET_LOCK('acadlytic_dataset_import', 5)")) {
                    locked = rs.next() && rs.getInt(1) == 1;
                }
                lockAttemptUncertain = false;
                if (!locked)
                    return report(bundle, mode, target, auth, plan, false, List.of("Import lock busy"), List.of(),
                            "NOT_EXECUTED", "DENIED");
            }
            final VerifiedDbTarget expected = target;
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.setReadOnly(mode == ImportMode.DRY_RUN);
            tx.setIsolationLevel(mode == ImportMode.DRY_RUN
                    ? org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ
                    : org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
            result = tx.execute(status -> {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int state) {
                        completion.set(state);
                    }
                });
                return planInTransaction(bundle, mode, expected, auth, plan);
            });
            if (result == null)
                throw new IllegalStateException("No transaction result");
            if (mode == ImportMode.EXECUTE && result.valid()) {
                if (completion.get() != TransactionSynchronization.STATUS_COMMITTED)
                    throw new IllegalStateException("Commit not confirmed");
                result = new ImportReport(result.datasetId(), result.schemaVersion(), result.universityCode(),
                        result.datasetFingerprint(), result.releaseVersion(), result.academicCertificationRef(),
                        result.synthetic(), result.verifiedTargetDatabase(), result.operatorId(),
                        result.authorizationRef(), mode, true, result.validationErrors(), result.operationsByEntity(),
                        result.conflicts(), "COMMITTED", result.authorizationOutcome(), result.plannedOperations(),
                        result.plannedOperations(), result.warnings());
            }
        } catch (Exception ex) {
            // The error class is safe to disclose; raw SQL exceptions can contain
            // credentials or data.
            String outcome = completion.get() == TransactionSynchronization.STATUS_ROLLED_BACK ? "ROLLED_BACK"
                    : completion.get() == TransactionSynchronization.STATUS_COMMITTED ? "COMMIT_CONFIRMED_REPORT_ERROR"
                            : completion.get() == TransactionSynchronization.STATUS_UNKNOWN
                                    ? "TRANSACTION_OUTCOME_UNCERTAIN"
                                    : "NOT_EXECUTED";
            result = report(bundle, mode, target, auth, plan, false, List.of(safeError(ex)), List.of(), outcome,
                    "DENIED_OR_FAILED");
        } finally {
            // Always release only after TransactionTemplate has returned or rolled back.
            if (lockConnection != null) {
                if (lockAttemptUncertain && !locked) {
                    warnings.add("Lock acquisition outcome uncertain; connection aborted");
                    try {
                        lockConnection.abort(Runnable::run);
                    } catch (SQLException ignored) {
                        warnings.add("Lock connection abort failed; operator intervention required");
                    }
                }
                if (locked) {
                    try (var st = lockConnection.createStatement();
                            var rs = st.executeQuery("SELECT RELEASE_LOCK('acadlytic_dataset_import')")) {
                        if (!rs.next() || rs.getInt(1) != 1)
                            throw new SQLException("Lock release not confirmed");
                    } catch (SQLException releaseFailure) {
                        warnings.add("Lock release not confirmed; connection aborted");
                        try {
                            lockConnection.abort(Runnable::run);
                        } catch (SQLException ignored) {
                            warnings.add("Lock connection abort failed; operator intervention required");
                        }
                    }
                }
                try {
                    lockConnection.close();
                } catch (SQLException ignored) {
                    warnings.add("Lock connection close failed");
                }
            }
        }
        if (!warnings.isEmpty()) {
            List<String> combined = new ArrayList<>(result.warnings());
            combined.addAll(warnings);
            result = new ImportReport(result.datasetId(), result.schemaVersion(), result.universityCode(),
                    result.datasetFingerprint(), result.releaseVersion(), result.academicCertificationRef(),
                    result.synthetic(), result.verifiedTargetDatabase(), result.operatorId(), result.authorizationRef(),
                    result.mode(), result.valid(), result.validationErrors(), result.operationsByEntity(),
                    result.conflicts(), result.transactionOutcome(), result.authorizationOutcome(),
                    result.plannedOperations(), result.actualOperations(), combined);
        }
        return result;
    }

    private static String safeError(Exception ex) {
        if (ex instanceof TargetGuardException)
            return ex.getMessage();
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql)
                return "Database operation failed: SQLState=" + sql.getSQLState() + ", vendorCode="
                        + sql.getErrorCode();
            if (cause.getCause() == cause)
                break;
        }
        return "Import failed: " + ex.getClass().getSimpleName();
    }

    private static final class TargetGuardException extends IllegalStateException {
        TargetGuardException(String message) {
            super(message);
        }
    }

    private ImportReport report(DatasetBundle bundle, ImportMode mode, VerifiedDbTarget target,
            TrustedExecutionAuthorization auth,
            ImportPlan plan, boolean valid, List<String> errors, List<String> conflicts, String outcome,
            String authorization) {
        List<String> warnings = mode == ImportMode.DRY_RUN ? List.of(
                "Structural/database planning only; academic certification and execution authorization are not established by dry-run")
                : List.of();
        return new ImportReport(bundle.manifest().datasetId(), bundle.manifest().schemaVersion(),
                bundle.manifest().universityCode(), bundle.datasetFingerprint(), bundle.manifest().releaseVersion(),
                bundle.manifest().academicCertificationRef(), bundle.manifest().synthetic(),
                target == null ? "UNVERIFIED" : target.description(), auth == null ? null : auth.operatorId(),
                auth == null ? null : auth.authorizationRef(), mode, valid, errors, plan.counts, conflicts, outcome,
                authorization, plan.details, List.of(), warnings);
    }

    private ImportReport planInTransaction(DatasetBundle bundle, ImportMode mode, VerifiedDbTarget target,
            TrustedExecutionAuthorization auth, ImportPlan plan) {
        if (!target.equals(verifyActualDatabaseTarget(target.schema())))
            throw new TargetGuardException("Transaction target mismatch");
        if (mode == ImportMode.EXECUTE) {
            String denied = validateTrustedAuthorization(auth, bundle, target);
            if (denied != null)
                return report(bundle, mode, target, auth, plan, false, List.of(denied), List.of(), "NOT_EXECUTED",
                        "DENIED");
        }
        // Synthetic dry-run is a read-only simulation; only execution is subject to the
        // test trust boundary.
        if (bundle.university() == null)
            return report(bundle, mode, target, auth, plan, false, List.of("University required"), List.of(),
                    "NOT_EXECUTED", "DENIED");
        Optional<University> existingUniv = universityRepository.findByCode(bundle.university().code());
        Set<String> dbCourses = new HashSet<>();
        Set<String> dbSubjects = new HashSet<>();
        if (existingUniv.isPresent()) {
            Long uid = existingUniv.get().getId();
            for (UniversityCentralCourse ucc : universityCentralCourseRepository
                    .findAllByUniversityIdOrderByIdAsc(uid)) {
                if (ucc.getSourceCourseCode() != null)
                    dbCourses.add(ucc.getSourceCourseCode());
            }
        }
        centralCourseRepository.findAll().forEach(c -> dbCourses.add(c.getCode()));
        centralSubjectRepository.findAll().forEach(s -> dbSubjects.add(s.getOfficialCode() + "::" + s.getContextKey()));
        List<String> errors = validator.validate(bundle,
                mode == ImportMode.EXECUTE && !executionPolicy.isDisposableTarget(target), dbCourses, dbSubjects);
        if (!errors.isEmpty())
            return report(bundle, mode, target, auth, plan, false, errors, List.of(), "NOT_EXECUTED_VALIDATION",
                    "DENIED");
        errors = validateCollationAndDependencies(bundle, existingUniv);
        if (!errors.isEmpty())
            return report(bundle, mode, target, auth, plan, false, errors, List.of(), "NOT_EXECUTED_VALIDATION",
                    "DENIED");
        return planAndExecute(bundle, mode, target, auth, plan, existingUniv);
    }

    private List<String> validateCollationAndDependencies(DatasetBundle bundle, Optional<University> existingUniv) {
        List<String> errors = new ArrayList<>();
        Map<String, String> weightCache = new HashMap<>();
        java.util.function.Function<String, String> weight = code -> weightCache.computeIfAbsent(code,
                k -> jdbcTemplate.queryForObject(
                        "SELECT HEX(WEIGHT_STRING(CONVERT(? USING utf8mb4) COLLATE utf8mb4_unicode_ci AS CHAR(64)))",
                        String.class, k));
        Map<String, String> courseWeights = new HashMap<>(), subjectWeights = new HashMap<>();
        Map<String, Integer> durations = new HashMap<>();
        Map<String, AcademicRecordStatus> courseStatus = new HashMap<>(), subjectStatus = new HashMap<>();
        Map<String, String> subjectNames = new HashMap<>();
        if (existingUniv.isPresent()) {
            University u = existingUniv.get();
            if (!u.getCode().equals(bundle.university().code()))
                errors.add("University code collides under database collation");
        }
        for (CentralCourse c : centralCourseRepository.findAll()) {
            courseWeights.put(weight.apply(c.getCode()), c.getCode());
            durations.put(c.getCode(), c.getDurationSemesters());
            courseStatus.put(c.getCode(), c.getStatus());
        }
        if (existingUniv.isPresent()) {
            for (UniversityCentralCourse ucc : universityCentralCourseRepository
                    .findAllByUniversityIdOrderByIdAsc(existingUniv.get().getId())) {
                if (ucc.getSourceCourseCode() != null) {
                    centralCourseRepository.findById(ucc.getCentralCourseId()).ifPresent(c -> {
                        courseWeights.put(weight.apply(ucc.getSourceCourseCode()), ucc.getSourceCourseCode());
                        durations.put(ucc.getSourceCourseCode(), c.getDurationSemesters());
                        courseStatus.put(ucc.getSourceCourseCode(), c.getStatus());
                    });
                }
            }
        }
        for (CentralSubject sub : centralSubjectRepository.findAll()) {
            String key = sub.getOfficialCode() + "::" + sub.getContextKey();
            subjectWeights.put(weight.apply(sub.getOfficialCode()) + ":" + weight.apply(sub.getContextKey()), key);
            subjectStatus.put(key, sub.getStatus());
            subjectNames.put(key, sub.getOfficialName());
        }
        for (CoursePayload c : bundle.courses()) {
            String canonical = toCanonicalCourseCode(bundle.university().code(), c.code());
            if (!durations.containsKey(c.code()) && !durations.containsKey(canonical)
                    && bundle.university().status() != AcademicRecordStatus.ACTIVE)
                errors.add("New course requires an active university: " + c.code());
            String prior = courseWeights.putIfAbsent(weight.apply(canonical), canonical);
            if (prior != null && !prior.equals(canonical) && !prior.equals(c.code()))
                errors.add("Course identity collides under database collation: " + c.code());
            durations.putIfAbsent(c.code(), c.durationSemesters());
            courseStatus.putIfAbsent(c.code(), c.status());
        }
        for (SubjectPayload sub : bundle.subjects()) {
            String key = sub.officialCode() + "::" + sub.contextKey();
            if (!subjectStatus.containsKey(key) && bundle.university().status() != AcademicRecordStatus.ACTIVE)
                errors.add("New subject requires an active university: " + key);
            String prior = subjectWeights
                    .putIfAbsent(weight.apply(sub.officialCode()) + ":" + weight.apply(sub.contextKey()), key);
            if (prior != null && !prior.equals(key))
                errors.add("Subject identity collides under database collation: " + key);
            subjectStatus.putIfAbsent(key, sub.status());
            subjectNames.putIfAbsent(key, sub.officialName());
        }
        for (CurriculumFile c : bundle.curricula()) {
            if (!Objects.equals(durations.get(c.courseCode()), c.durationSemesters()))
                errors.add("Curriculum duration differs from parent course: " + c.courseCode());
            // Enforce active parents and subjects for NEW graphs only. Identical existing
            // historical graphs are not reset.
            boolean existing = existingUniv
                    .flatMap(
                            u -> universityCentralCourseRepository.findAllByUniversityIdOrderByIdAsc(u.getId()).stream()
                                    .map(ucc -> centralCourseRepository.findById(ucc.getCentralCourseId()).orElse(null))
                                    .filter(Objects::nonNull)
                                    .filter(x -> x.getCode().equals(toCanonicalCourseCode(u.getCode(), c.courseCode()))
                                            || x.getCode().equals(c.courseCode()))
                                    .findFirst())
                    .map(course -> centralCurriculumRepository
                            .findAllByCentralCourseIdOrderByVersionNumberDesc(course.getId()).stream()
                            .anyMatch(v -> Objects.equals(v.getUniversityId(), existingUniv.get().getId())
                                    && Objects.equals(v.getVersionNumber(), c.versionNumber())))
                    .orElse(false);
            if (!existing && (bundle.university().status() != AcademicRecordStatus.ACTIVE
                    || courseStatus.get(c.courseCode()) != AcademicRecordStatus.ACTIVE))
                errors.add("New curriculum requires active university and course");
            for (SemesterPayload sem : c.semesters()) {
                Set<String> groups = new HashSet<>(), effective = new HashSet<>();
                if (sem.electiveGroups() != null)
                    for (ElectiveGroupPayload g : sem.electiveGroups())
                        if (!groups.add(weight.apply(g.code())))
                            errors.add("Elective group identities collide under database collation");
                for (AssignmentPayload a : sem.assignments()) {
                    String key = a.officialSubjectCode() + "::" + a.contextKey();
                    if (!existing && subjectStatus.get(key) != AcademicRecordStatus.ACTIVE)
                        errors.add("Inactive or unresolved subject: " + key);
                    if (!existing && !Objects.equals(subjectNames.get(key), a.officialSubjectName()))
                        errors.add("Assignment official name differs from subject catalog: " + key);
                    if (!effective.add(weight.apply(
                            a.officialAssignmentCode() == null ? a.officialSubjectCode() : a.officialAssignmentCode())))
                        errors.add("Effective assignment codes collide under database collation");
                }
            }
        }
        return errors;
    }

    private String validateTrustedAuthorization(TrustedExecutionAuthorization auth, DatasetBundle bundle,
            VerifiedDbTarget target) {
        if (auth == null || isBlank(auth.operatorId()) || isBlank(auth.authorizationRef()))
            return "Missing trusted execution authorization";
        if (auth.expiresAt() == null || !auth.expiresAt().isAfter(Instant.now()))
            return "Authorization expired";
        if (!Objects.equals(auth.expectedDatasetFingerprint(), bundle.datasetFingerprint())
                || !target.schema().equals(auth.expectedTargetSchema()) || auth.authorizedMode() != ImportMode.EXECUTE)
            return "Authorization binding mismatch";
        boolean disposable = bundle.manifest().synthetic() && auth.disposableTestEnvironment()
                && executionPolicy.isDisposableTarget(target);
        boolean shared = !bundle.manifest().synthetic() && !auth.disposableTestEnvironment()
                && !executionPolicy.isDisposableTarget(target) && executionPolicy.permitsSharedTarget(target);
        if (!(disposable || shared) || !executionPolicy.permits(bundle, target, auth))
            return "Execution denied: independent trusted authorization required";
        return null;
    }

    private ImportReport planAndExecute(
            DatasetBundle bundle,
            ImportMode mode,
            VerifiedDbTarget target,
            TrustedExecutionAuthorization auth,
            ImportPlan plan,
            Optional<University> existingUniv) {

        List<String> conflicts = new ArrayList<>();
        boolean execute = (mode == ImportMode.EXECUTE);

        // Phase 1: Plan & Conflict Detection (Read-only across all 7 entity types)
        Long univId = existingUniv.map(University::getId).orElse(null);
        UniversityPayload up = bundle.university();
        if (existingUniv.isPresent()) {
            University u = existingUniv.get();
            if (!Objects.equals(u.getCode(), up.code()) || !Objects.equals(u.getName(), up.name())
                    || u.getUniversityType() != up.universityType()
                    || !Objects.equals(u.getShortName(), up.shortName())
                    || !Objects.equals(u.getLocation(), up.location()) || u.getStatus() != up.status()) {
                plan.add("University", up.code(), OperationType.REJECT_CONFLICT, "REJECT_CONFLICT");
                conflicts.add("University conflict: " + up.code());
            } else {
                plan.add("University", up.code(), OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL");
            }
        } else {
            plan.add("University", up.code(), OperationType.CREATE, "CREATE");
        }

        Map<String, CentralCourse> existingCoursesMap = new HashMap<>();
        Map<String, CentralCourse> globalCoursesByCode = new HashMap<>();
        centralCourseRepository.findAll()
                .forEach(c -> globalCoursesByCode.put(c.getCode().toUpperCase(Locale.ROOT), c));
        if (univId != null) {
            for (UniversityCentralCourse ucc : universityCentralCourseRepository
                    .findAllByUniversityIdOrderByIdAsc(univId)) {
                CentralCourse cc = centralCourseRepository.findById(ucc.getCentralCourseId()).orElse(null);
                if (cc != null) {
                    existingCoursesMap.put(cc.getCode().toUpperCase(Locale.ROOT), cc);
                    if (ucc.getSourceCourseCode() != null) {
                        existingCoursesMap.put(ucc.getSourceCourseCode().toUpperCase(Locale.ROOT), cc);
                    }
                }
            }
        }
        for (CoursePayload cp : bundle.courses()) {
            String canonical = toCanonicalCourseCode(up.code(), cp.code());
            CentralCourse ex = existingCoursesMap.get(cp.code().toUpperCase(Locale.ROOT));
            if (ex == null) {
                ex = globalCoursesByCode.get(canonical);
            }
            if (ex != null) {
                boolean codeMatches = Objects.equals(ex.getCode(), canonical)
                        || Objects.equals(ex.getCode(), cp.code());
                if (!codeMatches || !Objects.equals(ex.getName(), cp.name()) || ex.getDegreeType() != cp.degreeType()
                        || !Objects.equals(ex.getDurationSemesters(), cp.durationSemesters())
                        || ex.getOfferingScope() != cp.offeringScope()
                        || !Objects.equals(ex.getCourseFamily(), cp.courseFamily())
                        || !Objects.equals(ex.getVariantName(), cp.variantName()) || ex.getStatus() != cp.status()) {
                    plan.add("CentralCourse", up.code() + "/" + cp.code(), OperationType.REJECT_CONFLICT,
                            "REJECT_CONFLICT");
                    conflicts.add("CentralCourse conflict: " + cp.code());
                } else {
                    existingCoursesMap.put(cp.code().toUpperCase(Locale.ROOT), ex);
                    plan.add("CentralCourse", up.code() + "/" + cp.code(), OperationType.SKIP_IDENTICAL,
                            "SKIP_IDENTICAL");
                }
            } else {
                plan.add("CentralCourse", up.code() + "/" + cp.code(), OperationType.CREATE, "CREATE");
            }
        }

        Map<String, CentralSubject> existingSubjectsMap = new HashMap<>();
        centralSubjectRepository.findAll().stream()
                .forEach(s -> existingSubjectsMap.put(s.getOfficialCode().toUpperCase(Locale.ROOT) + "::"
                        + s.getContextKey().toUpperCase(Locale.ROOT), s));
        for (SubjectPayload sp : bundle.subjects()) {
            String key = sp.officialCode().toUpperCase(Locale.ROOT) + "::" + sp.contextKey().toUpperCase(Locale.ROOT);
            CentralSubject ex = existingSubjectsMap.get(key);
            if (ex != null) {
                if (!Objects.equals(ex.getOfficialCode(), sp.officialCode())
                        || !Objects.equals(ex.getContextKey(), sp.contextKey())
                        || !Objects.equals(ex.getOfficialName(), sp.officialName())
                        || ex.getDefaultUnitType() != sp.defaultUnitType() || ex.getStatus() != sp.status()) {
                    plan.add("CentralSubject", up.code() + "/" + key, OperationType.REJECT_CONFLICT, "REJECT_CONFLICT");
                    conflicts.add("CentralSubject conflict: " + key);
                } else {
                    plan.add("CentralSubject", up.code() + "/" + key, OperationType.SKIP_IDENTICAL, "SKIP_IDENTICAL");
                }
            } else {
                plan.add("CentralSubject", up.code() + "/" + key, OperationType.CREATE, "CREATE");
            }
        }

        Map<CurriculumFile, Optional<CentralCurriculum>> curriculumPlan = new LinkedHashMap<>();
        for (CurriculumFile cur : bundle.curricula()) {
            String identity = up.code() + "/" + cur.courseCode() + "/v" + cur.versionNumber();
            CentralCourse parentCourse = existingCoursesMap.get(cur.courseCode().toUpperCase(Locale.ROOT));
            Optional<CentralCurriculum> exCur = (parentCourse != null && univId != null)
                    ? centralCurriculumRepository.findAllByCentralCourseIdOrderByVersionNumberDesc(parentCourse.getId())
                            .stream()
                            .filter(c -> Objects.equals(c.getUniversityId(), univId)
                                    && Objects.equals(c.getVersionNumber(), cur.versionNumber()))
                            .findFirst()
                    : Optional.empty();
            curriculumPlan.put(cur, exCur);
            if (exCur.isPresent()) {
                String diff = compareCurriculumGraph(exCur.get(), cur);
                if (diff == null)
                    planGraph(plan, identity, cur, OperationType.SKIP_IDENTICAL);
                else {
                    plan.add("CentralCurriculum", identity, OperationType.REJECT_CONFLICT, diff);
                    conflicts.add("Curriculum graph conflict: " + identity + ": " + diff);
                }
            } else
                planGraph(plan, identity, cur, OperationType.CREATE);
        }

        if (!conflicts.isEmpty())
            return report(bundle, mode, target, auth, plan, false, List.of(), conflicts, "CONFLICTS_DETECTED_NO_WRITES",
                    "DENIED_CONFLICT");
        if (!execute)
            return report(bundle, mode, target, auth, plan, true, List.of(), List.of(), "DRY_RUN_NO_MUTATION",
                    "DRY_RUN");

        if (!executionPolicy.permitsPlan(bundle, target, auth, List.copyOf(plan.details)))
            return report(bundle, mode, target, auth, plan, false,
                    List.of("Authorized dry-run plan changed or permission denied"), List.of(), "NOT_EXECUTED",
                    "DENIED_PLAN");

        // Phase 2: Atomic Persistence (only reached when mode == EXECUTE and zero
        // conflicts)
        Long finalUnivId = existingUniv.map(University::getId).orElseGet(() -> {
            University u = new University();
            u.setCode(up.code());
            u.setName(up.name());
            u.setShortName(up.shortName());
            u.setLocation(up.location());
            u.setUniversityType(up.universityType());
            u.setStatus(up.status());
            return universityRepository.save(u).getId();
        });

        Map<String, Long> courseIdMap = new HashMap<>();
        existingCoursesMap.forEach((k, v) -> courseIdMap.put(k, v.getId()));
        for (CoursePayload cp : bundle.courses()) {
            String ck = cp.code().toUpperCase(Locale.ROOT);
            String canonical = toCanonicalCourseCode(up.code(), cp.code());
            Long courseId = courseIdMap.get(ck);
            if (courseId == null) {
                CentralCourse c = new CentralCourse();
                c.setUniversityId(null);
                c.setCode(canonical);
                c.setName(cp.name());
                c.setDegreeType(cp.degreeType());
                c.setCourseFamily(cp.courseFamily());
                c.setVariantName(cp.variantName());
                c.setOfferingScope(cp.offeringScope());
                c.setDurationSemesters(cp.durationSemesters());
                c.setStatus(cp.status());
                courseId = centralCourseRepository.save(c).getId();
                courseIdMap.put(ck, courseId);
            }
            if (!universityCentralCourseRepository.existsByUniversityIdAndCentralCourseId(finalUnivId, courseId)) {
                UniversityCentralCourse ucc = new UniversityCentralCourse();
                ucc.setUniversityId(finalUnivId);
                ucc.setCentralCourseId(courseId);
                ucc.setSourceCourseCode(cp.code());
                ucc.setStatus(cp.status());
                universityCentralCourseRepository.save(ucc);
            }
        }

        Map<String, Long> subjectIdMap = new HashMap<>();
        existingSubjectsMap.forEach((k, v) -> subjectIdMap.put(k, v.getId()));
        for (SubjectPayload sp : bundle.subjects()) {
            String sk = sp.officialCode().toUpperCase(Locale.ROOT) + "::" + sp.contextKey().toUpperCase(Locale.ROOT);
            if (!subjectIdMap.containsKey(sk)) {
                CentralSubject s = new CentralSubject();
                s.setUniversityId(null);
                s.setOfficialCode(sp.officialCode());
                s.setOfficialName(sp.officialName());
                s.setContextKey(sp.contextKey());
                s.setDefaultUnitType(sp.defaultUnitType());
                s.setStatus(sp.status());
                subjectIdMap.put(sk, centralSubjectRepository.save(s).getId());
            }
        }

        for (Map.Entry<CurriculumFile, Optional<CentralCurriculum>> entry : curriculumPlan.entrySet()) {
            if (entry.getValue().isPresent())
                continue; // SKIP_IDENTICAL preserves existing status & children
            CurriculumFile cur = entry.getKey();
            CentralCurriculum cc = new CentralCurriculum();
            cc.setUniversityId(finalUnivId);
            cc.setCentralCourseId(courseIdMap.get(cur.courseCode().toUpperCase(Locale.ROOT)));
            cc.setVersionNumber(cur.versionNumber());
            cc.setVersionLabel(cur.versionLabel());
            cc.setSchemeLabel(cur.schemeLabel());
            cc.setAcademicYearRef(cur.academicYearRef());
            cc.setDurationSemesters(cur.durationSemesters());
            cc.setSyllabusSourceTitle(cur.syllabusSourceTitle());
            cc.setSyllabusSourceUrl(cur.syllabusSourceUrl());
            cc.setVerificationStatus(CentralTemplateVerificationStatus.UNVERIFIED);
            cc.setStatus(CurriculumStatus.DRAFT);
            Long curId = centralCurriculumRepository.save(cc).getId();

            for (SemesterPayload sp : cur.semesters()) {
                CentralSemester sem = new CentralSemester();
                sem.setUniversityId(finalUnivId);
                sem.setCentralCurriculumId(curId);
                sem.setSemesterNumber(sp.semesterNumber());
                sem.setName(sp.name());
                Long semId = centralSemesterRepository.save(sem).getId();

                Map<String, Long> egIds = new HashMap<>();
                if (sp.electiveGroups() != null) {
                    for (ElectiveGroupPayload egp : sp.electiveGroups()) {
                        CentralElectiveGroup eg = new CentralElectiveGroup();
                        eg.setUniversityId(finalUnivId);
                        eg.setCentralCurriculumId(curId);
                        eg.setCentralSemesterId(semId);
                        eg.setCode(egp.code());
                        eg.setName(egp.name());
                        eg.setMinSelectCount(egp.minSelectCount());
                        eg.setMaxSelectCount(egp.maxSelectCount());
                        eg.setRequiredCredits(egp.requiredCredits());
                        egIds.put(egp.code(), centralElectiveGroupRepository.save(eg).getId());
                    }
                }

                for (AssignmentPayload ap : sp.assignments()) {
                    String sk = ap.officialSubjectCode().toUpperCase(Locale.ROOT) + "::"
                            + ap.contextKey().toUpperCase(Locale.ROOT);
                    CentralCurriculumSubject ccs = new CentralCurriculumSubject();
                    ccs.setUniversityId(finalUnivId);
                    ccs.setCentralCurriculumId(curId);
                    ccs.setCentralSemesterId(semId);
                    ccs.setCentralSubjectId(subjectIdMap.get(sk));
                    ccs.setCentralElectiveGroupId(
                            ap.electiveGroupCode() != null ? egIds.get(ap.electiveGroupCode()) : null);
                    ccs.setOfficialAssignmentCode(ap.officialAssignmentCode());
                    ccs.setOfficialSubjectCode(ap.officialSubjectCode());
                    ccs.setOfficialSubjectName(ap.officialSubjectName());
                    ccs.setUnitType(ap.unitType());
                    ccs.setRequirementType(ap.requirementType());
                    ccs.setIsMandatoryOfficial(ap.isMandatoryOfficial());
                    ccs.setCredits(ap.credits());
                    ccs.setMaxMarks(ap.maxMarks());
                    ccs.setPassingMarks(ap.passingMarks());
                    ccs.setDisplayOrder(ap.displayOrder());
                    centralCurriculumSubjectRepository.save(ccs);
                }
            }
        }

        return report(bundle, mode, target, auth, plan, true, List.of(), List.of(), "PENDING_COMMIT",
                executionPolicy.isDisposableTarget(target) ? "AUTHORIZED_TEST_ONLY" : "AUTHORIZED_SIGNED_DIRECTORY");
    }

    private static void planGraph(ImportPlan plan, String identity, CurriculumFile cur, OperationType op) {
        plan.add("CentralCurriculum", identity, op, op.name());
        for (SemesterPayload sem : cur.semesters()) {
            String semId = identity + "/semester/" + sem.semesterNumber();
            plan.add("CentralSemester", semId, op, op.name());
            if (sem.electiveGroups() != null)
                for (ElectiveGroupPayload eg : sem.electiveGroups())
                    plan.add("CentralElectiveGroup", semId + "/group/" + eg.code(), op, op.name());
            for (AssignmentPayload a : sem.assignments())
                plan.add("CentralCurriculumSubject",
                        semId + "/subject/" + a.officialSubjectCode() + "::" + a.contextKey(), op, op.name());
        }
    }

    /**
     * Null means semantically identical; compare every persisted academic field,
     * not lifecycle metadata.
     */
    private String compareCurriculumGraph(CentralCurriculum ex, CurriculumFile cur) {
        if (!Objects.equals(ex.getVersionNumber(), cur.versionNumber())
                || !Objects.equals(ex.getVersionLabel(), cur.versionLabel())
                || !Objects.equals(ex.getSchemeLabel(), cur.schemeLabel())
                || !Objects.equals(ex.getAcademicYearRef(), cur.academicYearRef())
                || !Objects.equals(ex.getDurationSemesters(), cur.durationSemesters())
                || !Objects.equals(ex.getSyllabusSourceTitle(), cur.syllabusSourceTitle())
                || !Objects.equals(ex.getSyllabusSourceUrl(), cur.syllabusSourceUrl()))
            return "Curriculum metadata differs";
        List<CentralSemester> existing = centralSemesterRepository
                .findAllByCentralCurriculumIdOrderBySemesterNumberAsc(ex.getId());
        if (existing.size() != cur.semesters().size())
            return "Semester count differs";
        for (int i = 0; i < existing.size(); i++) {
            CentralSemester sem = existing.get(i);
            SemesterPayload expected = cur.semesters().get(i);
            String at = "Semester " + expected.semesterNumber() + ": ";
            if (!Objects.equals(sem.getSemesterNumber(), expected.semesterNumber())
                    || !Objects.equals(sem.getName(), expected.name())
                    || !Objects.equals(sem.getUniversityId(), ex.getUniversityId()))
                return at + "semester metadata differs";
            List<CentralElectiveGroup> existingGroups = centralElectiveGroupRepository
                    .findAllByCentralSemesterIdOrderByIdAsc(sem.getId());
            List<ElectiveGroupPayload> expectedGroups = expected.electiveGroups() == null ? List.of()
                    : expected.electiveGroups();
            if (existingGroups.size() != expectedGroups.size())
                return at + "elective group count differs";
            Map<Long, String> groupCodes = new HashMap<>();
            for (CentralElectiveGroup eg : existingGroups) {
                groupCodes.put(eg.getId(), eg.getCode());
                ElectiveGroupPayload pg = expectedGroups.stream().filter(g -> g.code().equals(eg.getCode())).findFirst()
                        .orElse(null);
                if (pg == null || !Objects.equals(eg.getName(), pg.name())
                        || !Objects.equals(eg.getMinSelectCount(), pg.minSelectCount())
                        || !Objects.equals(eg.getMaxSelectCount(), pg.maxSelectCount())
                        || compareBd(eg.getRequiredCredits(), pg.requiredCredits()) != 0
                        || !Objects.equals(eg.getUniversityId(), ex.getUniversityId())
                        || !Objects.equals(eg.getCentralCurriculumId(), ex.getId()))
                    return at + "elective group differs: " + eg.getCode();
            }
            List<CentralCurriculumSubject> existingAssignments = centralCurriculumSubjectRepository
                    .findAllByCentralSemesterIdOrderByDisplayOrderAscIdAsc(sem.getId());
            if (existingAssignments.size() != expected.assignments().size())
                return at + "assignment count differs";
            Map<String, AssignmentPayload> expectedBySubject = new HashMap<>();
            for (AssignmentPayload a : expected.assignments())
                expectedBySubject.put(a.officialSubjectCode() + "::" + a.contextKey(), a);
            for (CentralCurriculumSubject ea : existingAssignments) {
                CentralSubject linked = centralSubjectRepository.findById(ea.getCentralSubjectId()).orElse(null);
                if (linked == null)
                    return at + "missing subject identity";
                String key = linked.getOfficialCode() + "::" + linked.getContextKey();
                AssignmentPayload pa = expectedBySubject.remove(key);
                if (pa == null || !Objects.equals(ea.getOfficialAssignmentCode(), pa.officialAssignmentCode())
                        || (ea.getCentralElectiveGroupId() != null
                                && !groupCodes.containsKey(ea.getCentralElectiveGroupId()))
                        || !Objects.equals(groupCodes.get(ea.getCentralElectiveGroupId()), pa.electiveGroupCode())
                        || !Objects.equals(ea.getOfficialSubjectCode(), pa.officialSubjectCode())
                        || !Objects.equals(ea.getOfficialSubjectName(), pa.officialSubjectName())
                        || ea.getUnitType() != pa.unitType() || ea.getRequirementType() != pa.requirementType()
                        || !Objects.equals(ea.getIsMandatoryOfficial(), pa.isMandatoryOfficial())
                        || compareBd(ea.getCredits(), pa.credits()) != 0
                        || compareBd(ea.getMaxMarks(), pa.maxMarks()) != 0
                        || compareBd(ea.getPassingMarks(), pa.passingMarks()) != 0
                        || !Objects.equals(ea.getDisplayOrder(), pa.displayOrder())
                        || !Objects.equals(ea.getUniversityId(), ex.getUniversityId())
                        || !Objects.equals(ea.getCentralCurriculumId(), ex.getId()))
                    return at + "assignment differs: " + key;
            }
            if (!expectedBySubject.isEmpty())
                return at + "missing assignment identities";
        }
        return null;
    }

    private static String toCanonicalCourseCode(String universityCode, String sourceCode) {
        String prefix = universityCode.toUpperCase(Locale.ROOT) + "-";
        String upper = sourceCode.toUpperCase(Locale.ROOT);
        return upper.startsWith(prefix) && upper.length() > prefix.length()
                ? upper.substring(prefix.length())
                : upper;
    }

    private static final class ImportPlan {
        final Map<String, Map<OperationType, Integer>> counts = initOps();
        final List<OperationDetail> details = new ArrayList<>();

        void add(String entity, String id, OperationType op, String reason) {
            counts.get(entity).merge(op, 1, Integer::sum);
            details.add(new OperationDetail(entity, id, op, reason));
        }
    }

    private static int compareBd(BigDecimal a, BigDecimal b) {
        if (a == null && b == null)
            return 0;
        if (a == null || b == null)
            return -1;
        return a.compareTo(b);
    }

    private static Map<String, Map<OperationType, Integer>> initOps() {
        Map<String, Map<OperationType, Integer>> ops = new LinkedHashMap<>();
        for (String k : List.of("University", "CentralCourse", "CentralSubject", "CentralCurriculum", "CentralSemester",
                "CentralElectiveGroup", "CentralCurriculumSubject")) {
            Map<OperationType, Integer> m = new EnumMap<>(OperationType.class);
            for (OperationType t : OperationType.values())
                m.put(t, 0);
            ops.put(k, m);
        }
        return ops;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
