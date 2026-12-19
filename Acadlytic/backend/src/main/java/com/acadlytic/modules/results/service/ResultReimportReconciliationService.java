package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateRevisionView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateState;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ReceiptOutcome;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionOperation;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionSourceKind;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReconcileDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileItem;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunView;
import com.acadlytic.modules.results.repository.ResultImportRepository;
import com.acadlytic.modules.results.repository.ResultImportRepository.JobRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ExamContextRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.SourceRecord;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Module 8.5: Corrected XLSX/CSV Reimport Reconciliation Service.
 * Compares incoming corrected import job observations against effective V21+V23 observations
 * by canonical academic identity (row/column order independent), preserves OMITTED rows,
 * and applies selected corrections through Module 8.4.
 */
@Service
public class ResultReimportReconciliationService {

    private final ResultImportRepository importRepository;
    private final ResultStagingRepository stagingRepository;
    private final ResultValidationRepository validationRepository;
    private final ResultEffectiveObservationService effectiveObservationService;
    private final ResultCorrectionAndIssueService correctionService;
    private final AcademicTenantSupport tenant;

    public ResultReimportReconciliationService(
            ResultImportRepository importRepository,
            ResultStagingRepository stagingRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService,
            ResultCorrectionAndIssueService correctionService,
            AcademicTenantSupport tenant) {
        this.importRepository = importRepository;
        this.stagingRepository = stagingRepository;
        this.validationRepository = validationRepository;
        this.effectiveObservationService = effectiveObservationService;
        this.correctionService = correctionService;
        this.tenant = tenant;
    }

