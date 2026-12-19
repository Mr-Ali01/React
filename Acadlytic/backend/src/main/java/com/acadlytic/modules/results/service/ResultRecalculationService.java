package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultRecalculationDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.AllocatedSubjectRow;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.EffectiveContributionDetailRow;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.RevisionSourcePartitionRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService.AggregateMetricResult;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectAllocationContext;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectCalculationInput;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.SubjectCalculationResult;
import com.acadlytic.security.SecurityContextService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * Module 9.6 — Owner-Authorized Historical Recalculation & Policy Impact Service.
 * Enforces DV-09-01 (V20 intent tenant parity), DV-09-02 (sealed policy immutability & no silent rebinding),
 * DV-09-03/OBS-09-01 (non-blocking REQUIRES_NEW dependency groups), DV-09-06/07/08, DV-09-10, and DV-08-11.
 */
@Service
public class ResultRecalculationService {

    private final ResultProcessingFoundationRepository procRepo;
    private final ResultStagingRepository stagingRepo;
    private final ResultPolicyRepository policyRepo;
    private final ResultEffectiveObservationService effectiveObservationService;
    private final ResultSubjectCalculationService subjectCalcService;
    private final ResultEffectiveAttemptSelectionService selectionService;
    private final ResultAggregateCalculationService aggCalcService;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate requiresNewTx;
    private final Clock clock = Clock.systemUTC();

    public ResultRecalculationService(
            ResultProcessingFoundationRepository procRepo,
            ResultStagingRepository stagingRepo,
            ResultPolicyRepository policyRepo,
            ResultEffectiveObservationService effectiveObservationService,
            ResultSubjectCalculationService subjectCalcService,
            ResultEffectiveAttemptSelectionService selectionService,
            ResultAggregateCalculationService aggCalcService,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            ObjectMapper objectMapper,
            PlatformTransactionManager txManager) {
        this.procRepo = procRepo;
        this.stagingRepo = stagingRepo;
        this.policyRepo = policyRepo;
        this.effectiveObservationService = effectiveObservationService;
        this.subjectCalcService = subjectCalcService;
        this.selectionService = selectionService;
        this.aggCalcService = aggCalcService;
        this.tenant = tenant;
        this.security = security;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public List<RecalculationIntentView> listDeferredIntents() {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return procRepo.listRecalculationIntents(collegeId);
    }

    @Transactional(readOnly = true)
    public Page<RecalculationRunView> listRuns(int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return new Page<>(procRepo.listRecalculationRuns(collegeId, page, size),
                page, size, procRepo.countRecalculationRuns(collegeId));
    }

    @Transactional(readOnly = true)
    public RecalculationRunDetailView getRunDetail(long runId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        RecalculationRunView run = procRepo.findRecalculationRun(collegeId, runId)
                .orElseThrow(() -> new AppException("RECALCULATION_RUN_NOT_FOUND",
                        "Recalculation run not found.", HttpStatus.NOT_FOUND));
        RecalculationIntentView intent = run.intentId() == null ? null
                : procRepo.findRecalculationIntent(collegeId, run.intentId()).orElse(null);
        List<RecalculationRevisionOutcomeView> revisions = procRepo.listRecalculationRunRevisions(collegeId, runId);
        return new RecalculationRunDetailView(run, intent, revisions);
    }

    /**
     * Zero-business-write read-only impact preview (Owner-only per BD-09-20 / OBS-96-01; SUPER_ADMIN & COLLEGE_ADMIN denied).
     */
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    @Transactional(readOnly = true)
    public RecalculationPreviewResult previewRecalculation(RecalculationPreviewCommand cmd, HttpServletRequest http) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<Long> sortedAttemptIds = dedupeSortedIds(cmd.attemptIds());
        RecalculationPreviewResult result = computePreview(
                collegeId, cmd.intentId(), cmd.mode(), cmd.targetPolicyVersionId(), sortedAttemptIds, cmd.reason());
        requiresNewTx.executeWithoutResult(s -> tenant.recordAudit(
                AuditEventType.RESULT_RECALCULATION_PREVIEWED, collegeId, http,
                Map.of("mode", cmd.mode().name(), "eligibleCount", result.eligibleCount(),
                        "blockedCount", result.blockedCount(), "changedCount", result.changedCount(),
                        "impactDigest", result.impactDigest())));
        return result;
    }

