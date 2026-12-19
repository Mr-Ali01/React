package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Component;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.ExceptionalStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Grade;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.GradeAlias;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateRevisionView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ReceiptOutcome;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningKind;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.AllocatedSubjectDetail;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.EnrollmentRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ExamContextRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.PublicationReleaseRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ReceiptRow;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Module 8.2: Deterministic Academic & Result Policy Validation Engine.
 * Evaluates confirmed staged partitions against historical enrollment, placement,
 * Subject allocations, directional equivalences, assessment components, decimal bounds,
 * grade scales/aliases, credit rules, exceptional statuses, and mode-specific requirements.
 * Never mutates V21 evidence or executes authoritative Phase 09 calculations.
 */
@Service
public class ResultPolicyValidationEngine {

    public record ValidationFinding(
            String observationRef,
            String issueCode,
            ValidationIssueSeverity severity,
            WarningKind warningKind,
            String warningFingerprint,
            String affectedScope,
            String message) {}

    public record ValidationRunResult(
            ValidationRunView run,
            List<ValidationIssueView> issues) {}

    private final ResultStagingRepository stagingRepository;
    private final ResultPolicyRepository policyRepository;
    private final ResultValidationRepository validationRepository;
    private final ResultCompletenessAndConflictValidator completenessAndConflictValidator;
    private final ResultEffectiveObservationService effectiveObservationService;
    private final Clock clock;

    @Autowired
    public ResultPolicyValidationEngine(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultCompletenessAndConflictValidator completenessAndConflictValidator,
            ResultEffectiveObservationService effectiveObservationService) {
        this(stagingRepository, policyRepository, validationRepository,
                completenessAndConflictValidator, effectiveObservationService, Clock.systemUTC());
    }

    ResultPolicyValidationEngine(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            Clock clock) {
        this(stagingRepository, policyRepository, validationRepository,
                new ResultCompletenessAndConflictValidator(stagingRepository, validationRepository,
                        new ResultEffectiveObservationService(stagingRepository, validationRepository)),
                new ResultEffectiveObservationService(stagingRepository, validationRepository), clock);
    }

    ResultPolicyValidationEngine(
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            ResultValidationRepository validationRepository,
            ResultCompletenessAndConflictValidator completenessAndConflictValidator,
            ResultEffectiveObservationService effectiveObservationService,
            Clock clock) {
        this.stagingRepository = stagingRepository;
        this.policyRepository = policyRepository;
        this.validationRepository = validationRepository;
        this.completenessAndConflictValidator = completenessAndConflictValidator;
        this.effectiveObservationService = effectiveObservationService;
        this.clock = clock;
    }

