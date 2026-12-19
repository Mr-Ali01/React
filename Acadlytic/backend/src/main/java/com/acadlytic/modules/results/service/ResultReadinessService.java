package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateRevisionView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateState;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ReceiptOutcome;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.PartitionReadinessView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessQueueRowView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationDashboardSummaryView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationEnqueueCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationTriggerKind;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAcknowledgmentView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningKind;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ProcessingHandoffPayload;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.AllocatedSubjectDetail;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ReceiptRow;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository.PeerCandidateEvidence;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Module 8.6: Processing Readiness, Dependency Fingerprinting, Dependent-Peer Invalidation,
 * and Phase 09 Transactional verifyAndLockForProcessing Handoff Contract.
 * Never creates authoritative attempts or executes Phase 09 calculations.
 */
@Service
public class ResultReadinessService {

    private final ResultStagingRepository stagingRepository;
    private final ResultPolicyRepository policyRepository;
    private final ResultValidationRepository validationRepository;
    private final ResultEffectiveObservationService effectiveObservationService;
    private final ResultValidationOutboxService outboxService;
    private final AcademicTenantSupport tenant;
    private final Clock clock;

    @Autowired
    public ResultReadinessService(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService,
            ResultValidationOutboxService outboxService,
            AcademicTenantSupport tenant) {
        this(stagingRepository, policyRepository, validationRepository,
                effectiveObservationService, outboxService, tenant, Clock.systemUTC());
    }

    ResultReadinessService(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService,
            ResultValidationOutboxService outboxService,
            AcademicTenantSupport tenant,
            Clock clock) {
        this.stagingRepository = stagingRepository;
        this.policyRepository = policyRepository;
        this.validationRepository = validationRepository;
        this.effectiveObservationService = effectiveObservationService;
        this.outboxService = outboxService;
        this.tenant = tenant;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public String computeLiveDependencyDigest(long collegeId, long candidateId, String partitionKey) {
        CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null || cand.confirmedRevision() == null) {
            return sha256("UNCONFIRMED:" + collegeId + ":" + candidateId + ":" + partitionKey);
        }
        CandidateRevisionView rev = stagingRepository.findRevision(collegeId, candidateId, cand.confirmedRevision());
        int corrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        List<EffectiveObservationView> effective = rev == null
                ? List.of()
                : effectiveObservationService.resolveEffectiveObservations(collegeId, candidateId, rev.id(), partitionKey);
        String effDigest = effectiveObservationService.computeEffectiveDigest(effective);

        StringBuilder allocSig = new StringBuilder();
        if (cand.enrollmentId() != null && cand.semesterId() != null) {
            for (AllocatedSubjectDetail a : stagingRepository.findAllocatedSubjectsWithDetails(
                    collegeId, cand.enrollmentId(), cand.semesterId())) {
                allocSig.append(a.curriculumSubjectId()).append(':')
                        .append(a.requirementType()).append(':')
                        .append(Objects.toString(a.credits(), "")).append(';');
            }
        }

        String ackSig = validationRepository.listAcknowledgments(collegeId, candidateId, partitionKey).stream()
                .filter(a -> a.status().name().equals("ACTIVE"))
                .map(a -> a.id() + ":" + a.warningFingerprint() + ":" + a.policyVersionId())
                .sorted()
                .collect(Collectors.joining(","));

        StringBuilder peerSig = new StringBuilder();
        if (cand.studentId() != null) {
            for (PeerCandidateEvidence p : validationRepository.findPeerConfirmedOrActiveCandidates(
                    collegeId, cand.studentId(), candidateId)) {
                if (Objects.equals(p.enrollmentId(), cand.enrollmentId())
                        && Objects.equals(p.semesterId(), cand.semesterId())
                        && Objects.equals(p.examContextId(), cand.examContextId())) {
                    int pRev = p.confirmedRevision() != null ? p.confirmedRevision() : p.currentRevision();
                    List<String> pParts = validationRepository.findConfirmedPartitions(collegeId, p.candidateId(), pRev)
                            .stream().sorted().toList();
                    for (String pPart : pParts) {
                        int pCorr = validationRepository.findLatestCorrectionRevisionNumber(collegeId, p.candidateId(), pPart);
                        peerSig.append(p.candidateId()).append(':').append(pRev)
                                .append(':').append(pPart).append(':').append(pCorr).append(';');
                    }
                }
            }
        }

        return sha256(collegeId + "|" + candidateId + "|" + partitionKey + "|"
                + cand.confirmedRevision() + "|" + corrRev + "|"
                + Objects.toString(cand.enrollmentId(), "") + "|"
                + Objects.toString(cand.semesterId(), "") + "|"
                + Objects.toString(cand.examContextId(), "") + "|"
                + Objects.toString(cand.publicationReleaseId(), "") + "|"
                + Objects.toString(cand.policyVersionId(), "") + "|"
                + allocSig + "|" + effDigest + "|" + ackSig + "|" + peerSig);
    }

