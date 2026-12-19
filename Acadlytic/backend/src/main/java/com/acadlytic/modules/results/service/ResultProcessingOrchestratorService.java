package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.*;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.AllocatedSubjectRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ReceiptRow;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectAllocationContext;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectCalculationInput;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectCalculationResult;
import com.acadlytic.security.SecurityContextService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

/**
 * Module 9.5 — Result Processing Orchestration & Governance Service.
 * Orchestrates zero-write preview, non-blocking 3-phase REQUIRES_NEW confirmation (OBS-09-01, DV-09-03),
 * Phase 08 verifyAndLockForProcessing handoff, Modules 9.2/9.4/9.3 execution, idempotent replay,
 * generation-fenced lease recovery, exact-scope retry, and discrepancy review (DV-09-06).
 */
@Service
public class ResultProcessingOrchestratorService {

    private static final long LEASE_SECONDS = 300L;

    private final ResultProcessingFoundationRepository procRepo;
    private final ResultValidationRepository valRepo;
    private final ResultStagingRepository stagingRepo;
    private final ResultReadinessService readinessService;
    private final ResultSubjectCalculationService subjectCalcService;
    private final ResultEffectiveAttemptSelectionService selectionService;
    private final ResultAggregateCalculationService aggCalcService;
    private final ResultPolicyRepository policyRepo;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate requiresNewTx;
    private final Clock clock = Clock.systemUTC();