    @Transactional
    public ValidationRunResult validateConfirmedPartition(
            long collegeId,
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int correctionRevision,
            long requestGeneration,
            Long outboxId,
            String dependencyDigest) {

        CandidateRow candidate = stagingRepository.findCandidate(collegeId, candidateId);
        if (candidate == null) {
            throw new AppException("RESULT_CANDIDATE_NOT_FOUND", "Result candidate not found.", HttpStatus.NOT_FOUND);
        }

        List<ReceiptRow> receipts = stagingRepository.findReceiptsByCandidate(collegeId, candidateId);
        boolean partitionConfirmed = receipts.stream().anyMatch(r ->
                r.outcome() == ReceiptOutcome.CONFIRMED
                        && r.revisionNumber() == candidateRevision
                        && Objects.equals(r.partitionKey(), partitionKey));
        if (!partitionConfirmed) {
            throw new AppException("RESULT_VALIDATION_INELIGIBLE",
                    "Only confirmed staged partitions are eligible for detailed Phase 08 validation.",
                    HttpStatus.CONFLICT);
        }

        CandidateRevisionView revision = stagingRepository.findRevision(collegeId, candidateId, candidateRevision);
        if (revision == null || !revision.frozen()) {
            throw new AppException("RESULT_VALIDATION_INELIGIBLE",
                    "Confirmed frozen candidate revision not found.", HttpStatus.CONFLICT);
        }

        if (candidate.policyVersionId() == null) {
            throw new AppException("RESULT_POLICY_NOT_APPLICABLE",
                    "Confirmed partition lacks pinned historical policy version.", HttpStatus.CONFLICT);
        }

        ResultPolicyDtos.Version policyVersion = policyRepository.version(collegeId, candidate.policyVersionId());
        Configuration policyConfig = policyRepository.configuration(collegeId, candidate.policyVersionId());
        if (policyVersion == null || policyConfig == null) {
            throw new AppException("RESULT_POLICY_NOT_FOUND",
                    "Pinned policy version not found for tenant.", HttpStatus.NOT_FOUND);
        }

        List<ObservationView> partitionObs = effectiveObservationService.resolveEffectiveAsStagingViews(
                collegeId, candidateId, revision.id(), partitionKey);

        List<ValidationFinding> findings = new ArrayList<>();
        ResolvedContext ctx = validateHistoricalContext(collegeId, candidate, policyConfig, findings);
        List<AllocatedSubjectDetail> allocatedSubjects = (candidate.enrollmentId() != null && candidate.semesterId() != null)
                ? stagingRepository.findAllocatedSubjectsWithDetails(collegeId, candidate.enrollmentId(), candidate.semesterId())
                : List.of();

        Map<Long, Long> resolvedTargetSubjectByObsId = new HashMap<>();
        evaluateObservations(
                collegeId, candidate, partitionKey, policyVersion.id(), policyConfig, ctx,
                allocatedSubjects, partitionObs, resolvedTargetSubjectByObsId, findings);

        completenessAndConflictValidator.validate(
                collegeId, candidate, partitionKey, policyVersion.id(), policyConfig,
                ctx.examDate(), ctx.release(), allocatedSubjects, resolvedTargetSubjectByObsId,
                partitionObs, findings);

        int blockingCount = 0;
        int ackWarnCount = 0;
        int advWarnCount = 0;
        int infoCount = 0;
        for (ValidationFinding f : findings) {
            switch (f.severity()) {
                case BLOCKING -> blockingCount++;
                case WARNING -> {
                    if (f.warningKind() == WarningKind.ACK_REQUIRED) ackWarnCount++;
                    else advWarnCount++;
                }
                case INFORMATION -> infoCount++;
            }
        }

        String validationDigest = computeValidationDigest(
                collegeId, candidateId, partitionKey, candidateRevision, correctionRevision, policyVersion.id(), findings);
        Instant now = clock.instant();
        long runId = validationRepository.insertValidationRun(
                collegeId, candidateId, partitionKey, candidateRevision, correctionRevision,
                requestGeneration, outboxId, policyVersion.id(), dependencyDigest, validationDigest,
                ValidationRunStatus.COMPLETED, blockingCount, ackWarnCount, advWarnCount, infoCount, now);

        for (ValidationFinding f : findings) {
            validationRepository.insertValidationIssue(
                    collegeId, runId, candidateId, partitionKey, f.observationRef(),
                    f.issueCode(), f.severity(), f.warningKind(), f.warningFingerprint(),
                    f.affectedScope(), f.message(), now);
        }

        ValidationRunView run = validationRepository.findValidationRun(collegeId, runId).orElseThrow();
        List<ValidationIssueView> savedIssues = validationRepository.listIssuesForRun(collegeId, runId);
        return new ValidationRunResult(run, savedIssues);
    }

    private record ResolvedContext(LocalDate examDate, PublicationReleaseRow release) {}