    @Transactional
    public PartitionReadinessView evaluateAndPublishReadiness(
            long collegeId, long candidateId, String partitionKey, ValidationRunView run) {
        CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null || cand.confirmedRevision() == null) {
            throw new AppException("RESULT_READINESS_INELIGIBLE",
                    "Candidate partition is not confirmed.", HttpStatus.CONFLICT);
        }
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        long latestGen = validationRepository.latestGeneration(collegeId, candidateId, partitionKey);
        String liveDepDigest = computeLiveDependencyDigest(collegeId, candidateId, partitionKey);

        List<ValidationIssueView> issues = validationRepository.listIssuesForRun(collegeId, run.id());
        boolean hasBlocking = issues.stream().anyMatch(i -> i.severity() == ValidationIssueSeverity.BLOCKING);
        boolean allAckRequiredValid = allAckRequiredWarningsAcknowledged(
                collegeId, candidateId, partitionKey, run.policyVersionId(), issues);

        ReadinessState state;
        if (run.status() != ValidationRunStatus.COMPLETED
                || run.candidateRevision() != cand.confirmedRevision()
                || run.correctionRevision() != currentCorrRev
                || !Objects.equals(run.policyVersionId(), cand.policyVersionId())
                || run.requestGeneration() < latestGen
                || !Objects.equals(run.dependencyDigest(), liveDepDigest)) {
            state = ReadinessState.STALE;
        } else if (hasBlocking || !allAckRequiredValid) {
            state = ReadinessState.NOT_READY;
        } else {
            state = ReadinessState.READY_FOR_PROCESSING;
        }

        validationRepository.upsertReadiness(
                collegeId, candidateId, partitionKey,
                run.candidateRevision(), run.correctionRevision(), run.requestGeneration(),
                run.id(), run.policyVersionId(), run.validationDigest(), liveDepDigest,
                state, clock.instant());

