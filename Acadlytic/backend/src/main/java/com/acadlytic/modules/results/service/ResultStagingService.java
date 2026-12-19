package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.storage.DocumentStorageService;
import com.acadlytic.modules.colleges.storage.StoredFileMetadata;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Resolution;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationEnqueueCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationTriggerKind;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.*;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ResultStagingService {
    private static final String DEFAULT_PARTITION = "DEFAULT";
    private static final Set<String> SHARED_PARTITIONS = Set.of("SHARED", "GLOBAL");

    private final ResultStagingRepository repository;
    private final PolicyAssignmentService policyAssignmentService;
    private final ResultRetentionService retentionService;
    private final DocumentStorageService storage;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final ResultValidationOutboxService outboxService;
    private final ResultReadinessService readinessService;

    @org.springframework.beans.factory.annotation.Autowired
    public ResultStagingService(
            ResultStagingRepository repository,
            PolicyAssignmentService policyAssignmentService,
            ResultRetentionService retentionService,
            DocumentStorageService storage,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            ResultValidationOutboxService outboxService,
            ResultReadinessService readinessService) {
        this.repository = repository;
        this.policyAssignmentService = policyAssignmentService;
        this.retentionService = retentionService;
        this.storage = storage;
        this.tenant = tenant;
        this.security = security;
        this.outboxService = outboxService;
        this.readinessService = readinessService;
    }

    public ResultStagingService(
            ResultStagingRepository repository,
            PolicyAssignmentService policyAssignmentService,
            ResultRetentionService retentionService,
            DocumentStorageService storage,
            AcademicTenantSupport tenant,
            SecurityContextService security) {
        this(repository, policyAssignmentService, retentionService, storage, tenant, security, null, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SourceSummary registerSource(SourceRegistrationCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = now();

        String storageKey = null;
        String fileDigest = null;
        Long fileSizeBytes = null;
        String filename = command.originalFilename();
        String mimeType = command.mimeType();

        if (command.content() != null && command.content().length > 0) {
            fileDigest = sha256Hex(command.content());
            StoredFileMetadata stored = storage.store(
                    command.content(),
                    filename != null && !filename.isBlank() ? filename : "result-source.bin",
                    mimeType != null && !mimeType.isBlank() ? mimeType : "application/octet-stream",
                    fileDigest);
            storageKey = stored.storageKey();
            fileSizeBytes = stored.fileSizeBytes();
            filename = stored.originalFilename();
            mimeType = stored.mimeType();
        } else if (command.sourceKind() == SourceKind.FILE && !command.failedParse()) {
            throw new AppException("RESULT_SOURCE_CONTENT_REQUIRED",
                    "File source registration requires private file content.", HttpStatus.BAD_REQUEST);
        }

        RetentionClass retentionClass = command.failedParse()
                ? RetentionClass.FAILED_PARSE
                : command.retentionClass();
        SourceStatus status = command.failedParse() ? SourceStatus.FAILED_PARSE : SourceStatus.ACTIVE;
        Instant expiresAt = retentionService.computeExpiry(retentionClass, now, null);

        long sourceId = repository.insertSource(
                collegeId, command.sourceKind(), status, command.originReference(),
                filename, mimeType, fileSizeBytes, storageKey, fileDigest,
                command.mappingVersion(), command.mappingDigest(),
                retentionClass, now, expiresAt, command.metadata(), actorId, now);

        tenant.recordAudit(AuditEventType.RESULT_SOURCE_REGISTERED, collegeId, http,
                Map.of("sourceId", sourceId, "sourceKind", command.sourceKind().name(),
                        "retentionClass", retentionClass.name()));

        return toSourceSummary(repository.findSourceRecord(collegeId, sourceId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CandidateDetail stageCandidate(CandidateStageCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = now();

        if (command.targetState() != CandidateState.DRAFT && command.targetState() != CandidateState.PREVIEW) {
            throw new AppException("RESULT_STAGE_STATE_INVALID",
                    "Staging target state must be DRAFT or PREVIEW.", HttpStatus.BAD_REQUEST);
        }

        SourceRecord source = repository.findSourceRecord(collegeId, command.sourceId());
        if (source.sourceStatus() == SourceStatus.FAILED_PARSE) {
            throw new AppException("RESULT_SOURCE_FAILED_PARSE",
                    "Cannot stage a candidate from a failed-parse source.", HttpStatus.CONFLICT);
        }

        CandidateRow existing = null;
        int nextRevision = 1;
        if (command.candidateId() != null) {
            existing = repository.findCandidate(collegeId, command.candidateId());
            if (existing.lifecycleState() == CandidateState.CONFIRMED) {
                throw new AppException("RESULT_CANDIDATE_CONFIRMED_IMMUTABLE",
                        "Confirmed candidate revisions cannot be overwritten through draft editing.",
                        HttpStatus.CONFLICT);
            }
            if (existing.lifecycleState() != CandidateState.DRAFT
                    && existing.lifecycleState() != CandidateState.PREVIEW
                    && existing.lifecycleState() != CandidateState.PARTIALLY_CONFIRMED) {
                throw new AppException("RESULT_CANDIDATE_NOT_EDITABLE",
                        "Candidate is not in an editable state.", HttpStatus.CONFLICT);
            }
            if (command.expectedVersion() == null || !command.expectedVersion().equals(existing.version())) {
                throw new AppException("RESULT_CANDIDATE_STALE",
                        "Candidate was modified concurrently; reload before editing.", HttpStatus.CONFLICT);
            }
            if (existing.lifecycleState() == CandidateState.PARTIALLY_CONFIRMED) {
                verifyConfirmedPartitionsUnchanged(collegeId, existing, command.observations());
            }
            nextRevision = existing.currentRevision() + 1;
        }

        AcademicContextInput ctx = command.context() != null
                ? command.context()
                : new AcademicContextInput(null, null, null, null, null, null, null, null, null, null);

        List<PendingIssue> issues = new ArrayList<>();
        boolean hasPerObservationExam = !command.observations().isEmpty()
                && command.observations().stream().anyMatch(o -> o.examContextId() != null);
        ResolvedContext resolved = resolveAcademicContext(collegeId, ctx, hasPerObservationExam, issues);

        validateObservations(command.observations());

        Map<String, ResolvedContext> partitionContexts = new LinkedHashMap<>();
        List<PendingObservation> pendingObs = new ArrayList<>();
        for (ObservationInput obs : command.observations()) {
            String partitionKey = normalizePartition(obs.partitionKey());
            ResolvedContext effectiveCtx = resolved;
            if (obs.examContextId() != null) {
                effectiveCtx = partitionContexts.computeIfAbsent(partitionKey, k ->
                        resolvePartitionContext(collegeId, partitionKey, resolved.enrollmentId(), obs, issues));
            } else if (ctx.examContextId() == null) {
                issues.add(new PendingIssue(partitionKey, null, "UNRESOLVED_EXAM_CONTEXT",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:EXAM:" + partitionKey,
                        obs.sourceCoordinate(), "Examination context is required for partition " + partitionKey + ".", null));
            }
            String scopeKey = obs.academicScopeKey() != null && !obs.academicScopeKey().isBlank()
                    ? obs.academicScopeKey()
                    : buildScopeKey(obs, effectiveCtx);
            pendingObs.add(new PendingObservation(partitionKey, scopeKey, obs));
            checkObservationIssues(collegeId, obs, partitionKey, effectiveCtx, issues);
        }

        if (command.producerIssues() != null) {
            for (PreliminaryIssueInput pi : command.producerIssues()) {
                issues.add(new PendingIssue(
                        normalizePartition(pi.partitionKey()),
                        null,
                        pi.issueCode(),
                        pi.severity(),
                        pi.blockingStage(),
                        pi.affectedScope(),
                        pi.sourceCoordinate(),
                        pi.message(),
                        pi.details()));
            }
        }

        String provisionalKey = buildProvisionalKey(ctx, resolved);
        String dependencyDigest = computeDependencyDigest(resolved, partitionContexts, command.mappingDigest(), command.declaredCoverage());

        Map<String, Object> contextMap = buildContextMap(ctx, resolved, partitionContexts);
        Map<String, Object> rawPayload = buildRawPayload(command.observations());
        Map<String, Object> normalizedPayload = buildNormalizedPayload(pendingObs);

        String previewDigest = sha256Hex(repository.encode(Map.of(
                "sourceId", source.id(),
                "revision", nextRevision,
                "dependencyDigest", dependencyDigest,
                "context", contextMap,
                "normalized", normalizedPayload)));

        RetentionClass targetRetention = source.sourceKind() == SourceKind.MANUAL
                && command.targetState() == CandidateState.DRAFT
                ? RetentionClass.MANUAL_DRAFT
                : RetentionClass.TEMP_PREVIEW;
        Instant expiresAt = retentionService.computeExpiry(targetRetention, now, null);

        long candidateId;
        if (existing == null) {
            candidateId = repository.insertCandidate(
                    collegeId, source.id(), source.sourceKind(), command.targetState(),
                    nextRevision, previewDigest, provisionalKey,
                    resolved.enrollmentId(), resolved.studentId(), resolved.courseId(),
                    resolved.batchId(), resolved.curriculumId(), resolved.semesterId(),
                    resolved.academicYearId(), resolved.authorityId(), resolved.regulationId(),
                    resolved.authorityScopeId(), resolved.examContextId(),
                    resolved.publicationReleaseId(), resolved.policyVersionId(),
                    now, expiresAt, actorId, now);
        } else {
            candidateId = existing.id();
            boolean updated = repository.updateCandidateHead(
                    collegeId, candidateId, existing.version(), command.targetState(),
                    nextRevision, previewDigest, provisionalKey,
                    resolved.enrollmentId(), resolved.studentId(), resolved.courseId(),
                    resolved.batchId(), resolved.curriculumId(), resolved.semesterId(),
                    resolved.academicYearId(), resolved.authorityId(), resolved.regulationId(),
                    resolved.authorityScopeId(), resolved.examContextId(),
                    resolved.publicationReleaseId(), resolved.policyVersionId(),
                    now, expiresAt, now);
            if (!updated) {
                throw new AppException("RESULT_CANDIDATE_STALE",
                        "Candidate was modified concurrently; reload before editing.", HttpStatus.CONFLICT);
            }
        }

        if (source.retentionClass() != RetentionClass.CONFIRMED_SOURCE) {
            repository.touchSourceRetention(collegeId, source.id(), source.version(),
                    targetRetention, source.sourceStatus(), now, expiresAt);
        }

        long revisionId = repository.insertRevision(
                collegeId, candidateId, nextRevision, source.id(),
                previewDigest, dependencyDigest, command.mappingVersion(), command.mappingDigest(),
                command.declaredCoverage(), contextMap, resolved.policyBinding(),
                rawPayload, normalizedPayload, actorId, now);

        Map<Integer, Long> obsIndexToId = new HashMap<>();
        for (int i = 0; i < pendingObs.size(); i++) {
            PendingObservation po = pendingObs.get(i);
            ObservationInput obs = po.input();
            long obsId = repository.insertObservation(
                    collegeId, candidateId, revisionId, po.partitionKey(),
                    obs.scope(), obs.unitType(), obs.curriculumSubjectId(),
                    obs.subjectCode(), obs.componentCode(), obs.metricCode(),
                    obs.sourceCoordinate(), obs.rawToken(), obs.rawValueType(), obs.valueDisposition(),
                    toBigDecimal(obs.normalizedDecimal()), toBigDecimal(obs.normalizedMaxDecimal()),
                    obs.normalizedText(), toBigDecimal(obs.assignedCredits()),
                    toBigDecimal(obs.earnedCredits()), toBigDecimal(obs.eligibleCredits()),
                    obs.derivedIntent(), po.scopeKey());
            obsIndexToId.put(i, obsId);
        }

        // Check provisional duplicates / conflicting observations without overwriting existing records
        List<DuplicateReviewItem> duplicates = detectDuplicates(collegeId, candidateId, provisionalKey, pendingObs);
        for (DuplicateReviewItem dup : duplicates) {
            issues.add(new PendingIssue(
                    "SHARED",
                    null,
                    dup.conflictingValues() ? "CONFLICTING_PROVISIONAL_OBSERVATIONS" : "PROVISIONAL_ACADEMIC_DUPLICATE",
                    IssueSeverity.WARNING,
                    BlockingStage.NONE,
                    "CANDIDATE:" + dup.otherCandidateId(),
                    null,
                    dup.conflictingValues()
                            ? "Conflicting observations detected against candidate #" + dup.otherCandidateId() + " for the same provisional academic identity."
                            : "Provisional academic duplicate detected against candidate #" + dup.otherCandidateId() + ".",
                    Map.of("otherCandidateId", dup.otherCandidateId(),
                            "otherSourceKind", dup.otherSourceKind().name(),
                            "conflictingValues", dup.conflictingValues())));
        }

        for (PendingIssue issue : issues) {
            Long obsId = issue.observationIndex() != null ? obsIndexToId.get(issue.observationIndex()) : null;
            repository.insertIssue(
                    collegeId, candidateId, revisionId, obsId,
                    issue.partitionKey(), issue.issueCode(), issue.severity(), issue.blockingStage(),
                    issue.affectedScope(), issue.sourceCoordinate(), issue.message(), issue.details(), now);
        }

        tenant.recordAudit(AuditEventType.RESULT_CANDIDATE_STAGED, collegeId, http,
                Map.of("candidateId", candidateId, "sourceId", source.id(),
                        "revision", nextRevision, "state", command.targetState().name()));

        return buildCandidateDetail(collegeId, candidateId);
    }

    public Page<CandidateSummary> listCandidates(CandidateState state, Long sourceId, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.listCandidates(collegeId, state, sourceId, page, size);
    }

    public CandidateDetail getCandidate(long candidateId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return buildCandidateDetail(collegeId, candidateId);
    }

    public List<IssueView> getCandidateIssues(long candidateId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        CandidateRow candidate = repository.findCandidate(collegeId, candidateId);
        CandidateRevisionView revision = repository.findRevision(collegeId, candidateId, candidate.currentRevision());
        return repository.listIssues(collegeId, revision.id());
    }

    public List<ConfirmationReceiptView> getCandidateReceipts(long candidateId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        repository.findCandidate(collegeId, candidateId);
        return repository.findReceiptsByCandidate(collegeId, candidateId).stream()
                .map(ReceiptRow::receiptView)
                .distinct()
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConfirmationReceiptView confirmCandidate(long candidateId, ConfirmCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = now();

        List<String> requestedPartitions = command.selectedPartitions() == null
                ? List.of()
                : command.selectedPartitions().stream().map(String::trim).distinct().sorted().toList();

        String requestDigest = sha256Hex(repository.encode(Map.of(
                "candidateId", candidateId,
                "expectedRevision", command.expectedRevision(),
                "expectedVersion", command.expectedVersion(),
                "previewDigest", command.previewDigest(),
                "selectedPartitions", requestedPartitions)));

        List<ReceiptRow> existingByIdempotency = repository.findReceiptsByIdempotencyKey(collegeId, command.idempotencyKey());
        if (!existingByIdempotency.isEmpty()) {
            ReceiptRow first = existingByIdempotency.getFirst();
            if (!first.requestDigest().equals(requestDigest) || first.candidateId() != candidateId) {
                throw new AppException("RESULT_IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used for a different confirmation request.",
                        HttpStatus.CONFLICT);
            }
            return first.receiptView();
        }

        CandidateRow candidate = repository.findCandidate(collegeId, candidateId);
        if (candidate.lifecycleState() == CandidateState.EXPIRED || candidate.lifecycleState() == CandidateState.DISCARDED) {
            throw new AppException("RESULT_CANDIDATE_NOT_CONFIRMABLE",
                    "Candidate is expired or discarded and cannot be confirmed.", HttpStatus.CONFLICT);
        }
        if (candidate.version() != command.expectedVersion()
                || candidate.currentRevision() != command.expectedRevision()
                || !Objects.equals(candidate.currentPreviewDigest(), command.previewDigest())) {
            throw new AppException("RESULT_CONFIRMATION_STALE",
                    "Candidate revision or preview digest is stale; re-preview before confirming.",
                    HttpStatus.CONFLICT);
        }

        CandidateRevisionView revision = repository.findRevision(collegeId, candidateId, candidate.currentRevision());
        List<ObservationView> observations = repository.listObservations(collegeId, revision.id());
        List<IssueView> issues = repository.listIssues(collegeId, revision.id());

        // Re-verify dependencies under the tenant write lock
        reverifyDependencies(collegeId, candidate, revision);

        // Determine all partitions in this revision
        LinkedHashSet<String> allPartitions = new LinkedHashSet<>();
        for (ObservationView obs : observations) {
            allPartitions.add(obs.partitionKey());
        }
        if (allPartitions.isEmpty()) {
            allPartitions.add(DEFAULT_PARTITION);
        }

        Set<String> selectedSet = requestedPartitions.isEmpty()
                ? new LinkedHashSet<>(allPartitions)
                : new LinkedHashSet<>(requestedPartitions);

        for (String selected : selectedSet) {
            if (!allPartitions.contains(selected)) {
                throw new AppException("RESULT_CONFIRMATION_PARTITION_INVALID",
                        "Selected partition '" + selected + "' does not exist in this candidate revision.",
                        HttpStatus.BAD_REQUEST);
            }
        }

        List<String> sharedBlockers = issues.stream()
                .filter(i -> i.severity() == IssueSeverity.BLOCKER
                        && i.blockingStage() == BlockingStage.CONFIRMATION
                        && SHARED_PARTITIONS.contains(i.partitionKey()))
                .map(IssueView::issueCode)
                .distinct()
                .toList();

        Set<String> alreadyConfirmed = new HashSet<>(repository.findConfirmedPartitions(collegeId, candidateId));
        List<PartitionOutcome> outcomes = new ArrayList<>();
        Set<String> confirmedInThisCall = new HashSet<>();
        int confirmedCount = 0;
        int blockedCount = 0;
        int skippedCount = 0;

        for (String partition : allPartitions) {
            if (alreadyConfirmed.contains(partition)) {
                outcomes.add(new PartitionOutcome(partition, ReceiptOutcome.SKIPPED, List.of(),
                        "Partition already confirmed in an earlier confirmation."));
                skippedCount++;
                continue;
            }
            if (!selectedSet.contains(partition)) {
                outcomes.add(new PartitionOutcome(partition, ReceiptOutcome.SKIPPED, List.of(),
                        "Partition was not selected for confirmation."));
                skippedCount++;
                continue;
            }
            if (!sharedBlockers.isEmpty()) {
                outcomes.add(new PartitionOutcome(partition, ReceiptOutcome.BLOCKED, sharedBlockers,
                        "Blocked by shared staging gate(s)."));
                blockedCount++;
                continue;
            }
            List<String> partitionBlockers = issues.stream()
                    .filter(i -> i.severity() == IssueSeverity.BLOCKER
                            && i.blockingStage() == BlockingStage.CONFIRMATION
                            && partition.equals(i.partitionKey()))
                    .map(IssueView::issueCode)
                    .distinct()
                    .toList();
            if (!partitionBlockers.isEmpty()) {
                outcomes.add(new PartitionOutcome(partition, ReceiptOutcome.BLOCKED, partitionBlockers,
                        "Blocked by partition staging gate(s)."));
                blockedCount++;
            } else {
                outcomes.add(new PartitionOutcome(partition, ReceiptOutcome.CONFIRMED, List.of(),
                        "Partition staged and frozen."));
                confirmedInThisCall.add(partition);
                confirmedCount++;
            }
        }

        if (confirmedCount == 0) {
            throw new AppException("RESULT_CONFIRMATION_BLOCKED",
                    "No selected partition passed mandatory staging confirmation gates.", HttpStatus.CONFLICT);
        }

        long remainingUnconfirmed = allPartitions.stream()
                .filter(p -> !alreadyConfirmed.contains(p) && !confirmedInThisCall.contains(p))
                .count();
        CandidateState targetState = remainingUnconfirmed == 0
                ? CandidateState.CONFIRMED
                : CandidateState.PARTIALLY_CONFIRMED;

        SourceRecord source = repository.findSourceRecord(collegeId, candidate.sourceId());
        Instant confirmedExpiry = retentionService.computeExpiry(RetentionClass.CONFIRMED_SOURCE, now, candidate.expiresAt());

        repository.freezeRevision(collegeId, candidateId, revision.id());
        if (!repository.markCandidateConfirmed(collegeId, candidateId, candidate.version(),
                targetState, revision.revisionNumber(), now, confirmedExpiry)) {
            throw new AppException("RESULT_CONFIRMATION_STALE",
                    "Candidate was modified concurrently during confirmation.", HttpStatus.CONFLICT);
        }

        Instant sourceExpiry = retentionService.computeExpiry(RetentionClass.CONFIRMED_SOURCE, now, source.expiresAt());
        repository.touchSourceRetention(collegeId, source.id(), source.version(),
                RetentionClass.CONFIRMED_SOURCE, source.sourceStatus(), now, sourceExpiry);

        ConfirmationReceiptView receiptView = new ConfirmationReceiptView(
                candidateId, revision.revisionNumber(), command.idempotencyKey(),
                revision.previewDigest(), confirmedCount, blockedCount, skippedCount, now, outcomes);

        try {
            boolean firstRow = true;
            for (PartitionOutcome po : outcomes) {
                repository.insertReceipt(
                        collegeId, candidateId, revision.id(), po.partitionKey(),
                        command.idempotencyKey(), firstRow, requestDigest, revision.previewDigest(),
                        po.outcome(), confirmedCount, blockedCount, skippedCount,
                        receiptView, actorId, now);
                firstRow = false;
            }
        } catch (DuplicateKeyException ex) {
            if (!repository.findReceiptsByIdempotencyKey(collegeId, command.idempotencyKey()).isEmpty()) {
                throw new AppException("RESULT_IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used for a different confirmation request.",
                        HttpStatus.CONFLICT);
            }
            throw new AppException("RESULT_ALREADY_CONFIRMED",
                    "Candidate partition was already confirmed.", HttpStatus.CONFLICT);
        }

        if (outboxService != null && outboxService.isOutboxSchemaPresent()) {
            for (PartitionOutcome po : outcomes) {
                if (po.outcome() == ReceiptOutcome.CONFIRMED) {
                    outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                            candidateId, revision.revisionNumber(), 0, po.partitionKey(),
                            ValidationTriggerKind.STAGING_CONFIRMED, revision.dependencyDigest(),
                            "stage-conf:" + candidateId + ":" + revision.revisionNumber() + ":" + po.partitionKey(),
                            actorId));
                    if (readinessService != null) {
                        readinessService.invalidateDependentPeers(collegeId, candidateId, po.partitionKey(), actorId);
                    }
                }
            }
        }

        tenant.recordAudit(AuditEventType.RESULT_CANDIDATE_CONFIRMED, collegeId, http,
                Map.of("candidateId", candidateId, "revision", revision.revisionNumber(),
                        "confirmedCount", confirmedCount, "blockedCount", blockedCount,
                        "skippedCount", skippedCount));

        return receiptView;
    }

    private CandidateDetail buildCandidateDetail(long collegeId, long candidateId) {
        CandidateSummary summary = repository.findCandidateSummary(collegeId, candidateId);
        SourceSummary source = toSourceSummary(repository.findSourceRecord(collegeId, summary.sourceId()));
        CandidateRevisionView revision = repository.findRevision(collegeId, candidateId, summary.currentRevision());
        List<ObservationView> observations = repository.listObservations(collegeId, revision.id());
        List<IssueView> issues = repository.listIssues(collegeId, revision.id());
        List<ConfirmationReceiptView> receipts = repository.findReceiptsByCandidate(collegeId, candidateId)
                .stream().map(ReceiptRow::receiptView).distinct().toList();

        List<PendingObservation> pendingObs = observations.stream()
                .map(o -> new PendingObservation(o.partitionKey(), o.academicScopeKey(),
                        new ObservationInput(o.partitionKey(), o.scope(), o.unitType(), o.curriculumSubjectId(),
                                o.subjectCode(), o.componentCode(), o.metricCode(), o.sourceCoordinate(),
                                o.rawToken(), o.rawValueType(), o.valueDisposition(), o.normalizedDecimal(),
                                o.normalizedMaxDecimal(), o.normalizedText(), o.assignedCredits(),
                                o.earnedCredits(), o.eligibleCredits(), o.derivedIntent(), o.academicScopeKey())))
                .toList();
        List<DuplicateReviewItem> duplicates = detectDuplicates(collegeId, candidateId, summary.provisionalKey(), pendingObs);

        return new CandidateDetail(summary, source, revision, observations, issues, receipts, duplicates);
    }

    private void verifyConfirmedPartitionsUnchanged(long collegeId, CandidateRow existing, List<ObservationInput> incoming) {
        List<String> confirmedPartitions = repository.findConfirmedPartitions(collegeId, existing.id());
        if (confirmedPartitions.isEmpty()) {
            return;
        }
        CandidateRevisionView prevRev = repository.findRevision(collegeId, existing.id(), existing.currentRevision());
        List<ObservationView> prevObs = repository.listObservations(collegeId, prevRev.id());
        for (String partition : confirmedPartitions) {
            List<String> expectedSigs = prevObs.stream()
                    .filter(o -> partition.equals(o.partitionKey()))
                    .map(ResultStagingService::immutableSignature)
                    .toList();
            List<String> actualSigs = incoming.stream()
                    .filter(o -> partition.equals(normalizePartition(o.partitionKey())))
                    .map(ResultStagingService::immutableSignature)
                    .toList();
            if (!expectedSigs.equals(actualSigs)) {
                throw new AppException("RESULT_CONFIRMED_PARTITION_IMMUTABLE",
                        "Previously confirmed partition '" + partition + "' is immutable and cannot be modified.",
                        HttpStatus.CONFLICT);
            }
        }
    }

    private static String immutableSignature(ObservationView o) {
        return o.scope() + "|" + o.curriculumSubjectId() + "|" + o.sourceCoordinate() + "|"
                + o.valueDisposition() + "|" + (o.normalizedDecimal() != null ? o.normalizedDecimal().text() : "")
                + "|" + (o.normalizedText() != null ? o.normalizedText() : "");
    }

    private static String immutableSignature(ObservationInput o) {
        return o.scope() + "|" + o.curriculumSubjectId() + "|" + o.sourceCoordinate() + "|"
                + o.valueDisposition() + "|" + (o.normalizedDecimal() != null ? o.normalizedDecimal().text() : "")
                + "|" + (o.normalizedText() != null ? o.normalizedText() : "");
    }

    private ResolvedContext resolveAcademicContext(long collegeId, AcademicContextInput ctx,
                                                   boolean hasPerObservationExam, List<PendingIssue> issues) {
        EnrollmentRow enrollment = null;
        if (ctx.enrollmentId() == null) {
            issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_ENROLLMENT", IssueSeverity.BLOCKER,
                    BlockingStage.CONFIRMATION, "CONTEXT:ENROLLMENT", null,
                    "Student enrollment is required for staging confirmation.", null));
        } else {
            enrollment = repository.findEnrollment(collegeId, ctx.enrollmentId());
            if (enrollment == null || "DRAFT".equals(enrollment.lifecycleStatus())) {
                issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_ENROLLMENT", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:ENROLLMENT", null,
                        "Referenced student enrollment was not found or is still DRAFT.", null));
                enrollment = null;
            }
        }

        ExamContextRow exam = null;
        if (ctx.examContextId() == null) {
            if (!hasPerObservationExam) {
                issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_EXAM_CONTEXT", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:EXAM", null,
                        "Examination context is required for staging confirmation.", null));
            }
        } else {
            exam = repository.findExamContext(collegeId, ctx.examContextId());
            if (exam == null) {
                issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_EXAM_CONTEXT", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:EXAM", null,
                        "Referenced examination context was not found.", null));
            }
        }

        PublicationReleaseRow release = null;
        if (ctx.publicationReleaseId() == null) {
            if (!hasPerObservationExam) {
                issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_PUBLICATION_RELEASE", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:RELEASE", null,
                        "Declared publication release is required for staging confirmation.", null));
            }
        } else if (exam != null) {
            release = repository.findPublicationRelease(collegeId, exam.id(), ctx.publicationReleaseId());
            if (release == null) {
                issues.add(new PendingIssue("SHARED", null, "UNRESOLVED_PUBLICATION_RELEASE", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:RELEASE", null,
                        "Publication release does not belong to the examination context.", null));
            }
        }

        boolean historicalPlacement = false;
        List<Long> allocatedSubjects = List.of();
        if (enrollment != null && exam != null) {
            if (enrollment.batchId() != exam.batchId() || enrollment.curriculumId() != exam.curriculumId()) {
                issues.add(new PendingIssue("SHARED", null, "CONTEXT_BATCH_CURRICULUM_MISMATCH",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:ENROLLMENT_EXAM", null,
                        "Enrollment batch or curriculum does not match the examination context.", null));
            }
            historicalPlacement = repository.hasHistoricalPlacement(collegeId, enrollment.id(), exam.semesterId());
            if (!historicalPlacement) {
                issues.add(new PendingIssue("SHARED", null, "MISSING_SEMESTER_PLACEMENT", IssueSeverity.BLOCKER,
                        BlockingStage.CONFIRMATION, "CONTEXT:PLACEMENT", null,
                        "Historical semester placement is missing for this enrollment and semester.", null));
            } else {
                allocatedSubjects = repository.findAllocatedSubjectIds(collegeId, enrollment.id(), exam.semesterId());
            }
        }

        PolicyBinding policyBinding = null;
        Long authorityId = null;
        Long regulationId = null;
        Long authorityScopeId = ctx.authorityScopeId();
        if (exam != null) {
            authorityScopeId = exam.authorityScopeId();
            Resolution resolution = policyAssignmentService.resolveExam(exam.id(), ctx.establishedBinding());
            if (!"RESOLVED".equals(resolution.status()) || resolution.binding() == null) {
                issues.add(new PendingIssue("SHARED", null, "POLICY_" + resolution.status(),
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:POLICY", null,
                        "Exact policy resolution failed with status: " + resolution.status(), null));
            } else {
                policyBinding = resolution.binding();
            }
        }

        return new ResolvedContext(
                enrollment != null ? enrollment.id() : null,
                enrollment != null ? enrollment.studentId() : null,
                enrollment != null ? enrollment.courseId() : null,
                exam != null ? Long.valueOf(exam.batchId()) : (enrollment != null ? Long.valueOf(enrollment.batchId()) : null),
                exam != null ? Long.valueOf(exam.curriculumId()) : (enrollment != null ? Long.valueOf(enrollment.curriculumId()) : null),
                exam != null ? Long.valueOf(exam.semesterId()) : null,
                exam != null ? Long.valueOf(exam.academicYearId()) : (enrollment != null ? Long.valueOf(enrollment.academicYearId()) : null),
                authorityId,
                regulationId,
                authorityScopeId,
                exam != null ? exam.id() : null,
                release != null ? release.id() : null,
                policyBinding != null ? policyBinding.policyVersionId() : null,
                policyBinding,
                historicalPlacement,
                allocatedSubjects);
    }

    private ResolvedContext resolvePartitionContext(long collegeId, String partitionKey, Long enrollmentId,
                                                    ObservationInput obs, List<PendingIssue> issues) {
        EnrollmentRow enrollment = enrollmentId == null ? null : repository.findEnrollment(collegeId, enrollmentId);
        ExamContextRow exam = repository.findExamContext(collegeId, obs.examContextId());
        if (exam == null) {
            issues.add(new PendingIssue(partitionKey, null, "UNRESOLVED_EXAM_CONTEXT",
                    IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:EXAM:" + partitionKey,
                    obs.sourceCoordinate(), "Referenced examination context was not found for partition " + partitionKey + ".", null));
            return new ResolvedContext(enrollmentId, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, false, List.of());
        }
        PublicationReleaseRow release = null;
        if (obs.publicationReleaseId() == null) {
            issues.add(new PendingIssue(partitionKey, null, "UNRESOLVED_PUBLICATION_RELEASE",
                    IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:RELEASE:" + partitionKey,
                    obs.sourceCoordinate(), "Declared publication release is required for partition " + partitionKey + ".", null));
        } else {
            release = repository.findPublicationRelease(collegeId, exam.id(), obs.publicationReleaseId());
            if (release == null) {
                issues.add(new PendingIssue(partitionKey, null, "UNRESOLVED_PUBLICATION_RELEASE",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:RELEASE:" + partitionKey,
                        obs.sourceCoordinate(), "Publication release does not belong to examination context for partition " + partitionKey + ".", null));
            }
        }
        boolean historicalPlacement = false;
        List<Long> allocatedSubjects = List.of();
        if (enrollment != null) {
            if (enrollment.batchId() != exam.batchId() || enrollment.curriculumId() != exam.curriculumId()) {
                issues.add(new PendingIssue(partitionKey, null, "CONTEXT_BATCH_CURRICULUM_MISMATCH",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:ENROLLMENT_EXAM:" + partitionKey,
                        obs.sourceCoordinate(), "Enrollment batch or curriculum does not match examination context for partition " + partitionKey + ".", null));
            }
            historicalPlacement = repository.hasHistoricalPlacement(collegeId, enrollment.id(), exam.semesterId());
            if (!historicalPlacement) {
                issues.add(new PendingIssue(partitionKey, null, "MISSING_SEMESTER_PLACEMENT",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:PLACEMENT:" + partitionKey,
                        obs.sourceCoordinate(), "Historical semester placement is missing for partition " + partitionKey + ".", null));
            } else {
                allocatedSubjects = repository.findAllocatedSubjectIds(collegeId, enrollment.id(), exam.semesterId());
            }
        }
        PolicyBinding policyBinding = null;
        Resolution resolution = policyAssignmentService.resolveExam(exam.id(), obs.establishedBinding());
        if (!"RESOLVED".equals(resolution.status()) || resolution.binding() == null) {
            issues.add(new PendingIssue(partitionKey, null, "POLICY_" + resolution.status(),
                    IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:POLICY:" + partitionKey,
                    obs.sourceCoordinate(), "Exact policy resolution failed for partition " + partitionKey + ": " + resolution.status(), null));
        } else {
            policyBinding = resolution.binding();
        }
        return new ResolvedContext(
                enrollment != null ? enrollment.id() : null,
                enrollment != null ? enrollment.studentId() : null,
                enrollment != null ? enrollment.courseId() : null,
                exam.batchId(), exam.curriculumId(), exam.semesterId(), exam.academicYearId(),
                null, null, exam.authorityScopeId(), exam.id(),
                release != null ? release.id() : null,
                policyBinding != null ? policyBinding.policyVersionId() : null,
                policyBinding, historicalPlacement, allocatedSubjects);
    }

    private void reverifyDependencies(long collegeId, CandidateRow candidate, CandidateRevisionView revision) {
        if (candidate.enrollmentId() == null) {
            throw new AppException("RESULT_CONFIRMATION_BLOCKED",
                    "Mandatory enrollment is unresolved.", HttpStatus.CONFLICT);
        }
        Map<String, ResolvedContext> partitionContexts = new LinkedHashMap<>();
        Object rawPartCtx = revision.context().get("partitionContexts");
        if (rawPartCtx instanceof Map<?, ?> map && !map.isEmpty()) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String pk = String.valueOf(entry.getKey());
                Map<?, ?> val = (Map<?, ?>) entry.getValue();
                Long pExamId = toLong(val.get("examContextId"));
                Long pRelId = toLong(val.get("publicationReleaseId"));
                Long pPolicyId = toLong(val.get("policyVersionId"));
                Long pAssignmentId = toLong(val.get("assignmentId"));
                Long pActivationId = toLong(val.get("activationId"));
                String pResolvedAt = val.get("resolvedAt") != null ? String.valueOf(val.get("resolvedAt")) : null;
                if (pExamId != null && pPolicyId != null && pActivationId != null && pResolvedAt != null) {
                    PolicyBinding pb = new PolicyBinding(pExamId, pPolicyId, pAssignmentId, pActivationId, Instant.parse(pResolvedAt));
                    Resolution res = policyAssignmentService.resolveExam(pExamId, pb);
                    if (!"RESOLVED".equals(res.status())) {
                        throw new AppException("RESULT_DEPENDENCY_CHANGED",
                                "Policy binding for partition " + pk + " is no longer valid (" + res.status() + "); re-preview required.",
                                HttpStatus.CONFLICT);
                    }
                    ExamContextRow ex = repository.findExamContext(collegeId, pExamId);
                    List<Long> alloc = ex == null ? List.of() : repository.findAllocatedSubjectIds(collegeId, candidate.enrollmentId(), ex.semesterId());
                    partitionContexts.put(pk, new ResolvedContext(candidate.enrollmentId(), candidate.studentId(), candidate.courseId(),
                            ex != null ? ex.batchId() : null, ex != null ? ex.curriculumId() : null,
                            ex != null ? ex.semesterId() : null, ex != null ? ex.academicYearId() : null,
                            null, null, ex != null ? ex.authorityScopeId() : null, pExamId, pRelId, pPolicyId, pb, true, alloc));
                }
            }
        } else {
            if (candidate.examContextId() == null || candidate.publicationReleaseId() == null) {
                throw new AppException("RESULT_CONFIRMATION_BLOCKED",
                        "Mandatory enrollment, examination context, or publication release is unresolved.",
                        HttpStatus.CONFLICT);
            }
            Resolution resolution = policyAssignmentService.resolveExam(candidate.examContextId(), revision.policyBinding());
            if (!"RESOLVED".equals(resolution.status())) {
                throw new AppException("RESULT_DEPENDENCY_CHANGED",
                        "Policy binding is no longer valid (" + resolution.status() + "); re-preview required.",
                        HttpStatus.CONFLICT);
            }
        }
        List<Long> allocated = candidate.semesterId() == null
                ? List.of()
                : repository.findAllocatedSubjectIds(collegeId, candidate.enrollmentId(), candidate.semesterId());
        String currentDepDigest = computeDependencyDigest(
                new ResolvedContext(candidate.enrollmentId(), candidate.studentId(), candidate.courseId(),
                        candidate.batchId(), candidate.curriculumId(), candidate.semesterId(),
                        candidate.academicYearId(), candidate.authorityId(), candidate.regulationId(),
                        candidate.authorityScopeId(), candidate.examContextId(), candidate.publicationReleaseId(),
                        candidate.policyVersionId(), revision.policyBinding(), true, allocated),
                partitionContexts, revision.mappingDigest(), revision.declaredCoverage());
        if (!currentDepDigest.equals(revision.dependencyDigest())) {
            throw new AppException("RESULT_DEPENDENCY_CHANGED",
                    "Academic or mapping dependencies changed since preview; re-preview required.",
                    HttpStatus.CONFLICT);
        }
    }

    private static Long toLong(Object val) {
        return val instanceof Number n ? n.longValue() : null;
    }

    private void validateObservations(List<ObservationInput> observations) {
        for (ObservationInput obs : observations) {
            checkDecimal(obs.normalizedDecimal(), "normalizedDecimal");
            checkDecimal(obs.normalizedMaxDecimal(), "normalizedMaxDecimal");
            checkDecimal(obs.assignedCredits(), "assignedCredits");
            checkDecimal(obs.earnedCredits(), "earnedCredits");
            checkDecimal(obs.eligibleCredits(), "eligibleCredits");
        }
    }

    private void checkDecimal(DecimalText value, String field) {
        if (value != null && !value.isValid()) {
            throw new AppException("RESULT_DECIMAL_INVALID",
                    "Field '" + field + "' must be a valid plain decimal string.", HttpStatus.BAD_REQUEST);
        }
    }

    private void checkObservationIssues(long collegeId, ObservationInput obs, String partitionKey,
                                        ResolvedContext resolved, List<PendingIssue> issues) {
        if (obs.curriculumSubjectId() != null && resolved.curriculumId() != null && resolved.semesterId() != null) {
            if (!repository.isSubjectInCurriculum(collegeId, resolved.curriculumId(), resolved.semesterId(),
                    obs.curriculumSubjectId())) {
                issues.add(new PendingIssue(partitionKey, null, "SUBJECT_NOT_IN_CURRICULUM",
                        IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION,
                        "SUBJECT:" + obs.curriculumSubjectId(), obs.sourceCoordinate(),
                        "Subject does not belong to the examination curriculum and semester.", null));
            } else if (resolved.historicalPlacement() && !resolved.allocatedSubjects().contains(obs.curriculumSubjectId())) {
                issues.add(new PendingIssue(partitionKey, null, "SUBJECT_NOT_ALLOCATED",
                        IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION,
                        "SUBJECT:" + obs.curriculumSubjectId(), obs.sourceCoordinate(),
                        "Subject is not allocated to the student's historical semester placement.", null));
            }
        }
        if (obs.valueDisposition() == ValueDisposition.MISSING_SUBJECT
                || obs.valueDisposition() == ValueDisposition.UNMAPPED_FIELD
                || obs.valueDisposition() == ValueDisposition.UNKNOWN_TOKEN
                || obs.valueDisposition() == ValueDisposition.MISSING_COLUMN
                || obs.valueDisposition() == ValueDisposition.BLANK) {
            issues.add(new PendingIssue(partitionKey, null, "UNRESOLVED_" + obs.valueDisposition().name(),
                    IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION,
                    obs.scope().name() + ":" + (obs.subjectCode() != null ? obs.subjectCode() : partitionKey),
                    obs.sourceCoordinate(),
                    "Observation has unresolved disposition " + obs.valueDisposition().name() + " for Phase 08 review.",
                    null));
        }
    }

    private List<DuplicateReviewItem> detectDuplicates(long collegeId, long candidateId, String provisionalKey,
                                                     List<PendingObservation> currentObs) {
        if (provisionalKey == null || provisionalKey.isBlank()) {
            return List.of();
        }
        List<CandidateRow> others = repository.findByProvisionalKey(collegeId, provisionalKey, candidateId);
        if (others.isEmpty()) {
            return List.of();
        }
        Map<String, String> currentSignatures = new HashMap<>();
        for (PendingObservation po : currentObs) {
            currentSignatures.put(po.scopeKey(), obsSignature(po.input()));
        }
        List<DuplicateReviewItem> items = new ArrayList<>();
        for (CandidateRow other : others) {
            CandidateRevisionView otherRev = repository.findRevision(collegeId, other.id(), other.currentRevision());
            List<ObservationView> otherObs = repository.listObservations(collegeId, otherRev.id());
            boolean conflicting = false;
            for (ObservationView oo : otherObs) {
                String mine = currentSignatures.get(oo.academicScopeKey());
                String theirs = obsSignature(oo);
                if (mine != null && !mine.equals(theirs)) {
                    conflicting = true;
                    break;
                }
            }
            if (!conflicting && otherObs.size() != currentObs.size()) {
                conflicting = true;
            }
            items.add(new DuplicateReviewItem(
                    other.id(), other.sourceId(), other.sourceKind(), other.lifecycleState(),
                    conflicting ? "CONFLICTING_OBSERVATIONS" : "PROVISIONAL_DUPLICATE",
                    provisionalKey, conflicting));
        }
        return items;
    }

    private static String obsSignature(ObservationInput obs) {
        return obs.valueDisposition() + "|"
                + (obs.normalizedDecimal() != null ? obs.normalizedDecimal().text() : "") + "|"
                + (obs.normalizedText() != null ? obs.normalizedText() : "");
    }

    private static String obsSignature(ObservationView obs) {
        return obs.valueDisposition() + "|"
                + (obs.normalizedDecimal() != null ? obs.normalizedDecimal().text() : "") + "|"
                + (obs.normalizedText() != null ? obs.normalizedText() : "");
    }

    private String computeDependencyDigest(ResolvedContext resolved, Map<String, ResolvedContext> partitionContexts,
                                           String mappingDigest, String declaredCoverage) {
        Map<String, Object> deps = new LinkedHashMap<>();
        deps.put("enrollmentId", resolved.enrollmentId());
        deps.put("examContextId", resolved.examContextId());
        deps.put("publicationReleaseId", resolved.publicationReleaseId());
        deps.put("policyVersionId", resolved.policyVersionId());
        deps.put("allocatedSubjects", resolved.allocatedSubjects());
        if (partitionContexts != null && !partitionContexts.isEmpty()) {
            Map<String, Object> pcMap = new LinkedHashMap<>();
            partitionContexts.forEach((pk, pc) -> {
                if (pc.examContextId() != null) {
                    pcMap.put(pk, Map.of(
                            "examContextId", String.valueOf(pc.examContextId()),
                            "publicationReleaseId", String.valueOf(pc.publicationReleaseId()),
                            "policyVersionId", String.valueOf(pc.policyVersionId()),
                            "allocatedSubjects", pc.allocatedSubjects()));
                }
            });
            if (!pcMap.isEmpty()) {
                deps.put("partitionContexts", pcMap);
            }
        }
        deps.put("mappingDigest", mappingDigest);
        deps.put("declaredCoverage", declaredCoverage);
        return sha256Hex(repository.encode(deps));
    }

    private static String normalizePartition(String partitionKey) {
        return partitionKey == null || partitionKey.isBlank() ? DEFAULT_PARTITION : partitionKey.trim();
    }

    private static String buildScopeKey(ObservationInput obs, ResolvedContext resolved) {
        if (obs.scope() == ObservationScope.AGGREGATE) {
            return "AGGREGATE:" + (resolved.semesterId() != null ? resolved.semesterId() : "NA")
                    + ":" + (obs.metricCode() != null ? obs.metricCode().name() : "DEFAULT");
        }
        String subject = obs.curriculumSubjectId() != null
                ? String.valueOf(obs.curriculumSubjectId())
                : (obs.subjectCode() != null ? obs.subjectCode() : "UNRESOLVED");
        if (obs.scope() == ObservationScope.COMPONENT) {
            return "COMPONENT:" + subject + ":" + (obs.componentCode() != null ? obs.componentCode() : "DEFAULT");
        }
        return "SUBJECT:" + subject + ":" + (obs.metricCode() != null ? obs.metricCode().name() : "DEFAULT");
    }

    private static String buildProvisionalKey(AcademicContextInput ctx, ResolvedContext resolved) {
        if (resolved.enrollmentId() != null && resolved.examContextId() != null) {
            return "E:" + resolved.enrollmentId() + ":X:" + resolved.examContextId()
                    + ":S:" + (ctx.sittingCode() != null ? ctx.sittingCode().trim() : "DEFAULT");
        }
        if (ctx.externalIdentifier() != null && !ctx.externalIdentifier().isBlank() && resolved.examContextId() != null) {
            return "EXT:" + (ctx.externalNamespace() != null ? ctx.externalNamespace().trim() : "DEFAULT")
                    + ":" + ctx.externalIdentifier().trim() + ":X:" + resolved.examContextId();
        }
        return null;
    }

    private static Map<String, Object> buildContextMap(AcademicContextInput ctx, ResolvedContext resolved,
                                                     Map<String, ResolvedContext> partitionContexts) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("enrollmentId", resolved.enrollmentId());
        map.put("studentId", resolved.studentId());
        map.put("courseId", resolved.courseId());
        map.put("batchId", resolved.batchId());
        map.put("curriculumId", resolved.curriculumId());
        map.put("semesterId", resolved.semesterId());
        map.put("academicYearId", resolved.academicYearId());
        map.put("authorityScopeId", resolved.authorityScopeId());
        map.put("examContextId", resolved.examContextId());
        map.put("publicationReleaseId", resolved.publicationReleaseId());
        map.put("policyVersionId", resolved.policyVersionId());
        map.put("externalNamespace", ctx.externalNamespace());
        map.put("externalIdentifier", ctx.externalIdentifier());
        map.put("sittingCode", ctx.sittingCode());
        if (partitionContexts != null && !partitionContexts.isEmpty()) {
            Map<String, Object> pcMap = new LinkedHashMap<>();
            partitionContexts.forEach((pk, pc) -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("examContextId", pc.examContextId());
                entry.put("publicationReleaseId", pc.publicationReleaseId());
                entry.put("policyVersionId", pc.policyVersionId());
                entry.put("authorityScopeId", pc.authorityScopeId());
                entry.put("semesterId", pc.semesterId());
                if (pc.policyBinding() != null) {
                    entry.put("assignmentId", pc.policyBinding().assignmentId());
                    entry.put("activationId", pc.policyBinding().activationId());
                    entry.put("resolvedAt", pc.policyBinding().resolvedAt().toString());
                }
                pcMap.put(pk, entry);
            });
            map.put("partitionContexts", pcMap);
        }
        if (ctx.extraContext() != null) {
            map.put("extra", ctx.extraContext());
        }
        return map;
    }

    private static Map<String, Object> buildRawPayload(List<ObservationInput> observations) {
        List<Map<String, Object>> items = observations.stream().map(obs -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("partitionKey", normalizePartition(obs.partitionKey()));
            m.put("scope", obs.scope().name());
            m.put("sourceCoordinate", obs.sourceCoordinate());
            m.put("rawToken", obs.rawToken());
            m.put("rawValueType", obs.rawValueType().name());
            return m;
        }).toList();
        return Map.of("observations", items);
    }

    private static Map<String, Object> buildNormalizedPayload(List<PendingObservation> pending) {
        List<Map<String, Object>> items = pending.stream().map(po -> {
            ObservationInput obs = po.input();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("partitionKey", po.partitionKey());
            m.put("scopeKey", po.scopeKey());
            m.put("disposition", obs.valueDisposition().name());
            m.put("decimal", obs.normalizedDecimal() != null ? obs.normalizedDecimal().text() : null);
            m.put("maxDecimal", obs.normalizedMaxDecimal() != null ? obs.normalizedMaxDecimal().text() : null);
            m.put("text", obs.normalizedText());
            return m;
        }).toList();
        return Map.of("observations", items);
    }

    private static SourceSummary toSourceSummary(SourceRecord s) {
        return new SourceSummary(
                s.id(), s.sourceKind(), s.sourceStatus(), s.originReference(),
                s.originalFilename(), s.mimeType(), s.fileSizeBytes(), s.fileDigest(),
                s.mappingVersion(), s.mappingDigest(), s.retentionClass(),
                s.lastActivityAt(), s.expiresAt(), s.bytesPurgedAt(), s.activeHoldCount(), s.createdAt());
    }

    private static BigDecimal toBigDecimal(DecimalText text) {
        return text == null ? null : text.value();
    }

    private static String sha256Hex(String input) {
        return sha256Hex(input.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private record PendingObservation(String partitionKey, String scopeKey, ObservationInput input) {}

    private record PendingIssue(
            String partitionKey,
            Integer observationIndex,
            String issueCode,
            IssueSeverity severity,
            BlockingStage blockingStage,
            String affectedScope,
            String sourceCoordinate,
            String message,
            Map<String, Object> details) {}

    private record ResolvedContext(
            Long enrollmentId,
            Long studentId,
            Long courseId,
            Long batchId,
            Long curriculumId,
            Long semesterId,
            Long academicYearId,
            Long authorityId,
            Long regulationId,
            Long authorityScopeId,
            Long examContextId,
            Long publicationReleaseId,
            Long policyVersionId,
            PolicyBinding policyBinding,
            boolean historicalPlacement,
            List<Long> allocatedSubjects) {}
}