    private ResolvedContext validateHistoricalContext(
            long collegeId, CandidateRow candidate, Configuration policyConfig, List<ValidationFinding> findings) {

        if (candidate.authorityId() != null && policyConfig.authorityId() != null
                && !Objects.equals(candidate.authorityId(), policyConfig.authorityId())) {
            findings.add(blocking(null, "VAL_POLICY_BINDING_INCOMPATIBLE", "CONTEXT:POLICY",
                    "Pinned policy authority does not match staged candidate authority."));
        }
        if (candidate.regulationId() != null && policyConfig.regulationId() != null
                && !Objects.equals(candidate.regulationId(), policyConfig.regulationId())) {
            findings.add(blocking(null, "VAL_POLICY_BINDING_INCOMPATIBLE", "CONTEXT:POLICY",
                    "Pinned policy regulation does not match staged candidate regulation."));
        }

        if (candidate.enrollmentId() == null || candidate.studentId() == null) {
            findings.add(blocking(null, "VAL_ENROLLMENT_UNRESOLVED", "CONTEXT:ENROLLMENT",
                    "Student identity or enrollment is unresolved."));
            return new ResolvedContext(null, null);
        }
        EnrollmentRow enrollment = stagingRepository.findEnrollment(collegeId, candidate.enrollmentId());
        if (enrollment == null || enrollment.studentId() != candidate.studentId()) {
            findings.add(blocking(null, "VAL_ENROLLMENT_MISMATCH", "CONTEXT:ENROLLMENT",
                    "Enrollment does not belong to the staged student or tenant."));
            return new ResolvedContext(null, null);
        }
        if ("DRAFT".equalsIgnoreCase(enrollment.lifecycleStatus())
                || "CANCELLED".equalsIgnoreCase(enrollment.lifecycleStatus())) {
            findings.add(blocking(null, "VAL_ENROLLMENT_INACTIVE", "CONTEXT:ENROLLMENT",
                    "Enrollment status " + enrollment.lifecycleStatus() + " is ineligible for result validation."));
        }

        if (candidate.semesterId() == null
                || !stagingRepository.hasHistoricalPlacement(collegeId, candidate.enrollmentId(), candidate.semesterId())) {
            findings.add(blocking(null, "VAL_HISTORICAL_PLACEMENT_MISSING", "CONTEXT:PLACEMENT",
                    "Historical semester placement evidence is missing (e.g., unverified Senior Entry)."));
        }

        LocalDate examDate = null;
        PublicationReleaseRow release = null;
        if (candidate.examContextId() == null) {
            findings.add(blocking(null, "VAL_EXAM_CONTEXT_MISSING", "CONTEXT:EXAM",
                    "Historical examination context is missing."));
        } else {
            ExamContextRow exam = stagingRepository.findExamContext(collegeId, candidate.examContextId());
            if (exam == null) {
                findings.add(blocking(null, "VAL_EXAM_CONTEXT_INVALID", "CONTEXT:EXAM",
                        "Examination context does not exist in tenant."));
            } else {
                examDate = exam.examDate();
                if (exam.batchId() != enrollment.batchId()
                        || exam.curriculumId() != enrollment.curriculumId()
                        || !Objects.equals(exam.semesterId(), candidate.semesterId())
                        || (candidate.authorityScopeId() != null && exam.authorityScopeId() != candidate.authorityScopeId())) {
                    findings.add(blocking(null, "VAL_EXAM_CONTEXT_INCOMPATIBLE", "CONTEXT:EXAM",
                            "Examination context batch, curriculum, semester, or authority scope is incompatible with enrollment."));
                }
                release = candidate.publicationReleaseId() == null
                        ? null
                        : stagingRepository.findPublicationRelease(collegeId, exam.id(), candidate.publicationReleaseId());
                if (release == null) {
                    findings.add(blocking(null, "VAL_PUBLICATION_RELEASE_INVALID", "CONTEXT:RELEASE",
                            "Publication release is missing or does not belong to the examination context."));
                }
            }
        }
        return new ResolvedContext(examDate, release);
    }