        return validationRepository.findReadiness(collegeId, candidateId, partitionKey).orElseThrow();
    }

    @Transactional
    public void invalidateDependentPeers(
            long collegeId, long candidateId, String partitionKey, long actorId) {
        CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null || cand.studentId() == null) return;
        Instant now = clock.instant();
        for (PeerCandidateEvidence peer : validationRepository.findPeerConfirmedOrActiveCandidates(
                collegeId, cand.studentId(), candidateId)) {
            if (!Objects.equals(peer.enrollmentId(), cand.enrollmentId())
                    || !Objects.equals(peer.semesterId(), cand.semesterId())
                    || !Objects.equals(peer.examContextId(), cand.examContextId())) {
                continue;
            }
            Set<String> peerParts = validationRepository.findConfirmedPartitions(
                    collegeId, peer.candidateId(),
                    peer.confirmedRevision() != null ? peer.confirmedRevision() : peer.currentRevision());
            for (String pKey : peerParts) {
                validationRepository.markReadinessStale(collegeId, peer.candidateId(), pKey, now);
                int pCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, peer.candidateId(), pKey);
                String depDigest = computeLiveDependencyDigest(collegeId, peer.candidateId(), pKey);
                outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                        peer.candidateId(),
                        peer.confirmedRevision() != null ? peer.confirmedRevision() : peer.currentRevision(),
                        pCorrRev, pKey, ValidationTriggerKind.DEPENDENCY_CHANGE,
                        depDigest, null, actorId));
            }
        }
    }

    @Transactional(readOnly = true)
    public ValidationDashboardSummaryView getDashboardSummary() {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return validationRepository.fetchDashboardSummary(collegeId, outboxService.isAutoWorkerEnabled());
    }

    @Transactional(readOnly = true)
    public Page<ReadinessQueueRowView> listReadinessQueue(
            ReadinessState readinessState, Long candidateId, String search, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return validationRepository.listReadinessQueue(collegeId, readinessState, candidateId, search, page, size);
    }

    @Transactional(readOnly = true)
    public ReadinessDetailView getReadinessDetail(long candidateId, String partitionKey) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null || cand.confirmedRevision() == null) {
            throw new AppException("RESULT_CANDIDATE_NOT_FOUND",
                    "Confirmed result candidate not found.", HttpStatus.NOT_FOUND);
        }
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        PartitionReadinessView readiness = validationRepository.findReadiness(collegeId, candidateId, partitionKey).orElse(null);
        ValidationRunView latestRun = validationRepository.listValidationRuns(collegeId, candidateId, partitionKey).stream()
                .filter(r -> r.status() == ValidationRunStatus.COMPLETED)
                .findFirst().orElse(null);
        List<ValidationIssueView> issues = latestRun == null
                ? List.of()
                : validationRepository.listIssuesForRun(collegeId, latestRun.id());
        List<ValidationIssueView> blocking = issues.stream()
                .filter(i -> i.severity() == ValidationIssueSeverity.BLOCKING).toList();
        List<ValidationIssueView> unackWarnings = issues.stream()
                .filter(i -> i.severity() == ValidationIssueSeverity.WARNING && i.warningKind() == WarningKind.ACK_REQUIRED)
                .filter(i -> i.warningFingerprint() == null || validationRepository.findActiveAcknowledgment(
                        collegeId, candidateId, partitionKey, i.warningFingerprint()).isEmpty())
                .toList();
        long latestGen = validationRepository.latestGeneration(collegeId, candidateId, partitionKey);
        PartitionReadinessView effectiveReadiness = readiness;
        if (readiness != null && readiness.readinessState() == ReadinessState.READY_FOR_PROCESSING) {
            String liveDepDigest = computeLiveDependencyDigest(collegeId, candidateId, partitionKey);
            if (readiness.candidateRevision() != cand.confirmedRevision()
                    || readiness.correctionRevision() != currentCorrRev
                    || readiness.requestGeneration() < latestGen
                    || !Objects.equals(readiness.policyVersionId(), cand.policyVersionId())
                    || !Objects.equals(readiness.dependencyDigest(), liveDepDigest)) {
                effectiveReadiness = new PartitionReadinessView(
                        readiness.id(), readiness.collegeId(), readiness.candidateId(), readiness.partitionKey(),
                        readiness.candidateRevision(), readiness.correctionRevision(), readiness.requestGeneration(),
                        readiness.validationRunId(), readiness.policyVersionId(), readiness.validationDigest(),
                        readiness.dependencyDigest(), ReadinessState.STALE, readiness.updatedAt(), readiness.version());
            } else if (!blocking.isEmpty() || !unackWarnings.isEmpty()) {
                effectiveReadiness = new PartitionReadinessView(
                        readiness.id(), readiness.collegeId(), readiness.candidateId(), readiness.partitionKey(),
                        readiness.candidateRevision(), readiness.correctionRevision(), readiness.requestGeneration(),
                        readiness.validationRunId(), readiness.policyVersionId(), readiness.validationDigest(),
                        readiness.dependencyDigest(), ReadinessState.NOT_READY, readiness.updatedAt(), readiness.version());
            }
        }
        return new ReadinessDetailView(
                candidateId, partitionKey, cand.confirmedRevision(), currentCorrRev,
                effectiveReadiness, latestRun, blocking, unackWarnings, latestGen);
    }

    /**
     * Phase 09 Transactional Handoff Contract:
     * Requires an active caller transaction (Propagation.MANDATORY), acquires College-first lock,
     * locks result_partition_readiness FOR UPDATE (held until caller transaction commits/rolls back),
     * re-verifies revisions, digests, latest generation, blocking issues, and acknowledgments,
     * and returns immutable validated effective-observation & policy evidence without mutating results.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ProcessingHandoffPayload verifyAndLockForProcessing(
            long candidateId,
            String partitionKey,
            int expectedCandidateRevision,
            int expectedCorrectionRevision,
            String expectedValidationDigest,
            String expectedDependencyDigest) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();

        CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null
                || (cand.lifecycleState() != CandidateState.CONFIRMED
                        && cand.lifecycleState() != CandidateState.PARTIALLY_CONFIRMED)
                || cand.confirmedRevision() == null
                || cand.confirmedRevision() != expectedCandidateRevision
                || cand.policyVersionId() == null) {
            throw new AppException("RESULT_READINESS_INELIGIBLE",
                    "Candidate partition is not confirmed at expected revision with pinned policy.", HttpStatus.CONFLICT);
        }

        List<ReceiptRow> receipts = stagingRepository.findReceiptsByCandidate(collegeId, candidateId);
        boolean partConfirmed = receipts.stream().anyMatch(r ->
                r.outcome() == ReceiptOutcome.CONFIRMED
                        && r.revisionNumber() == expectedCandidateRevision
                        && Objects.equals(r.partitionKey(), partitionKey));
        if (!partConfirmed) {
            throw new AppException("RESULT_READINESS_INELIGIBLE",
                    "Target partition is not confirmed.", HttpStatus.CONFLICT);
        }

        PartitionReadinessView readiness = validationRepository.findReadinessForUpdate(collegeId, candidateId, partitionKey)
                .orElseThrow(() -> new AppException("RESULT_NOT_READY",
                        "Partition readiness record does not exist; run validation first.", HttpStatus.CONFLICT));

        if (readiness.readinessState() != ReadinessState.READY_FOR_PROCESSING) {
            throw new AppException("RESULT_NOT_READY",
                    "Partition readiness state is " + readiness.readinessState() + ", not READY_FOR_PROCESSING.",
                    HttpStatus.CONFLICT);
        }

        int liveCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        long latestGen = validationRepository.latestGeneration(collegeId, candidateId, partitionKey);
        if (readiness.candidateRevision() != expectedCandidateRevision
                || readiness.correctionRevision() != expectedCorrectionRevision
                || liveCorrRev != expectedCorrectionRevision
                || !Objects.equals(readiness.policyVersionId(), cand.policyVersionId())
                || readiness.requestGeneration() < latestGen
                || !Objects.equals(readiness.validationDigest(), expectedValidationDigest)
                || !Objects.equals(readiness.dependencyDigest(), expectedDependencyDigest)) {
            throw new AppException("RESULT_READINESS_STALE",
                    "Readiness evidence is stale or superseded; revalidate before processing.", HttpStatus.CONFLICT);
        }

        String liveDepDigest = computeLiveDependencyDigest(collegeId, candidateId, partitionKey);
        if (!liveDepDigest.equals(readiness.dependencyDigest())) {
            validationRepository.markReadinessStale(collegeId, candidateId, partitionKey, clock.instant());
            throw new AppException("RESULT_READINESS_STALE",
                    "Relevant academic, observation, or peer dependency changed since last validation.",
                    HttpStatus.CONFLICT);
        }

        ValidationRunView run = validationRepository.findValidationRun(collegeId, readiness.validationRunId())
                .orElseThrow(() -> new AppException("RESULT_VALIDATION_RUN_NOT_FOUND",
                        "Bound validation run not found.", HttpStatus.CONFLICT));
        List<ValidationIssueView> issues = validationRepository.listIssuesForRun(collegeId, run.id());
        if (issues.stream().anyMatch(i -> i.severity() == ValidationIssueSeverity.BLOCKING)
                || !allAckRequiredWarningsAcknowledged(collegeId, candidateId, partitionKey, cand.policyVersionId(), issues)) {
            throw new AppException("RESULT_NOT_READY",
                    "Unresolved blocking issues or missing warning acknowledgments prevent processing.",
                    HttpStatus.CONFLICT);
        }

        CandidateRevisionView rev = stagingRepository.findRevision(collegeId, candidateId, expectedCandidateRevision);
        Configuration policyConfig = policyRepository.configuration(collegeId, cand.policyVersionId());
        List<EffectiveObservationView> effective = effectiveObservationService.resolveEffectiveObservations(
                collegeId, candidateId, rev.id(), partitionKey).stream()
                .filter(e -> !e.excluded())
                .toList();

        return new ProcessingHandoffPayload(
                collegeId, candidateId, partitionKey,
                expectedCandidateRevision, expectedCorrectionRevision,
                cand.policyVersionId(), run.id(),
                readiness.validationDigest(), readiness.dependencyDigest(),
                policyConfig, effective);
    }

    private boolean allAckRequiredWarningsAcknowledged(
            long collegeId, long candidateId, String partitionKey,
            long policyVersionId, List<ValidationIssueView> issues) {
        for (ValidationIssueView issue : issues) {
            if (issue.severity() == ValidationIssueSeverity.WARNING
                    && issue.warningKind() == WarningKind.ACK_REQUIRED) {
                if (issue.warningFingerprint() == null) return false;
                WarningAcknowledgmentView ack = validationRepository.findActiveAcknowledgment(
                        collegeId, candidateId, partitionKey, issue.warningFingerprint()).orElse(null);
                if (ack == null || ack.policyVersionId() != policyVersionId) {
                    return false;
                }
            }
        }
        return true;
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
