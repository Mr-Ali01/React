package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionItem;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionItemPreview;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkGroupOutcome;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionRevisionView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionSourceKind;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionResult;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Module 8.5: Limited Bulk Correction Grid Service.
 * Enforces <= 100 distinct partitions, zero-write preview, duplicate/contradictory target rejection,
 * atomic per-dependency-group execution, and request/operation-level idempotency.
 */
@Service
public class ResultBulkCorrectionService {

    public static final int MAX_BULK_PARTITIONS = 100;

    private final ResultCorrectionAndIssueService correctionService;
    private final ResultValidationRepository validationRepository;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final TransactionTemplate requiresNewTx;

    public ResultBulkCorrectionService(
            ResultCorrectionAndIssueService correctionService,
            ResultValidationRepository validationRepository,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            PlatformTransactionManager txManager) {
        this.correctionService = correctionService;
        this.validationRepository = validationRepository;
        this.tenant = tenant;
        this.security = security;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true, noRollbackFor = AppException.class)
    public BulkCorrectionPreviewResult previewBulkCorrections(BulkCorrectionPreviewCommand command) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        List<BulkCorrectionItem> items = command.items();
        int distinctPartitions = countDistinctPartitions(items);
        if (distinctPartitions > MAX_BULK_PARTITIONS) {
            throw new AppException("RESULT_BULK_LIMIT_EXCEEDED",
                    "Bulk correction request exceeds maximum of " + MAX_BULK_PARTITIONS + " partitions.",
                    HttpStatus.BAD_REQUEST);
        }

        Map<String, Integer> targetCounts = countTargets(items);
        Map<String, List<IndexedItem>> grouped = groupItemsByConnectedComponent(items);
        Map<Integer, String> indexToGroup = new HashMap<>();
        for (Map.Entry<String, List<IndexedItem>> e : grouped.entrySet()) {
            for (IndexedItem ii : e.getValue()) {
                indexToGroup.put(ii.index(), e.getKey());
            }
        }

        List<BulkCorrectionItemPreview> itemPreviews = new ArrayList<>(items.size());
        Map<String, Boolean> groupBlocked = new LinkedHashMap<>();

        for (int i = 0; i < items.size(); i++) {
            BulkCorrectionItem item = items.get(i);
            String groupKey = indexToGroup.get(i);
            groupBlocked.putIfAbsent(groupKey, false);
            String targetKey = resolveTargetKey(item);
            String uniqueTargetKey = item.candidateId() + "|" + item.partitionKey().trim() + "|" + targetKey;

            boolean eligible = true;
            String errCode = null;
            String message = "Eligible";

            if (targetCounts.getOrDefault(uniqueTargetKey, 0) > 1) {
                eligible = false;
                errCode = "RESULT_BULK_DUPLICATE_TARGET";
                message = "Duplicate or contradictory operation targeting " + targetKey + " in same request.";
            } else {
                try {
                    correctionService.validateCorrectionReadOnly(
                            collegeId, item.candidateId(), toIndividualCommand(item, command.reason(), "preview:" + i));
                } catch (AppException ex) {
                    eligible = false;
                    errCode = ex.getErrorCode();
                    message = ex.getMessage();
                }
            }
            if (!eligible) {
                groupBlocked.put(groupKey, true);
            }
            itemPreviews.add(new BulkCorrectionItemPreview(
                    i, item.candidateId(), item.partitionKey().trim(), groupKey,
                    item.operation(), targetKey, eligible, errCode, message));
        }

        int eligibleGroups = (int) groupBlocked.values().stream().filter(b -> !b).count();
        int blockedGroups = groupBlocked.size() - eligibleGroups;
        String digest = computeBulkDigest(collegeId, command.reason(), items);