    @Transactional(readOnly = true)
    public ReimportReconcilePreviewResult previewReimportReconciliation(ReimportReconcilePreviewCommand command) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return buildReconciliationPreview(collegeId, command.correctedImportJobId(),
                command.targetCandidateId(), command.partitionKey().trim()).preview();
    }

    @Transactional
    public ReimportReconcileConfirmResult confirmReimportReconciliation(
            ReimportReconcileConfirmCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        String partitionKey = command.partitionKey().trim();

        ReconciliationPlan plan = buildReconciliationPreview(
                collegeId, command.correctedImportJobId(), command.targetCandidateId(), partitionKey);

        if (!plan.preview().previewDigest().equals(command.previewDigest())) {
            throw new AppException("RESULT_PREVIEW_STALE",
                    "Reimport reconciliation preview digest is stale; regenerate preview.", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(plan.candidate().confirmedRevision(), command.expectedCandidateRevision())
                || plan.candidate().version() != command.expectedCandidateVersion()
                || plan.preview().currentCorrectionRevision() != command.expectedCorrectionRevision()) {
            throw new AppException("RESULT_CORRECTION_STALE",
                    "Target candidate or correction revision changed; reload before confirming reconciliation.",
                    HttpStatus.CONFLICT);
        }

        Map<String, PlannedItem> byKey = new LinkedHashMap<>();
        for (PlannedItem pi : plan.plannedItems()) {
            byKey.put(pi.item().canonicalKey(), pi);
        }

        List<PlannedItem> toApply = new ArrayList<>();
        for (String selectedKey : command.selectedCanonicalKeys()) {
            PlannedItem pi = byKey.get(selectedKey);
            if (pi == null) {
                throw new AppException("RESULT_REIMPORT_KEY_NOT_FOUND",
                        "Selected canonical key '" + selectedKey + "' not found in reconciliation preview.",
                        HttpStatus.NOT_FOUND);
            }
            if (pi.item().disposition() == ReconcileDisposition.AMBIGUOUS) {
                throw new AppException("RESULT_REIMPORT_AMBIGUOUS",
                        "Ambiguous item '" + selectedKey + "' cannot be applied until resolved.",
                        HttpStatus.CONFLICT);
            }
            if (pi.item().disposition() == ReconcileDisposition.CONFLICT && pi.item().proposedOperation() == null) {
                throw new AppException("RESULT_REIMPORT_EXCLUDED_CONFLICT",
                        "Item '" + selectedKey + "' matches an explicitly excluded observation and cannot be restored via reimport.",
                        HttpStatus.CONFLICT);
            }
            if (pi.item().disposition() == ReconcileDisposition.UNCHANGED
                    || pi.item().disposition() == ReconcileDisposition.OMITTED) {
                continue; // Never needlessly mutate UNCHANGED or auto-delete OMITTED
            }
            toApply.add(pi);
        }

        int corrRev = plan.preview().currentCorrectionRevision();
        int applied = 0;
        ValidationOutboxView lastOutbox = null;
        List<EffectiveObservationView> latestEffective = plan.currentEffective();

        for (int i = 0; i < toApply.size(); i++) {
            PlannedItem pi = toApply.get(i);
            ObservationView inc = pi.incoming();
            String grade = null;
            String exc = null;
            if (inc.valueDisposition() == ValueDisposition.ABSENT
                    || inc.valueDisposition() == ValueDisposition.WITHHELD
                    || inc.valueDisposition() == ValueDisposition.NOT_APPLICABLE) {
                exc = inc.rawToken() != null ? inc.rawToken() : inc.valueDisposition().name();
            } else {
                grade = inc.normalizedText();
            }
            IndividualCorrectionCommand indCmd = new IndividualCorrectionCommand(
                    partitionKey,
                    plan.candidate().confirmedRevision(),
                    corrRev,
                    plan.candidate().version(),
                    command.idempotencyKey() + ":" + i,
                    command.reason().trim(),
                    pi.item().proposedOperation(),
                    pi.item().originalObservationId(),
                    null,
                    pi.item().targetEffectiveKey(),
                    inc.scope(),
                    pi.resolvedSubjectId(),
                    inc.subjectCode(),
                    inc.componentCode(),
                    inc.metricCode(),
                    inc.rawToken(),
                    inc.normalizedDecimal(),
                    inc.normalizedMaxDecimal(),
                    grade,
                    exc,
                    inc.assignedCredits(),
                    inc.earnedCredits(),
                    inc.eligibleCredits());
            IndividualCorrectionResult res = correctionService.applyCorrectionWithSourceKind(
                    command.targetCandidateId(), indCmd, CorrectionSourceKind.REIMPORT, http);
            corrRev = res.revision().correctionRevision();
            latestEffective = res.effectiveObservations();
            lastOutbox = res.revalidationOutbox();
            applied++;
        }

        if (applied > 0) {
            tenant.recordAudit(AuditEventType.RESULT_REIMPORT_RECONCILED, collegeId, http,
                    Map.of("correctedImportJobId", command.correctedImportJobId(),
                            "targetCandidateId", command.targetCandidateId(),
                            "partitionKey", partitionKey,
                            "appliedCount", applied,
                            "newCorrectionRevision", corrRev));
        }

        return new ReimportReconcileConfirmResult(
                command.previewDigest(), command.idempotencyKey(),
                applied, corrRev, latestEffective, lastOutbox);
    }

    private record PlannedItem(ReimportReconcileItem item, ObservationView incoming, Long resolvedSubjectId) {}

    private record ReconciliationPlan(
            ReimportReconcilePreviewResult preview,
            CandidateRow candidate,
            List<EffectiveObservationView> currentEffective,
            List<PlannedItem> plannedItems) {}

    private ReconciliationPlan buildReconciliationPreview(
            long collegeId, long correctedImportJobId, long targetCandidateId, String partitionKey) {

        JobRow job = importRepository.findJob(collegeId, correctedImportJobId);
        SourceRecord src = stagingRepository.findSourceRecord(collegeId, job.sourceId());
        CandidateRow targetCand = stagingRepository.findCandidate(collegeId, targetCandidateId);
        if (targetCand == null
                || (targetCand.lifecycleState() != CandidateState.CONFIRMED
                        && targetCand.lifecycleState() != CandidateState.PARTIALLY_CONFIRMED)
                || targetCand.confirmedRevision() == null) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Target candidate partition must be confirmed before reimport reconciliation.",
                    HttpStatus.CONFLICT);
        }
        boolean partConfirmed = stagingRepository.findReceiptsByCandidate(collegeId, targetCandidateId).stream()
                .anyMatch(r -> r.outcome() == ReceiptOutcome.CONFIRMED
                        && r.revisionNumber() == targetCand.confirmedRevision()
                        && Objects.equals(r.partitionKey(), partitionKey));
        if (!partConfirmed) {
            throw new AppException("RESULT_CORRECTION_INELIGIBLE",
                    "Target partition is not confirmed.", HttpStatus.CONFLICT);
        }

        CandidateRevisionView targetRev = stagingRepository.findRevision(
                collegeId, targetCandidateId, targetCand.confirmedRevision());
        int currentCorrRev = validationRepository.findLatestCorrectionRevisionNumber(
                collegeId, targetCandidateId, partitionKey);
        List<EffectiveObservationView> currentEffective = effectiveObservationService.resolveEffectiveObservations(
                collegeId, targetCandidateId, targetRev.id(), partitionKey);

        LocalDate examDate = targetCand.examContextId() != null
                ? Optional.ofNullable(stagingRepository.findExamContext(collegeId, targetCand.examContextId()))
                        .map(ExamContextRow::examDate).orElse(null)
                : null;

        // Index ALL effective observations (including excluded!) so excluded rows are never restored via ADD (OBS-85-04)
        Map<String, EffectiveObservationView> effectiveByCanonical = new LinkedHashMap<>();
        for (EffectiveObservationView ev : currentEffective) {
            Long resolvedSubj = resolveEquivalentIfApplicable(
                    collegeId, targetCand.authorityScopeId(), ev.curriculumSubjectId(), examDate);
            effectiveByCanonical.put(canonicalKey(ev.scope(), resolvedSubj, ev.subjectCode(), ev.componentCode(), ev.metricCode()), ev);
        }

        // Check active conflict issues in latest completed validation run
        ValidationRunView latestRun = validationRepository.listValidationRuns(collegeId, targetCandidateId, partitionKey)
                .stream().filter(r -> r.status() == ValidationRunStatus.COMPLETED).findFirst().orElse(null);
        List<ValidationIssueView> activeIssues = latestRun != null
                ? validationRepository.listIssuesForRun(collegeId, latestRun.id())
                : List.of();
        boolean hasPartitionConflict = activeIssues.stream()
                .anyMatch(i -> i.issueCode().startsWith("CONF_") || i.issueCode().startsWith("DUP_"));

        // Collect incoming observations from corrected import job matching target enrollment (or all if single candidate)
        List<ObservationView> incomingObs = new ArrayList<>();
        for (Long cid : job.candidateIds()) {
            CandidateRow ic = stagingRepository.findCandidate(collegeId, cid);
            if (ic == null) continue;
            if (targetCand.enrollmentId() != null && ic.enrollmentId() != null
                    && !Objects.equals(targetCand.enrollmentId(), ic.enrollmentId())) {
                continue;
            }
            CandidateRevisionView irev = stagingRepository.findRevision(collegeId, cid, ic.currentRevision());
            if (irev != null) {
                incomingObs.addAll(stagingRepository.listObservations(collegeId, irev.id()));
            }
        }

        // Detect canonical key collisions within incoming file
        Map<String, Integer> incomingKeyCounts = new HashMap<>();
        Map<ObservationView, Long> resolvedIncomingSubj = new LinkedHashMap<>();
        for (ObservationView ov : incomingObs) {
            Long subjId = resolveEquivalentIfApplicable(
                    collegeId, targetCand.authorityScopeId(), ov.curriculumSubjectId(), examDate);
            resolvedIncomingSubj.put(ov, subjId);
            String ck = canonicalKey(ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode());
            incomingKeyCounts.merge(ck, 1, Integer::sum);
        }

        List<PlannedItem> planned = new ArrayList<>();
        Set<String> seenEffectiveKeys = new HashSet<>();
        int unchanged = 0, changed = 0, added = 0, omitted = 0, conflict = 0, ambiguous = 0;

        for (ObservationView ov : incomingObs) {
            Long subjId = resolvedIncomingSubj.get(ov);
            String ck = canonicalKey(ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode());
            String incVal = valueSignature(ov);

            boolean isAmbiguous = (ov.scope() != ObservationScope.AGGREGATE && subjId == null)
                    || ov.valueDisposition() == ValueDisposition.UNKNOWN_TOKEN
                    || incomingKeyCounts.getOrDefault(ck, 0) > 1;
            if (isAmbiguous) {
                ambiguous++;
                planned.add(new PlannedItem(new ReimportReconcileItem(
                        ck, null, null, ReconcileDisposition.AMBIGUOUS, null,
                        ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                        null, incVal, ov.sourceCoordinate(),
                        "Unresolved subject/token or duplicate canonical key in corrected file."), ov, subjId));
                continue;
            }

            EffectiveObservationView cur = effectiveByCanonical.get(ck);
            if (cur == null) {
                added++;
                planned.add(new PlannedItem(new ReimportReconcileItem(
                        ck, null, null, ReconcileDisposition.ADDED, CorrectionOperation.ADD,
                        ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                        null, incVal, ov.sourceCoordinate(),
                        "New observation not present in current effective state."), ov, subjId));
            } else if (cur.excluded()) {
                seenEffectiveKeys.add(ck);
                conflict++;
                planned.add(new PlannedItem(new ReimportReconcileItem(
                        ck, cur.effectiveObservationKey(), cur.originalObservationId(),
                        ReconcileDisposition.CONFLICT, null,
                        ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                        "EXCLUDED", incVal, ov.sourceCoordinate(),
                        "Matches an explicitly excluded observation; cannot be restored via reimport ADD."), ov, subjId));
            } else {
                seenEffectiveKeys.add(ck);
                String curVal = valueSignature(cur);
                if (curVal.equals(incVal)) {
                    unchanged++;
                    planned.add(new PlannedItem(new ReimportReconcileItem(
                            ck, cur.effectiveObservationKey(), cur.originalObservationId(),
                            ReconcileDisposition.UNCHANGED, null,
                            ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                            curVal, incVal, ov.sourceCoordinate(),
                            "Matches current effective observation."), ov, subjId));
                } else if (hasPartitionConflict || cur.activeCorrectionEntryId() != null) {
                    conflict++;
                    planned.add(new PlannedItem(new ReimportReconcileItem(
                            ck, cur.effectiveObservationKey(), cur.originalObservationId(),
                            ReconcileDisposition.CONFLICT, CorrectionOperation.CONFLICT_RECONCILE,
                            ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                            curVal, incVal, ov.sourceCoordinate(),
                            "Differs from existing confirmed/corrected or conflicting evidence; requires reconciliation."), ov, subjId));
                } else {
                    changed++;
                    planned.add(new PlannedItem(new ReimportReconcileItem(
                            ck, cur.effectiveObservationKey(), cur.originalObservationId(),
                            ReconcileDisposition.CHANGED, CorrectionOperation.REPLACE,
                            ov.scope(), subjId, ov.subjectCode(), ov.componentCode(), ov.metricCode(),
                            curVal, incVal, ov.sourceCoordinate(),
                            "Differs from current effective observation; eligible for REPLACE."), ov, subjId));
                }
            }
        }

        for (Map.Entry<String, EffectiveObservationView> entry : effectiveByCanonical.entrySet()) {
            if (!seenEffectiveKeys.contains(entry.getKey()) && !entry.getValue().excluded()) {
                omitted++;
                EffectiveObservationView ev = entry.getValue();
                planned.add(new PlannedItem(new ReimportReconcileItem(
                        entry.getKey(), ev.effectiveObservationKey(), ev.originalObservationId(),
                        ReconcileDisposition.OMITTED, null,
                        ev.scope(), ev.curriculumSubjectId(), ev.subjectCode(), ev.componentCode(), ev.metricCode(),
                        valueSignature(ev), null, null,
                        "Omitted in corrected file; preserved without deletion."), null, ev.curriculumSubjectId()));
            }
        }

        String fileDigest = Objects.toString(src.fileDigest(), "");
        String mappingDigest = Objects.toString(job.oneTimeMappingDigest(),
                job.mappingProfileVersionId() != null ? "PROFILE_VER:" + job.mappingProfileVersionId() : "");
        List<ReimportReconcileItem> items = planned.stream().map(PlannedItem::item).toList();
        String previewDigest = computePreviewDigest(
                correctedImportJobId, fileDigest, mappingDigest,
                targetCandidateId, partitionKey, targetCand.confirmedRevision(),
                currentCorrRev, Objects.toString(targetCand.policyVersionId(), ""), items);

        ReimportReconcilePreviewResult previewResult = new ReimportReconcilePreviewResult(
                previewDigest, correctedImportJobId, targetCandidateId, partitionKey,
                targetCand.confirmedRevision(), currentCorrRev, fileDigest, mappingDigest,
                unchanged, changed, added, omitted, conflict, ambiguous, items);
        return new ReconciliationPlan(previewResult, targetCand, currentEffective, planned);
    }

    private Long resolveEquivalentIfApplicable(
            long collegeId, Long authorityScopeId, Long subjectId, LocalDate examDate) {
        if (subjectId == null || authorityScopeId == null) return subjectId;
        List<Long> eq = validationRepository.findEquivalentTargetIds(collegeId, authorityScopeId, subjectId, examDate);
        return eq.size() == 1 ? eq.getFirst() : subjectId;
    }

    private static String canonicalKey(
            ObservationScope scope, Long subjectId, String subjectCode, String componentCode, MetricCode metricCode) {
        if (scope == ObservationScope.AGGREGATE) {
            return "AGGREGATE:" + (metricCode != null ? metricCode.name() : "DEFAULT");
        }
        String subj = subjectId != null
                ? String.valueOf(subjectId)
                : (subjectCode != null ? subjectCode.trim().toUpperCase(Locale.ROOT) : "UNKNOWN");
        String comp = componentCode != null ? componentCode.trim().toUpperCase(Locale.ROOT) : "SUBJECT";
        String metric = metricCode != null ? metricCode.name() : "MARKS";
        return subj + ":" + comp + ":" + metric;
    }

    private static String valueSignature(ObservationView ov) {
        return ov.valueDisposition() + "|"
                + decimalStr(ov.normalizedDecimal()) + "|"
                + Objects.toString(ov.normalizedText(), "").trim().toUpperCase(Locale.ROOT) + "|"
                + decimalStr(ov.earnedCredits());
    }

    private static String valueSignature(EffectiveObservationView ev) {
        String dispOrStatus = ev.exceptionalStatus() != null && !ev.exceptionalStatus().isBlank()
                ? ev.exceptionalStatus().trim().toUpperCase(Locale.ROOT)
                : (ev.normalizedDecimal() != null
                        ? ("0".equals(ev.normalizedDecimal().text()) ? "ZERO" : "NUMERIC")
                        : (ev.gradeCode() != null ? "GRADE_ONLY" : "BLANK"));
        return dispOrStatus + "|"
                + decimalStr(ev.normalizedDecimal()) + "|"
                + Objects.toString(ev.gradeCode(), "").trim().toUpperCase(Locale.ROOT) + "|"
                + decimalStr(ev.earnedCredits());
    }

    private static String decimalStr(DecimalText d) {
        return d == null ? "" : d.text();
    }

    private static String computePreviewDigest(
            long jobId, String fileDigest, String mappingDigest, long candId, String partKey,
            int candRev, int corrRev, String policyVerId, List<ReimportReconcileItem> items) {
        StringBuilder sb = new StringBuilder();
        sb.append(jobId).append('|').append(fileDigest).append('|').append(mappingDigest).append('|')
                .append(candId).append('|').append(partKey).append('|').append(candRev).append('|')
                .append(corrRev).append('|').append(policyVerId);
        List<ReimportReconcileItem> sorted = items.stream()
                .sorted(java.util.Comparator.comparing(ReimportReconcileItem::canonicalKey))
                .toList();
        for (ReimportReconcileItem it : sorted) {
            sb.append('|').append(it.canonicalKey()).append(':')
                    .append(it.disposition()).append(':')
                    .append(Objects.toString(it.incomingValue(), ""));
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