    private void evaluateObservations(
            long collegeId,
            CandidateRow candidate,
            String partitionKey,
            long policyVersionId,
            Configuration policy,
            ResolvedContext ctx,
            List<AllocatedSubjectDetail> allocatedSubjects,
            List<ObservationView> observations,
            Map<Long, Long> resolvedTargetSubjectByObsId,
            List<ValidationFinding> findings) {

        Map<Long, AllocatedSubjectDetail> allocatedById = allocatedSubjects.stream()
                .collect(Collectors.toMap(AllocatedSubjectDetail::curriculumSubjectId, a -> a, (a, b) -> a));
        Map<String, Component> componentByCode = new HashMap<>();
        for (Component c : policy.components()) {
            componentByCode.put(c.code().toUpperCase(Locale.ROOT), c);
        }
        Map<String, Grade> gradeByCode = new HashMap<>();
        for (Grade g : policy.gradeBands()) {
            gradeByCode.put(g.code().toUpperCase(Locale.ROOT), g);
        }
        Map<String, String> aliasToGrade = new HashMap<>();
        for (GradeAlias ga : policy.gradeAliases()) {
            aliasToGrade.put(ga.code().toUpperCase(Locale.ROOT), ga.gradeCode().toUpperCase(Locale.ROOT));
        }
        Map<String, ExceptionalStatus> statusByCode = new HashMap<>();
        for (ExceptionalStatus es : policy.exceptionalStatuses()) {
            statusByCode.put(es.code().toUpperCase(Locale.ROOT), es);
        }

        Set<Long> subjectsWithComponentObs = new HashSet<>();
        Set<Long> subjectsWithAnyObs = new HashSet<>();

        for (ObservationView obs : observations) {
            String obsRef = String.valueOf(obs.id());
            if (obs.scope() == ObservationScope.SUBJECT || obs.scope() == ObservationScope.COMPONENT) {
                AllocatedSubjectDetail alloc = obs.curriculumSubjectId() == null
                        ? null
                        : allocatedById.get(obs.curriculumSubjectId());
                if (alloc == null && obs.curriculumSubjectId() != null && candidate.authorityScopeId() != null) {
                    List<Long> eqTargets = validationRepository.findEquivalentTargetIds(
                            collegeId, candidate.authorityScopeId(), obs.curriculumSubjectId(), ctx.examDate());
                    List<AllocatedSubjectDetail> matched = new ArrayList<>();
                    for (Long tid : eqTargets) {
                        if (allocatedById.containsKey(tid)) {
                            matched.add(allocatedById.get(tid));
                        }
                    }
                    if (matched.size() > 1) {
                        findings.add(blocking(obsRef, "VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE",
                                "SUBJECT:" + (obs.subjectCode() != null ? obs.subjectCode() : obs.curriculumSubjectId()),
                                "Multiple active directional subject equivalences match allocated subjects."));
                        continue;
                    }
                    if (matched.size() == 1) {
                        alloc = matched.getFirst();
                    }
                }
                if (alloc == null) {
                    findings.add(blocking(obsRef, "VAL_UNALLOCATED_SUBJECT",
                            "SUBJECT:" + (obs.subjectCode() != null ? obs.subjectCode() : obs.curriculumSubjectId()),
                            "Subject is not in the student's historical allocation or selected electives."));
                    continue;
                }
                resolvedTargetSubjectByObsId.put(obs.id(), alloc.curriculumSubjectId());
                subjectsWithAnyObs.add(alloc.curriculumSubjectId());
                if (obs.scope() == ObservationScope.COMPONENT) {
                    subjectsWithComponentObs.add(alloc.curriculumSubjectId());
                }
                validateSingleObservationValues(
                        collegeId, candidate.id(), partitionKey, policyVersionId,
                        policy, alloc, obs, obsRef, componentByCode, gradeByCode, aliasToGrade, statusByCode, findings);
            } else {
                // AGGREGATE observation
                validateSingleObservationValues(
                        collegeId, candidate.id(), partitionKey, policyVersionId,
                        policy, null, obs, obsRef, componentByCode, gradeByCode, aliasToGrade, statusByCode, findings);
            }
        }

        // Mode-specific required-component check (BD-08-07, OBS-83-01)
        // Never blanket-skip PARTIAL/AMENDED; respect declared subject/component coverage
        Mode mode = policy.mode() != null ? policy.mode() : Mode.IMPORT_OFFICIAL;
        String coverageKind = ctx.release() != null ? ctx.release().coverageKind() : null;
        String declaredCoverage = ctx.release() != null ? ctx.release().declaredCoverage() : null;
        boolean isPartialOrAmended = "PARTIAL".equalsIgnoreCase(coverageKind)
                || (ctx.release() != null && validationRepository.findSupersedesReleaseId(collegeId, ctx.release().id()) != null);
        Set<String> declaredCompCodes = isPartialOrAmended
                ? ResultCompletenessAndConflictValidator.extractDeclaredComponentCodes(declaredCoverage, policy.components())
                : Set.of();

        if (mode == Mode.CALCULATE_FROM_DATA || mode == Mode.IMPORT_AND_VERIFY) {
            List<Component> requiredComps = policy.components().stream().filter(Component::required).toList();
            if (!requiredComps.isEmpty()) {
                for (Long subjId : subjectsWithAnyObs) {
                    AllocatedSubjectDetail alloc = allocatedById.get(subjId);
                    if (alloc == null || "NON_CREDIT".equalsIgnoreCase(alloc.requirementType())) continue;
                    Set<String> presentComps = observations.stream()
                            .filter(o -> Objects.equals(resolvedTargetSubjectByObsId.getOrDefault(o.id(), o.curriculumSubjectId()), subjId)
                                    && o.scope() == ObservationScope.COMPONENT
                                    && o.componentCode() != null)
                            .map(o -> o.componentCode().toUpperCase(Locale.ROOT))
                            .collect(Collectors.toSet());
                    for (Component rc : requiredComps) {
                        String rcCode = rc.code().toUpperCase(Locale.ROOT);
                        if (isPartialOrAmended && !declaredCompCodes.isEmpty() && !declaredCompCodes.contains(rcCode)) {
                            continue;
                        }
                        if (!presentComps.contains(rcCode)) {
                            findings.add(blocking(null, "VAL_MISSING_REQUIRED_COMPONENT",
                                    "SUBJECT:" + alloc.subjectCode() + ":" + rc.code(),
                                    "Mode " + mode + " requires component " + rc.code() + " for subject " + alloc.subjectCode() + "."));
                        }
                    }
                }
            }
        }
    }

