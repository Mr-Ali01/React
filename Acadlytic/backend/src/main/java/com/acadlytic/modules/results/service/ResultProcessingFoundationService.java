package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Module 9.1 Persistence Foundation Service.
 * Provides idempotent request persistence, claim-generation lease recovery (IG-09-18),
 * and atomic persistence primitives without implementing Modules 9.2-9.6 business engines.
 */
@Service
public class ResultProcessingFoundationService {
    private final ResultProcessingFoundationRepository repository;
    private final AcademicTenantSupport tenant;
    private final Clock clock = Clock.systemUTC();

    public ResultProcessingFoundationService(
            ResultProcessingFoundationRepository repository,
            AcademicTenantSupport tenant) {
        this.repository = repository;
        this.tenant = tenant;
    }

    @Transactional
    public ProcessingRequestView createOrReplayProcessingRequest(
            String idempotencyKey,
            String requestScopeJson,
            String requestPayloadDigest,
            String previewDigest,
            String dependencyDigest,
            String claimToken,
            Instant leaseExpiresAt,
            long actorUserId) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        ProcessingRequestView existing = repository.findProcessingRequestByIdempotencyKey(collegeId, idempotencyKey)
                .orElse(null);
        if (existing != null) {
            if (!Objects.equals(existing.requestPayloadDigest(), requestPayloadDigest)
                    || !Objects.equals(existing.previewDigest(), previewDigest)
                    || !Objects.equals(existing.dependencyDigest(), dependencyDigest)) {
                throw new AppException(
                        "RESULT_PROCESSING_IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used with a different processing request payload or digest.",
                        HttpStatus.CONFLICT);
            }
            return existing;
        }
        Instant now = clock.instant();
        long id = repository.insertProcessingRequest(
                collegeId, idempotencyKey, requestScopeJson, requestPayloadDigest,
                previewDigest, dependencyDigest, claimToken, leaseExpiresAt, actorUserId, now);
        return repository.findProcessingRequestById(collegeId, id).orElseThrow();
    }

    @Transactional
    public ProcessingRequestView reclaimExpiredProcessingRequest(
            long requestId,
            long expectedClaimGeneration,
            String newClaimToken,
            Instant newLeaseExpiresAt) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        Instant now = clock.instant();
        boolean reclaimed = repository.tryReclaimExpiredRequest(
                collegeId, requestId, expectedClaimGeneration, newClaimToken, newLeaseExpiresAt, now);
        if (!reclaimed) {
            throw new AppException(
                    "RESULT_PROCESSING_LEASE_CONFLICT",
                    "Processing request lease is active, already completed, or fenced by a newer generation.",
                    HttpStatus.CONFLICT);
        }
        return repository.findProcessingRequestById(collegeId, requestId).orElseThrow();
    }

    @Transactional
    public long recordEffectiveSubjectContribution(
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long attemptId,
            long revisionId,
            SubjectOutcomeCommand subjectCmd,
            AttemptSelectionRule selectionRule,
            String selectionEvidenceJson) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        Instant now = clock.instant();
        long subjectOutcomeId = repository.insertSubjectOutcome(collegeId, subjectCmd);
        return repository.insertEffectiveContribution(
                collegeId,
                enrollmentId,
                curriculumId,
                semesterId,
                subjectCmd.canonicalCurriculumSubjectId(),
                attemptId,
                revisionId,
                subjectOutcomeId,
                selectionRule,
                selectionEvidenceJson,
                now);
    }

    /**
     * OBS-91-01: Enforces tenant parity on V20 result_recalculation_intent (which lacks UNIQUE(id, college_id)).
     */
    @Transactional
    public RecalculationRunView createRecalculationRun(
            Long intentId,
            long actorUserId,
            String idempotencyKey,
            String impactDigest,
            String impactJson,
            RecalculationRunStatus status,
            String reason) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        if (intentId != null) {
            Long intentCollegeId = repository.findRecalculationIntentCollegeId(intentId)
                    .orElseThrow(() -> new AppException(
                            "RECALCULATION_INTENT_NOT_FOUND",
                            "Referenced recalculation intent does not exist.",
                            HttpStatus.NOT_FOUND));
            if (intentCollegeId != collegeId) {
                throw new AppException(
                        "CROSS_TENANT_RECALCULATION_INTENT",
                        "Recalculation intent belongs to another college.",
                        HttpStatus.FORBIDDEN);
            }
        }
        long id = repository.insertRecalculationRun(
                collegeId, intentId, actorUserId, idempotencyKey, impactDigest, impactJson, status, reason, clock.instant());
        return repository.findRecalculationRun(collegeId, id).orElseThrow();
    }

    /**
     * OBS-91-03: Enforces immutable sealed processing-rule bindings.
     */
    @Transactional
    public PolicyProcessingRuleView updateDraftPolicyProcessingRule(
            long policyVersionId,
            AttemptSelectionRule attemptSelectionRule,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText toleranceDecimal,
            PreferredSource preferredSource,
            com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus evidenceStatus,
            String sourceEvidence,
            long expectedVersion) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        int updated = repository.updateDraftPolicyProcessingRule(
                collegeId, policyVersionId, attemptSelectionRule, discrepancyDispositionRule,
                toleranceDecimal, preferredSource, evidenceStatus, sourceEvidence, expectedVersion);
        if (updated == 0) {
            throw new AppException(
                    "PROCESSING_RULE_IMMUTABLE_OR_STALE",
                    "Processing rule is already SEALED or version is stale.",
                    HttpStatus.CONFLICT);
        }
        return repository.findPolicyProcessingRule(collegeId, policyVersionId).orElseThrow();
    }

    @Transactional
    public PolicyProcessingRuleView sealPolicyProcessingRule(long policyVersionId, long expectedVersion) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        int updated = repository.sealPolicyProcessingRule(collegeId, policyVersionId, expectedVersion, clock.instant());
        if (updated == 0) {
            throw new AppException(
                    "PROCESSING_RULE_IMMUTABLE_OR_STALE",
                    "Processing rule is already SEALED or version is stale.",
                    HttpStatus.CONFLICT);
        }
        return repository.findPolicyProcessingRule(collegeId, policyVersionId).orElseThrow();
    }
}
