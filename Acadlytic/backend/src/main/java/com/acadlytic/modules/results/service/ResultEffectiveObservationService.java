package com.acadlytic.modules.results.service;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationView;
import com.acadlytic.modules.results.dto.ResultStagingDtos.RawValueType;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionEntryView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionOperation;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Module 8.4: Immutable Effective Observation Overlay Resolver.
 * Applies V23 correction revisions/entries over immutable V21 confirmed observations
 * deterministically. Reusable by Modules 8.5-8.6 and Phase 09.
 */
@Service
@Transactional(readOnly = true)
public class ResultEffectiveObservationService {

    private final ResultStagingRepository stagingRepository;
    private final ResultValidationRepository validationRepository;

    public ResultEffectiveObservationService(
            ResultStagingRepository stagingRepository,
            ResultValidationRepository validationRepository) {
        this.stagingRepository = stagingRepository;
        this.validationRepository = validationRepository;
    }

    public List<EffectiveObservationView> resolveEffectiveObservations(
            long collegeId, long candidateId, long confirmedRevisionId, String partitionKey) {

        List<ObservationView> originals = stagingRepository.listObservations(collegeId, confirmedRevisionId).stream()
                .filter(o -> Objects.equals(o.partitionKey(), partitionKey))
                .toList();

        Map<Long, Integer> revIdToNumber = new LinkedHashMap<>();
        validationRepository.listCorrectionRevisions(collegeId, candidateId, partitionKey)
                .forEach(r -> revIdToNumber.put(r.id(), r.correctionRevision()));

        List<CorrectionEntryView> entries = validationRepository.listCorrectionEntries(collegeId, candidateId, partitionKey);

        Map<String, EffectiveObservationView> overlay = new LinkedHashMap<>();
        for (ObservationView obs : originals) {
            String key = "OBS:" + obs.id();
            String grade = null;
            String exc = null;
            if (obs.valueDisposition() == ValueDisposition.ABSENT
                    || obs.valueDisposition() == ValueDisposition.WITHHELD
                    || obs.valueDisposition() == ValueDisposition.NOT_APPLICABLE) {
                exc = obs.rawToken() != null ? obs.rawToken() : obs.valueDisposition().name();
            } else {
                grade = obs.normalizedText();
            }
            overlay.put(key, new EffectiveObservationView(
                    key,
                    obs.id(),
                    null,
                    0,
                    null,
                    false,
                    obs.scope(),
                    obs.curriculumSubjectId(),
                    obs.subjectCode(),
                    obs.componentCode(),
                    obs.metricCode(),
                    obs.rawToken(),
                    obs.normalizedDecimal(),
                    obs.normalizedMaxDecimal(),
                    grade,
                    exc,
                    obs.assignedCredits(),
                    obs.earnedCredits(),
                    obs.eligibleCredits()));
        }

        for (CorrectionEntryView entry : entries) {
            String key = entry.effectiveObservationKey();
            EffectiveObservationView base = overlay.get(key);
            Integer revNum = revIdToNumber.getOrDefault(entry.correctionRevisionId(), 0);
            boolean excluded = entry.operation() == CorrectionOperation.EXCLUDE;
            Long origId = entry.originalObservationId() != null
                    ? entry.originalObservationId()
                    : (base != null ? base.originalObservationId() : null);

            if (excluded && base != null) {
                overlay.put(key, new EffectiveObservationView(
                        key, origId, entry.id(), revNum, entry.operation(), true,
                        base.scope(), base.curriculumSubjectId(), base.subjectCode(),
                        base.componentCode(), base.metricCode(), base.rawToken(),
                        base.normalizedDecimal(), base.normalizedMaxDecimal(),
                        base.gradeCode(), base.exceptionalStatus(),
                        base.assignedCredits(), base.earnedCredits(), base.eligibleCredits()));
            } else {
                overlay.put(key, new EffectiveObservationView(
                        key, origId, entry.id(), revNum, entry.operation(), excluded,
                        entry.observationScope(),
                        entry.curriculumSubjectId(),
                        entry.subjectCode(),
                        entry.componentCode(),
                        entry.metricCode(),
                        entry.rawToken(),
                        entry.normalizedDecimal(),
                        entry.normalizedMaxDecimal(),
                        entry.gradeCode(),
                        entry.exceptionalStatus(),
                        entry.assignedCredits(),
                        entry.earnedCredits(),
                        entry.eligibleCredits()));
            }
        }

        return new ArrayList<>(overlay.values());
    }