    /**
     * Owner-only explicit historical recalculation confirmation and execution (BD-09-20, DV-09-01, DV-09-02, DV-09-10).
     */
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    public RecalculationRunResult confirmRecalculation(RecalculationConfirmCommand cmd, HttpServletRequest http) {
        long actorUserId = security.requireCurrentUserId();
        List<RecalculationAttemptSelection> sortedSelections = dedupeSortedSelections(cmd.attempts());
        List<Long> sortedAttemptIds = sortedSelections.stream().map(RecalculationAttemptSelection::attemptId).toList();

        // Phase A (Short TX): Check idempotency / verify preview & intent / create PREVIEWED run record
        PhaseAInit init = requiresNewTx.execute(status -> {
            long collegeId = tenant.requireLockedEligibleCollege().getId();
            RecalculationRunView existing = procRepo.findRecalculationRunByIdempotencyKey(collegeId, cmd.idempotencyKey())
                    .orElse(null);
            if (existing != null) {
                if (!Objects.equals(existing.impactDigest(), cmd.impactDigest())
                        || !Objects.equals(existing.intentId(), cmd.intentId())
                        || !Objects.equals(existing.reason(), cmd.reason())) {
                    throw new AppException("RECALCULATION_IDEMPOTENCY_CONFLICT",
                            "Idempotency key reused with different recalculation scope, impact digest, or reason.",
                            HttpStatus.CONFLICT);
                }
                if (existing.status() == RecalculationRunStatus.CONFIRMED) {
                    return new PhaseAInit(collegeId, existing, true, Map.of());
                }
                throw new AppException("RECALCULATION_RUN_NOT_REPLAYABLE",
                        "Existing recalculation run is in state " + existing.status() + " and cannot be replayed.",
                        HttpStatus.CONFLICT);
            }

            RecalculationPreviewResult serverPreview = computePreview(
                    collegeId, cmd.intentId(), cmd.mode(), cmd.targetPolicyVersionId(), sortedAttemptIds, cmd.reason());
            if (!Objects.equals(serverPreview.impactDigest(), cmd.impactDigest())
                    || !Objects.equals(serverPreview.dependencyDigest(), cmd.dependencyDigest())) {
                throw new AppException("RECALCULATION_PREVIEW_MISMATCH",
                        "Impact or dependency digest is stale or tampered; refresh impact preview before confirming.",
                        HttpStatus.CONFLICT);
            }
            if (serverPreview.blockedCount() > 0 || serverPreview.eligibleCount() == 0) {
                throw new AppException("RECALCULATION_SCOPE_BLOCKED",
                        "One or more selected attempts are blocked or ineligible for recalculation.",
                        HttpStatus.CONFLICT);
            }

            Map<Long, RecalculationAttemptImpactView> impactByAttempt = new LinkedHashMap<>();
            for (RecalculationAttemptImpactView iv : serverPreview.attempts()) {
                impactByAttempt.put(iv.attemptId(), iv);
            }
            for (RecalculationAttemptSelection sel : sortedSelections) {
                RecalculationAttemptImpactView iv = impactByAttempt.get(sel.attemptId());
                if (iv == null
                        || iv.attemptVersion() != sel.expectedAttemptVersion()
                        || !Objects.equals(iv.currentEffectiveRevisionId(), sel.expectedEffectiveRevisionId())
                        || !Objects.equals(iv.currentPolicyVersionId(), sel.expectedPolicyVersionId())) {
                    throw new AppException("RECALCULATION_OPTIMISTIC_CONFLICT",
                            "Attempt version, effective revision, or policy version changed for attemptId=" + sel.attemptId(),
                            HttpStatus.CONFLICT);
                }
            }

            long runId = procRepo.insertRecalculationRun(
                    collegeId, cmd.intentId(), actorUserId, cmd.idempotencyKey(),
                    serverPreview.impactDigest(), toJson(Map.of(
                            "mode", cmd.mode().name(),
                            "scopeDigest", serverPreview.scopeDigest(),
                            "dependencyDigest", serverPreview.dependencyDigest(),
                            "attemptCount", sortedSelections.size())),
                    RecalculationRunStatus.PREVIEWED, cmd.reason(), clock.instant());
            RecalculationRunView created = procRepo.findRecalculationRun(collegeId, runId).orElseThrow();
            return new PhaseAInit(collegeId, created, false, impactByAttempt);
        });

        if (init.idempotentReplay()) {
            return new RecalculationRunResult(init.run(), true, List.of());
        }

        // Phase B (OBS-96-05): Execute the entire approved recalculation scope in ONE atomic REQUIRES_NEW transaction
        // so any failure rolls back all affected attempts cleanly without partial/concealed historical mutations.
        List<RecalculationAttemptOutcomeView> outcomes = new ArrayList<>();
        boolean anyFailure = false;
        try {
            List<RecalculationAttemptOutcomeView> allOutcomes = requiresNewTx.execute(status ->
                    executeDependencyGroupInTx(
                            init.collegeId(), init.run().id(), cmd.intentId(), cmd.mode(),
                            cmd.targetPolicyVersionId(), cmd.reason(), actorUserId, sortedSelections));
            if (allOutcomes != null) {
                outcomes.addAll(allOutcomes);
            }
        } catch (RuntimeException ex) {
            anyFailure = true;
            for (RecalculationAttemptSelection sel : sortedSelections) {
                String code = (ex instanceof AppException ae) ? ae.getErrorCode() : "RECALCULATION_EXECUTION_ERROR";
                outcomes.add(new RecalculationAttemptOutcomeView(
                        sel.attemptId(), sel.expectedEffectiveRevisionId(), null, "FAILED", code, ex.getMessage()));
            }
        }

        final boolean failed = anyFailure;
        RecalculationRunView finalizedRun = requiresNewTx.execute(status -> {
            long lockedCollege = tenant.requireLockedEligibleCollege().getId();
            RecalculationRunStatus finalStatus = failed ? RecalculationRunStatus.FAILED : RecalculationRunStatus.CONFIRMED;
            procRepo.updateRecalculationRunStatus(
                    lockedCollege, init.run().id(), finalStatus, clock.instant(), init.run().version());
            RecalculationRunView done = procRepo.findRecalculationRun(lockedCollege, init.run().id()).orElseThrow();
            tenant.recordAudit(AuditEventType.RESULT_RECALCULATION_CONFIRMED, lockedCollege, http,
                    Map.of("runId", done.id(), "status", finalStatus.name(),
                            "mode", cmd.mode().name(), "reason", cmd.reason(),
                            "attemptCount", sortedSelections.size()));
            return done;
        });

        if (failed) {
            throw new AppException("RECALCULATION_FAILED",
                    "Recalculation failed for one or more dependency groups; affected groups were rolled back.",
                    HttpStatus.CONFLICT);
        }
        return new RecalculationRunResult(finalizedRun, false, outcomes);
    }