    private void validateSingleObservationValues(
            long collegeId,
            long candidateId,
            String partitionKey,
            long policyVersionId,
            Configuration policy,
            AllocatedSubjectDetail alloc,
            ObservationView obs,
            String obsRef,
            Map<String, Component> componentByCode,
            Map<String, Grade> gradeByCode,
            Map<String, String> aliasToGrade,
            Map<String, ExceptionalStatus> statusByCode,
            List<ValidationFinding> findings) {

        String scopeLabel = obs.academicScopeKey() != null ? obs.academicScopeKey() : obs.scope().name();
        Component compDef = null;
        if (obs.scope() == ObservationScope.COMPONENT) {
            String code = obs.componentCode() == null ? "" : obs.componentCode().toUpperCase(Locale.ROOT);
            compDef = componentByCode.get(code);
            if (compDef == null && !componentByCode.isEmpty()) {
                findings.add(blocking(obsRef, "VAL_UNKNOWN_COMPONENT", scopeLabel,
                        "Component code '" + obs.componentCode() + "' is not defined in pinned policy."));
            } else if (compDef != null && compDef.unitType() != null && alloc != null
                    && !compDef.unitType().name().equalsIgnoreCase(alloc.unitType())) {
                findings.add(blocking(obsRef, "VAL_COMPONENT_UNIT_MISMATCH", scopeLabel,
                        "Component unit type " + compDef.unitType() + " does not match subject unit type " + alloc.unitType() + "."));
            }
        }

        // Preserve ZERO, BLANK, ABSENT, WITHHELD, NOT_APPLICABLE without silent coercion (BD-08-08)
        ValueDisposition disp = obs.valueDisposition();
        if (disp == ValueDisposition.UNKNOWN_TOKEN) {
            findings.add(blocking(obsRef, "VAL_UNKNOWN_TOKEN", scopeLabel,
                    "Unsupported observation token '" + obs.rawToken() + "'."));
            return;
        }
        if (disp == ValueDisposition.ABSENT || disp == ValueDisposition.WITHHELD || disp == ValueDisposition.NOT_APPLICABLE) {
            String token = obs.rawToken() == null ? disp.name() : obs.rawToken().trim().toUpperCase(Locale.ROOT);
            if (!statusByCode.isEmpty() && !statusByCode.containsKey(token)) {
                findings.add(blocking(obsRef, "VAL_UNSUPPORTED_EXCEPTIONAL_STATUS", scopeLabel,
                        "Exceptional status '" + token + "' is not configured in the pinned policy."));
            }
            return;
        }

        // Numeric / Zero precision & bounds (BD-08-06, OBS-82-02)
        BigDecimal numericVal = null;
        if (obs.normalizedDecimal() != null) {
            numericVal = new BigDecimal(obs.normalizedDecimal().text());
            if (numericVal.scale() > 10 || (numericVal.precision() - numericVal.scale()) > 14) {
                findings.add(blocking(obsRef, "VAL_UNSUPPORTED_PRECISION", scopeLabel,
                        "Decimal value exceeds DECIMAL(24,10) precision limit."));
            }
            if (numericVal.compareTo(BigDecimal.ZERO) < 0) {
                findings.add(blocking(obsRef, "VAL_NEGATIVE_VALUE", scopeLabel,
                        "Negative numeric value " + numericVal.toPlainString() + " is invalid."));
            }
            BigDecimal authMax = null;
            if (compDef != null && compDef.maximum() != null) {
                authMax = new BigDecimal(compDef.maximum().text());
            } else if (alloc != null && alloc.maxMarks() != null) {
                authMax = alloc.maxMarks();
            } else if (obs.metricCode() == ResultPolicyDtos.MetricCode.PERCENTAGE) {
                authMax = new BigDecimal("100");
            }
            if (obs.normalizedMaxDecimal() != null && authMax != null) {
                BigDecimal importedMax = new BigDecimal(obs.normalizedMaxDecimal().text());
                if (importedMax.compareTo(authMax) != 0) {
                    findings.add(blocking(obsRef, "VAL_INCONSISTENT_MAX_MARKS", scopeLabel,
                            "Imported maximum " + importedMax.toPlainString() + " does not match authoritative maximum " + authMax.toPlainString() + "."));
                }
            }
            if (authMax != null && numericVal.compareTo(authMax) > 0) {
                findings.add(blocking(obsRef, "VAL_MARKS_EXCEED_MAX", scopeLabel,
                        "Value " + numericVal.toPlainString() + " exceeds authoritative maximum " + authMax.toPlainString() + "."));
            }
            if (policy.pointMin() != null && policy.pointMax() != null
                    && obs.metricCode() == ResultPolicyDtos.MetricCode.GRADE_POINTS) {
                BigDecimal pMin = new BigDecimal(policy.pointMin().text());
                BigDecimal pMax = new BigDecimal(policy.pointMax().text());
                if (numericVal.compareTo(pMin) < 0 || numericVal.compareTo(pMax) > 0) {
                    findings.add(blocking(obsRef, "VAL_GRADE_POINT_OUT_OF_RANGE", scopeLabel,
                            "Grade point " + numericVal.toPlainString() + " outside [" + pMin + ", " + pMax + "]."));
                }
            }
        }

        // Grade code / alias & grade-point consistency check (OBS-82-03)
        if ((disp == ValueDisposition.GRADE_ONLY || disp == ValueDisposition.NUMERIC || disp == ValueDisposition.ZERO)
                && obs.normalizedText() != null && !obs.normalizedText().isBlank() && !gradeByCode.isEmpty()) {
            String rawGrade = obs.normalizedText().trim().toUpperCase(Locale.ROOT);
            String resolvedGrade = aliasToGrade.getOrDefault(rawGrade, rawGrade);
            Grade gradeBand = gradeByCode.get(resolvedGrade);
            if (gradeBand == null) {
                findings.add(blocking(obsRef, "VAL_UNKNOWN_GRADE", scopeLabel,
                        "Grade code '" + obs.normalizedText() + "' is not defined in policy grade bands or aliases."));
            } else if (numericVal != null && obs.metricCode() == ResultPolicyDtos.MetricCode.GRADE_POINTS
                    && gradeBand.points() != null && numericVal.compareTo(new BigDecimal(gradeBand.points().text())) != 0) {
                findings.add(blocking(obsRef, "VAL_GRADE_POINT_MISMATCH", scopeLabel,
                        "Grade point " + numericVal.toPlainString() + " does not match grade '" + gradeBand.code() + "' points (" + gradeBand.points().text() + ")."));
            }
        }

        // Credit consistency check
        validateCredits(collegeId, candidateId, partitionKey, policyVersionId, policy, alloc, obs, obsRef, scopeLabel, findings);

        // Policy rounding advisory/ack warning if input decimal exceeds output rounding scale
        if (obs.normalizedDecimal() != null && policy.outputRounding() != null && policy.outputRounding().scale() != null) {
            BigDecimal val = new BigDecimal(obs.normalizedDecimal().text()).stripTrailingZeros();
            if (val.scale() > policy.outputRounding().scale()) {
                findings.add(warning(collegeId, candidateId, partitionKey, policyVersionId, obsRef,
                        "VAL_PRECISION_EXCEEDS_OUTPUT_SCALE", WarningKind.ADVISORY, scopeLabel,
                        "Input decimal scale exceeds configured output rounding scale " + policy.outputRounding().scale() + "."));
            }
        }
    }

