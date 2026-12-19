package com.acadlytic.modules.results.service;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Component;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.CreditRule;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Metric;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateRevisionView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningKind;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.AllocatedSubjectDetail;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.PublicationReleaseRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.SourceRecord;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository.PeerCandidateEvidence;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine.ValidationFinding;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Module 8.3: Academic & Publication Completeness, Policy-Derived 3-Mode Input Completeness,
 * and Canonical Duplicate & Conflict Validator.
 * Integrates with Module 8.2 without mutating V21 evidence or executing Phase 09 calculations.
 */
@org.springframework.stereotype.Component
public class ResultCompletenessAndConflictValidator {

    private final ResultStagingRepository stagingRepository;
    private final ResultValidationRepository validationRepository;
    private final ResultEffectiveObservationService effectiveObservationService;

    @org.springframework.beans.factory.annotation.Autowired
    public ResultCompletenessAndConflictValidator(
            ResultStagingRepository stagingRepository,
            ResultValidationRepository validationRepository,
            ResultEffectiveObservationService effectiveObservationService) {
        this.stagingRepository = stagingRepository;
        this.validationRepository = validationRepository;
        this.effectiveObservationService = effectiveObservationService;
    }

    public void validate(
            long collegeId,
            CandidateRow candidate,
            String partitionKey,
            long policyVersionId,
            Configuration policy,
            LocalDate examDate,
            PublicationReleaseRow release,
            List<AllocatedSubjectDetail> allocatedSubjects,
            Map<Long, Long> resolvedTargetSubjectByObsId,
            List<ObservationView> partitionObs,
            List<ValidationFinding> findings) {

        boolean isAmendedRelease = release != null
                && validationRepository.findSupersedesReleaseId(collegeId, release.id()) != null;

        validateCompleteness(
                collegeId, candidate, partitionKey, policyVersionId, policy,
                release, isAmendedRelease, allocatedSubjects, resolvedTargetSubjectByObsId, partitionObs, findings);

        validateDuplicatesAndConflicts(
                collegeId, candidate, partitionKey, policyVersionId, examDate, isAmendedRelease,
                resolvedTargetSubjectByObsId, partitionObs, findings);
    }

