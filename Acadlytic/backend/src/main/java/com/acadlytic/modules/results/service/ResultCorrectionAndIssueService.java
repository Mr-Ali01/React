package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Component;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateRevisionView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateState;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ReceiptOutcome;
import com.acadlytic.modules.results.dto.ResultValidationDtos.*;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.AllocatedSubjectDetail;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ExamContextRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ReceiptRow;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Module 8.4: Validation Issue Management, Individual Correction Overlays,
 * Policy-Defined Warning Acknowledgment/Revocation, and Transactional Revalidation Triggers.
 */
@Service
@Transactional(readOnly = true)
public class ResultCorrectionAndIssueService {

    private final ResultStagingRepository stagingRepository;
    private final ResultPolicyRepository policyRepository;
    private final ResultValidationRepository validationRepository;
    private final ResultEffectiveObservationService effectiveObservationService;
    private final ResultValidationOutboxService outboxService;
    private final ResultReadinessService readinessService;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final Clock clock;

    @Autowired
    public ResultCorrectionAndIssueService(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService,
            ResultValidationOutboxService outboxService,
            ResultReadinessService readinessService,
            AcademicTenantSupport tenant,
            SecurityContextService security) {
        this(stagingRepository, policyRepository, validationRepository, effectiveObservationService,
                outboxService, readinessService, tenant, security, Clock.systemUTC());
    }

    ResultCorrectionAndIssueService(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService,
            ResultValidationOutboxService outboxService,
            ResultReadinessService readinessService,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            Clock clock) {
        this.stagingRepository = stagingRepository;
        this.policyRepository = policyRepository;
        this.validationRepository = validationRepository;
        this.effectiveObservationService = effectiveObservationService;
        this.outboxService = outboxService;
        this.readinessService = readinessService;
        this.tenant = tenant;
        this.security = security;
        this.clock = clock;
    }

    public Page<ValidationIssueDetailView> listValidationIssues(
            Long candidateId,
            String partitionKey,
            ValidationIssueSeverity severity,
            String issueCode,
            boolean currentOnly,
            int page,
            int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<ValidationIssueView> issues = validationRepository.listIssuesFiltered(
                collegeId, candidateId, partitionKey, severity, issueCode, currentOnly, page, size);
        long total = validationRepository.countIssuesFiltered(
                collegeId, candidateId, partitionKey, severity, issueCode, currentOnly);

        Map<String, Long> latestRunIdCache = new HashMap<>();
        List<ValidationIssueDetailView> items = issues.stream().map(issue -> {
            String key = issue.candidateId() + "|" + issue.partitionKey();
            Long latestRunId = latestRunIdCache.computeIfAbsent(key, k ->
                    validationRepository.listValidationRuns(collegeId, issue.candidateId(), issue.partitionKey()).stream()
                            .filter(r -> r.status() == ValidationRunStatus.COMPLETED)
                            .map(ValidationRunView::id)
                            .findFirst()
                            .orElse(null));
            boolean isCurrent = Objects.equals(latestRunId, issue.validationRunId());
            boolean acknowledgeable = issue.severity() == ValidationIssueSeverity.WARNING
                    && issue.warningFingerprint() != null;
            WarningAcknowledgmentView activeAck = acknowledgeable
                    ? validationRepository.findActiveAcknowledgment(
                            collegeId, issue.candidateId(), issue.partitionKey(), issue.warningFingerprint())
                            .orElse(null)
                    : null;
            return new ValidationIssueDetailView(issue, isCurrent, acknowledgeable, activeAck);
        }).toList();

        return new Page<>(items, page, size, total);
    }