    private RecalculationPreviewResult computePreview(
            long collegeId,
            Long intentId,
            RecalculationMode mode,
            Long targetPolicyVersionId,
            List<Long> attemptIds,
            String reason) {
        RecalculationIntentView intent = verifyIntentIfPresent(collegeId, intentId, mode, targetPolicyVersionId);
        List<RecalculationAttemptImpactView> views = new ArrayList<>();
        int eligible = 0;
        int blocked = 0;
        int changed = 0;
        int unchanged = 0;
        StringBuilder depSb = new StringBuilder();
        StringBuilder scopeSb = new StringBuilder();
        scopeSb.append(intentId).append('|').append(mode.name()).append('|').append(targetPolicyVersionId).append('|').append(reason);

        for (Long attemptId : attemptIds) {
            ExamAttemptView att = procRepo.findExamAttempt(collegeId, attemptId).orElse(null);
            if (att == null || att.effectiveRevisionId() == null) {
                blocked++;
                views.add(blockedImpact(attemptId, 0L, 0L, 0L, 0L, 0L, null, null, null,
                        "ATTEMPT_OR_REVISION_NOT_FOUND", "Exam attempt or effective revision not found.", "UNRESOLVED:" + attemptId));
                continue;
            }
            String grpKey = att.enrollmentId() + ":" + att.curriculumId();
            AuthoritativeRevisionView rev = procRepo.findAuthoritativeRevision(collegeId, att.effectiveRevisionId()).orElse(null);
            if (rev == null) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), att.effectiveRevisionId(), null, null,
                        "REVISION_NOT_FOUND", "Authoritative revision not found.", grpKey));
                continue;
            }
            if (rev.finalityState() == FinalityState.CANCELLED || rev.finalityState() == FinalityState.SUPERSEDED) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), rev.id(), rev.policyVersionId(), null,
                        "REVISION_NOT_ACTIVE", "Revision finality is " + rev.finalityState(), grpKey));
                continue;
            }
            if (rev.discrepancyState() == DiscrepancyState.BLOCKED || rev.discrepancyState() == DiscrepancyState.REVIEW_REQUIRED) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), rev.id(), rev.policyVersionId(), null,
                        "UNRESOLVED_DISCREPANCY", "Resolve existing discrepancy before recalculating.", grpKey));
                continue;
            }

            long resolvedTargetPv;
            try {
                resolvedTargetPv = resolveAndValidateTargetPolicy(
                        collegeId, att, rev, intent, mode, targetPolicyVersionId);
            } catch (AppException ex) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), rev.id(), rev.policyVersionId(), targetPolicyVersionId,
                        ex.getErrorCode(), ex.getMessage(), grpKey));
                continue;
            }

            List<RevisionSourcePartitionRow> srcParts = procRepo.listRevisionSourcePartitions(collegeId, rev.id());
            if (srcParts.isEmpty()) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), rev.id(), rev.policyVersionId(), resolvedTargetPv,
                        "SOURCE_PARTITIONS_MISSING", "No source partition lineage found on revision.", grpKey));
                continue;
            }

            PolicyProcessingRuleView targetRule = procRepo.findPolicyProcessingRule(collegeId, resolvedTargetPv).orElse(null);
            Configuration targetCfg = policyRepo.configuration(collegeId, resolvedTargetPv);
            List<AllocatedSubjectRow> allocs = procRepo.listAllocatedSubjectsForSemester(collegeId, att.enrollmentId(), att.semesterId());
            List<SubjectOutcomeView> beforeOutcomes = procRepo.listSubjectOutcomesByRevision(collegeId, rev.id());
            Map<Long, SubjectOutcomeView> beforeBySubj = new LinkedHashMap<>();
            beforeOutcomes.forEach(o -> beforeBySubj.put(o.canonicalCurriculumSubjectId(), o));

            Map<Long, List<EffectiveObservationView>> obsBySubject = new LinkedHashMap<>();
            Map<MetricCode, BigDecimal> officialAggs = new LinkedHashMap<>();
            for (RevisionSourcePartitionRow sp : srcParts) {
                CandidateRow cand = stagingRepo.findCandidate(collegeId, sp.candidateId());
                if (cand == null) {
                    blocked++;
                    views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                            att.examContextId(), rev.id(), rev.policyVersionId(), resolvedTargetPv,
                            "SOURCE_CANDIDATE_MISSING", "Original staged candidate missing.", grpKey));
                    obsBySubject = null;
                    break;
                }
                List<EffectiveObservationView> obsList = effectiveObservationService.resolveEffectiveObservations(
                        collegeId, sp.candidateId(), sp.candidateRevision(), sp.partitionKey());
                for (EffectiveObservationView obs : obsList) {
                    if (obs.scope() == ObservationScope.AGGREGATE && obs.metricCode() != null && obs.normalizedDecimal() != null) {
                        officialAggs.put(obs.metricCode(), obs.normalizedDecimal().value());
                    } else if (obs.curriculumSubjectId() != null) {
                        obsBySubject.computeIfAbsent(obs.curriculumSubjectId(), k -> new ArrayList<>()).add(obs);
                    }
                }
                depSb.append(sp.candidateId()).append('|').append(sp.partitionKey()).append('|')
                        .append(sp.validationDigest()).append('|').append(sp.dependencyDigest()).append(';');
            }
            if (obsBySubject == null) continue;

            List<RecalculationSubjectDeltaView> subjDeltas = new ArrayList<>();
            List<EffectiveContributionDetailRow> simulatedContribs = new ArrayList<>();
            boolean subjBlocked = false;
            String subjBlockCode = null;
            String subjBlockReason = null;
            boolean anyChanged = (resolvedTargetPv != rev.policyVersionId());

            for (AllocatedSubjectRow alloc : allocs) {
                List<EffectiveObservationView> subjObs = obsBySubject.getOrDefault(alloc.curriculumSubjectId(), List.of());
                if (rev.coverageKind() == CoverageKind.PARTIAL && subjObs.isEmpty()) {
                    continue;
                }
                try {
                    SubjectCalculationResult calc = subjectCalcService.calculateSubject(new SubjectCalculationInput(
                            rev.id(), srcParts.getFirst().id(), targetCfg, targetRule, rev.coverageKind(), true,
                            new SubjectAllocationContext(
                                    alloc.curriculumSubjectId(), alloc.curriculumSubjectId(), null,
                                    alloc.subjectCode(), alloc.unitType(), alloc.requirementType(),
                                    alloc.credits(), alloc.maxMarks(), alloc.passMarks()),
                            subjObs));
                    if (!calc.covered()) continue;
                    SubjectOutcomeCommand after = calc.subjectOutcome();
                    SubjectOutcomeView before = beforeBySubj.get(alloc.curriculumSubjectId());
                    boolean sChanged = subjectChanged(before, after) || calc.discrepancyBlocking();
                    if (sChanged) anyChanged = true;
                    if (calc.discrepancyBlocking()) {
                        subjBlocked = true;
                        subjBlockCode = "DISCREPANCY_BLOCKING";
                        subjBlockReason = "Proposed recalculation triggers a discrepancy requiring review/blocking.";
                    }
                    subjDeltas.add(new RecalculationSubjectDeltaView(
                            alloc.curriculumSubjectId(), alloc.subjectCode(), sChanged, calc.discrepancyBlocking(),
                            calc.discrepancyBlocking() ? calc.discrepancyDisposition() : null,
                            before != null ? before.effectiveMarks() : null, after.effectiveMarks(),
                            before != null ? before.effectiveGrade() : null, after.effectiveGrade(),
                            before != null ? before.effectiveGradePoints() : null, after.effectiveGradePoints(),
                            before != null ? before.effectiveEarnedCredits() : null, after.effectiveEarnedCredits(),
                            before != null ? before.effectiveEligibleCredits() : null, after.effectiveEligibleCredits(),
                            before != null ? before.effectiveOutcome() : null, after.effectiveOutcome()));
                    simulatedContribs.add(new EffectiveContributionDetailRow(
                            0L, att.semesterId(), 1, alloc.curriculumSubjectId(),
                            att.id(), rev.id(), 0L, resolvedTargetPv,
                            rev.finalityState(),
                            calc.discrepancyBlocking() ? DiscrepancyState.REVIEW_REQUIRED : DiscrepancyState.NONE,
                            alloc.requirementType(),
                            after.effectiveMarks(), after.maxMarks(), after.effectiveGradePoints(),
                            after.effectiveAssignedCredits(), after.effectiveEarnedCredits(), after.effectiveEligibleCredits(),
                            after.effectiveOutcome(), calc.discrepancyDisposition()));
                } catch (AppException ex) {
                    subjBlocked = true;
                    subjBlockCode = ex.getErrorCode();
                    subjBlockReason = ex.getMessage();
                    break;
                }
            }

            if (subjBlocked) {
                blocked++;
                views.add(blockedImpact(attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                        att.examContextId(), rev.id(), rev.policyVersionId(), resolvedTargetPv,
                        subjBlockCode, subjBlockReason, grpKey));
                continue;
            }

            Map<MetricCode, DecimalText> beforeAggs = procRepo.findEffectiveSemesterAggregateMap(
                    collegeId, att.enrollmentId(), att.curriculumId(), att.semesterId());
            List<RecalculationAggregateDeltaView> aggDeltas = new ArrayList<>();
            if (!simulatedContribs.isEmpty()) {
                CoverageCompleteness covComp = (rev.coverageKind() == CoverageKind.PARTIAL)
                        ? CoverageCompleteness.PARTIAL : CoverageCompleteness.COMPLETE;
                List<AggregateMetricResult> afterAggs = aggCalcService.calculateAggregates(
                        targetCfg, targetRule, simulatedContribs, officialAggs, covComp, false, Set.of());
                for (AggregateMetricResult ar : afterAggs) {
                    DecimalText bVal = beforeAggs.get(ar.metricCode());
                    DecimalText aVal = DecimalText.fromSql(ar.effectiveValue());
                    boolean aChanged = !Objects.equals(bVal == null ? null : bVal.text(), aVal == null ? null : aVal.text());
                    if (aChanged) anyChanged = true;
                    aggDeltas.add(new RecalculationAggregateDeltaView(ar.metricCode(), aChanged, bVal, aVal));
                }
            }

            int semNum = procRepo.findSemesterNumber(collegeId, att.semesterId());
            List<Long> cumSemIds = procRepo.listDownstreamSemesterIdsWithEffectiveAggregates(
                    collegeId, att.enrollmentId(), att.curriculumId(), semNum);

            eligible++;
            if (anyChanged) changed++;
            else unchanged++;
            scopeSb.append('|').append(attemptId).append(':').append(att.version()).append(':')
                    .append(rev.id()).append(':').append(resolvedTargetPv).append(':').append(anyChanged);
            views.add(new RecalculationAttemptImpactView(
                    attemptId, att.version(), att.enrollmentId(), att.curriculumId(), att.semesterId(),
                    att.examContextId(), rev.id(), rev.policyVersionId(), resolvedTargetPv,
                    true, null, null, anyChanged, grpKey, subjDeltas, aggDeltas, cumSemIds));
        }

        String scopeDigest = sha256(scopeSb.toString());
        String depDigest = sha256(depSb.toString());
        String impactDigest = sha256(scopeDigest + "|" + depDigest + "|" + eligible + "|" + blocked + "|" + changed);
        return new RecalculationPreviewResult(
                intentId, mode, impactDigest, depDigest, scopeDigest, eligible, blocked, changed, unchanged, views);
    }

    private List<RecalculationAttemptOutcomeView> executeDependencyGroupInTx(
            long collegeId,
            long runId,
            Long intentId,
            RecalculationMode mode,
            Long targetPolicyVersionId,
            String reason,
            long actorUserId,
            List<RecalculationAttemptSelection> grpSelections) {
        tenant.requireLockedEligibleCollege();
        RecalculationIntentView intent = verifyIntentIfPresent(collegeId, intentId, mode, targetPolicyVersionId);
        List<RecalculationAttemptOutcomeView> outcomes = new ArrayList<>();
        Instant now = clock.instant();

        for (RecalculationAttemptSelection sel : grpSelections) {
            ExamAttemptView att = procRepo.findExamAttempt(collegeId, sel.attemptId())
                    .orElseThrow(() -> new AppException("ATTEMPT_NOT_FOUND", "Attempt not found.", HttpStatus.NOT_FOUND));
            if (att.version() != sel.expectedAttemptVersion()
                    || !Objects.equals(att.effectiveRevisionId(), sel.expectedEffectiveRevisionId())) {
                throw new AppException("RECALCULATION_OPTIMISTIC_CONFLICT",
                        "Attempt changed concurrently; transaction rolled back.", HttpStatus.CONFLICT);
            }
            AuthoritativeRevisionView prevRev = procRepo.findAuthoritativeRevision(collegeId, att.effectiveRevisionId())
                    .orElseThrow();
            long resolvedTargetPv = resolveAndValidateTargetPolicy(
                    collegeId, att, prevRev, intent, mode, targetPolicyVersionId);
            PolicyProcessingRuleView targetRule = procRepo.findPolicyProcessingRule(collegeId, resolvedTargetPv)
                    .orElseThrow(() -> new AppException("POLICY_PROCESSING_RULE_MISSING",
                            "Sealed, verified processing rule required.", HttpStatus.UNPROCESSABLE_ENTITY));
            Configuration targetCfg = policyRepo.configuration(collegeId, resolvedTargetPv);
            List<RevisionSourcePartitionRow> srcParts = procRepo.listRevisionSourcePartitions(collegeId, prevRev.id());

            int nextRevNum = procRepo.nextRevisionNumberForAttempt(collegeId, att.id());
            long newRevId = procRepo.insertAuthoritativeRevision(
                    collegeId, att.id(), nextRevNum, prevRev.id(),
                    resolvedTargetPv, targetCfg.mode(), prevRev.sourceRequestId(), runId,
                    prevRev.coverageKind(), FinalityState.FINAL, DiscrepancyState.NONE, reason, actorUserId, now);

            long primarySpId = 0L;
            Map<Long, List<EffectiveObservationView>> obsBySubject = new LinkedHashMap<>();
            Map<MetricCode, BigDecimal> officialAggs = new LinkedHashMap<>();
            for (RevisionSourcePartitionRow sp : srcParts) {
                long newSpId = procRepo.insertRevisionSourcePartition(
                        collegeId, newRevId, sp.candidateId(), sp.candidateRevision(), sp.correctionRevision(),
                        sp.partitionKey(), sp.confirmationReceiptId(), sp.validationRunId(), sp.publicationReleaseId(),
                        resolvedTargetPv, sp.validationDigest(), sp.dependencyDigest(),
                        ContributionKind.CARRIED_FORWARD_SNAPSHOT, now);
                if (primarySpId == 0L) primarySpId = newSpId;

                CandidateRow cand = stagingRepo.findCandidate(collegeId, sp.candidateId());
                if (cand == null || cand.confirmedRevision() == null || cand.confirmedRevision() != sp.candidateRevision()) {
                    throw new AppException("SOURCE_CANDIDATE_OR_REVISION_MISMATCH",
                            "Original staged candidate or confirmed revision changed.", HttpStatus.CONFLICT);
                }
                List<EffectiveObservationView> obsList = effectiveObservationService.resolveEffectiveObservations(
                        collegeId, sp.candidateId(), sp.candidateRevision(), sp.partitionKey());
                for (EffectiveObservationView obs : obsList) {
                    if (obs.scope() == ObservationScope.AGGREGATE && obs.metricCode() != null && obs.normalizedDecimal() != null) {
                        officialAggs.put(obs.metricCode(), obs.normalizedDecimal().value());
                    } else if (obs.curriculumSubjectId() != null) {
                        obsBySubject.computeIfAbsent(obs.curriculumSubjectId(), k -> new ArrayList<>()).add(obs);
                    }
                }
            }

            List<AllocatedSubjectRow> allocs = procRepo.listAllocatedSubjectsForSemester(
                    collegeId, att.enrollmentId(), att.semesterId());
            boolean anyBlockingDiscrepancy = false;
            List<Long> processedSubjectIds = new ArrayList<>();
            for (AllocatedSubjectRow alloc : allocs) {
                List<EffectiveObservationView> subjObs = obsBySubject.getOrDefault(alloc.curriculumSubjectId(), List.of());
                if (prevRev.coverageKind() == CoverageKind.PARTIAL && subjObs.isEmpty()) {
                    continue;
                }
                SubjectCalculationResult calc = subjectCalcService.calculateSubject(new SubjectCalculationInput(
                        newRevId, primarySpId, targetCfg, targetRule, prevRev.coverageKind(), true,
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
                procRepo.updateRevisionDiscrepancyState(collegeId, newRevId, DiscrepancyState.REVIEW_REQUIRED);
                throw new AppException("RECALCULATION_DISCREPANCY_BLOCKED",
                        "Recalculation produced a blocking/review-required discrepancy.", HttpStatus.CONFLICT);
            }

            if (!processedSubjectIds.isEmpty()) {
                for (Long subjId : processedSubjectIds) {
                    selectionService.selectAndPersistEffectiveContribution(
                            att.enrollmentId(), att.curriculumId(), att.semesterId(), subjId, targetRule);
                }
                int semNum = procRepo.findSemesterNumber(collegeId, att.semesterId());
                CoverageCompleteness covComp = (prevRev.coverageKind() == CoverageKind.PARTIAL)
                        ? CoverageCompleteness.PARTIAL : CoverageCompleteness.COMPLETE;
                aggCalcService.calculateAndPersistSemesterAggregates(
                        att.enrollmentId(), att.curriculumId(), att.semesterId(), semNum,
                        newRevId, targetCfg, targetRule, officialAggs, covComp);

                List<Long> cumSemIds = procRepo.listDownstreamSemesterIdsWithEffectiveAggregates(
                        collegeId, att.enrollmentId(), att.curriculumId(), semNum);
                for (Long cumSemId : cumSemIds) {
                    int cumSemNum = procRepo.findSemesterNumber(collegeId, cumSemId);
                    aggCalcService.calculateAndPersistCumulativeAggregates(
                            att.enrollmentId(), att.curriculumId(), cumSemId, cumSemNum,
                            resolvedTargetPv, newRevId, targetCfg, targetRule, Map.of(), covComp,
                            Set.of(prevRev.policyVersionId(), resolvedTargetPv));
                }
            }

            procRepo.updateEffectiveRevisionPointer(collegeId, att.id(), newRevId, att.version());
            outcomes.add(new RecalculationAttemptOutcomeView(
                    att.id(), prevRev.id(), newRevId, "RECALCULATED", null, null));
        }
        return outcomes;
    }

    private RecalculationIntentView verifyIntentIfPresent(
            long collegeId, Long intentId, RecalculationMode mode, Long targetPolicyVersionId) {
        if (intentId == null) {
            return null;
        }
        // DV-09-01: Service-level V20 intent tenant parity guard (never trust client intentId across tenants)
        Long intentCollege = procRepo.findRecalculationIntentCollegeId(intentId).orElse(null);
        if (intentCollege == null) {
            throw new AppException("RECALCULATION_INTENT_NOT_FOUND",
                    "Recalculation intent not found.", HttpStatus.NOT_FOUND);
        }
        if (intentCollege != collegeId) {
            throw new AppException("RECALCULATION_INTENT_TENANT_MISMATCH",
                    "Recalculation intent belongs to another College.", HttpStatus.FORBIDDEN);
        }
        RecalculationIntentView intent = procRepo.findRecalculationIntent(collegeId, intentId)
                .orElseThrow(() -> new AppException("RECALCULATION_INTENT_NOT_FOUND",
                        "Recalculation intent not found.", HttpStatus.NOT_FOUND));
        if (mode != RecalculationMode.AUTHORIZED_POLICY_AMENDMENT) {
            throw new AppException("RECALCULATION_MODE_INTENT_MISMATCH",
                    "V20 recalculation intent requires AUTHORIZED_POLICY_AMENDMENT mode.", HttpStatus.BAD_REQUEST);
        }
        if (targetPolicyVersionId != null && targetPolicyVersionId != intent.nextPolicyVersionId()) {
            throw new AppException("RECALCULATION_POLICY_INTENT_MISMATCH",
                    "Target policy version does not match authorized V20 recalculation intent.", HttpStatus.CONFLICT);
        }
        return intent;
    }

    private long resolveAndValidateTargetPolicy(
            long collegeId,
            ExamAttemptView att,
            AuthoritativeRevisionView rev,
            RecalculationIntentView intent,
            RecalculationMode mode,
            Long requestedTargetPvId) {
        long targetPvId;
        if (mode == RecalculationMode.HISTORICAL_POLICY) {
            if (requestedTargetPvId != null && requestedTargetPvId != rev.policyVersionId()) {
                throw new AppException("SILENT_POLICY_REBINDING_DENIED",
                        "HISTORICAL_POLICY mode cannot rebind to a different policy version.", HttpStatus.CONFLICT);
            }
            targetPvId = rev.policyVersionId();
        } else {
            if (intent == null) {
                throw new AppException("RECALCULATION_INTENT_REQUIRED",
                        "AUTHORIZED_POLICY_AMENDMENT requires an authorized V20 recalculation intent (SEALED policy alone cannot authorize historical rebinding).",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (!"DEFERRED".equals(intent.state())) {
                throw new AppException("RECALCULATION_INTENT_INVALID_STATE",
                        "Recalculation intent state must be DEFERRED.", HttpStatus.CONFLICT);
            }
            if (att.courseId() != intent.courseId()) {
                throw new AppException("RECALCULATION_INTENT_COURSE_MISMATCH",
                        "Attempt course does not match V20 recalculation intent course.", HttpStatus.CONFLICT);
            }
            if (rev.policyVersionId() != intent.priorPolicyVersionId()) {
                throw new AppException("RECALCULATION_INTENT_PRIOR_POLICY_MISMATCH",
                        "Attempt policy version does not match V20 intent prior_policy_version_id.", HttpStatus.CONFLICT);
            }
            if (intent.authorityScopeId() != null) {
                List<RevisionSourcePartitionRow> parts = procRepo.listRevisionSourcePartitions(collegeId, rev.id());
                for (RevisionSourcePartitionRow sp : parts) {
                    CandidateRow c = stagingRepo.findCandidate(collegeId, sp.candidateId());
                    if (c == null || !Objects.equals(c.authorityScopeId(), intent.authorityScopeId())) {
                        throw new AppException("RECALCULATION_INTENT_SCOPE_MISMATCH",
                                "Attempt authority scope does not match V20 recalculation intent authorityScopeId.",
                                HttpStatus.CONFLICT);
                    }
                }
            }
            targetPvId = intent.nextPolicyVersionId();
        }

        Version pv = policyRepo.version(collegeId, targetPvId);
        if (pv == null || !"SEALED".equals(pv.state())) {
            throw new AppException("TARGET_POLICY_NOT_SEALED",
                    "Target policy version must exist in the same College and be SEALED.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        PolicyProcessingRuleView rule = procRepo.findPolicyProcessingRule(collegeId, targetPvId).orElse(null);
        if (rule == null || rule.state() != ProcessingRuleState.SEALED || rule.evidenceStatus() != EvidenceStatus.VERIFIED) {
            throw new AppException("TARGET_PROCESSING_RULE_UNVERIFIED",
                    "Target policy processing rule must be SEALED and VERIFIED.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        Configuration cfg = policyRepo.configuration(collegeId, targetPvId);
        for (CalculationRule cr : cfg.rules()) {
            if (cr.evidenceStatus() != EvidenceStatus.VERIFIED) {
                throw new AppException("TARGET_POLICY_RULE_UNVERIFIED_OR_CONTRADICTORY",
                        "Target policy contains " + cr.evidenceStatus() + " calculation rule for " + cr.output(),
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }
        if (targetPvId != rev.policyVersionId()) {
            Configuration priorCfg = policyRepo.configuration(collegeId, rev.policyVersionId());
            if (!Objects.equals(priorCfg.authorityId(), cfg.authorityId())
                    || !Objects.equals(priorCfg.regulationId(), cfg.regulationId())) {
                throw new AppException("INCOMPATIBLE_HISTORICAL_AUTHORITY_OR_REGULATION",
                        "Target policy authority/regulation does not match historical policy.",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (!Objects.equals(priorCfg.pointMin(), cfg.pointMin())
                    || !Objects.equals(priorCfg.pointMax(), cfg.pointMax())) {
                throw new AppException("INCOMPATIBLE_HISTORICAL_POLICY_SCALES",
                        "Target policy grade-point scale is incompatible with historical policy.",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }
        return targetPvId;
    }

    private static boolean subjectChanged(SubjectOutcomeView before, SubjectOutcomeCommand after) {
        if (before == null) return true;
        return !Objects.equals(before.effectiveMarks() == null ? null : before.effectiveMarks().text(),
                after.effectiveMarks() == null ? null : after.effectiveMarks().text())
                || !Objects.equals(before.effectiveGrade(), after.effectiveGrade())
                || !Objects.equals(before.effectiveGradePoints() == null ? null : before.effectiveGradePoints().text(),
                after.effectiveGradePoints() == null ? null : after.effectiveGradePoints().text())
                || !Objects.equals(before.effectiveEarnedCredits() == null ? null : before.effectiveEarnedCredits().text(),
                after.effectiveEarnedCredits() == null ? null : after.effectiveEarnedCredits().text())
                || !Objects.equals(before.effectiveOutcome(), after.effectiveOutcome());
    }

    private static RecalculationAttemptImpactView blockedImpact(
            long attemptId, long attemptVersion, long enrollmentId, long curriculumId, long semesterId,
            long examContextId, Long revId, Long curPvId, Long propPvId,
            String code, String reason, String grpKey) {
        return new RecalculationAttemptImpactView(
                attemptId, attemptVersion, enrollmentId, curriculumId, semesterId, examContextId,
                revId, curPvId, propPvId, false, code, reason, false, grpKey, List.of(), List.of(), List.of());
    }

    private static List<Long> dedupeSortedIds(List<Long> ids) {
        return ids.stream().distinct().sorted().toList();
    }

    private static List<RecalculationAttemptSelection> dedupeSortedSelections(List<RecalculationAttemptSelection> items) {
        Map<Long, RecalculationAttemptSelection> map = new TreeMap<>();
        for (RecalculationAttemptSelection s : items) {
            map.put(s.attemptId(), s);
        }
        return List.copyOf(map.values());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private record PhaseAInit(
            long collegeId,
            RecalculationRunView run,
            boolean idempotentReplay,
            Map<Long, RecalculationAttemptImpactView> impactByAttempt) {}
}