    private void validateCompleteness(
            long collegeId,
            CandidateRow candidate,
            String partitionKey,
            long policyVersionId,
            Configuration policy,
            PublicationReleaseRow release,
            boolean isAmendedRelease,
            List<AllocatedSubjectDetail> allocatedSubjects,
            Map<Long, Long> resolvedTargetSubjectByObsId,
            List<ObservationView> partitionObs,
            List<ValidationFinding> findings) {

        String coverageKind = release != null && release.coverageKind() != null
                ? release.coverageKind().trim().toUpperCase(Locale.ROOT)
                : "FULL";
        String declaredRaw = release != null ? release.declaredCoverage() : null;
        Set<String> declaredSubjects = extractDeclaredSubjectCodes(declaredRaw, allocatedSubjects);
        Set<String> declaredComps = extractDeclaredComponentCodes(declaredRaw, policy.components());

        if ("PARTIAL".equals(coverageKind) && declaredSubjects.isEmpty() && declaredComps.isEmpty()) {
            findings.add(blocking(null, "COMP_AMBIGUOUS_PUBLICATION_COVERAGE", "CONTEXT:RELEASE",
                    "PARTIAL publication release declared_coverage cannot be resolved to any allocated subject or component."));
        }

        // Missing value check (BLANK / MISSING_COLUMN / UNMAPPED_FIELD / MISSING_SUBJECT)
        // preserving ZERO, ABSENT, WITHHELD, NOT_APPLICABLE as valid explicit dispositions (BD-08-08)
        for (ObservationView obs : partitionObs) {
            ValueDisposition disp = obs.valueDisposition();
            if (disp == ValueDisposition.BLANK
                    || disp == ValueDisposition.MISSING_COLUMN
                    || disp == ValueDisposition.UNMAPPED_FIELD
                    || disp == ValueDisposition.MISSING_SUBJECT) {
                String scopeLabel = obs.academicScopeKey() != null ? obs.academicScopeKey() : obs.scope().name();
                findings.add(blocking(String.valueOf(obs.id()), "COMP_MISSING_OBSERVATION_VALUE", scopeLabel,
                        "Observation has missing value disposition (" + disp + ")."));
            }
        }

        Map<Long, AllocatedSubjectDetail> allocatedById = allocatedSubjects.stream()
                .collect(Collectors.toMap(AllocatedSubjectDetail::curriculumSubjectId, a -> a, (a, b) -> a));

        Map<Long, List<ObservationView>> obsByTargetSubj = new HashMap<>();
        for (ObservationView obs : partitionObs) {
            Long targetId = resolvedTargetSubjectByObsId.getOrDefault(obs.id(), obs.curriculumSubjectId());
            if (targetId != null) {
                obsByTargetSubj.computeIfAbsent(targetId, k -> new ArrayList<>()).add(obs);
                if (isAmendedRelease && !declaredSubjects.isEmpty()) {
                    AllocatedSubjectDetail alloc = allocatedById.get(targetId);
                    if (alloc != null && alloc.subjectCode() != null
                            && !declaredSubjects.contains(alloc.subjectCode().toUpperCase(Locale.ROOT))) {
                        findings.add(blocking(String.valueOf(obs.id()), "COMP_OUTSIDE_DECLARED_COVERAGE",
                                "SUBJECT:" + alloc.subjectCode(),
                                "Observation for " + alloc.subjectCode() + " is outside declared amendment coverage."));
                    }
                }
            }
        }

        // Academic & publication completeness (BD-08-09, OBS-83-01 / DV-08-05)
        if ("FULL".equals(coverageKind) && !isAmendedRelease) {
            for (AllocatedSubjectDetail alloc : allocatedSubjects) {
                List<ObservationView> subObs = obsByTargetSubj.getOrDefault(alloc.curriculumSubjectId(), List.of());
                if (subObs.isEmpty()) {
                    if ("NON_CREDIT".equalsIgnoreCase(alloc.requirementType())) {
                        findings.add(warning(collegeId, candidate.id(), partitionKey, policyVersionId, null,
                                "COMP_MISSING_NON_CREDIT_SUBJECT", WarningKind.ACK_REQUIRED,
                                "SUBJECT:" + alloc.subjectCode(),
                                "Allocated non-credit subject " + alloc.subjectCode() + " has no observation in FULL release."));
                    } else {
                        findings.add(blocking(null, "COMP_MISSING_ALLOCATED_SUBJECT",
                                "SUBJECT:" + alloc.subjectCode(),
                                "Allocated subject " + alloc.subjectCode() + " is missing from FULL publication release."));
                    }
                }
            }
        } else if (("PARTIAL".equals(coverageKind) || isAmendedRelease) && !declaredSubjects.isEmpty()) {
            for (AllocatedSubjectDetail alloc : allocatedSubjects) {
                if (declaredSubjects.contains(alloc.subjectCode().toUpperCase(Locale.ROOT))) {
                    List<ObservationView> subObs = obsByTargetSubj.getOrDefault(alloc.curriculumSubjectId(), List.of());
                    if (subObs.isEmpty() && !"NON_CREDIT".equalsIgnoreCase(alloc.requirementType())) {
                        findings.add(blocking(null, "COMP_MISSING_COVERED_SUBJECT",
                                "SUBJECT:" + alloc.subjectCode(),
                                "Declared covered subject " + alloc.subjectCode() + " is missing from release."));
                    }
                }
            }
        }

        // Policy-derived 3-mode input completeness (BD-08-07, OBS-83-02 / DV-08-06)
        Mode mode = policy.mode() != null ? policy.mode() : Mode.IMPORT_OFFICIAL;
        Set<MetricCode> officialRequiredMetrics = policy.metrics().stream()
                .filter(Metric::officialReported)
                .map(Metric::code)
                .collect(Collectors.toSet());
        boolean requireNumericCalculationInputs = mode == Mode.CALCULATE_FROM_DATA || mode == Mode.IMPORT_AND_VERIFY;

        for (Map.Entry<Long, List<ObservationView>> entry : obsByTargetSubj.entrySet()) {
            List<ObservationView> subObs = entry.getValue();
            if (subObs.isEmpty()) continue;

            boolean allExempt = subObs.stream().allMatch(o ->
                    o.valueDisposition() == ValueDisposition.ABSENT
                            || o.valueDisposition() == ValueDisposition.WITHHELD
                            || o.valueDisposition() == ValueDisposition.NOT_APPLICABLE);
            if (allExempt) continue;

            AllocatedSubjectDetail alloc = allocatedById.get(entry.getKey());
            String subjLabel = subObs.getFirst().subjectCode() != null
                    ? "SUBJECT:" + subObs.getFirst().subjectCode()
                    : "SUBJECT:" + entry.getKey();

            boolean hasNumericMarks = subObs.stream().anyMatch(o ->
                    (o.valueDisposition() == ValueDisposition.NUMERIC || o.valueDisposition() == ValueDisposition.ZERO)
                            && o.normalizedDecimal() != null
                            && (o.metricCode() == null || o.metricCode() == MetricCode.MARKS));
            boolean hasPercentage = subObs.stream().anyMatch(o ->
                    (o.valueDisposition() == ValueDisposition.NUMERIC || o.valueDisposition() == ValueDisposition.ZERO)
                            && o.normalizedDecimal() != null && o.metricCode() == MetricCode.PERCENTAGE);
            boolean hasGradePoints = subObs.stream().anyMatch(o ->
                    (o.valueDisposition() == ValueDisposition.NUMERIC || o.valueDisposition() == ValueDisposition.ZERO)
                            && o.normalizedDecimal() != null && o.metricCode() == MetricCode.GRADE_POINTS);
            boolean hasOfficialGrade = subObs.stream().anyMatch(o ->
                    o.normalizedText() != null && !o.normalizedText().isBlank());
            boolean hasEarnedCredits = subObs.stream().anyMatch(o ->
                    o.earnedCredits() != null
                            || (o.metricCode() == MetricCode.EARNED_CREDITS && o.normalizedDecimal() != null));
            boolean hasAnyOfficialOutcome = hasNumericMarks || hasPercentage || hasGradePoints || hasOfficialGrade
                    || subObs.stream().anyMatch(o -> o.valueDisposition() == ValueDisposition.EXPLICIT_OUTCOME);

            if (mode == Mode.IMPORT_OFFICIAL || mode == Mode.IMPORT_AND_VERIFY) {
                if (officialRequiredMetrics.contains(MetricCode.MARKS) && !hasNumericMarks) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            mode + " requires official MARKS as configured in pinned policy."));
                }
                if (officialRequiredMetrics.contains(MetricCode.GRADE) && !policy.gradeBands().isEmpty() && !hasOfficialGrade) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            mode + " requires official GRADE as configured in pinned policy."));
                }
                if (officialRequiredMetrics.contains(MetricCode.GRADE_POINTS) && !hasGradePoints) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            mode + " requires official GRADE_POINTS as configured in pinned policy."));
                }
                if (officialRequiredMetrics.contains(MetricCode.PERCENTAGE) && !hasPercentage) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            mode + " requires official PERCENTAGE as configured in pinned policy."));
                }
                if (officialRequiredMetrics.contains(MetricCode.EARNED_CREDITS) && !hasEarnedCredits) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            mode + " requires official EARNED_CREDITS as configured in pinned policy."));
                }
                if (mode == Mode.IMPORT_OFFICIAL && officialRequiredMetrics.isEmpty() && !hasAnyOfficialOutcome) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", subjLabel,
                            "IMPORT_OFFICIAL requires at least one official mark, grade, or outcome."));
                }
            }

            if (requireNumericCalculationInputs) {
                if (!hasNumericMarks) {
                    findings.add(blocking(null, "COMP_MISSING_CALCULATION_INPUT", subjLabel,
                            mode + " requires numeric marks/values for calculation."));
                }
                if (policy.creditRule() != null && policy.creditRule() != CreditRule.NO_CREDIT
                        && (alloc == null || alloc.credits() == null)
                        && subObs.stream().noneMatch(o -> o.assignedCredits() != null)) {
                    findings.add(blocking(null, "COMP_MISSING_CALCULATION_INPUT", subjLabel,
                            mode + " requires assigned credits under credit rule " + policy.creditRule() + "."));
                }
            }
        }

        // DV-08-09: All configured aggregate official metrics (SGPA, CGPA, WAM, GPA, ACADEMIC_OUTCOME)
        // and derived calculation rule prerequisites must be present or explicitly blocked
        if (mode == Mode.IMPORT_OFFICIAL && "FULL".equals(coverageKind) && !isAmendedRelease) {
            Set<MetricCode> presentAggregateMetrics = partitionObs.stream()
                    .filter(o -> o.scope() == ObservationScope.AGGREGATE && o.metricCode() != null
                            && (o.normalizedDecimal() != null
                                    || (o.normalizedText() != null && !o.normalizedText().isBlank())
                                    || o.valueDisposition() == ValueDisposition.EXPLICIT_OUTCOME))
                    .map(ObservationView::metricCode)
                    .collect(Collectors.toSet());
            for (MetricCode mc : List.of(MetricCode.SGPA, MetricCode.CGPA, MetricCode.WAM, MetricCode.GPA, MetricCode.ACADEMIC_OUTCOME)) {
                if (officialRequiredMetrics.contains(mc) && !presentAggregateMetrics.contains(mc)) {
                    findings.add(blocking(null, "COMP_MISSING_OFFICIAL_OUTCOME", "AGGREGATE:" + mc.name(),
                            "IMPORT_OFFICIAL requires official aggregate metric " + mc.name() + " as configured in pinned policy."));
                }
            }
        }
        if (requireNumericCalculationInputs) {
            Set<MetricCode> ruleOutputs = policy.rules().stream()
                    .map(com.acadlytic.modules.results.dto.ResultPolicyDtos.CalculationRule::output)
                    .collect(Collectors.toSet());
            for (Metric m : policy.metrics()) {
                if (m.derivedIntent() && !ruleOutputs.contains(m.code())) {
                    findings.add(blocking(null, "COMP_UNSUPPORTED_CALCULATION_PREREQUISITE", "POLICY:METRIC:" + m.code().name(),
                            "Derived metric " + m.code().name() + " lacks a configured calculation rule in pinned policy."));
                }
            }
        }
    }

    private void validateDuplicatesAndConflicts(
            long collegeId,
            CandidateRow candidate,
            String partitionKey,
            long policyVersionId,
            LocalDate examDate,
            boolean isAmendedRelease,
            Map<Long, Long> resolvedTargetSubjectByObsId,
            List<ObservationView> partitionObs,
            List<ValidationFinding> findings) {

        Map<String, ObservationView> seenCanonical = new LinkedHashMap<>();
        Map<String, String> currentSignatures = new LinkedHashMap<>();
        for (ObservationView obs : partitionObs) {
            String key = canonicalObservationKey(obs, resolvedTargetSubjectByObsId.get(obs.id()));
            String sig = canonicalValueSignature(obs);
            ObservationView prev = seenCanonical.get(key);
            if (prev != null) {
                String prevSig = canonicalValueSignature(prev);
                String scopeLabel = obs.academicScopeKey() != null ? obs.academicScopeKey() : key;
                if (prevSig.equals(sig)) {
                    findings.add(warning(collegeId, candidate.id(), partitionKey, policyVersionId,
                            String.valueOf(obs.id()), "DUP_WITHIN_PARTITION_IDENTICAL", WarningKind.ADVISORY,
                            scopeLabel, "Duplicate identical observation for canonical key " + key + " within partition."));
                } else {
                    findings.add(blocking(String.valueOf(obs.id()), "DUP_WITHIN_PARTITION_CONFLICT",
                            scopeLabel, "Conflicting values for canonical key " + key + " within partition."));
                }
            } else {
                seenCanonical.put(key, obs);
                currentSignatures.put(key, sig);
            }
        }

        if (candidate.studentId() == null || candidate.enrollmentId() == null || candidate.examContextId() == null) {
            return;
        }

        List<PeerCandidateEvidence> peers = validationRepository.findPeerConfirmedOrActiveCandidates(
                collegeId, candidate.studentId(), candidate.id());
        if (peers.isEmpty()) {
            return;
        }

        SourceRecord mySource = stagingRepository.findSourceRecord(collegeId, candidate.sourceId());
        String myFileDigest = mySource != null ? mySource.fileDigest() : null;

        for (PeerCandidateEvidence peer : peers) {
            // Distinct enrollments or distinct semesters never produce cross-enrollment conflicts (OBS-83-04)
            if (!Objects.equals(peer.enrollmentId(), candidate.enrollmentId())
                    || !Objects.equals(peer.semesterId(), candidate.semesterId())) {
                continue;
            }
            if (!Objects.equals(peer.examContextId(), candidate.examContextId())) {
                findings.add(info("INFO_DISTINCT_EXAM_SITTING", "CANDIDATE:" + peer.candidateId(),
                        "Peer confirmed evidence in candidate #" + peer.candidateId()
                                + " belongs to a separate examination context (#" + peer.examContextId() + ")."));
                continue;
            }

            // Lineage-verified amendment check (OBS-83-03): only suppress conflict if peer's release
            // is an actual ancestor in the previous_release_id chain of candidate's release
            if (isAmendedRelease
                    && candidate.publicationReleaseId() != null
                    && peer.publicationReleaseId() != null
                    && !Objects.equals(peer.publicationReleaseId(), candidate.publicationReleaseId())
                    && validationRepository.isAncestorRelease(collegeId, candidate.publicationReleaseId(), peer.publicationReleaseId())) {
                findings.add(info("INFO_AMENDED_PUBLICATION_EVIDENCE", "CANDIDATE:" + peer.candidateId(),
                        "Amended publication release supersedes prior ancestor release in candidate #"
                                + peer.candidateId() + "; original evidence preserved."));
                continue;
            }

            int peerRevNum = peer.confirmedRevision() != null ? peer.confirmedRevision() : peer.currentRevision();
            CandidateRevisionView peerRev = stagingRepository.findRevision(collegeId, peer.candidateId(), peerRevNum);
            if (peerRev == null) continue;

            Set<String> peerConfirmedPartitions = validationRepository.findConfirmedPartitions(
                    collegeId, peer.candidateId(), peerRevNum);
            if (peerConfirmedPartitions.isEmpty()) continue;

            List<ObservationView> peerObs = new ArrayList<>();
            for (String pKey : peerConfirmedPartitions) {
                peerObs.addAll(effectiveObservationService.resolveEffectiveAsStagingViews(
                        collegeId, peer.candidateId(), peerRev.id(), pKey));
            }

            boolean hasOverlap = false;
            boolean hasConflict = false;
            for (ObservationView po : peerObs) {
                Long resolvedPeerSubj = resolveEquivalentIfApplicable(
                        collegeId, candidate.authorityScopeId(), po.curriculumSubjectId(), examDate);
                String key = canonicalObservationKey(po, resolvedPeerSubj);
                String mySig = currentSignatures.get(key);
                if (mySig != null) {
                    hasOverlap = true;
                    if (!mySig.equals(canonicalValueSignature(po))) {
                        hasConflict = true;
                        break;
                    }
                }
            }

            if (!hasOverlap) {
                continue;
            }

            if (hasConflict) {
                findings.add(blocking(null, "CONF_CROSS_SOURCE_CONFLICT",
                        "CANDIDATE:" + peer.candidateId(),
                        "Conflicting academic observation values against " + peer.sourceKind()
                                + " candidate #" + peer.candidateId() + " in the same examination context."));
            } else if (myFileDigest != null && myFileDigest.equals(peer.fileDigest())) {
                findings.add(warning(collegeId, candidate.id(), partitionKey, policyVersionId, null,
                        "DUP_IDENTICAL_SOURCE_EVIDENCE", WarningKind.ACK_REQUIRED,
                        "CANDIDATE:" + peer.candidateId(),
                        "Repeated identical source file digest matches confirmed candidate #" + peer.candidateId() + "."));
            } else {
                findings.add(warning(collegeId, candidate.id(), partitionKey, policyVersionId, null,
                        "DUP_CROSS_SOURCE_IDENTICAL", WarningKind.ACK_REQUIRED,
                        "CANDIDATE:" + peer.candidateId(),
                        "Duplicate identical academic observations match " + peer.sourceKind()
                                + " candidate #" + peer.candidateId() + "."));
            }
        }
    }

    private Long resolveEquivalentIfApplicable(
            long collegeId, Long authorityScopeId, Long subjectId, LocalDate examDate) {
        if (subjectId == null || authorityScopeId == null) return subjectId;
        List<Long> eq = validationRepository.findEquivalentTargetIds(collegeId, authorityScopeId, subjectId, examDate);
        return eq.size() == 1 ? eq.getFirst() : subjectId;
    }

    private static Set<String> tokenizeCoverage(String declaredCoverage) {
        if (declaredCoverage == null || declaredCoverage.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(declaredCoverage.toUpperCase(Locale.ROOT).split("[^A-Z0-9_-]+"))
                .filter(t -> !t.isBlank())
                .collect(Collectors.toSet());
    }

    static Set<String> extractDeclaredSubjectCodes(
            String declaredCoverage, List<AllocatedSubjectDetail> allocatedSubjects) {
        Set<String> tokens = tokenizeCoverage(declaredCoverage);
        if (tokens.isEmpty() || allocatedSubjects.isEmpty()) {
            return Set.of();
        }
        Set<String> matched = new HashSet<>();
        for (AllocatedSubjectDetail alloc : allocatedSubjects) {
            if (alloc.subjectCode() != null && tokens.contains(alloc.subjectCode().toUpperCase(Locale.ROOT))) {
                matched.add(alloc.subjectCode().toUpperCase(Locale.ROOT));
            }
        }
        return matched;
    }

    static Set<String> extractDeclaredComponentCodes(
            String declaredCoverage, List<Component> components) {
        Set<String> tokens = tokenizeCoverage(declaredCoverage);
        if (tokens.isEmpty() || components == null || components.isEmpty()) {
            return Set.of();
        }
        Set<String> matched = new HashSet<>();
        for (Component c : components) {
            if (c.code() != null && tokens.contains(c.code().toUpperCase(Locale.ROOT))) {
                matched.add(c.code().toUpperCase(Locale.ROOT));
            }
        }
        return matched;
    }

    private static String canonicalObservationKey(ObservationView obs, Long resolvedSubjectId) {
        if (obs.scope() == ObservationScope.AGGREGATE) {
            return "AGGREGATE:" + (obs.metricCode() != null ? obs.metricCode().name() : "DEFAULT");
        }
        String subj = resolvedSubjectId != null
                ? String.valueOf(resolvedSubjectId)
                : (obs.subjectCode() != null ? obs.subjectCode().trim().toUpperCase(Locale.ROOT) : "UNKNOWN");
        String comp = obs.componentCode() != null ? obs.componentCode().trim().toUpperCase(Locale.ROOT) : "SUBJECT";
        String metric = obs.metricCode() != null ? obs.metricCode().name() : "MARKS";
        return subj + ":" + comp + ":" + metric;
    }

    private static String canonicalValueSignature(ObservationView obs) {
        return obs.valueDisposition() + "|"
                + (obs.normalizedDecimal() != null ? obs.normalizedDecimal().text() : "") + "|"
                + (obs.normalizedText() != null ? obs.normalizedText().trim().toUpperCase(Locale.ROOT) : "") + "|"
                + (obs.earnedCredits() != null ? obs.earnedCredits().text() : "");
    }

    private static ValidationFinding blocking(String obsRef, String code, String scope, String msg) {
        return new ValidationFinding(obsRef, code, ValidationIssueSeverity.BLOCKING, null, null, scope, msg);
    }

    private static ValidationFinding info(String code, String scope, String msg) {
        return new ValidationFinding(null, code, ValidationIssueSeverity.INFORMATION, null, null, scope, msg);
    }

    private static ValidationFinding warning(
            long collegeId, long candidateId, String partitionKey, long policyVersionId,
            String obsRef, String code, WarningKind kind, String scope, String msg) {
        String fp = sha256(collegeId + "|" + candidateId + "|" + partitionKey + "|" + code + "|" + scope + "|" + policyVersionId);
        return new ValidationFinding(obsRef, code, ValidationIssueSeverity.WARNING, kind, fp, scope, msg);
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