        return new BulkCorrectionPreviewResult(
                digest, items.size(), distinctPartitions, eligibleGroups, blockedGroups, itemPreviews);
    }

    public BulkCorrectionConfirmResult confirmBulkCorrections(
            BulkCorrectionConfirmCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        long actorId = security.requireCurrentUserId();

        List<BulkCorrectionItem> items = command.items();
        int distinctPartitions = countDistinctPartitions(items);
        if (distinctPartitions > MAX_BULK_PARTITIONS) {
            throw new AppException("RESULT_BULK_LIMIT_EXCEEDED",
                    "Bulk correction request exceeds maximum of " + MAX_BULK_PARTITIONS + " partitions.",
                    HttpStatus.BAD_REQUEST);
        }

        String computedDigest = computeBulkDigest(collegeId, command.reason(), items);
        if (!computedDigest.equals(command.previewDigest())) {
            throw new AppException("RESULT_PREVIEW_STALE",
                    "Bulk correction preview digest does not match current payload; regenerate preview.",
                    HttpStatus.CONFLICT);
        }

        // Check request-level idempotency across any already persisted item keys for this bulk idempotencyKey
        for (int i = 0; i < items.size(); i++) {
            String opKey = command.idempotencyKey() + ":" + i;
            Optional<CorrectionRevisionView> existing =
                    validationRepository.findCorrectionRevisionByIdempotencyKey(collegeId, opKey);
            if (existing.isPresent()) {
                BulkCorrectionItem item = items.get(i);
                if (existing.get().candidateId() != item.candidateId()
                        || !Objects.equals(existing.get().partitionKey(), item.partitionKey().trim())) {
                    throw new AppException("RESULT_IDEMPOTENCY_CONFLICT",
                            "Bulk idempotency key was already used for a different payload.",
                            HttpStatus.CONFLICT);
                }
            }
        }

        Map<String, List<IndexedItem>> grouped = groupItemsByConnectedComponent(items);

        Set<String> selectedGroups = command.selectedDependencyGroups() == null
                || command.selectedDependencyGroups().isEmpty()
                ? null
                : new HashSet<>(command.selectedDependencyGroups());

        Map<String, Integer> targetCounts = countTargets(items);
        List<BulkGroupOutcome> outcomes = new ArrayList<>();
        int appliedGroups = 0;
        int blockedGroups = 0;
        int skippedGroups = 0;

        for (Map.Entry<String, List<IndexedItem>> entry : grouped.entrySet()) {
            String groupKey = entry.getKey();
            List<IndexedItem> groupItems = entry.getValue();

            if (selectedGroups != null && !selectedGroups.contains(groupKey)) {
                skippedGroups++;
                outcomes.add(new BulkGroupOutcome(groupKey, "SKIPPED", 0, List.of(), null, "Not selected."));
                continue;
            }

            // Pre-check duplicate targets within this group
            boolean hasDupTarget = groupItems.stream().anyMatch(ii -> {
                String tk = ii.item().candidateId() + "|" + ii.item().partitionKey().trim() + "|" + resolveTargetKey(ii.item());
                return targetCounts.getOrDefault(tk, 0) > 1;
            });
            if (hasDupTarget) {
                blockedGroups++;
                outcomes.add(new BulkGroupOutcome(groupKey, "BLOCKED", 0, List.of(),
                        "RESULT_BULK_DUPLICATE_TARGET", "Duplicate or contradictory target in dependency group."));
                continue;
            }

            // OBS-85-02: If all items in this group already committed under this idempotencyKey, return idempotently without re-executing
            List<Integer> alreadyCommittedRevs = new ArrayList<>();
            boolean allCommitted = true;
            for (IndexedItem ii : groupItems) {
                Optional<CorrectionRevisionView> existing = validationRepository.findCorrectionRevisionByIdempotencyKey(
                        collegeId, command.idempotencyKey() + ":" + ii.index());
                if (existing.isPresent()) {
                    alreadyCommittedRevs.add(existing.get().correctionRevision());
                } else {
                    allCommitted = false;
                    break;
                }
            }
            if (allCommitted && !alreadyCommittedRevs.isEmpty()) {
                appliedGroups++;
                outcomes.add(new BulkGroupOutcome(
                        groupKey, "APPLIED", alreadyCommittedRevs.size(),
                        alreadyCommittedRevs, null, "Already applied (idempotent replay)."));
                continue;
            }

            try {
                List<Integer> revs = requiresNewTx.execute(status -> {
                    List<Integer> appliedRevs = new ArrayList<>();
                    Map<String, Integer> partitionRevOffsets = new HashMap<>();
                    for (IndexedItem ii : groupItems) {
                        BulkCorrectionItem item = ii.item();
                        String partKey = item.candidateId() + "|" + item.partitionKey().trim();
                        int offset = partitionRevOffsets.getOrDefault(partKey, 0);
                        String opIdemKey = command.idempotencyKey() + ":" + ii.index();
                        IndividualCorrectionCommand indCmd = toIndividualCommandWithOffset(
                                item, command.reason(), opIdemKey, offset);
                        IndividualCorrectionResult res = correctionService.applyCorrectionWithSourceKind(
                                item.candidateId(), indCmd, CorrectionSourceKind.BULK_GRID, http);
                        appliedRevs.add(res.revision().correctionRevision());
                        partitionRevOffsets.put(partKey, offset + 1);
                    }
                    return appliedRevs;
                });
                appliedGroups++;
                outcomes.add(new BulkGroupOutcome(
                        groupKey, "APPLIED", revs == null ? 0 : revs.size(),
                        revs == null ? List.of() : revs, null, "Applied atomically."));
            } catch (AppException ex) {
                blockedGroups++;
                outcomes.add(new BulkGroupOutcome(groupKey, "BLOCKED", 0, List.of(), ex.getErrorCode(), ex.getMessage()));
            }
        }

        if (appliedGroups > 0) {
            int finalApplied = appliedGroups;
            int finalBlocked = blockedGroups;
            int finalSkipped = skippedGroups;
            requiresNewTx.executeWithoutResult(status ->
                    tenant.recordAudit(AuditEventType.RESULT_BULK_CORRECTION_CONFIRMED, collegeId, http,
                            Map.of("actorId", actorId, "appliedGroups", finalApplied,
                                    "blockedGroups", finalBlocked, "skippedGroups", finalSkipped)));
        }

        return new BulkCorrectionConfirmResult(
                command.previewDigest(), command.idempotencyKey(),
                appliedGroups, blockedGroups, skippedGroups, outcomes);
    }

    private static int countDistinctPartitions(List<BulkCorrectionItem> items) {
        Set<String> parts = new LinkedHashSet<>();
        for (BulkCorrectionItem item : items) {
            parts.add(item.candidateId() + "|" + item.partitionKey().trim());
        }
        return parts.size();
    }

    private static Map<String, Integer> countTargets(List<BulkCorrectionItem> items) {
        Map<String, Integer> counts = new HashMap<>();
        for (BulkCorrectionItem item : items) {
            String tk = item.candidateId() + "|" + item.partitionKey().trim() + "|" + resolveTargetKey(item);
            counts.merge(tk, 1, Integer::sum);
        }
        return counts;
    }

    private static String resolveGroupKey(BulkCorrectionItem item) {
        if (item.dependencyGroupKey() != null && !item.dependencyGroupKey().isBlank()) {
            return item.dependencyGroupKey().trim();
        }
        return "CAND:" + item.candidateId() + ":" + item.partitionKey().trim();
    }

    private static String resolveTargetKey(BulkCorrectionItem item) {
        if (item.effectiveObservationKey() != null && !item.effectiveObservationKey().isBlank()) {
            return item.effectiveObservationKey().trim();
        }
        if (item.originalObservationId() != null) {
            return "OBS:" + item.originalObservationId();
        }
        return "ADD:" + Objects.toString(item.curriculumSubjectId(), Objects.toString(item.subjectCode(), "AGG"))
                + ":" + Objects.toString(item.componentCode(), "SUBJECT")
                + ":" + (item.metricCode() != null ? item.metricCode().name() : "MARKS");
    }

    private static IndividualCorrectionCommand toIndividualCommand(
            BulkCorrectionItem item, String batchReason, String idempotencyKey) {
        return toIndividualCommandWithOffset(item, batchReason, idempotencyKey, 0);
    }

    private static IndividualCorrectionCommand toIndividualCommandWithOffset(
            BulkCorrectionItem item, String batchReason, String idempotencyKey, int corrRevOffset) {
        String reason = (item.itemReason() != null && !item.itemReason().isBlank())
                ? item.itemReason().trim()
                : batchReason.trim();
        return new IndividualCorrectionCommand(
                item.partitionKey().trim(),
                item.expectedCandidateRevision(),
                item.expectedCorrectionRevision() + corrRevOffset,
                item.expectedCandidateVersion(),
                idempotencyKey,
                reason,
                item.operation(),
                item.originalObservationId(),
                item.priorCorrectionEntryId(),
                item.effectiveObservationKey(),
                item.observationScope(),
                item.curriculumSubjectId(),
                item.subjectCode(),
                item.componentCode(),
                item.metricCode(),
                item.rawToken(),
                item.normalizedDecimal(),
                item.normalizedMaxDecimal(),
                item.gradeCode(),
                item.exceptionalStatus(),
                item.assignedCredits(),
                item.earnedCredits(),
                item.eligibleCredits());
    }

    private record IndexedItem(int index, BulkCorrectionItem item) {}

    private static Map<String, List<IndexedItem>> groupItemsByConnectedComponent(List<BulkCorrectionItem> items) {
        int n = items.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;

        Map<String, Integer> firstByPartition = new HashMap<>();
        Map<String, Integer> firstByClientGroup = new HashMap<>();
        for (int i = 0; i < n; i++) {
            BulkCorrectionItem item = items.get(i);
            String pk = item.candidateId() + "|" + item.partitionKey().trim();
            Integer prevPk = firstByPartition.putIfAbsent(pk, i);
            if (prevPk != null) union(parent, prevPk, i);
            if (item.dependencyGroupKey() != null && !item.dependencyGroupKey().isBlank()) {
                String cg = item.dependencyGroupKey().trim();
                Integer prevCg = firstByClientGroup.putIfAbsent(cg, i);
                if (prevCg != null) union(parent, prevCg, i);
            }
        }

        Map<Integer, List<IndexedItem>> componentItems = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            componentItems.computeIfAbsent(find(parent, i), k -> new ArrayList<>())
                    .add(new IndexedItem(i, items.get(i)));
        }

        Map<String, List<IndexedItem>> grouped = new LinkedHashMap<>();
        for (List<IndexedItem> comp : componentItems.values()) {
            String groupKey = resolveGroupKey(comp.getFirst().item());
            grouped.put(groupKey, comp);
        }
        return grouped;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) parent[rb] = ra;
    }

    private String computeBulkDigest(long collegeId, String reason, List<BulkCorrectionItem> items) {
        StringBuilder sb = new StringBuilder(collegeId + "|" + reason.trim());
        for (BulkCorrectionItem i : items) {
            sb.append('|').append(i.candidateId())
                    .append(':').append(i.partitionKey().trim())
                    .append(':').append(i.expectedCandidateRevision())
                    .append(':').append(i.expectedCorrectionRevision())
                    .append(':').append(i.expectedCandidateVersion())
                    .append(':').append(resolveGroupKey(i))
                    .append(':').append(i.operation())
                    .append(':').append(resolveTargetKey(i))
                    .append(':').append(i.observationScope())
                    .append(':').append(Objects.toString(i.curriculumSubjectId(), ""))
                    .append(':').append(Objects.toString(i.componentCode(), ""))
                    .append(':').append(Objects.toString(i.metricCode(), ""))
                    .append(':').append(Objects.toString(i.rawToken(), ""))
                    .append(':').append(i.normalizedDecimal() != null ? i.normalizedDecimal().text() : "")
                    .append(':').append(i.normalizedMaxDecimal() != null ? i.normalizedMaxDecimal().text() : "")
                    .append(':').append(Objects.toString(i.gradeCode(), ""))
                    .append(':').append(Objects.toString(i.exceptionalStatus(), ""))
                    .append(':').append(i.assignedCredits() != null ? i.assignedCredits().text() : "")
                    .append(':').append(i.earnedCredits() != null ? i.earnedCredits().text() : "")
                    .append(':').append(i.eligibleCredits() != null ? i.eligibleCredits().text() : "")
                    .append(':').append(Objects.toString(i.itemReason(), ""));
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