    public ResultProcessingOrchestratorService(
            ResultProcessingFoundationRepository procRepo,
            ResultValidationRepository valRepo,
            ResultStagingRepository stagingRepo,
            ResultReadinessService readinessService,
            ResultSubjectCalculationService subjectCalcService,
            ResultEffectiveAttemptSelectionService selectionService,
            ResultAggregateCalculationService aggCalcService,
            ResultPolicyRepository policyRepo,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            ObjectMapper objectMapper,
            PlatformTransactionManager txManager) {
        this.procRepo = procRepo;
        this.valRepo = valRepo;
        this.stagingRepo = stagingRepo;
        this.readinessService = readinessService;
        this.subjectCalcService = subjectCalcService;
        this.selectionService = selectionService;
        this.aggCalcService = aggCalcService;
        this.policyRepo = policyRepo;
        this.tenant = tenant;
        this.security = security;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public ProcessingDashboardSummaryView getDashboardSummary() {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        ValidationDashboardSummaryView valSummary = valRepo.fetchDashboardSummary(collegeId, false);
        int processed = procRepo.countProcessedPartitions(collegeId);
        int failedReqs = procRepo.countFailedRequests(collegeId);
        List<ProcessingRequestView> recent = procRepo.listProcessingRequests(collegeId, 0, 10);
        return new ProcessingDashboardSummaryView(
                valSummary.readyCount(),
                valSummary.notReadyCount(),
                valSummary.staleCount(),
                processed,
                failedReqs,
                recent);
    }

    @Transactional(readOnly = true)
    public Page<ReadinessQueueRowView> listEligiblePartitions(
            ReadinessState readinessState,
            Long academicYearId,
            Long courseId,
            Long batchId,
            Long semesterId,
            Long examContextId,
            Long publicationReleaseId,
            String search,
            int page,
            int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        ReadinessState effectiveState = (readinessState == null) ? ReadinessState.READY_FOR_PROCESSING : readinessState;
        if (effectiveState != ReadinessState.READY_FOR_PROCESSING) {
            return valRepo.listReadinessQueueFiltered(
                    collegeId, effectiveState, academicYearId, courseId, batchId, semesterId,
                    examContextId, publicationReleaseId, search, page, size);
        }
        // OBS-97A-03: Never expose persisted READY_FOR_PROCESSING rows with external dependency drift as selectable,
        // and preserve accurate multi-page slicing and totalElements across drifted rows.
        final int batchSize = 200;
        final long targetStart = (long) page * size;
        final long targetEnd = targetStart + size;
        List<ReadinessQueueRowView> pageItems = new ArrayList<>(size);
        long liveTotal = 0L;
        int batchPage = 0;
        while (true) {
            Page<ReadinessQueueRowView> batch = valRepo.listReadinessQueueFiltered(
                    collegeId, effectiveState, academicYearId, courseId, batchId, semesterId,
                    examContextId, publicationReleaseId, search, batchPage, batchSize);
            if (batch.items().isEmpty()) {
                break;
            }
            for (ReadinessQueueRowView row : batch.items()) {
                String liveDep = readinessService.computeLiveDependencyDigest(collegeId, row.candidateId(), row.partitionKey());
                if (Objects.equals(liveDep, row.dependencyDigest())) {
                    if (liveTotal >= targetStart && liveTotal < targetEnd) {
                        pageItems.add(row);
                    }
                    liveTotal++;
                }
            }
            if (batch.items().size() < batchSize || (long) (batchPage + 1) * batchSize >= batch.totalElements()) {
                break;
            }
            batchPage++;
        }
        return new Page<>(pageItems, page, size, liveTotal);
    }

    @Transactional(readOnly = true)
    public Page<DiscrepancyQueueRowView> listDiscrepancyQueue(
            DiscrepancyState discrepancyState,
            Long courseId,
            Long semesterId,
            Boolean reviewableOnly,
            String search,
            int page,
            int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<DiscrepancyQueueRowView> items = procRepo.listDiscrepancyQueue(
                collegeId, discrepancyState, courseId, semesterId, reviewableOnly, search, page, size);
        long total = procRepo.countDiscrepancyQueue(
                collegeId, discrepancyState, courseId, semesterId, reviewableOnly, search);
        return new Page<>(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public DiscrepancyDetailView getDiscrepancyDetail(long revisionId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return procRepo.findDiscrepancyDetail(collegeId, revisionId)
                .orElseThrow(() -> new AppException("AUTHORITATIVE_REVISION_NOT_FOUND",
                        "Authoritative revision not found.", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Page<ProcessingRequestView> listProcessingRequests(int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<ProcessingRequestView> items = procRepo.listProcessingRequests(collegeId, page, size);
        long total = procRepo.countProcessingRequests(collegeId);
        return new Page<>(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public ProcessingConfirmResult getProcessingRequestDetail(long requestId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        ProcessingRequestView req = procRepo.findProcessingRequestById(collegeId, requestId)
                .orElseThrow(() -> new AppException("PROCESSING_REQUEST_NOT_FOUND",
                        "Processing request not found.", HttpStatus.NOT_FOUND));
        List<ProcessingPartitionOutcomeView> outcomes = procRepo.listPartitionOutcomes(collegeId, requestId);
        return new ProcessingConfirmResult(req, outcomes, false);
    }

    @Transactional(readOnly = true)
    public List<DiscrepancyReviewView> listDiscrepancyReviews(long revisionId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return procRepo.listDiscrepancyReviews(collegeId, revisionId);
    }

    /**
     * Zero-write server-side preview bound to exact revisions and dependency digests.
     */
    @Transactional(readOnly = true)
    public ProcessingPreviewResult previewProcessing(ProcessingPreviewCommand cmd, HttpServletRequest http) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<ProcessingPartitionSelectionItem> items = dedupeSorted(cmd.partitions());
        ProcessingPreviewResult result = computePreview(collegeId, items);
        requiresNewTx.executeWithoutResult(s -> tenant.recordAudit(
                AuditEventType.RESULT_PROCESSING_PREVIEWED, collegeId, http,
                Map.of("eligibleCount", result.eligibleCount(), "blockedCount", result.blockedCount(),
                        "previewDigest", result.previewDigest())));
        return result;
    }

    private ProcessingPreviewResult computePreview(long collegeId, List<ProcessingPartitionSelectionItem> items) {
        List<ProcessingPreviewPartitionView> views = new ArrayList<>();
        int eligibleCount = 0;
        int blockedCount = 0;
        StringBuilder depSb = new StringBuilder();

        for (ProcessingPartitionSelectionItem item : items) {
            CandidateRow cand = stagingRepo.findCandidate(collegeId, item.candidateId());
            if (cand == null || cand.enrollmentId() == null || cand.curriculumId() == null || cand.semesterId() == null) {
                blockedCount++;
                views.add(new ProcessingPreviewPartitionView(
                        item.candidateId(), item.partitionKey(), "UNRESOLVED:" + item.candidateId(),
                        false, "CANDIDATE_OR_CONTEXT_MISSING", "Candidate or historical context is missing.",
                        null, 0, 0));
                continue;
            }
            // Group by (enrollmentId, curriculumId) so cross-semester cumulative dependencies are atomic (OBS-95-03)
            String groupKey = cand.enrollmentId() + ":" + cand.curriculumId();
            depSb.append(item.candidateId()).append('|').append(item.partitionKey()).append('|')
                    .append(item.expectedCandidateRevision()).append('|').append(item.expectedCorrectionRevision()).append('|')
                    .append(item.expectedValidationDigest()).append('|').append(item.expectedDependencyDigest()).append(';');

            ReadinessDetailView detail = readinessService.getReadinessDetail(item.candidateId(), item.partitionKey());
            if (detail.readiness().readinessState() != ReadinessState.READY_FOR_PROCESSING
                    || detail.confirmedRevision() != item.expectedCandidateRevision()
                    || detail.currentCorrectionRevision() != item.expectedCorrectionRevision()
                    || detail.latestRun() == null
                    || !Objects.equals(detail.latestRun().validationDigest(), item.expectedValidationDigest())
                    || !Objects.equals(detail.latestRun().dependencyDigest(), item.expectedDependencyDigest())) {
                blockedCount++;
                views.add(new ProcessingPreviewPartitionView(
                        item.candidateId(), item.partitionKey(), groupKey,
                        false, "NOT_READY_OR_STALE", "Partition is not READY_FOR_PROCESSING or digests/revisions changed.",
                        null, 0, 0));
                continue;
            }

            List<AllocatedSubjectRow> allocs = procRepo.listAllocatedSubjectsForSemester(
                    collegeId, cand.enrollmentId(), cand.semesterId());
            eligibleCount++;
            views.add(new ProcessingPreviewPartitionView(
                    item.candidateId(), item.partitionKey(), groupKey,
                    true, null, null, null, allocs.size(), 0));
        }

        String depDigest = sha256(depSb.toString());
        String previewDigest = sha256(depDigest + "|" + eligibleCount + "|" + blockedCount);
        return new ProcessingPreviewResult(previewDigest, depDigest, eligibleCount, blockedCount, views);
    }

    /**
     * Non-blocking 3-phase REQUIRES_NEW orchestration (OBS-09-01, DV-09-03).
     * Never holds an outer College lock across independent dependency-group transactions.
     */
    public ProcessingConfirmResult confirmProcessing(ProcessingConfirmCommand cmd, HttpServletRequest http) {
        List<ProcessingPartitionSelectionItem> items = dedupeSorted(cmd.partitions());
        String payloadDigest = computePayloadDigest(cmd.previewDigest(), cmd.dependencyDigest(), items);
        String claimToken = UUID.randomUUID().toString();
        long actorUserId = security.requireCurrentUserId();

        // Phase A (Short TX): Register request or return idempotent replay / reclaim expired lease
        PhaseAOutcome phaseA = requiresNewTx.execute(status -> {
            long collegeId = tenant.requireLockedEligibleCollege().getId();
            ProcessingRequestView existing = procRepo.findProcessingRequestByIdempotencyKey(collegeId, cmd.idempotencyKey())
                    .orElse(null);
            if (existing != null) {
                if (!Objects.equals(existing.requestPayloadDigest(), payloadDigest)
                        || !Objects.equals(existing.previewDigest(), cmd.previewDigest())
                        || !Objects.equals(existing.dependencyDigest(), cmd.dependencyDigest())) {
                    throw new AppException("RESULT_PROCESSING_IDEMPOTENCY_CONFLICT",
                            "Idempotency key reused with different processing scope, preview, or dependency digest.",
                            HttpStatus.CONFLICT);
                }
                if (existing.status() != ProcessingRequestStatus.IN_PROGRESS) {
                    List<ProcessingPartitionOutcomeView> outcomes = procRepo.listPartitionOutcomes(collegeId, existing.id());
                    return new PhaseAOutcome(collegeId, existing, outcomes, true);
                }
                Instant now = clock.instant();
                if (!procRepo.tryReclaimExpiredRequest(
                        collegeId, existing.id(), existing.claimGeneration(), claimToken, now.plusSeconds(LEASE_SECONDS), now)) {
                    throw new AppException("RESULT_PROCESSING_IN_PROGRESS",
                            "Processing request is currently executing under an active lease.", HttpStatus.CONFLICT);
                }
                ProcessingRequestView reclaimed = procRepo.findProcessingRequestById(collegeId, existing.id()).orElseThrow();
                return new PhaseAOutcome(collegeId, reclaimed, procRepo.listPartitionOutcomes(collegeId, existing.id()), false);
            }

            // Server-derived preview verification (OBS-95-01): never trust client digests without server verification
            ProcessingPreviewResult serverPreview = computePreview(collegeId, items);
            if (!Objects.equals(serverPreview.previewDigest(), cmd.previewDigest())
                    || !Objects.equals(serverPreview.dependencyDigest(), cmd.dependencyDigest())) {
                throw new AppException("RESULT_PROCESSING_PREVIEW_MISMATCH",
                        "Preview or dependency digest is stale or tampered; refresh preview before confirming.",
                        HttpStatus.CONFLICT);
            }

            Instant now = clock.instant();
            long reqId = procRepo.insertProcessingRequest(
                    collegeId, cmd.idempotencyKey(), toJson(items), payloadDigest,
                    cmd.previewDigest(), cmd.dependencyDigest(), claimToken, now.plusSeconds(LEASE_SECONDS), actorUserId, now);

            for (ProcessingPartitionSelectionItem item : items) {
                CandidateRow cand = stagingRepo.findCandidate(collegeId, item.candidateId());
                String grp = (cand != null && cand.enrollmentId() != null && cand.curriculumId() != null && cand.semesterId() != null)
                        ? cand.enrollmentId() + ":" + cand.curriculumId()
                        : "UNRESOLVED:" + item.candidateId();
                procRepo.insertPartitionOutcome(
                        collegeId, reqId, item.candidateId(), item.expectedCandidateRevision(),
                        item.expectedCorrectionRevision(), item.partitionKey(), grp,
                        PartitionProcessingOutcome.PENDING, now);
            }
            ProcessingRequestView created = procRepo.findProcessingRequestById(collegeId, reqId).orElseThrow();
            return new PhaseAOutcome(collegeId, created, procRepo.listPartitionOutcomes(collegeId, reqId), false);
        });

        if (phaseA.idempotentReplay()) {
            return new ProcessingConfirmResult(phaseA.request(), phaseA.outcomes(), true);
        }

        return executeGroupsAndFinalize(phaseA.collegeId(), phaseA.request(), items, actorUserId, http, false);
    }

    /**
     * Exact-scope retry of PENDING / FAILED partitions for an interrupted or partial request.
     */
    public ProcessingConfirmResult retryFailedRequest(long requestId, HttpServletRequest http) {
        String newToken = UUID.randomUUID().toString();
        long actorUserId = security.requireCurrentUserId();

        PhaseAOutcome retryInit = requiresNewTx.execute(status -> {
            long collegeId = tenant.requireLockedEligibleCollege().getId();
            ProcessingRequestView req = procRepo.findProcessingRequestById(collegeId, requestId)
                    .orElseThrow(() -> new AppException("PROCESSING_REQUEST_NOT_FOUND",
                            "Processing request not found.", HttpStatus.NOT_FOUND));
            if (req.status() == ProcessingRequestStatus.COMPLETED) {
                return new PhaseAOutcome(collegeId, req, procRepo.listPartitionOutcomes(collegeId, req.id()), true);
            }
            Instant now = clock.instant();
            if (req.status() == ProcessingRequestStatus.IN_PROGRESS) {
                if (!procRepo.tryReclaimExpiredRequest(
                        collegeId, req.id(), req.claimGeneration(), newToken, now.plusSeconds(LEASE_SECONDS), now)) {
                    throw new AppException("RESULT_PROCESSING_IN_PROGRESS",
                            "Processing request has an active lease.", HttpStatus.CONFLICT);
                }
            } else {
                // Re-open PARTIAL/FAILED request with bumped generation for exact-scope retry (OBS-95-06)
                if (!procRepo.reopenFailedOrPartialRequest(
                        collegeId, req.id(), req.claimGeneration(), newToken, now.plusSeconds(LEASE_SECONDS))) {
                    throw new AppException("RESULT_PROCESSING_RETRY_CONFLICT",
                            "Processing request state or generation changed; refresh before retrying.", HttpStatus.CONFLICT);
                }
            }
            ProcessingRequestView refreshed = procRepo.findProcessingRequestById(collegeId, req.id()).orElseThrow();
            return new PhaseAOutcome(collegeId, refreshed, procRepo.listPartitionOutcomes(collegeId, req.id()), false);
        });

        if (retryInit.idempotentReplay()) {
            return new ProcessingConfirmResult(retryInit.request(), retryInit.outcomes(), true);
        }

        List<ProcessingPartitionSelectionItem> originalItems;
        try {
            originalItems = objectMapper.readValue(
                    retryInit.request().requestScopeJson(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, ProcessingPartitionSelectionItem.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Corrupt request_scope_json", e);
        }
        return executeGroupsAndFinalize(retryInit.collegeId(), retryInit.request(), originalItems, actorUserId, http, true);
    }

    /**
     * Discrepancy review workflow (DV-09-06, DV-09-10).
     */
    @Transactional
    public DiscrepancyReviewResult reviewDiscrepancy(DiscrepancyReviewCommand cmd, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorUserId = security.requireCurrentUserId();
        AuthoritativeRevisionView rev = procRepo.findAuthoritativeRevision(collegeId, cmd.revisionId())
                .orElseThrow(() -> new AppException("AUTHORITATIVE_REVISION_NOT_FOUND",
                        "Authoritative revision not found.", HttpStatus.NOT_FOUND));
        ExamAttemptView attempt = procRepo.findExamAttempt(collegeId, rev.attemptId()).orElseThrow();
        if (attempt.version() != cmd.expectedAttemptVersion()) {
            throw new AppException("STALE_ATTEMPT_VERSION",
                    "Attempt version changed; refresh before reviewing discrepancy.", HttpStatus.CONFLICT);
        }
        if (rev.discrepancyState() != DiscrepancyState.REVIEW_REQUIRED) {
            throw new AppException("DISCREPANCY_NOT_REVIEWABLE",
                    "Revision has no policy-reviewable discrepancy (state=" + rev.discrepancyState() + ").",
                    HttpStatus.CONFLICT);
        }
        if (rev.finalityState() == FinalityState.SUPERSEDED || rev.finalityState() == FinalityState.CANCELLED) {
            throw new AppException("REVISION_SUPERSEDED_OR_CANCELLED",
                    "Cannot review discrepancy on a superseded or cancelled revision.",
                    HttpStatus.CONFLICT);
        }
        if (attempt.effectiveRevisionId() != null && attempt.effectiveRevisionId() != rev.id()) {
            throw new AppException("HISTORICAL_REVISION_RECALCULATION_REQUIRED",
                    "Discrepancy review cannot modify an older historical revision; use Owner-only historical recalculation.",
                    HttpStatus.CONFLICT);
        }
        PolicyProcessingRuleView rule = procRepo.findPolicyProcessingRule(collegeId, rev.policyVersionId())
                .filter(r -> r.state() == ProcessingRuleState.SEALED && r.evidenceStatus() == EvidenceStatus.VERIFIED)
                .orElseThrow(() -> new AppException("POLICY_PROCESSING_RULE_MISSING",
                        "Sealed, verified processing rule required.", HttpStatus.UNPROCESSABLE_ENTITY));
        if (rule.discrepancyDispositionRule() != DiscrepancyDispositionRule.REVIEW_REQUIRED) {
            throw new AppException("DISCREPANCY_POLICY_NOT_REVIEWABLE",
                    "Policy discrepancy disposition " + rule.discrepancyDispositionRule() + " does not permit review override.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }

        Instant now = clock.instant();
        String offVal = null;
        String calcVal = null;
        SubjectOutcomeView subjOut = null;
        if (cmd.scopeKind() == DiscrepancyScopeKind.SUBJECT) {
            if (cmd.subjectOutcomeId() == null) {
                throw new AppException("SUBJECT_OUTCOME_ID_REQUIRED", "subjectOutcomeId required.", HttpStatus.BAD_REQUEST);
            }
            subjOut = procRepo.findSubjectOutcome(collegeId, cmd.subjectOutcomeId())
                    .orElseThrow(() -> new AppException("SUBJECT_OUTCOME_NOT_FOUND", "Subject outcome not found.", HttpStatus.NOT_FOUND));
            if (subjOut.revisionId() != rev.id()) {
                throw new AppException("SUBJECT_OUTCOME_REVISION_MISMATCH", "Subject outcome belongs to another revision.", HttpStatus.CONFLICT);
            }
            if (!"REVIEW_REQUIRED".equals(subjOut.discrepancyDisposition())) {
                throw new AppException("DISCREPANCY_SUBJECT_NOT_REVIEWABLE",
                        "Subject outcome disposition " + subjOut.discrepancyDisposition() + " is not reviewable.",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (cmd.decision() == DiscrepancyDecision.APPROVED_OFFICIAL
                    && subjOut.officialOutcome() == null && subjOut.officialMarks() == null && subjOut.officialGrade() == null) {
                throw new AppException("DISCREPANCY_EVIDENCE_MISSING",
                        "Cannot approve official value when official outcome/marks/grade are missing.",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (cmd.decision() == DiscrepancyDecision.APPROVED_CALCULATED
                    && subjOut.calculatedOutcome() == null && subjOut.calculatedMarks() == null && subjOut.calculatedGrade() == null) {
                throw new AppException("DISCREPANCY_EVIDENCE_MISSING",
                        "Cannot approve calculated value when calculated outcome/marks/grade are missing.",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            offVal = subjOut.officialMarks() == null ? subjOut.officialGrade() : subjOut.officialMarks().text();
            calcVal = subjOut.calculatedMarks() == null ? subjOut.calculatedGrade() : subjOut.calculatedMarks().text();
        }

        long reviewId = procRepo.insertDiscrepancyReview(
                collegeId, rev.id(), cmd.scopeKind(), cmd.subjectOutcomeId(), cmd.metricCode(),
                offVal, calcVal, null, rev.discrepancyState().name(), cmd.decision(), cmd.reason(), actorUserId, now);

        int updatedContrib = 0;
        DiscrepancyState newState = rev.discrepancyState();
        if (cmd.decision() != DiscrepancyDecision.REJECTED && subjOut != null) {
            boolean useOfficial = (cmd.decision() == DiscrepancyDecision.APPROVED_OFFICIAL);
            procRepo.resolveSubjectOutcomeDiscrepancy(
                    collegeId, subjOut.id(),
                    useOfficial ? subjOut.officialMarks() : subjOut.calculatedMarks(),
                    useOfficial ? subjOut.officialGrade() : subjOut.calculatedGrade(),
                    useOfficial ? subjOut.officialGradePoints() : subjOut.calculatedGradePoints(),
                    useOfficial ? subjOut.officialAssignedCredits() : subjOut.calculatedAssignedCredits(),
                    useOfficial ? subjOut.officialEarnedCredits() : subjOut.calculatedEarnedCredits(),
                    useOfficial ? subjOut.officialEligibleCredits() : subjOut.calculatedEligibleCredits(),
                    useOfficial ? subjOut.officialOutcome() : subjOut.calculatedOutcome(),
                    "RESOLVED");
            procRepo.updateRevisionDiscrepancyState(collegeId, rev.id(), DiscrepancyState.RESOLVED);
            newState = DiscrepancyState.RESOLVED;

            selectionService.selectAndPersistEffectiveContribution(
                    attempt.enrollmentId(), attempt.curriculumId(), attempt.semesterId(),
                    subjOut.canonicalCurriculumSubjectId(), rule);
            Configuration policyConfig = policyRepo.configuration(collegeId, rev.policyVersionId());
            int semNum = procRepo.findSemesterNumber(collegeId, attempt.semesterId());
            CoverageCompleteness covComp = (rev.coverageKind() == CoverageKind.PARTIAL)
                    ? CoverageCompleteness.PARTIAL : CoverageCompleteness.COMPLETE;
            aggCalcService.calculateAndPersistSemesterAggregates(
                    attempt.enrollmentId(), attempt.curriculumId(), attempt.semesterId(), semNum,
                    rev.id(), policyConfig, rule, Map.of(), covComp);
            persistCumulativeAndDownstreamAggregates(
                    collegeId, attempt.enrollmentId(), attempt.curriculumId(), attempt.semesterId(), semNum,
                    rev.policyVersionId(), rev.id(), policyConfig, rule, Map.of(), covComp);
            updatedContrib = 1;
        }

        procRepo.updateEffectiveRevisionPointer(collegeId, attempt.id(), rev.id(), attempt.version());
        DiscrepancyReviewView reviewView = procRepo.listDiscrepancyReviews(collegeId, rev.id()).stream()
                .filter(r -> r.id() == reviewId).findFirst().orElseThrow();

        tenant.recordAudit(AuditEventType.RESULT_DISCREPANCY_REVIEWED, collegeId, http,
                Map.of("revisionId", rev.id(), "decision", cmd.decision().name()));
        return new DiscrepancyReviewResult(reviewView, newState, updatedContrib);
    }

    private ProcessingConfirmResult executeGroupsAndFinalize(
            long collegeId,
            ProcessingRequestView req,
            List<ProcessingPartitionSelectionItem> items,
            long actorUserId,
            HttpServletRequest http,
            boolean isRetry) {
        List<ProcessingPartitionOutcomeView> existingOutcomes = procRepo.listPartitionOutcomes(collegeId, req.id());
        Map<String, ProcessingPartitionOutcomeView> outcomeByKey = new LinkedHashMap<>();
        existingOutcomes.forEach(o -> outcomeByKey.put(o.candidateId() + "|" + o.partitionKey(), o));

        // Group server-side by dependencyGroupKey
        Map<String, List<ProcessingPartitionSelectionItem>> groups = new LinkedHashMap<>();
        for (ProcessingPartitionSelectionItem item : items) {
            ProcessingPartitionOutcomeView existing = outcomeByKey.get(item.candidateId() + "|" + item.partitionKey());
            if (existing != null && existing.outcome() == PartitionProcessingOutcome.PROCESSED) {
                continue; // Never re-execute already committed groups
            }
            String grpKey = existing != null ? existing.dependencyGroupKey() : "GRP:" + item.candidateId();
            groups.computeIfAbsent(grpKey, k -> new ArrayList<>()).add(item);
        }

        // Phase B1..Bn (Independent REQUIRES_NEW TX per dependency group)
        for (Map.Entry<String, List<ProcessingPartitionSelectionItem>> entry : groups.entrySet()) {
            List<ProcessingPartitionSelectionItem> grpItems = entry.getValue();
            try {
                requiresNewTx.executeWithoutResult(status ->
                        processDependencyGroupInTx(collegeId, req, grpItems, actorUserId));
            } catch (AppException ex) {
                if ("RESULT_PROCESSING_FENCED".equals(ex.getErrorCode())) {
                    throw ex;
                }
                PartitionProcessingOutcome failOutcome = switch (ex.getErrorCode()) {
                    case "RESULT_READINESS_STALE" -> PartitionProcessingOutcome.STALE;
                    case "RESULT_NOT_READY", "RESULT_READINESS_INELIGIBLE" -> PartitionProcessingOutcome.BLOCKED;
                    default -> PartitionProcessingOutcome.FAILED;
                };
                recordGroupFailureInRecoveryTx(collegeId, req.id(), req.claimToken(), req.claimGeneration(),
                        grpItems, failOutcome, ex.getErrorCode(), ex.getMessage());
            } catch (RuntimeException ex) {
                recordGroupFailureInRecoveryTx(collegeId, req.id(), req.claimToken(), req.claimGeneration(),
                        grpItems, PartitionProcessingOutcome.FAILED, "PROCESSING_EXECUTION_ERROR", ex.getMessage());
            }
        }

        // Phase C (Short Finalization TX)
        ProcessingConfirmResult finalResult = requiresNewTx.execute(status -> {
            long lockedCollege = tenant.requireLockedEligibleCollege().getId();
            List<ProcessingPartitionOutcomeView> outcomes = procRepo.listPartitionOutcomes(lockedCollege, req.id());
            long processedCnt = outcomes.stream().filter(o -> o.outcome() == PartitionProcessingOutcome.PROCESSED).count();
            ProcessingRequestStatus reqStatus = processedCnt == outcomes.size()
                    ? ProcessingRequestStatus.COMPLETED
                    : (processedCnt > 0 ? ProcessingRequestStatus.PARTIAL : ProcessingRequestStatus.FAILED);

            boolean finalized = procRepo.finalizeProcessingRequestWithFencing(
                    lockedCollege, req.id(), req.claimToken(), req.claimGeneration(), reqStatus, clock.instant());
            if (!finalized) {
                throw new AppException("RESULT_PROCESSING_FENCED",
                        "Processing executor was fenced by a newer claim generation.", HttpStatus.CONFLICT);
            }
            ProcessingRequestView doneReq = procRepo.findProcessingRequestById(lockedCollege, req.id()).orElseThrow();
            tenant.recordAudit(isRetry ? AuditEventType.RESULT_PROCESSING_RETRIED : AuditEventType.RESULT_PROCESSING_CONFIRMED,
                    lockedCollege, http,
                    Map.of("requestId", req.id(), "status", reqStatus.name(), "processedCount", processedCnt, "totalCount", outcomes.size()));
            return new ProcessingConfirmResult(doneReq, outcomes, false);
        });

        return finalResult;
    }

    private void processDependencyGroupInTx(
            long collegeId,
            ProcessingRequestView req,
            List<ProcessingPartitionSelectionItem> grpItems,
            long actorUserId) {
        for (ProcessingPartitionSelectionItem item : grpItems) {
            // 1. Phase 08 transactional verifyAndLockForProcessing (College-first lock + readiness FOR UPDATE)
            ProcessingHandoffPayload handoff = readinessService.verifyAndLockForProcessing(
                    item.candidateId(), item.partitionKey(),
                    item.expectedCandidateRevision(), item.expectedCorrectionRevision(),
                    item.expectedValidationDigest(), item.expectedDependencyDigest());

            // 2. Atomic FOR UPDATE claim-generation fencing inside the authoritative write transaction (DV-09-03, OBS-95-02)
            if (!procRepo.lockAndVerifyActiveClaim(collegeId, req.id(), req.claimToken(), req.claimGeneration())) {
                throw new AppException("RESULT_PROCESSING_FENCED",
                        "Processing executor was fenced by a newer claim generation.", HttpStatus.CONFLICT);
            }

            CandidateRow cand = stagingRepo.findCandidate(collegeId, item.candidateId());
            if (cand == null || cand.enrollmentId() == null || cand.curriculumId() == null
                    || cand.semesterId() == null || cand.examContextId() == null || cand.publicationReleaseId() == null) {
                throw new AppException("CANDIDATE_CONTEXT_INCOMPLETE", "Candidate historical context incomplete.", HttpStatus.CONFLICT);
            }

            ReceiptRow receipt = stagingRepo.findReceiptsByCandidate(collegeId, item.candidateId()).stream()
                    .filter(r -> r.outcome() == com.acadlytic.modules.results.dto.ResultStagingDtos.ReceiptOutcome.CONFIRMED
                            && r.revisionNumber() == item.expectedCandidateRevision()
                            && Objects.equals(r.partitionKey(), item.partitionKey()))
                    .findFirst()
                    .orElseThrow(() -> new AppException("CONFIRMATION_RECEIPT_MISSING", "Confirmed receipt missing.", HttpStatus.CONFLICT));

            Instant now = clock.instant();
            PolicyProcessingRuleView procRule = procRepo.findPolicyProcessingRule(collegeId, handoff.policyVersionId()).orElse(null);

            // 3. Get or create immutable exam sitting (result_exam_attempt)
            ExamAttemptView attempt = procRepo.findExamAttemptByContext(
                    collegeId, cand.enrollmentId(), cand.curriculumId(), cand.semesterId(), cand.examContextId()).orElse(null);
            long attemptId;
            if (attempt == null) {
                ExamKind kind = procRepo.findExamKind(collegeId, cand.examContextId());
                int attNum = procRepo.nextAttemptNumber(collegeId, cand.enrollmentId(), cand.curriculumId(), cand.semesterId());
                attemptId = procRepo.insertExamAttempt(
                        collegeId, cand.enrollmentId(), cand.studentId(), cand.courseId(), cand.batchId(),
                        cand.curriculumId(), cand.semesterId(), cand.academicYearId(), cand.examContextId(),
                        kind, attNum, now);
                attempt = procRepo.findExamAttempt(collegeId, attemptId).orElseThrow();
            } else {
                attemptId = attempt.id();
            }

            CoverageKind coverageKind = procRepo.findPublicationCoverageKind(collegeId, cand.publicationReleaseId());
            int revNum = procRepo.nextRevisionNumberForAttempt(collegeId, attemptId);
            long revisionId = procRepo.insertAuthoritativeRevision(
                    collegeId, attemptId, revNum, attempt.effectiveRevisionId(),
                    handoff.policyVersionId(), handoff.policyConfig().mode(), req.id(), null,
                    coverageKind, FinalityState.FINAL, DiscrepancyState.NONE, null, actorUserId, now);

            long srcPartId = procRepo.insertRevisionSourcePartition(
                    collegeId, revisionId, item.candidateId(), item.expectedCandidateRevision(),
                    item.expectedCorrectionRevision(), item.partitionKey(), receipt.id(),
                    handoff.validationRunId(), cand.publicationReleaseId(), handoff.policyVersionId(),
                    handoff.validationDigest(), handoff.dependencyDigest(), ContributionKind.NEW_PARTITION, now);

            // 4. Calculate and persist Subject + Component outcomes (Module 9.2)
            List<AllocatedSubjectRow> allocs = procRepo.listAllocatedSubjectsForSemester(
                    collegeId, cand.enrollmentId(), cand.semesterId());
            Map<Long, List<EffectiveObservationView>> obsBySubject = new LinkedHashMap<>();
            Map<MetricCode, BigDecimal> officialAggs = new LinkedHashMap<>();
            for (EffectiveObservationView obs : handoff.effectiveObservations()) {
                if (obs.scope() == ObservationScope.AGGREGATE && obs.metricCode() != null && obs.normalizedDecimal() != null) {
                    officialAggs.put(obs.metricCode(), obs.normalizedDecimal().value());
                } else if (obs.curriculumSubjectId() != null) {
                    obsBySubject.computeIfAbsent(obs.curriculumSubjectId(), k -> new ArrayList<>()).add(obs);
                }
            }

            boolean anyBlockingDiscrepancy = false;
            List<Long> processedSubjectIds = new ArrayList<>();
            for (AllocatedSubjectRow alloc : allocs) {
                List<EffectiveObservationView> subjObs = obsBySubject.getOrDefault(alloc.curriculumSubjectId(), List.of());
                if (coverageKind == CoverageKind.PARTIAL && subjObs.isEmpty()) {
                    continue;
                }
                SubjectCalculationResult calc = subjectCalcService.calculateSubject(new SubjectCalculationInput(
                        revisionId, srcPartId, handoff.policyConfig(), procRule, coverageKind, true,
                        new SubjectAllocationContext(
                                alloc.curriculumSubjectId(), alloc.curriculumSubjectId(), null,
                                alloc.subjectCode(), alloc.unitType(), alloc.requirementType(),
                                alloc.credits(), alloc.maxMarks(), alloc.passMarks()),
                        subjObs));

                if (!calc.covered()) continue;
                long subjOutId = procRepo.insertSubjectOutcome(collegeId, calc.subjectOutcome());
                for (ComponentOutcomeCommand compCmd : calc.componentOutcomes()) {
                    procRepo.insertComponentOutcome(collegeId, new ComponentOutcomeCommand(
                            subjOutId, compCmd.componentCode(), compCmd.officialMarks(), compCmd.calculatedMarks(),
                            compCmd.effectiveMarks(), compCmd.maxMarks(), compCmd.passMarks(),
                            compCmd.officialOutcome(), compCmd.calculatedOutcome(), compCmd.effectiveOutcome(),
                            compCmd.exceptionalStatusCode(), compCmd.provenanceJson()));
                }
                if (calc.discrepancyBlocking()) {
                    anyBlockingDiscrepancy = true;
                } else {
                    processedSubjectIds.add(alloc.curriculumSubjectId());
                }
            }

            if (anyBlockingDiscrepancy) {
                procRepo.updateRevisionDiscrepancyState(collegeId, revisionId, DiscrepancyState.REVIEW_REQUIRED);
                procRepo.updatePartitionOutcome(collegeId, req.id(), item.candidateId(), item.partitionKey(),
                        PartitionProcessingOutcome.DISCREPANCY_REVIEW_REQUIRED, attemptId, revisionId,
                        "DISCREPANCY_REVIEW_REQUIRED", "Subject discrepancy requires review before effective contribution.", now);
                continue;
            }

            // 5. Effective Attempt Selection (Module 9.4) -> Semester Aggregation (Module 9.3)
            if (procRule != null && !processedSubjectIds.isEmpty()) {
                for (Long subjId : processedSubjectIds) {
                    selectionService.selectAndPersistEffectiveContribution(
                            cand.enrollmentId(), cand.curriculumId(), cand.semesterId(), subjId, procRule);
                }
                int semNum = procRepo.findSemesterNumber(collegeId, cand.semesterId());
                CoverageCompleteness covComp = (coverageKind == CoverageKind.PARTIAL)
                        ? CoverageCompleteness.PARTIAL : CoverageCompleteness.COMPLETE;
                aggCalcService.calculateAndPersistSemesterAggregates(
                        cand.enrollmentId(), cand.curriculumId(), cand.semesterId(), semNum,
                        revisionId, handoff.policyConfig(), procRule, officialAggs, covComp);
                persistCumulativeAndDownstreamAggregates(
                        collegeId, cand.enrollmentId(), cand.curriculumId(), cand.semesterId(), semNum,
                        cand.policyVersionId(), revisionId, handoff.policyConfig(), procRule, officialAggs, covComp);
            }

            procRepo.updateEffectiveRevisionPointer(collegeId, attemptId, revisionId, attempt.version());
            procRepo.updatePartitionOutcome(collegeId, req.id(), item.candidateId(), item.partitionKey(),
                    PartitionProcessingOutcome.PROCESSED, attemptId, revisionId, null, null, now);
        }
    }

    private void recordGroupFailureInRecoveryTx(
            long collegeId, long requestId, String claimToken, long claimGeneration,
            List<ProcessingPartitionSelectionItem> grpItems,
            PartitionProcessingOutcome outcome, String errorCode, String message) {
        requiresNewTx.executeWithoutResult(status -> {
            tenant.requireLockedEligibleCollege();
            if (!procRepo.lockAndVerifyActiveClaim(collegeId, requestId, claimToken, claimGeneration)) {
                throw new AppException("RESULT_PROCESSING_FENCED",
                        "Processing executor was fenced before recording group failure.", HttpStatus.CONFLICT);
            }
            Instant now = clock.instant();
            for (ProcessingPartitionSelectionItem item : grpItems) {
                procRepo.updatePartitionOutcome(
                        collegeId, requestId, item.candidateId(), item.partitionKey(),
                        outcome, null, null, errorCode, message, now);
            }
        });
    }

    private static List<ProcessingPartitionSelectionItem> dedupeSorted(List<ProcessingPartitionSelectionItem> items) {
        Map<String, ProcessingPartitionSelectionItem> map = new TreeMap<>();
        for (ProcessingPartitionSelectionItem i : items) {
            map.put(i.candidateId() + "|" + i.partitionKey(), i);
        }
        return List.copyOf(map.values());
    }

    private String computePayloadDigest(String previewDigest, String depDigest, List<ProcessingPartitionSelectionItem> items) {
        StringBuilder sb = new StringBuilder(previewDigest).append('|').append(depDigest);
        for (ProcessingPartitionSelectionItem i : items) {
            sb.append('|').append(i.candidateId()).append(':').append(i.partitionKey())
                    .append(':').append(i.expectedCandidateRevision()).append(':').append(i.expectedCorrectionRevision());
        }
        return sha256(sb.toString());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void persistCumulativeAndDownstreamAggregates(
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            int semesterNumber,
            long policyVersionId,
            long revisionId,
            Configuration policyConfig,
            PolicyProcessingRuleView procRule,
            Map<MetricCode, BigDecimal> officialAggs,
            CoverageCompleteness covComp) {
        Map<MetricCode, BigDecimal> officialCum = extractOfficialCumulativeMetrics(officialAggs);
        boolean shouldComputeCurrent = (policyConfig.mode() == Mode.IMPORT_OFFICIAL)
                ? !officialCum.isEmpty()
                : hasCumulativeMetricConfig(policyConfig);
        if (shouldComputeCurrent) {
            aggCalcService.calculateAndPersistCumulativeAggregates(
                    enrollmentId, curriculumId, semesterId, semesterNumber,
                    policyVersionId, revisionId, policyConfig, procRule,
                    officialCum, covComp, Set.of(policyVersionId));
        }

        // OBS-98-02: Recalculate affected downstream cumulative semesters when an earlier-semester contribution changes
        List<Long> downstreamSemIds = procRepo.listDownstreamSemesterIdsWithEffectiveAggregates(
                collegeId, enrollmentId, curriculumId, semesterNumber + 1);
        for (Long downSemId : downstreamSemIds) {
            var downInfo = procRepo.findEffectiveCumulativeSourceInfo(
                    collegeId, enrollmentId, curriculumId, downSemId).orElse(null);
            if (downInfo == null) {
                continue;
            }
            Configuration downCfg = policyRepo.configuration(collegeId, downInfo.policyVersionId());
            if (downCfg.mode() == Mode.IMPORT_OFFICIAL) {
                continue;
            }
            int downSemNum = procRepo.findSemesterNumber(collegeId, downSemId);
            PolicyProcessingRuleView downRule = procRepo.findPolicyProcessingRule(collegeId, downInfo.policyVersionId()).orElse(null);
            aggCalcService.calculateAndPersistCumulativeAggregates(
                    enrollmentId, curriculumId, downSemId, downSemNum,
                    downInfo.policyVersionId(), downInfo.sourceRevisionId(), downCfg, downRule,
                    Map.of(), downInfo.coverageCompleteness(), Set.of(downInfo.policyVersionId()));
        }
    }

    private static Map<MetricCode, BigDecimal> extractOfficialCumulativeMetrics(Map<MetricCode, BigDecimal> officialAggs) {
        if (officialAggs == null || officialAggs.isEmpty()) {
            return Map.of();
        }
        Map<MetricCode, BigDecimal> cum = new LinkedHashMap<>();
        for (Map.Entry<MetricCode, BigDecimal> entry : officialAggs.entrySet()) {
            if (entry.getKey() == MetricCode.SGPA) {
                continue;
            }
            if (Set.of(MetricCode.CGPA, MetricCode.WAM, MetricCode.GPA, MetricCode.PERCENTAGE).contains(entry.getKey())) {
                cum.put(entry.getKey(), entry.getValue());
            }
        }
        return cum;
    }

    private static boolean hasCumulativeMetricConfig(Configuration policyConfig) {
        Set<MetricCode> cumCodes = Set.of(MetricCode.CGPA, MetricCode.WAM, MetricCode.GPA);
        boolean hasRule = policyConfig.rules().stream().anyMatch(r -> cumCodes.contains(r.output()));
        if (hasRule) {
            return true;
        }
        return policyConfig.metrics().stream().anyMatch(m -> cumCodes.contains(m.code()) && m.derivedIntent());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private record PhaseAOutcome(
            long collegeId,
            ProcessingRequestView request,
            List<ProcessingPartitionOutcomeView> outcomes,
            boolean idempotentReplay) {}
}