    public PartitionValidationHistoryView getPartitionHistory(long candidateId, String partitionKey) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        CandidateRow candidate = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
        CandidateRevisionView rev = stagingRepository.findRevision(collegeId, candidateId, candidate.confirmedRevision());
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        List<ValidationRunView> runs = validationRepository.listValidationRuns(collegeId, candidateId, partitionKey);
        List<CorrectionRevisionView> revisions = validationRepository.listCorrectionRevisions(collegeId, candidateId, partitionKey);
        List<WarningAcknowledgmentView> acks = validationRepository.listAcknowledgments(collegeId, candidateId, partitionKey);
        List<EffectiveObservationView> effective = rev == null
                ? List.of()
                : effectiveObservationService.resolveEffectiveObservations(collegeId, candidateId, rev.id(), partitionKey);
        return new PartitionValidationHistoryView(
                candidateId, partitionKey, candidate.confirmedRevision(), currentCorrRev,
                runs, revisions, acks, effective);
    }

    @Transactional
    public IndividualCorrectionResult applyIndividualCorrection(
            long candidateId, IndividualCorrectionCommand command, HttpServletRequest http) {
        return applyCorrectionWithSourceKind(candidateId, command, CorrectionSourceKind.INDIVIDUAL, http);
    }

    @Transactional
    public IndividualCorrectionResult applyCorrectionWithSourceKind(
            long candidateId, IndividualCorrectionCommand command, CorrectionSourceKind sourceKind, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = clock.instant();
        String partitionKey = command.partitionKey().trim();

        String requestDigest = computeCorrectionRequestDigest(candidateId, partitionKey, command);
        Optional<CorrectionRevisionView> existingRev =
                validationRepository.findCorrectionRevisionByIdempotencyKey(collegeId, command.idempotencyKey());
        if (existingRev.isPresent()) {
            CorrectionRevisionView rev = existingRev.get();
            if (!rev.previewDigest().equals(requestDigest)
                    || rev.candidateId() != candidateId
                    || !Objects.equals(rev.partitionKey(), partitionKey)) {
                throw new AppException("RESULT_IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used for a different correction request.",
                        HttpStatus.CONFLICT);
            }
            CandidateRow cand = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
            CandidateRevisionView candRev = stagingRepository.findRevision(collegeId, candidateId, cand.confirmedRevision());
            List<CorrectionEntryView> entries = validationRepository.listCorrectionEntriesByRevisionId(collegeId, rev.id());
            List<EffectiveObservationView> effective = effectiveObservationService.resolveEffectiveObservations(
                    collegeId, candidateId, candRev.id(), partitionKey);
            String replayDepDigest = sha256(candRev.dependencyDigest() + "|"
                    + effectiveObservationService.computeEffectiveDigest(effective));
            ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                    candidateId, cand.confirmedRevision(), rev.correctionRevision(), partitionKey,
                    ValidationTriggerKind.CORRECTION_APPLIED, replayDepDigest,
                    "corr:" + command.idempotencyKey(), actorId));
            return new IndividualCorrectionResult(rev, entries.getFirst(), effective, outbox);
        }

        CandidateRow candidate = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
        if (!Objects.equals(candidate.confirmedRevision(), command.expectedCandidateRevision())) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Confirmed candidate revision mismatch; reload before applying correction.", HttpStatus.CONFLICT);
        }
        if (candidate.version() != command.expectedCandidateVersion()) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Candidate was modified concurrently; reload before applying correction.", HttpStatus.CONFLICT);
        }
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        if (currentCorrRev != command.expectedCorrectionRevision()) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Correction revision mismatch; reload before applying correction.", HttpStatus.CONFLICT);
        }

        CandidateRevisionView confirmedRev = stagingRepository.findRevision(
                collegeId, candidateId, candidate.confirmedRevision());
        if (confirmedRev == null || !confirmedRev.frozen()) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Confirmed frozen revision not found.", HttpStatus.CONFLICT);
        }

        validateOperationAndTarget(collegeId, candidate, confirmedRev.id(), partitionKey, command);
        validateDecimalBounds(command.normalizedDecimal(), "normalizedDecimal");
        validateDecimalBounds(command.normalizedMaxDecimal(), "normalizedMaxDecimal");
        validateDecimalBounds(command.assignedCredits(), "assignedCredits");
        validateDecimalBounds(command.earnedCredits(), "earnedCredits");
        validateDecimalBounds(command.eligibleCredits(), "eligibleCredits");

        String effectiveKey = resolveEffectiveKey(command);
        Optional<CorrectionEntryView> latestEntry = validationRepository.findLatestEntryForEffectiveKey(
                collegeId, candidateId, partitionKey, effectiveKey);
        if (command.priorCorrectionEntryId() != null
                && latestEntry.map(e -> !Objects.equals(e.id(), command.priorCorrectionEntryId())).orElse(true)) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "priorCorrectionEntryId does not match the latest correction entry for " + effectiveKey + ".",
                    HttpStatus.CONFLICT);
        }
        Long priorEntryId = command.priorCorrectionEntryId() != null
                ? command.priorCorrectionEntryId()
                : latestEntry.map(CorrectionEntryView::id).orElse(null);

        int nextCorrRev = currentCorrRev + 1;
        Integer parentCorrRev = currentCorrRev > 0 ? currentCorrRev : null;

        long revId = validationRepository.insertCorrectionRevision(
                collegeId, candidateId, partitionKey, nextCorrRev, parentCorrRev,
                sourceKind, command.reason().trim(), actorId,
                command.idempotencyKey(), requestDigest, confirmedRev.dependencyDigest(), now);

        long entryId = validationRepository.insertCorrectionEntry(
                collegeId, revId, candidateId, partitionKey, command.operation(), effectiveKey,
                command.originalObservationId(), priorEntryId, command.observationScope(),
                command.curriculumSubjectId(), command.subjectCode(), command.componentCode(),
                command.metricCode(), command.rawToken(),
                toBigDecimal(command.normalizedDecimal()),
                toBigDecimal(command.normalizedMaxDecimal()),
                command.gradeCode(), command.exceptionalStatus(),
                toBigDecimal(command.assignedCredits()),
                toBigDecimal(command.earnedCredits()),
                toBigDecimal(command.eligibleCredits()),
                now);

        validationRepository.markReadinessStale(collegeId, candidateId, partitionKey, now);

        List<EffectiveObservationView> effective = effectiveObservationService.resolveEffectiveObservations(
                collegeId, candidateId, confirmedRev.id(), partitionKey);
        String newDependencyDigest = sha256(confirmedRev.dependencyDigest() + "|"
                + effectiveObservationService.computeEffectiveDigest(effective));

        ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                candidateId, candidate.confirmedRevision(), nextCorrRev, partitionKey,
                ValidationTriggerKind.CORRECTION_APPLIED, newDependencyDigest,
                "corr:" + command.idempotencyKey(), actorId));

        if (readinessService != null) {
            readinessService.invalidateDependentPeers(collegeId, candidateId, partitionKey, actorId);
        }

        tenant.recordAudit(AuditEventType.RESULT_VALIDATION_CORRECTION_APPLIED, collegeId, http,
                Map.of("candidateId", candidateId, "partitionKey", partitionKey,
                        "operation", command.operation().name(), "correctionRevision", nextCorrRev));

        CorrectionRevisionView revView = validationRepository.findCorrectionRevisionByIdempotencyKey(
                collegeId, command.idempotencyKey()).orElseThrow();
        CorrectionEntryView entryView = validationRepository.listCorrectionEntriesByRevisionId(collegeId, revId)
                .stream().filter(e -> e.id() == entryId).findFirst().orElseThrow();
        return new IndividualCorrectionResult(revView, entryView, effective, outbox);
    }

    @Transactional
    public WarningAckResult acknowledgeWarning(
            long candidateId, WarningAckCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = clock.instant();
        String partitionKey = command.partitionKey().trim();

        Optional<WarningAcknowledgmentView> existingByKey =
                validationRepository.findAcknowledgmentByIdempotencyKey(collegeId, command.idempotencyKey());
        if (existingByKey.isPresent()) {
            WarningAcknowledgmentView existing = existingByKey.get();
            if (existing.candidateId() != candidateId
                    || !Objects.equals(existing.partitionKey(), partitionKey)
                    || !Objects.equals(existing.warningFingerprint(), command.warningFingerprint())
                    || !Objects.equals(existing.reason(), command.reason().trim())) {
                throw new AppException("RESULT_IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used for a different warning acknowledgment.",
                        HttpStatus.CONFLICT);
            }
            CandidateRow cand = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
            int corrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
            ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                    candidateId, cand.confirmedRevision(), corrRev, partitionKey,
                    ValidationTriggerKind.MANUAL_REVALIDATION, sha256(existing.warningFingerprint()),
                    "ack:" + command.idempotencyKey(), actorId));
            return new WarningAckResult(existing, outbox);
        }

        CandidateRow candidate = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
        ValidationRunView run = validationRepository.findValidationRun(collegeId, command.validationRunId())
                .orElseThrow(() -> new AppException("RESULT_VALIDATION_RUN_NOT_FOUND",
                        "Validation run not found.", HttpStatus.NOT_FOUND));
        ValidationRunView latestCompletedRun = validationRepository.listValidationRuns(collegeId, candidateId, partitionKey).stream()
                .filter(r -> r.status() == ValidationRunStatus.COMPLETED)
                .findFirst()
                .orElse(null);
        if (latestCompletedRun == null || latestCompletedRun.id() != run.id()) {
            throw new AppException("RESULT_VALIDATION_RUN_STALE",
                    "Target validation run is superseded or not the latest completed run.", HttpStatus.CONFLICT);
        }
        if (candidate.policyVersionId() != null && run.policyVersionId() != candidate.policyVersionId()) {
            throw new AppException("RESULT_POLICY_BINDING_STALE",
                    "Validation run policy version does not match candidate pinned policy.", HttpStatus.CONFLICT);
        }

        ValidationIssueView issue = validationRepository.listIssuesForRun(collegeId, run.id()).stream()
                .filter(i -> Objects.equals(i.warningFingerprint(), command.warningFingerprint()))
                .findFirst()
                .orElseThrow(() -> new AppException("RESULT_WARNING_NOT_FOUND",
                        "Target warning fingerprint not found in validation run.", HttpStatus.NOT_FOUND));

        if (issue.severity() == ValidationIssueSeverity.BLOCKING) {
            throw new AppException("RESULT_BLOCKING_NOT_ACKNOWLEDGEABLE",
                    "Mandatory BLOCKING integrity issues cannot be acknowledged or bypassed.", HttpStatus.CONFLICT);
        }
        if (issue.severity() != ValidationIssueSeverity.WARNING) {
            throw new AppException("RESULT_WARNING_NOT_ACKNOWLEDGEABLE",
                    "Only policy-defined WARNING issues can be acknowledged.", HttpStatus.CONFLICT);
        }

        Optional<WarningAcknowledgmentView> alreadyActive = validationRepository.findActiveAcknowledgment(
                collegeId, candidateId, partitionKey, command.warningFingerprint());
        if (alreadyActive.isPresent()) {
            throw new AppException("RESULT_WARNING_ALREADY_ACKNOWLEDGED",
                    "An active acknowledgment already exists for this warning.", HttpStatus.CONFLICT);
        }

        long ackId = validationRepository.insertWarningAcknowledgment(
                collegeId, candidateId, partitionKey, command.warningFingerprint(),
                run.policyVersionId(), command.reason().trim(), actorId, command.idempotencyKey(), now);

        validationRepository.markReadinessStale(collegeId, candidateId, partitionKey, now);
        int corrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                candidateId, candidate.confirmedRevision(), corrRev, partitionKey,
                ValidationTriggerKind.MANUAL_REVALIDATION,
                sha256(run.validationDigest() + "|ack:" + ackId),
                "ack:" + command.idempotencyKey(), actorId));

        tenant.recordAudit(AuditEventType.RESULT_WARNING_ACKNOWLEDGED, collegeId, http,
                Map.of("candidateId", candidateId, "partitionKey", partitionKey,
                        "issueCode", issue.issueCode(), "acknowledgmentId", ackId));

        WarningAcknowledgmentView saved = validationRepository.findAcknowledgmentById(collegeId, ackId).orElseThrow();
        return new WarningAckResult(saved, outbox);
    }

    @Transactional
    public WarningAckResult revokeWarningAcknowledgment(
            long candidateId, long ackId, WarningRevokeCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = clock.instant();
        String partitionKey = command.partitionKey().trim();

        WarningAcknowledgmentView ack = validationRepository.findAcknowledgmentById(collegeId, ackId)
                .orElseThrow(() -> new AppException("RESULT_ACKNOWLEDGMENT_NOT_FOUND",
                        "Warning acknowledgment not found.", HttpStatus.NOT_FOUND));
        if (ack.candidateId() != candidateId
                || !Objects.equals(ack.partitionKey(), partitionKey)
                || !Objects.equals(ack.warningFingerprint(), command.warningFingerprint())) {
            throw new AppException("RESULT_ACKNOWLEDGMENT_MISMATCH",
                    "Warning acknowledgment does not match candidate, partition, or fingerprint.", HttpStatus.CONFLICT);
        }

        String revDepDigest = sha256("rev:" + ackId + ":" + command.warningFingerprint() + ":" + command.reason().trim());
        Optional<ValidationOutboxView> existingRevOutbox =
                validationRepository.findOutboxByIdempotencyKey(collegeId, "rev:" + command.idempotencyKey());
        if (existingRevOutbox.isPresent()) {
            CandidateRow cand = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
            int corrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
            ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                    candidateId, cand.confirmedRevision(), corrRev, partitionKey,
                    ValidationTriggerKind.MANUAL_REVALIDATION, revDepDigest,
                    "rev:" + command.idempotencyKey(), actorId));
            return new WarningAckResult(ack, outbox);
        }
        if (ack.status() == AcknowledgmentStatus.REVOKED) {
            throw new AppException("RESULT_ACKNOWLEDGMENT_STALE",
                    "Warning acknowledgment is already revoked.", HttpStatus.CONFLICT);
        }

        boolean updated = validationRepository.revokeWarningAcknowledgment(
                collegeId, ackId, command.expectedVersion(), command.reason().trim(), actorId, now);
        if (!updated) {
            throw new AppException("RESULT_ACKNOWLEDGMENT_STALE",
                    "Warning acknowledgment was modified concurrently; reload before revoking.", HttpStatus.CONFLICT);
        }

        CandidateRow candidate = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
        validationRepository.markReadinessStale(collegeId, candidateId, partitionKey, now);
        int corrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                candidateId, candidate.confirmedRevision(), corrRev, partitionKey,
                ValidationTriggerKind.MANUAL_REVALIDATION,
                revDepDigest,
                "rev:" + command.idempotencyKey(), actorId));

        tenant.recordAudit(AuditEventType.RESULT_WARNING_ACK_REVOKED, collegeId, http,
                Map.of("candidateId", candidateId, "partitionKey", partitionKey, "acknowledgmentId", ackId));

        WarningAcknowledgmentView revoked = validationRepository.findAcknowledgmentById(collegeId, ackId).orElseThrow();
        return new WarningAckResult(revoked, outbox);
    }

    @Transactional(readOnly = true, noRollbackFor = AppException.class)
    public void validateCorrectionReadOnly(long collegeId, long candidateId, IndividualCorrectionCommand command) {
        String partitionKey = command.partitionKey().trim();
        CandidateRow candidate = requireConfirmedCandidate(collegeId, candidateId, partitionKey);
        if (!Objects.equals(candidate.confirmedRevision(), command.expectedCandidateRevision())) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Confirmed candidate revision mismatch; reload before applying correction.", HttpStatus.CONFLICT);
        }
        if (candidate.version() != command.expectedCandidateVersion()) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Candidate was modified concurrently; reload before applying correction.", HttpStatus.CONFLICT);
        }
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partitionKey);
        if (currentCorrRev != command.expectedCorrectionRevision()) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Correction revision mismatch; reload before applying correction.", HttpStatus.CONFLICT);
        }
        CandidateRevisionView confirmedRev = stagingRepository.findRevision(
                collegeId, candidateId, candidate.confirmedRevision());
        if (confirmedRev == null || !confirmedRev.frozen()) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Confirmed frozen revision not found.", HttpStatus.CONFLICT);
        }
        validateOperationAndTarget(collegeId, candidate, confirmedRev.id(), partitionKey, command);
        validateDecimalBounds(command.normalizedDecimal(), "normalizedDecimal");
        validateDecimalBounds(command.normalizedMaxDecimal(), "normalizedMaxDecimal");
        validateDecimalBounds(command.assignedCredits(), "assignedCredits");
        validateDecimalBounds(command.earnedCredits(), "earnedCredits");
        validateDecimalBounds(command.eligibleCredits(), "eligibleCredits");
    }

    private CandidateRow requireConfirmedCandidate(long collegeId, long candidateId, String partitionKey) {
        CandidateRow candidate = stagingRepository.findCandidate(collegeId, candidateId);
        if (candidate == null) {
            throw new AppException("RESULT_CANDIDATE_NOT_FOUND", "Result candidate not found.", HttpStatus.NOT_FOUND);
        }
        if ((candidate.lifecycleState() != CandidateState.CONFIRMED
                && candidate.lifecycleState() != CandidateState.PARTIALLY_CONFIRMED)
                || candidate.confirmedRevision() == null) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Only confirmed staged partitions can be corrected or acknowledged.", HttpStatus.CONFLICT);
        }
        List<ReceiptRow> receipts = stagingRepository.findReceiptsByCandidate(collegeId, candidateId);
        boolean confirmed = receipts.stream().anyMatch(r ->
                r.outcome() == ReceiptOutcome.CONFIRMED
                        && r.revisionNumber() == candidate.confirmedRevision()
                        && Objects.equals(r.partitionKey(), partitionKey));
        if (!confirmed) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Target partition is not confirmed in the active confirmed revision.", HttpStatus.CONFLICT);
        }
        return candidate;
    }

    private void validateOperationAndTarget(
            long collegeId, CandidateRow candidate, long confirmedRevisionId,
            String partitionKey, IndividualCorrectionCommand command) {
        List<EffectiveObservationView> currentEffective = effectiveObservationService.resolveEffectiveObservations(
                collegeId, candidate.id(), confirmedRevisionId, partitionKey);
        String resolvedKey = resolveEffectiveKey(command);

        if (command.operation() == CorrectionOperation.ADD) {
            if (command.originalObservationId() != null) {
                throw new AppException("RESULT_CORRECTION_INVALID",
                        "ADD operation must not reference an originalObservationId.", HttpStatus.BAD_REQUEST);
            }
            boolean duplicateTarget = currentEffective.stream()
                    .filter(v -> !v.excluded())
                    .anyMatch(v -> Objects.equals(v.effectiveObservationKey(), resolvedKey)
                            || (command.curriculumSubjectId() != null
                                    && Objects.equals(v.curriculumSubjectId(), command.curriculumSubjectId())
                                    && Objects.equals(v.scope(), command.observationScope())
                                    && Objects.equals(
                                            v.componentCode() == null ? "" : v.componentCode().toUpperCase(java.util.Locale.ROOT),
                                            command.componentCode() == null ? "" : command.componentCode().toUpperCase(java.util.Locale.ROOT))
                                    && Objects.equals(v.metricCode(), command.metricCode())));
            if (duplicateTarget) {
                throw new AppException("RESULT_CORRECTION_DUPLICATE_TARGET",
                        "Active effective observation already exists for this target; use REPLACE instead of ADD.",
                        HttpStatus.CONFLICT);
            }
        } else {
            if (command.originalObservationId() != null) {
                stagingRepository.listObservations(collegeId, confirmedRevisionId).stream()
                        .filter(o -> o.id() == command.originalObservationId() && Objects.equals(o.partitionKey(), partitionKey))
                        .findFirst()
                        .orElseThrow(() -> new AppException("RESULT_OBSERVATION_NOT_FOUND",
                                "Original observation not found in confirmed partition.", HttpStatus.NOT_FOUND));
            } else if (command.effectiveObservationKey() != null && !command.effectiveObservationKey().isBlank()) {
                boolean existsInEffective = currentEffective.stream()
                        .anyMatch(v -> Objects.equals(v.effectiveObservationKey(), command.effectiveObservationKey().trim()));
                if (!existsInEffective) {
                    throw new AppException("RESULT_OBSERVATION_NOT_FOUND",
                            "Effective observation key not found in confirmed partition.", HttpStatus.NOT_FOUND);
                }
            } else {
                throw new AppException("RESULT_CORRECTION_INVALID",
                        command.operation() + " operation requires originalObservationId or effectiveObservationKey.",
                        HttpStatus.BAD_REQUEST);
            }
        }

        if (command.operation() == CorrectionOperation.CONFLICT_RECONCILE) {
            ValidationRunView latestRun = validationRepository.listValidationRuns(collegeId, candidate.id(), partitionKey)
                    .stream().filter(r -> r.status() == ValidationRunStatus.COMPLETED).findFirst().orElse(null);
            boolean hasExactTargetConflict = latestRun != null
                    && validationRepository.listIssuesForRun(collegeId, latestRun.id()).stream()
                            .filter(i -> i.issueCode().startsWith("CONF_") || i.issueCode().startsWith("DUP_"))
                            .anyMatch(i -> matchesConflictTarget(collegeId, i, command));
            if (!hasExactTargetConflict) {
                throw new AppException("RESULT_CONFLICT_NOT_FOUND",
                        "CONFLICT_RECONCILE requires an active conflict or duplicate issue targeting this observation.",
                        HttpStatus.CONFLICT);
            }
        }

        if (command.observationScope() != ObservationScope.AGGREGATE && command.curriculumSubjectId() != null) {
            if (candidate.enrollmentId() == null || candidate.semesterId() == null) {
                throw new AppException("RESULT_CORRECTION_TARGET_INVALID",
                        "Cannot validate subject target without historical enrollment and semester.", HttpStatus.CONFLICT);
            }
            List<AllocatedSubjectDetail> allocated = stagingRepository.findAllocatedSubjectsWithDetails(
                    collegeId, candidate.enrollmentId(), candidate.semesterId());
            Map<Long, AllocatedSubjectDetail> allocatedById = allocated.stream()
                    .collect(Collectors.toMap(AllocatedSubjectDetail::curriculumSubjectId, a -> a, (a, b) -> a));
            AllocatedSubjectDetail targetAlloc = allocatedById.get(command.curriculumSubjectId());
            if (targetAlloc == null && candidate.authorityScopeId() != null) {
                LocalDate examDate = candidate.examContextId() != null
                        ? Optional.ofNullable(stagingRepository.findExamContext(collegeId, candidate.examContextId()))
                                .map(ExamContextRow::examDate).orElse(null)
                        : null;
                List<Long> eq = validationRepository.findEquivalentTargetIds(
                        collegeId, candidate.authorityScopeId(), command.curriculumSubjectId(), examDate);
                for (Long tid : eq) {
                    if (allocatedById.containsKey(tid)) {
                        targetAlloc = allocatedById.get(tid);
                        break;
                    }
                }
            }
            if (targetAlloc == null) {
                throw new AppException("RESULT_CORRECTION_TARGET_INVALID",
                        "Target curriculum subject is not in the student's historical allocation or active equivalence.",
                        HttpStatus.CONFLICT);
            }

            if (command.observationScope() == ObservationScope.COMPONENT && candidate.policyVersionId() != null) {
                Configuration policy = policyRepository.configuration(collegeId, candidate.policyVersionId());
                if (policy != null && !policy.components().isEmpty()) {
                    String compCode = command.componentCode() == null ? "" : command.componentCode().trim().toUpperCase(java.util.Locale.ROOT);
                    Component compDef = policy.components().stream()
                            .filter(c -> c.code().equalsIgnoreCase(compCode))
                            .findFirst()
                            .orElseThrow(() -> new AppException("RESULT_CORRECTION_TARGET_INVALID",
                                    "Component '" + command.componentCode() + "' is not defined in pinned policy.",
                                    HttpStatus.CONFLICT));
                    if (compDef.unitType() != null && targetAlloc.unitType() != null
                            && !compDef.unitType().name().equalsIgnoreCase(targetAlloc.unitType())) {
                        throw new AppException("RESULT_CORRECTION_TARGET_INVALID",
                                "Component unit type does not match subject unit type.", HttpStatus.CONFLICT);
                    }
                }
            }
        }
    }

    private boolean matchesConflictTarget(long collegeId, ValidationIssueView issue, IndividualCorrectionCommand command) {
        if (command.originalObservationId() != null
                && Objects.equals(issue.observationRef(), String.valueOf(command.originalObservationId()))) {
            return true;
        }
        String scope = issue.affectedScope() == null ? "" : issue.affectedScope().toUpperCase(java.util.Locale.ROOT);
        if (command.curriculumSubjectId() != null && scope.startsWith(command.curriculumSubjectId() + ":")) {
            return true;
        }
        if (command.subjectCode() != null && !command.subjectCode().isBlank()
                && scope.contains(command.subjectCode().trim().toUpperCase(java.util.Locale.ROOT))) {
            return true;
        }
        if (scope.startsWith("CANDIDATE:")) {
            try {
                long peerId = Long.parseLong(scope.substring("CANDIDATE:".length()));
                CandidateRow peer = stagingRepository.findCandidate(collegeId, peerId);
                if (peer != null) {
                    int peerRevNum = peer.confirmedRevision() != null ? peer.confirmedRevision() : peer.currentRevision();
                    CandidateRevisionView peerRev = stagingRepository.findRevision(collegeId, peerId, peerRevNum);
                    if (peerRev != null) {
                        return stagingRepository.listObservations(collegeId, peerRev.id()).stream().anyMatch(po ->
                                Objects.equals(po.curriculumSubjectId(), command.curriculumSubjectId())
                                        && Objects.equals(
                                                po.componentCode() == null ? "" : po.componentCode().toUpperCase(java.util.Locale.ROOT),
                                                command.componentCode() == null ? "" : command.componentCode().toUpperCase(java.util.Locale.ROOT)));
                    }
                }
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        return false;
    }

    private static String resolveEffectiveKey(IndividualCorrectionCommand command) {
        if (command.effectiveObservationKey() != null && !command.effectiveObservationKey().isBlank()) {
            return command.effectiveObservationKey().trim();
        }
        if (command.originalObservationId() != null) {
            return "OBS:" + command.originalObservationId();
        }
        String subj = command.curriculumSubjectId() != null
                ? String.valueOf(command.curriculumSubjectId())
                : Objects.toString(command.subjectCode(), "AGG");
        String comp = Objects.toString(command.componentCode(), "SUBJECT");
        String metric = command.metricCode() != null ? command.metricCode().name() : "MARKS";
        return "ADD:" + subj + ":" + comp + ":" + metric;
    }

    private static void validateDecimalBounds(DecimalText dt, String field) {
        if (dt == null) return;
        if (!dt.isValid()) {
            throw new AppException("RESULT_CORRECTION_INVALID_DECIMAL",
                    "Invalid decimal format for " + field + ".", HttpStatus.BAD_REQUEST);
        }
        BigDecimal bd = dt.value();
        if (bd.scale() > 10 || (bd.precision() - bd.scale()) > 14) {
            throw new AppException("RESULT_CORRECTION_INVALID_DECIMAL",
                    "Decimal value for " + field + " exceeds DECIMAL(24,10) bounds.", HttpStatus.BAD_REQUEST);
        }
    }

    private static BigDecimal toBigDecimal(DecimalText dt) {
        return dt == null ? null : dt.value();
    }

    private static String computeCorrectionRequestDigest(
            long candidateId, String partitionKey, IndividualCorrectionCommand c) {
        return sha256(candidateId + "|" + partitionKey + "|"
                + c.expectedCandidateRevision() + "|" + c.expectedCorrectionRevision() + "|"
                + c.expectedCandidateVersion() + "|" + c.operation() + "|"
                + Objects.toString(c.originalObservationId(), "") + "|"
                + resolveEffectiveKey(c) + "|"
                + c.observationScope() + "|"
                + Objects.toString(c.curriculumSubjectId(), "") + "|"
                + Objects.toString(c.componentCode(), "") + "|"
                + Objects.toString(c.metricCode(), "") + "|"
                + Objects.toString(c.rawToken(), "") + "|"
                + (c.normalizedDecimal() != null ? c.normalizedDecimal().text() : "") + "|"
                + Objects.toString(c.gradeCode(), "") + "|"
                + Objects.toString(c.exceptionalStatus(), "") + "|"
                + (c.earnedCredits() != null ? c.earnedCredits().text() : "") + "|"
                + c.reason().trim());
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