    private void validateCredits(
            long collegeId,
            long candidateId,
            String partitionKey,
            long policyVersionId,
            Configuration policy,
            AllocatedSubjectDetail alloc,
            ObservationView obs,
            String obsRef,
            String scopeLabel,
            List<ValidationFinding> findings) {

        BigDecimal assigned = obs.assignedCredits() != null ? new BigDecimal(obs.assignedCredits().text()) : null;
        BigDecimal earned = obs.earnedCredits() != null ? new BigDecimal(obs.earnedCredits().text()) : null;
        BigDecimal eligible = obs.eligibleCredits() != null ? new BigDecimal(obs.eligibleCredits().text()) : null;

        if ((assigned != null && assigned.compareTo(BigDecimal.ZERO) < 0)
                || (earned != null && earned.compareTo(BigDecimal.ZERO) < 0)
                || (eligible != null && eligible.compareTo(BigDecimal.ZERO) < 0)) {
            findings.add(blocking(obsRef, "VAL_CREDIT_NEGATIVE", scopeLabel, "Negative credit value is not allowed."));
        }
        if (assigned != null && earned != null && earned.compareTo(assigned) > 0) {
            findings.add(blocking(obsRef, "VAL_CREDIT_EARNED_EXCEEDS_ASSIGNED", scopeLabel,
                    "Earned credits " + earned + " exceed assigned credits " + assigned + "."));
        }
        if (assigned != null && eligible != null && eligible.compareTo(assigned) > 0) {
            findings.add(blocking(obsRef, "VAL_CREDIT_ELIGIBLE_EXCEEDS_ASSIGNED", scopeLabel,
                    "Eligible credits " + eligible + " exceed assigned credits " + assigned + "."));
        }
        if (policy.creditRule() == ResultPolicyDtos.CreditRule.NO_CREDIT
                && earned != null && earned.compareTo(BigDecimal.ZERO) > 0) {
            findings.add(blocking(obsRef, "VAL_CREDIT_RULE_VIOLATION", scopeLabel,
                    "Policy credit rule NO_CREDIT does not allow positive earned credits (" + earned + ")."));
        }
        if (alloc != null && "NON_CREDIT".equalsIgnoreCase(alloc.requirementType())
                && earned != null && earned.compareTo(BigDecimal.ZERO) > 0) {
            findings.add(warning(collegeId, candidateId, partitionKey, policyVersionId, obsRef,
                    "VAL_NON_CREDIT_EARNED_POSITIVE", WarningKind.ACK_REQUIRED, scopeLabel,
                    "Non-credit unit reports positive earned credits (" + earned + ")."));
        }
    }

    private static ValidationFinding blocking(String obsRef, String code, String scope, String msg) {
        return new ValidationFinding(obsRef, code, ValidationIssueSeverity.BLOCKING, null, null, scope, msg);
    }

    private static ValidationFinding warning(
            long collegeId, long candidateId, String partitionKey, long policyVersionId,
            String obsRef, String code, WarningKind kind, String scope, String msg) {
        String fp = sha256(collegeId + "|" + candidateId + "|" + partitionKey + "|" + code + "|" + scope + "|" + policyVersionId);
        return new ValidationFinding(obsRef, code, ValidationIssueSeverity.WARNING, kind, fp, scope, msg);
    }

    private static String computeValidationDigest(
            long collegeId, long candidateId, String partitionKey,
            int candidateRev, int correctionRev, long policyVersionId, List<ValidationFinding> findings) {
        String body = findings.stream()
                .map(f -> f.issueCode() + ":" + f.severity() + ":" + f.affectedScope() + ":" + Objects.toString(f.warningFingerprint(), ""))
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.joining(";"));
        return sha256(collegeId + "|" + candidateId + "|" + partitionKey + "|" + candidateRev + "|"
                + correctionRev + "|" + policyVersionId + "|" + body);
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
