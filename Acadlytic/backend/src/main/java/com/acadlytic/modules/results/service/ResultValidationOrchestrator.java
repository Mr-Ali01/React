package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultValidationDtos.DiscoveryResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.PartitionReadinessView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationEnqueueCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationTriggerKind;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository.ConfirmedPartitionRef;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine.ValidationRunResult;
import com.acadlytic.security.SecurityContextService;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Module 8.6: Durable Validation Orchestrator.
 * Executes claimed outbox entries with claim-token fencing, stale-generation rejection,
 * effective-observation validation, and readiness publication.
 * Automatic scheduled polling remains disabled when app.results.validation.auto-worker.enabled=false.
 */
@Service
public class ResultValidationOrchestrator {

    private final ResultValidationOutboxService outboxService;
    private final ResultPolicyValidationEngine validationEngine;
    private final ResultReadinessService readinessService;
    private final ResultStagingRepository stagingRepository;
    private final ResultValidationRepository validationRepository;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final TransactionTemplate txTemplate;

    public ResultValidationOrchestrator(
            ResultValidationOutboxService outboxService,
            ResultPolicyValidationEngine validationEngine,
            ResultReadinessService readinessService,
            ResultStagingRepository stagingRepository,
            ResultValidationRepository validationRepository,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            PlatformTransactionManager txManager) {
        this.outboxService = outboxService;
        this.validationEngine = validationEngine;
        this.readinessService = readinessService;
        this.stagingRepository = stagingRepository;
        this.validationRepository = validationRepository;
        this.tenant = tenant;
        this.security = security;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    @Scheduled(fixedDelayString = "${app.results.validation.auto-worker.poll-ms:5000}")
    public void scheduledPoll() {
        if (!outboxService.isAutoWorkerEnabled()) {
            return;
        }
        pollAndProcessBatch();
    }

    public List<ValidationOutboxView> pollAndProcessBatch() {
        List<ValidationOutboxView> claimed = outboxService.claimBatch(ResultValidationOutboxService.MAX_CLAIM_BATCH);
        List<ValidationOutboxView> processed = new ArrayList<>(claimed.size());
        for (ValidationOutboxView item : claimed) {
            processClaimed(item);
            validationRepository.findOutboxById(item.collegeId(), item.id()).ifPresent(processed::add);
        }
        return processed;
    }

    public void processClaimed(ValidationOutboxView claimed) {
        try {
            txTemplate.executeWithoutResult(status -> {
                long collegeId = claimed.collegeId();
                long latestGen = validationRepository.latestGeneration(
                        collegeId, claimed.candidateId(), claimed.partitionKey());
                if (claimed.requestGeneration() < latestGen) {
                    throw new AppException("VALIDATION_STALE_GENERATION",
                            "Superseded generation cannot publish validation or readiness.",
                            HttpStatus.CONFLICT);
                }

                int liveCorrRev = validationRepository.findLatestCorrectionRevisionNumber(
                        collegeId, claimed.candidateId(), claimed.partitionKey());
                String liveDepDigest = readinessService.computeLiveDependencyDigest(
                        collegeId, claimed.candidateId(), claimed.partitionKey());

                ValidationRunResult runResult = validationEngine.validateConfirmedPartition(
                        collegeId, claimed.candidateId(), claimed.partitionKey(),
                        claimed.candidateRevision(), liveCorrRev, claimed.requestGeneration(),
                        claimed.id(), liveDepDigest);

                readinessService.evaluateAndPublishReadiness(
                        collegeId, claimed.candidateId(), claimed.partitionKey(), runResult.run());

                outboxService.completeClaimed(collegeId, claimed.id(), claimed.claimToken());
            });
        } catch (AppException ex) {
            if ("VALIDATION_CLAIM_FENCED".equals(ex.getErrorCode())
                    || "VALIDATION_STALE_GENERATION".equals(ex.getErrorCode())) {
                return;
            }
            safeRecordFailure(claimed, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            safeRecordFailure(claimed, "VALIDATION_EXECUTION_ERROR", ex.getMessage());
        }
    }

    private void safeRecordFailure(ValidationOutboxView claimed, String code, String msg) {
        try {
            outboxService.recordFailure(claimed.collegeId(), claimed.id(), claimed.claimToken(),
                    code != null ? code : "VALIDATION_ERROR",
                    msg != null ? msg : "Validation execution failed.");
        } catch (AppException ignored) {
            // Claim expired or fenced by another worker
        }
    }

    @Transactional
    public RevalidateResult requestManualRevalidation(
            long candidateId, String partitionKey, RevalidateCommand command) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        String partKey = partitionKey.trim();

        ResultStagingRepository.CandidateRow cand = stagingRepository.findCandidate(collegeId, candidateId);
        if (cand == null || cand.confirmedRevision() == null) {
            throw new AppException("RESULT_CANDIDATE_NOT_FOUND",
                    "Confirmed candidate not found.", HttpStatus.NOT_FOUND);
        }
        if (!Objects.equals(cand.confirmedRevision(), command.expectedCandidateRevision())) {
            throw new AppException("RESULT_VALIDATION_STALE",
                    "Confirmed candidate revision mismatch.", HttpStatus.CONFLICT);
        }
        int liveCorrRev = validationRepository.findLatestCorrectionRevisionNumber(collegeId, candidateId, partKey);
        if (liveCorrRev != command.expectedCorrectionRevision()) {
            throw new AppException("RESULT_VALIDATION_STALE",
                    "Correction revision mismatch.", HttpStatus.CONFLICT);
        }

        String depDigest = readinessService.computeLiveDependencyDigest(collegeId, candidateId, partKey);
        ValidationOutboxView outbox = outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                candidateId, cand.confirmedRevision(), liveCorrRev, partKey,
                ValidationTriggerKind.MANUAL_REVALIDATION, depDigest, command.idempotencyKey(), actorId));
        PartitionReadinessView readiness = validationRepository.findReadiness(collegeId, candidateId, partKey).orElse(null);
        return new RevalidateResult(outbox, null, readiness);
    }

    @Transactional
    public ValidationOutboxView retryFailedOutbox(long outboxId) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        ValidationOutboxView failed = validationRepository.findOutboxById(collegeId, outboxId)
                .orElseThrow(() -> new AppException("OUTBOX_NOT_FOUND",
                        "Validation outbox entry not found.", HttpStatus.NOT_FOUND));
        if (failed.status() != ValidationOutboxStatus.FAILED) {
            throw new AppException("VALIDATION_RETRY_INELIGIBLE",
                    "Only FAILED outbox entries can be retried manually.", HttpStatus.CONFLICT);
        }
        int liveCorrRev = validationRepository.findLatestCorrectionRevisionNumber(
                collegeId, failed.candidateId(), failed.partitionKey());
        String depDigest = readinessService.computeLiveDependencyDigest(
                collegeId, failed.candidateId(), failed.partitionKey());
        return outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                failed.candidateId(), failed.candidateRevision(), liveCorrRev, failed.partitionKey(),
                ValidationTriggerKind.MANUAL_RETRY, depDigest, null, actorId));
    }

    @Transactional(readOnly = true)
    public Page<ValidationOutboxView> listOutbox(
            ValidationOutboxStatus status, Long candidateId, String partitionKey, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return validationRepository.listOutbox(collegeId, status, candidateId, partitionKey, page, size);
    }

    @Transactional
    public DiscoveryResult discoverAndEnqueueUnvalidated(int limit) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        List<ConfirmedPartitionRef> refs = outboxService.discoverUnvalidatedConfirmedPartitions(collegeId, limit);
        int enqueued = 0;
        for (ConfirmedPartitionRef ref : refs) {
            int corrRev = validationRepository.findLatestCorrectionRevisionNumber(
                    collegeId, ref.candidateId(), ref.partitionKey());
            String depDigest = readinessService.computeLiveDependencyDigest(
                    collegeId, ref.candidateId(), ref.partitionKey());
            outboxService.enqueue(collegeId, new ValidationEnqueueCommand(
                    ref.candidateId(), ref.revisionNumber(), corrRev, ref.partitionKey(),
                    ValidationTriggerKind.STAGING_CONFIRMED, depDigest,
                    "disc:" + ref.candidateId() + ":" + ref.revisionNumber() + ":" + ref.partitionKey(),
                    actorId));
            enqueued++;
        }
        return new DiscoveryResult(refs.size(), enqueued);
    }
}