    /**
     * Projects non-excluded effective observations back to ObservationView for validation
     * and peer-conflict comparison, preserving original observation IDs when present and
     * deterministic synthetic negative IDs for ADD-created entries.
     */
    public List<ObservationView> resolveEffectiveAsStagingViews(
            long collegeId, long candidateId, long confirmedRevisionId, String partitionKey) {
        Map<Long, ObservationView> origById = new LinkedHashMap<>();
        for (ObservationView ov : stagingRepository.listObservations(collegeId, confirmedRevisionId)) {
            if (Objects.equals(ov.partitionKey(), partitionKey)) {
                origById.put(ov.id(), ov);
            }
        }
        List<EffectiveObservationView> effective = resolveEffectiveObservations(
                collegeId, candidateId, confirmedRevisionId, partitionKey);
        List<ObservationView> projected = new ArrayList<>();
        for (EffectiveObservationView ev : effective) {
            if (ev.excluded()) continue;
            ObservationView orig = ev.originalObservationId() != null ? origById.get(ev.originalObservationId()) : null;
            if (orig != null && ev.activeCorrectionEntryId() == null) {
                projected.add(orig);
                continue;
            }
            long syntheticOrOrigId = ev.originalObservationId() != null
                    ? ev.originalObservationId()
                    : -(ev.activeCorrectionEntryId() != null ? ev.activeCorrectionEntryId() : Math.abs((long) ev.effectiveObservationKey().hashCode()));
            ValueDisposition disp = deriveDisposition(ev, orig);
            RawValueType rawType = orig != null ? orig.rawValueType() : RawValueType.NUMERIC_TEXT;
            String normalizedText = ev.gradeCode();
            String scopeKey = orig != null && orig.academicScopeKey() != null
                    ? orig.academicScopeKey()
                    : ev.effectiveObservationKey();
            projected.add(new ObservationView(
                    syntheticOrOrigId,
                    partitionKey,
                    ev.scope(),
                    orig != null ? orig.unitType() : null,
                    ev.curriculumSubjectId(),
                    ev.subjectCode(),
                    ev.componentCode(),
                    ev.metricCode(),
                    orig != null ? orig.sourceCoordinate() : "correction:" + ev.effectiveObservationKey(),
                    ev.rawToken(),
                    rawType,
                    disp,
                    ev.normalizedDecimal(),
                    ev.normalizedMaxDecimal(),
                    normalizedText,
                    ev.assignedCredits(),
                    ev.earnedCredits(),
                    ev.eligibleCredits(),
                    orig != null ? orig.derivedIntent() : Map.of(),
                    scopeKey));
        }
        return projected;
    }

    private static ValueDisposition deriveDisposition(EffectiveObservationView ev, ObservationView orig) {
        if (ev.exceptionalStatus() != null && !ev.exceptionalStatus().isBlank()) {
            String upper = ev.exceptionalStatus().trim().toUpperCase();
            if ("AB".equals(upper) || "ABSENT".equals(upper)) return ValueDisposition.ABSENT;
            if ("WH".equals(upper) || "WITHHELD".equals(upper)) return ValueDisposition.WITHHELD;
            return ValueDisposition.NOT_APPLICABLE;
        }
        if (ev.normalizedDecimal() != null) {
            return "0".equals(ev.normalizedDecimal().text()) ? ValueDisposition.ZERO : ValueDisposition.NUMERIC;
        }
        if (ev.gradeCode() != null && !ev.gradeCode().isBlank()) {
            return ValueDisposition.GRADE_ONLY;
        }
        if (orig != null && ev.activeCorrectionEntryId() == null) {
            return orig.valueDisposition();
        }
        return ValueDisposition.BLANK;
    }

    public String computeEffectiveDigest(List<EffectiveObservationView> views) {
        StringBuilder sb = new StringBuilder();
        for (EffectiveObservationView v : views) {
            sb.append(v.effectiveObservationKey()).append('|')
                    .append(v.excluded()).append('|')
                    .append(v.scope()).append('|')
                    .append(Objects.toString(v.curriculumSubjectId(), "")).append('|')
                    .append(Objects.toString(v.componentCode(), "")).append('|')
                    .append(Objects.toString(v.metricCode(), "")).append('|')
                    .append(decimalStr(v.normalizedDecimal())).append('|')
                    .append(Objects.toString(v.gradeCode(), "")).append('|')
                    .append(Objects.toString(v.exceptionalStatus(), "")).append('|')
                    .append(decimalStr(v.earnedCredits())).append(';');
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String decimalStr(DecimalText d) {
        return d == null ? "" : d.text();
    }
}
