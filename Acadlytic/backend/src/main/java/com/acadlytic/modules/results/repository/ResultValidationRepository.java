package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

@Repository
public class ResultValidationRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public ResultValidationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record ConfirmedPartitionRef(long candidateId, int revisionNumber, String partitionKey) {}

    public Optional<ValidationOutboxView> findOutboxByIdempotencyKey(long collegeId, String idempotencyKey) {
        List<ValidationOutboxView> rows = jdbc.query(
                "SELECT * FROM result_validation_outbox WHERE college_id=:college AND idempotency_key=:key",
                params("college", collegeId, "key", idempotencyKey),
                OUTBOX_MAPPER);
        return rows.stream().findFirst();
    }

    public Optional<ValidationOutboxView> findOutboxByDedupKey(long collegeId, String dedupKey) {
        List<ValidationOutboxView> rows = jdbc.query(
                "SELECT * FROM result_validation_outbox WHERE college_id=:college AND dedup_key=:dedup",
                params("college", collegeId, "dedup", dedupKey),
                OUTBOX_MAPPER);
        return rows.stream().findFirst();
    }

    public Optional<ValidationOutboxView> findOutboxById(long collegeId, long outboxId) {
        List<ValidationOutboxView> rows = jdbc.query(
                "SELECT * FROM result_validation_outbox WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", outboxId),
                OUTBOX_MAPPER);
        return rows.stream().findFirst();
    }

    public long nextRequestGeneration(long collegeId, long candidateId, String partitionKey) {
        Long current = jdbc.queryForObject(
                "SELECT COALESCE(MAX(request_generation), 0) FROM result_validation_outbox " +
                        "WHERE college_id=:college AND candidate_id=:cand AND partition_key=:part FOR UPDATE",
                params("college", collegeId, "cand", candidateId, "part", partitionKey),
                Long.class);
        return (current == null ? 0L : current) + 1L;
    }

    public long insertOutbox(
            long collegeId,
            ValidationEnqueueCommand cmd,
            long requestGeneration,
            String dedupKey,
            String payloadDigest,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        MapSqlParameterSource source = new MapSqlParameterSource()
                .addValue("college", collegeId)
                .addValue("cand", cmd.candidateId())
                .addValue("candRev", cmd.candidateRevision())
                .addValue("corrRev", cmd.correctionRevision())
                .addValue("part", cmd.partitionKey())
                .addValue("trig", cmd.triggerKind().name())
                .addValue("gen", requestGeneration)
                .addValue("dedup", dedupKey)
                .addValue("idem", cmd.idempotencyKey())
                .addValue("payloadDigest", payloadDigest)
                .addValue("depDigest", cmd.dependencyDigest())
                .addValue("userId", cmd.createdByUserId())
                .addValue("now", ts(now));
        jdbc.update(
                "INSERT INTO result_validation_outbox (college_id, candidate_id, candidate_revision, correction_revision, " +
                        "partition_key, trigger_kind, request_generation, dedup_key, idempotency_key, request_payload_digest, " +
                        "dependency_digest, status, attempt_count, next_attempt_at, created_by_user_id, created_at, updated_at) " +
                        "VALUES (:college, :cand, :candRev, :corrRev, :part, :trig, :gen, :dedup, :idem, :payloadDigest, " +
                        ":depDigest, 'PENDING', 0, :now, :userId, :now, :now)",
                source, keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new AppException("OUTBOX_INSERT_FAILED", "Failed to persist validation outbox entry.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return key.longValue();
    }

    public List<ValidationOutboxView> lockClaimableRows(int maxBatch, Instant now) {
        return jdbc.query(
                "SELECT * FROM result_validation_outbox " +
                        "WHERE (status = 'PENDING' AND next_attempt_at <= :now) " +
                        "   OR (status = 'PROCESSING' AND lease_expires_at IS NOT NULL AND lease_expires_at < :now) " +
                        "ORDER BY id ASC LIMIT :lim FOR UPDATE SKIP LOCKED",
                params("now", ts(now), "lim", maxBatch),
                OUTBOX_MAPPER);
    }

    public int markClaimed(long outboxId, long collegeId, String claimToken, Instant leaseExpiresAt, Instant now) {
        return jdbc.update(
                "UPDATE result_validation_outbox SET status='PROCESSING', claim_token=:token, " +
                        "lease_expires_at=:lease, attempt_count=attempt_count+1, updated_at=:now, version=version+1 " +
                        "WHERE id=:id AND college_id=:college",
                params("id", outboxId, "college", collegeId, "token", claimToken,
                        "lease", ts(leaseExpiresAt), "now", ts(now)));
    }

    public int completeIfClaimValid(long outboxId, long collegeId, String claimToken, Instant now) {
        return jdbc.update(
                "UPDATE result_validation_outbox SET status='COMPLETED', lease_expires_at=NULL, updated_at=:now, version=version+1 " +
                        "WHERE id=:id AND college_id=:college AND status='PROCESSING' AND claim_token=:token " +
                        "AND (lease_expires_at IS NULL OR lease_expires_at >= :now)",
                params("id", outboxId, "college", collegeId, "token", claimToken, "now", ts(now)));
    }

    public int markSupersededIfOlderGeneration(
            long collegeId, long candidateId, String partitionKey, long activeGeneration, Instant now) {
        return jdbc.update(
                "UPDATE result_validation_outbox SET status='SUPERSEDED', claim_token=NULL, lease_expires_at=NULL, " +
                        "updated_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND candidate_id=:cand AND partition_key=:part " +
                        "AND request_generation < :gen AND status IN ('PENDING', 'PROCESSING')",
                params("college", collegeId, "cand", candidateId, "part", partitionKey, "gen", activeGeneration, "now", ts(now)));
    }

    public int recordFailureIfClaimValid(
            long outboxId,
            long collegeId,
            String claimToken,
            int maxAttempts,
            String errorCode,
            String errorMessage,
            Instant nextAttemptAt,
            Instant now) {
        return jdbc.update(
                "UPDATE result_validation_outbox SET " +
                        "status = CASE WHEN attempt_count >= :maxAtt THEN 'FAILED' ELSE 'PENDING' END, " +
                        "claim_token = NULL, lease_expires_at = NULL, next_attempt_at = :nextAt, " +
                        "last_error_code = :errCode, last_error_message = :errMsg, updated_at = :now, version = version + 1 " +
                        "WHERE id=:id AND college_id=:college AND status='PROCESSING' AND claim_token=:token",
                params("id", outboxId, "college", collegeId, "token", claimToken, "maxAtt", maxAttempts,
                        "nextAt", ts(nextAttemptAt), "errCode", errorCode, "errMsg", errorMessage, "now", ts(now)));
    }

    public long latestGeneration(long collegeId, long candidateId, String partitionKey) {
        Long latest = jdbc.queryForObject(
                "SELECT COALESCE(MAX(request_generation), 0) FROM result_validation_outbox " +
                        "WHERE college_id=:college AND candidate_id=:cand AND partition_key=:part",
                params("college", collegeId, "cand", candidateId, "part", partitionKey),
                Long.class);
        return latest == null ? 0L : latest;
    }

    /**
     * IG-08-20: Discover confirmed Phase 07 partitions that do not yet have a Phase 08 validation outbox/run.
     */
    public List<ConfirmedPartitionRef> findConfirmedPartitionsWithoutValidation(long collegeId, int limit) {
        return jdbc.query(
                "SELECT DISTINCT rcr.candidate_id, rcrev.revision_number, rcr.partition_key " +
                        "FROM result_confirmation_receipt rcr " +
                        "JOIN result_candidate_revision rcrev ON rcrev.id = rcr.candidate_revision_id AND rcrev.college_id = rcr.college_id " +
                        "WHERE rcr.college_id = :college AND rcr.outcome = 'CONFIRMED' " +
                        "AND NOT EXISTS (" +
                        "  SELECT 1 FROM result_validation_outbox rvo " +
                        "  WHERE rvo.college_id = rcr.college_id AND rvo.candidate_id = rcr.candidate_id " +
                        "    AND rvo.partition_key = rcr.partition_key AND rvo.candidate_revision = rcrev.revision_number" +
                        ") ORDER BY rcr.candidate_id ASC, rcrev.revision_number ASC LIMIT :lim",
                params("college", collegeId, "lim", limit),
                (rs, i) -> new ConfirmedPartitionRef(
                        rs.getLong("candidate_id"),
                        rs.getInt("revision_number"),
                        rs.getString("partition_key")));
    }

    public long insertValidationRun(
            long collegeId,
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int correctionRevision,
            long requestGeneration,
            Long outboxId,
            long policyVersionId,
            String dependencyDigest,
            String validationDigest,
            ValidationRunStatus status,
            int blockingCount,
            int ackRequiredWarningCount,
            int advisoryWarningCount,
            int infoCount,
            Instant executedAt) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        MapSqlParameterSource source = new MapSqlParameterSource()
                .addValue("college", collegeId)
                .addValue("cand", candidateId)
                .addValue("part", partitionKey)
                .addValue("candRev", candidateRevision)
                .addValue("corrRev", correctionRevision)
                .addValue("gen", requestGeneration)
                .addValue("outboxId", outboxId)
                .addValue("polVer", policyVersionId)
                .addValue("depDigest", dependencyDigest)
                .addValue("valDigest", validationDigest)
                .addValue("status", status.name())
                .addValue("blk", blockingCount)
                .addValue("ackWarn", ackRequiredWarningCount)
                .addValue("advWarn", advisoryWarningCount)
                .addValue("info", infoCount)
                .addValue("execAt", ts(executedAt));
        jdbc.update(
                "INSERT INTO result_validation_run (college_id, candidate_id, partition_key, candidate_revision, " +
                        "correction_revision, request_generation, outbox_id, policy_version_id, dependency_digest, " +
                        "validation_digest, status, blocking_count, ack_required_warning_count, advisory_warning_count, " +
                        "info_count, executed_at) " +
                        "VALUES (:college, :cand, :part, :candRev, :corrRev, :gen, :outboxId, :polVer, :depDigest, " +
                        ":valDigest, :status, :blk, :ackWarn, :advWarn, :info, :execAt)",
                source, keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new AppException("VALIDATION_RUN_INSERT_FAILED", "Failed to persist validation run.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return key.longValue();
    }

    public void insertValidationIssue(
            long collegeId,
            long validationRunId,
            long candidateId,
            String partitionKey,
            String observationRef,
            String issueCode,
            ValidationIssueSeverity severity,
            WarningKind warningKind,
            String warningFingerprint,
            String affectedScope,
            String message,
            Instant createdAt) {
        jdbc.update(
                "INSERT INTO result_validation_issue (college_id, validation_run_id, candidate_id, partition_key, " +
                        "observation_ref, issue_code, severity, warning_kind, warning_fingerprint, affected_scope, message, created_at) " +
                        "VALUES (:college, :runId, :cand, :part, :obsRef, :code, :sev, :wKind, :wFp, :scope, :msg, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("runId", validationRunId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("obsRef", observationRef)
                        .addValue("code", issueCode)
                        .addValue("sev", severity.name())
                        .addValue("wKind", warningKind == null ? null : warningKind.name())
                        .addValue("wFp", warningFingerprint)
                        .addValue("scope", affectedScope)
                        .addValue("msg", message)
                        .addValue("now", ts(createdAt)));
    }

    public Optional<ValidationRunView> findValidationRun(long collegeId, long runId) {
        List<ValidationRunView> rows = jdbc.query(
                "SELECT * FROM result_validation_run WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", runId),
                (rs, i) -> new ValidationRunView(
                        rs.getLong("id"),
                        rs.getLong("college_id"),
                        rs.getLong("candidate_id"),
                        rs.getString("partition_key"),
                        rs.getInt("candidate_revision"),
                        rs.getInt("correction_revision"),
                        rs.getLong("request_generation"),
                        rs.getObject("outbox_id", Long.class),
                        rs.getLong("policy_version_id"),
                        rs.getString("dependency_digest"),
                        rs.getString("validation_digest"),
                        ValidationRunStatus.valueOf(rs.getString("status")),
                        rs.getInt("blocking_count"),
                        rs.getInt("ack_required_warning_count"),
                        rs.getInt("advisory_warning_count"),
                        rs.getInt("info_count"),
                        instant(rs, "executed_at"),
                        rs.getLong("version")));
        return rows.stream().findFirst();
    }

    public List<ValidationIssueView> listIssuesForRun(long collegeId, long runId) {
        return jdbc.query(
                "SELECT * FROM result_validation_issue WHERE college_id=:college AND validation_run_id=:runId ORDER BY id ASC",
                params("college", collegeId, "runId", runId),
                (rs, i) -> {
                    String wk = rs.getString("warning_kind");
                    return new ValidationIssueView(
                            rs.getLong("id"),
                            rs.getLong("validation_run_id"),
                            rs.getLong("candidate_id"),
                            rs.getString("partition_key"),
                            rs.getString("observation_ref"),
                            rs.getString("issue_code"),
                            ValidationIssueSeverity.valueOf(rs.getString("severity")),
                            wk == null ? null : WarningKind.valueOf(wk),
                            rs.getString("warning_fingerprint"),
                            rs.getString("affected_scope"),
                            rs.getString("message"),
                            instant(rs, "created_at"));
                });
    }

    public Long findSupersedesReleaseId(long collegeId, long releaseId) {
        List<Long> rows = jdbc.queryForList(
                "SELECT previous_release_id FROM result_publication_release WHERE college_id=:c AND id=:id",
                params("c", collegeId, "id", releaseId),
                Long.class);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public boolean isAncestorRelease(long collegeId, long currentReleaseId, long candidateAncestorId) {
        Long cursor = currentReleaseId;
        for (int i = 0; i < 20 && cursor != null; i++) {
            Long prev = findSupersedesReleaseId(collegeId, cursor);
            if (prev == null) return false;
            if (prev == candidateAncestorId) return true;
            cursor = prev;
        }
        return false;
    }

    public Set<String> findConfirmedPartitions(long collegeId, long candidateId, int revisionNumber) {
        return new java.util.HashSet<>(jdbc.queryForList(
                "SELECT r.partition_key FROM result_confirmation_receipt r " +
                        "JOIN result_candidate_revision cr ON cr.id = r.candidate_revision_id AND cr.college_id = r.college_id " +
                        "WHERE r.college_id = :c AND r.candidate_id = :cand AND cr.revision_number = :rev AND r.outcome = 'CONFIRMED'",
                params("c", collegeId, "cand", candidateId, "rev", revisionNumber),
                String.class));
    }

    public List<Long> findEquivalentTargetIds(long collegeId, long authorityScopeId, long sourceAssignmentId, LocalDate effectiveDate) {
        if (effectiveDate == null) {
            return jdbc.queryForList(
                    "SELECT target_assignment_id FROM result_subject_equivalence " +
                            "WHERE college_id=:college AND authority_scope_id=:scope AND source_assignment_id=:src",
                    params("college", collegeId, "scope", authorityScopeId, "src", sourceAssignmentId),
                    Long.class);
        }
        return jdbc.queryForList(
                "SELECT target_assignment_id FROM result_subject_equivalence " +
                        "WHERE college_id=:college AND authority_scope_id=:scope AND source_assignment_id=:src " +
                        "AND valid_from <= :dt AND (valid_to IS NULL OR valid_to >= :dt)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("scope", authorityScopeId)
                        .addValue("src", sourceAssignmentId)
                        .addValue("dt", java.sql.Date.valueOf(effectiveDate)),
                Long.class);
    }

    public record PeerCandidateEvidence(
            long candidateId,
            long sourceId,
            String sourceKind,
            String fileDigest,
            String lifecycleState,
            Integer confirmedRevision,
            int currentRevision,
            Long enrollmentId,
            Long semesterId,
            Long examContextId,
            Long publicationReleaseId) {}

    public List<PeerCandidateEvidence> findPeerConfirmedOrActiveCandidates(
            long collegeId, long studentId, long excludeCandidateId) {
        return jdbc.query(
                "SELECT c.id, c.source_id, c.source_kind, s.file_digest, c.lifecycle_state, " +
                        "c.confirmed_revision, c.current_revision, c.enrollment_id, c.semester_id, c.exam_context_id, c.publication_release_id " +
                        "FROM result_candidate c " +
                        "JOIN result_source s ON s.id = c.source_id AND s.college_id = c.college_id " +
                        "WHERE c.college_id = :college AND c.student_id = :student AND c.id <> :exclude " +
                        "AND c.lifecycle_state IN ('CONFIRMED', 'PARTIALLY_CONFIRMED') " +
                        "ORDER BY c.id ASC",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("student", studentId)
                        .addValue("exclude", excludeCandidateId),
                (rs, i) -> new PeerCandidateEvidence(
                        rs.getLong("id"),
                        rs.getLong("source_id"),
                        rs.getString("source_kind"),
                        rs.getString("file_digest"),
                        rs.getString("lifecycle_state"),
                        rs.getObject("confirmed_revision", Integer.class),
                        rs.getInt("current_revision"),
                        rs.getObject("enrollment_id", Long.class),
                        rs.getObject("semester_id", Long.class),
                        rs.getObject("exam_context_id", Long.class),
                        rs.getObject("publication_release_id", Long.class)));
    }

    private static Timestamp ts(Instant instant) {
        return Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        if (t == null) return null;
        LocalDateTime ldt = rs.getObject(col, LocalDateTime.class);
        return ldt != null ? ldt.toInstant(ZoneOffset.UTC) : t.toInstant();
    }

    private static final RowMapper<ValidationOutboxView> OUTBOX_MAPPER = (rs, i) -> new ValidationOutboxView(
            rs.getLong("id"),
            rs.getLong("college_id"),
            rs.getLong("candidate_id"),
            rs.getInt("candidate_revision"),
            rs.getInt("correction_revision"),
            rs.getString("partition_key"),
            ValidationTriggerKind.valueOf(rs.getString("trigger_kind")),
            rs.getLong("request_generation"),
            rs.getString("dedup_key"),
            rs.getString("idempotency_key"),
            rs.getString("request_payload_digest"),
            rs.getString("dependency_digest"),
            ValidationOutboxStatus.valueOf(rs.getString("status")),
            rs.getInt("attempt_count"),
            rs.getString("claim_token"),
            instant(rs, "lease_expires_at"),
            instant(rs, "next_attempt_at"),
            rs.getString("last_error_code"),
            rs.getString("last_error_message"),
            instant(rs, "created_at"),
            instant(rs, "updated_at"),
            rs.getLong("version"));

    // --- Module 8.4 Issue, Correction, Acknowledgment & Readiness Stale Queries ---

    public int findLatestCorrectionRevisionNumber(long collegeId, long candidateId, String partitionKey) {
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(correction_revision), 0) FROM result_correction_revision " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                Integer.class);
        return max == null ? 0 : max;
    }

    public Optional<CorrectionRevisionView> findCorrectionRevisionByIdempotencyKey(long collegeId, String idempotencyKey) {
        return jdbc.query(
                "SELECT * FROM result_correction_revision WHERE college_id = :c AND idempotency_key = :k",
                params("c", collegeId, "k", idempotencyKey),
                CORRECTION_REVISION_MAPPER).stream().findFirst();
    }

    public List<CorrectionRevisionView> listCorrectionRevisions(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_correction_revision " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part " +
                        "ORDER BY correction_revision ASC",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                CORRECTION_REVISION_MAPPER);
    }

    public List<CorrectionEntryView> listCorrectionEntries(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_correction_entry " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part " +
                        "ORDER BY id ASC",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                CORRECTION_ENTRY_MAPPER);
    }

    public List<CorrectionEntryView> listCorrectionEntriesByRevisionId(long collegeId, long correctionRevisionId) {
        return jdbc.query(
                "SELECT * FROM result_correction_entry " +
                        "WHERE college_id = :c AND correction_revision_id = :revId ORDER BY id ASC",
                params("c", collegeId, "revId", correctionRevisionId),
                CORRECTION_ENTRY_MAPPER);
    }

    public Optional<CorrectionEntryView> findLatestEntryForEffectiveKey(
            long collegeId, long candidateId, String partitionKey, String effectiveKey) {
        return jdbc.query(
                "SELECT * FROM result_correction_entry " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part AND effective_observation_key = :ek " +
                        "ORDER BY id DESC LIMIT 1",
                params("c", collegeId, "cand", candidateId, "part", partitionKey, "ek", effectiveKey),
                CORRECTION_ENTRY_MAPPER).stream().findFirst();
    }

    public long insertCorrectionRevision(
            long collegeId, long candidateId, String partitionKey, int correctionRevision,
            Integer parentCorrectionRevision, CorrectionSourceKind sourceKind, String reason,
            long actorUserId, String idempotencyKey, String previewDigest, String dependencyDigest, Instant createdAt) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_correction_revision " +
                        "(college_id, candidate_id, partition_key, correction_revision, parent_correction_revision, " +
                        "source_kind, reason, actor_user_id, idempotency_key, preview_digest, dependency_digest, created_at) " +
                        "VALUES (:c, :cand, :part, :rev, :parentRev, :kind, :reason, :actor, :idem, :prevDig, :depDig, :now)",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("rev", correctionRevision)
                        .addValue("parentRev", parentCorrectionRevision)
                        .addValue("kind", sourceKind.name())
                        .addValue("reason", reason)
                        .addValue("actor", actorUserId)
                        .addValue("idem", idempotencyKey)
                        .addValue("prevDig", previewDigest)
                        .addValue("depDig", dependencyDigest)
                        .addValue("now", ts(createdAt)),
                keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new AppException("CORRECTION_REVISION_INSERT_FAILED", "Failed to persist correction revision.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return key.longValue();
    }

    public long insertCorrectionEntry(
            long collegeId, long correctionRevisionId, long candidateId, String partitionKey,
            CorrectionOperation operation, String effectiveObservationKey, Long originalObservationId,
            Long priorCorrectionEntryId, ObservationScope observationScope, Long curriculumSubjectId,
            String subjectCode, String componentCode, MetricCode metricCode, String rawToken,
            BigDecimal normalizedDecimal, BigDecimal normalizedMaxDecimal, String gradeCode,
            String exceptionalStatus, BigDecimal assignedCredits, BigDecimal earnedCredits,
            BigDecimal eligibleCredits, Instant createdAt) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_correction_entry " +
                        "(college_id, correction_revision_id, candidate_id, partition_key, operation, effective_observation_key, " +
                        "original_observation_id, prior_correction_entry_id, observation_scope, curriculum_subject_id, " +
                        "subject_code, component_code, metric_code, raw_token, normalized_decimal, normalized_max_decimal, " +
                        "grade_code, exceptional_status, assigned_credits, earned_credits, eligible_credits, created_at) " +
                        "VALUES (:c, :revId, :cand, :part, :op, :ek, :origId, :priorId, :scope, :csId, " +
                        ":subj, :comp, :metric, :raw, :normDec, :normMax, :grade, :exc, :assCr, :earnCr, :eligCr, :now)",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("revId", correctionRevisionId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("op", operation.name())
                        .addValue("ek", effectiveObservationKey)
                        .addValue("origId", originalObservationId)
                        .addValue("priorId", priorCorrectionEntryId)
                        .addValue("scope", observationScope.name())
                        .addValue("csId", curriculumSubjectId)
                        .addValue("subj", subjectCode)
                        .addValue("comp", componentCode)
                        .addValue("metric", metricCode == null ? null : metricCode.name())
                        .addValue("raw", rawToken)
                        .addValue("normDec", normalizedDecimal)
                        .addValue("normMax", normalizedMaxDecimal)
                        .addValue("grade", gradeCode)
                        .addValue("exc", exceptionalStatus)
                        .addValue("assCr", assignedCredits)
                        .addValue("earnCr", earnedCredits)
                        .addValue("eligCr", eligibleCredits)
                        .addValue("now", ts(createdAt)),
                keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new AppException("CORRECTION_ENTRY_INSERT_FAILED", "Failed to persist correction entry.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return key.longValue();
    }

    public List<ValidationRunView> listValidationRuns(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_validation_run " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part " +
                        "ORDER BY id DESC",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                VALIDATION_RUN_MAPPER);
    }

    public List<ValidationIssueView> listIssuesFiltered(
            long collegeId, Long candidateId, String partitionKey,
            ValidationIssueSeverity severity, String issueCode, boolean currentOnly, int page, int size) {
        StringBuilder sql = new StringBuilder(
                "SELECT i.* FROM result_validation_issue i " +
                        "JOIN result_validation_run r ON r.id = i.validation_run_id AND r.college_id = i.college_id " +
                        "WHERE i.college_id = :c ");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("c", collegeId);
        appendIssueFilters(sql, p, candidateId, partitionKey, severity, issueCode, currentOnly);
        sql.append("ORDER BY i.id DESC LIMIT :lim OFFSET :off");
        p.addValue("lim", size).addValue("off", page * size);
        return jdbc.query(sql.toString(), p, ISSUE_MAPPER);
    }

    public long countIssuesFiltered(
            long collegeId, Long candidateId, String partitionKey,
            ValidationIssueSeverity severity, String issueCode, boolean currentOnly) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM result_validation_issue i " +
                        "JOIN result_validation_run r ON r.id = i.validation_run_id AND r.college_id = i.college_id " +
                        "WHERE i.college_id = :c ");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("c", collegeId);
        appendIssueFilters(sql, p, candidateId, partitionKey, severity, issueCode, currentOnly);
        Long total = jdbc.queryForObject(sql.toString(), p, Long.class);
        return total == null ? 0L : total;
    }

    private static void appendIssueFilters(
            StringBuilder sql, MapSqlParameterSource p, Long candidateId, String partitionKey,
            ValidationIssueSeverity severity, String issueCode, boolean currentOnly) {
        if (candidateId != null) {
            sql.append("AND i.candidate_id = :cand ");
            p.addValue("cand", candidateId);
        }
        if (partitionKey != null && !partitionKey.isBlank()) {
            sql.append("AND i.partition_key = :part ");
            p.addValue("part", partitionKey.trim());
        }
        if (severity != null) {
            sql.append("AND i.severity = :sev ");
            p.addValue("sev", severity.name());
        }
        if (issueCode != null && !issueCode.isBlank()) {
            sql.append("AND i.issue_code = :code ");
            p.addValue("code", issueCode.trim());
        }
        if (currentOnly) {
            sql.append("AND r.status = 'COMPLETED' AND r.id = (" +
                    "SELECT MAX(r2.id) FROM result_validation_run r2 " +
                    "WHERE r2.college_id = i.college_id AND r2.candidate_id = i.candidate_id " +
                    "AND r2.partition_key = i.partition_key AND r2.status = 'COMPLETED') ");
        }
    }

    public Optional<WarningAcknowledgmentView> findAcknowledgmentByIdempotencyKey(long collegeId, String idempotencyKey) {
        return jdbc.query(
                "SELECT * FROM result_warning_acknowledgment WHERE college_id = :c AND idempotency_key = :k",
                params("c", collegeId, "k", idempotencyKey),
                ACKNOWLEDGMENT_MAPPER).stream().findFirst();
    }

    public Optional<WarningAcknowledgmentView> findAcknowledgmentById(long collegeId, long ackId) {
        return jdbc.query(
                "SELECT * FROM result_warning_acknowledgment WHERE college_id = :c AND id = :id",
                params("c", collegeId, "id", ackId),
                ACKNOWLEDGMENT_MAPPER).stream().findFirst();
    }

    public Optional<WarningAcknowledgmentView> findActiveAcknowledgment(
            long collegeId, long candidateId, String partitionKey, String warningFingerprint) {
        return jdbc.query(
                "SELECT * FROM result_warning_acknowledgment " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part " +
                        "AND warning_fingerprint = :fp AND status = 'ACTIVE'",
                params("c", collegeId, "cand", candidateId, "part", partitionKey, "fp", warningFingerprint),
                ACKNOWLEDGMENT_MAPPER).stream().findFirst();
    }

    public List<WarningAcknowledgmentView> listAcknowledgments(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_warning_acknowledgment " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part " +
                        "ORDER BY created_at DESC, id DESC",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                ACKNOWLEDGMENT_MAPPER);
    }

    public long insertWarningAcknowledgment(
            long collegeId, long candidateId, String partitionKey, String warningFingerprint,
            long policyVersionId, String reason, long actorUserId, String idempotencyKey, Instant createdAt) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_warning_acknowledgment " +
                        "(college_id, candidate_id, partition_key, warning_fingerprint, policy_version_id, " +
                        "status, reason, actor_user_id, idempotency_key, created_at) " +
                        "VALUES (:c, :cand, :part, :fp, :pvId, 'ACTIVE', :reason, :actor, :idem, :now)",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("fp", warningFingerprint)
                        .addValue("pvId", policyVersionId)
                        .addValue("reason", reason)
                        .addValue("actor", actorUserId)
                        .addValue("idem", idempotencyKey)
                        .addValue("now", ts(createdAt)),
                keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new AppException("WARNING_ACK_INSERT_FAILED", "Failed to persist warning acknowledgment.",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return key.longValue();
    }

    public boolean revokeWarningAcknowledgment(
            long collegeId, long ackId, long expectedVersion, String revokedReason, long actorUserId, Instant now) {
        return jdbc.update(
                "UPDATE result_warning_acknowledgment " +
                        "SET status = 'REVOKED', revoked_reason = :reason, revoked_by_user_id = :actor, " +
                        "revoked_at = :now, version = version + 1 " +
                        "WHERE college_id = :c AND id = :id AND status = 'ACTIVE' AND version = :v",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("id", ackId)
                        .addValue("v", expectedVersion)
                        .addValue("reason", revokedReason)
                        .addValue("actor", actorUserId)
                        .addValue("now", ts(now))) == 1;
    }

    public boolean outboxTableExists() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'result_validation_outbox'",
                new MapSqlParameterSource(),
                Integer.class);
        return count != null && count > 0;
    }

    public int markReadinessStale(long collegeId, long candidateId, String partitionKey, Instant now) {
        return jdbc.update(
                "UPDATE result_partition_readiness " +
                        "SET readiness_state = 'STALE', updated_at = :now, version = version + 1 " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part AND readiness_state <> 'STALE'",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("now", ts(now)));
    }

    public Optional<PartitionReadinessView> findReadiness(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_partition_readiness " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                READINESS_MAPPER).stream().findFirst();
    }

    public Optional<PartitionReadinessView> findReadinessForUpdate(long collegeId, long candidateId, String partitionKey) {
        return jdbc.query(
                "SELECT * FROM result_partition_readiness " +
                        "WHERE college_id = :c AND candidate_id = :cand AND partition_key = :part FOR UPDATE",
                params("c", collegeId, "cand", candidateId, "part", partitionKey),
                READINESS_MAPPER).stream().findFirst();
    }

    public ValidationDashboardSummaryView fetchDashboardSummary(long collegeId, boolean autoWorkerEnabled) {
        MapSqlParameterSource p = new MapSqlParameterSource("c", collegeId);
        return jdbc.queryForObject(
                "SELECT " +
                        "COUNT(*) AS confirmed_cnt, " +
                        "COALESCE(SUM(CASE WHEN rpr.readiness_state = 'READY_FOR_PROCESSING' THEN 1 ELSE 0 END), 0) AS ready_cnt, " +
                        "COALESCE(SUM(CASE WHEN rpr.readiness_state = 'NOT_READY' THEN 1 ELSE 0 END), 0) AS not_ready_cnt, " +
                        "COALESCE(SUM(CASE WHEN rpr.readiness_state = 'STALE' THEN 1 ELSE 0 END), 0) AS stale_cnt, " +
                        "COALESCE(SUM(CASE WHEN rpr.id IS NULL THEN 1 ELSE 0 END), 0) AS unval_cnt, " +
                        "(SELECT COUNT(*) FROM result_validation_outbox WHERE college_id = :c AND status IN ('PENDING', 'PROCESSING')) AS pending_outbox, " +
                        "(SELECT COUNT(*) FROM result_validation_outbox WHERE college_id = :c AND status = 'FAILED') AS failed_outbox " +
                        "FROM (" +
                        "  SELECT DISTINCT rcr.college_id, rcr.candidate_id, rcr.partition_key " +
                        "  FROM result_confirmation_receipt rcr " +
                        "  WHERE rcr.college_id = :c AND rcr.outcome = 'CONFIRMED'" +
                        ") cp " +
                        "LEFT JOIN result_partition_readiness rpr " +
                        "  ON rpr.college_id = cp.college_id AND rpr.candidate_id = cp.candidate_id AND rpr.partition_key = cp.partition_key",
                p,
                (rs, i) -> new ValidationDashboardSummaryView(
                        rs.getInt("confirmed_cnt"),
                        rs.getInt("ready_cnt"),
                        rs.getInt("not_ready_cnt"),
                        rs.getInt("stale_cnt"),
                        rs.getInt("unval_cnt"),
                        rs.getInt("pending_outbox"),
                        rs.getInt("failed_outbox"),
                        autoWorkerEnabled));
    }

    public Page<ReadinessQueueRowView> listReadinessQueue(
            long collegeId, ReadinessState stateFilter, Long candidateIdFilter, String search, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("c", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (stateFilter != null) {
            where.append(" AND rpr.readiness_state = :st ");
            p.addValue("st", stateFilter.name());
        }
        if (candidateIdFilter != null) {
            where.append(" AND cp.candidate_id = :candId ");
            p.addValue("candId", candidateIdFilter);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (cp.partition_key LIKE :q OR COALESCE(st.full_name, '') LIKE :q " +
                    "OR COALESCE(st.student_code, '') LIKE :q OR COALESCE(rs.original_filename, rs.origin_reference, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }
        String fromClause =
                "FROM (" +
                        "  SELECT DISTINCT rcr.college_id, rcr.candidate_id, rcr.partition_key " +
                        "  FROM result_confirmation_receipt rcr " +
                        "  WHERE rcr.college_id = :c AND rcr.outcome = 'CONFIRMED'" +
                        ") cp " +
                        "JOIN result_candidate rc ON rc.id = cp.candidate_id AND rc.college_id = cp.college_id " +
                        "JOIN result_source rs ON rs.id = rc.source_id AND rs.college_id = rc.college_id " +
                        "LEFT JOIN students st ON st.id = rc.student_id AND st.college_id = rc.college_id " +
                        "LEFT JOIN result_exam_context rec ON rec.id = rc.exam_context_id AND rec.college_id = rc.college_id " +
                        "LEFT JOIN result_publication_release rel ON rel.id = rc.publication_release_id AND rel.college_id = rc.college_id " +
                        "LEFT JOIN result_policy_version rpv ON rpv.id = rc.policy_version_id AND rpv.college_id = rc.college_id " +
                        "LEFT JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                        "LEFT JOIN result_partition_readiness rpr ON rpr.college_id = cp.college_id " +
                        "  AND rpr.candidate_id = cp.candidate_id AND rpr.partition_key = cp.partition_key " +
                        "LEFT JOIN result_validation_run rvr ON rvr.id = rpr.validation_run_id AND rvr.college_id = rpr.college_id ";

        Long totalObj = jdbc.queryForObject("SELECT COUNT(*) " + fromClause + where, p, Long.class);
        long total = totalObj == null ? 0L : totalObj;
        if (total == 0) {
            return new Page<>(List.of(), page, size, 0L);
        }

        List<ReadinessQueueRowView> rows = jdbc.query(
                "SELECT cp.candidate_id, cp.partition_key, rc.source_kind, " +
                        "COALESCE(rs.original_filename, rs.origin_reference) AS source_ref, " +
                        "st.full_name, st.student_code, rec.session_code, rel.release_code, rp.name AS policy_name, " +
                        "COALESCE(rc.confirmed_revision, rc.current_revision) AS confirmed_rev, " +
                        "(SELECT COALESCE(MAX(corr.correction_revision), 0) FROM result_correction_revision corr " +
                        "  WHERE corr.college_id = cp.college_id AND corr.candidate_id = cp.candidate_id AND corr.partition_key = cp.partition_key) AS corr_rev, " +
                        "rpr.readiness_state, rvr.blocking_count, rvr.ack_required_warning_count, " +
                        "rpr.validation_run_id, rpr.validation_digest, rpr.dependency_digest, rpr.updated_at " +
                        fromClause + where +
                        "ORDER BY COALESCE(rpr.updated_at, rc.created_at) DESC, cp.candidate_id DESC, cp.partition_key ASC " +
                        "LIMIT :lim OFFSET :off",
                p,
                (rs, i) -> {
                    String rState = rs.getString("readiness_state");
                    return new ReadinessQueueRowView(
                            rs.getLong("candidate_id"),
                            rs.getString("partition_key"),
                            rs.getString("source_kind"),
                            rs.getString("source_ref"),
                            rs.getString("full_name"),
                            rs.getString("student_code"),
                            rs.getString("session_code"),
                            rs.getString("release_code"),
                            rs.getString("policy_name"),
                            rs.getInt("confirmed_rev"),
                            rs.getInt("corr_rev"),
                            rState == null ? null : ReadinessState.valueOf(rState),
                            rs.getObject("blocking_count", Integer.class),
                            rs.getObject("ack_required_warning_count", Integer.class),
                            rs.getObject("validation_run_id", Long.class),
                            rs.getString("validation_digest"),
                            rs.getString("dependency_digest"),
                            instant(rs, "updated_at"));
                });
        return new Page<>(rows, page, size, total);
    }

    public Page<ReadinessQueueRowView> listReadinessQueueFiltered(
            long collegeId,
            ReadinessState stateFilter,
            Long academicYearId,
            Long courseId,
            Long batchId,
            Long semesterId,
            Long examContextId,
            Long publicationReleaseId,
            String search,
            int page,
            int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("c", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (stateFilter != null) {
            where.append(" AND rpr.readiness_state = :st ");
            p.addValue("st", stateFilter.name());
        }
        if (academicYearId != null) {
            where.append(" AND rc.academic_year_id = :ayId ");
            p.addValue("ayId", academicYearId);
        }
        if (courseId != null) {
            where.append(" AND rc.course_id = :courseId ");
            p.addValue("courseId", courseId);
        }
        if (batchId != null) {
            where.append(" AND rc.batch_id = :batchId ");
            p.addValue("batchId", batchId);
        }
        if (semesterId != null) {
            where.append(" AND rc.semester_id = :semId ");
            p.addValue("semId", semesterId);
        }
        if (examContextId != null) {
            where.append(" AND rc.exam_context_id = :examId ");
            p.addValue("examId", examContextId);
        }
        if (publicationReleaseId != null) {
            where.append(" AND rc.publication_release_id = :relId ");
            p.addValue("relId", publicationReleaseId);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (cp.partition_key LIKE :q OR COALESCE(st.full_name, '') LIKE :q " +
                    "OR COALESCE(st.student_code, '') LIKE :q OR COALESCE(se.hall_ticket_number, '') LIKE :q " +
                    "OR COALESCE(rs.original_filename, rs.origin_reference, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }
        String fromClause =
                "FROM (" +
                        "  SELECT DISTINCT rcr.college_id, rcr.candidate_id, rcr.partition_key " +
                        "  FROM result_confirmation_receipt rcr " +
                        "  WHERE rcr.college_id = :c AND rcr.outcome = 'CONFIRMED'" +
                        ") cp " +
                        "JOIN result_candidate rc ON rc.id = cp.candidate_id AND rc.college_id = cp.college_id " +
                        "JOIN result_source rs ON rs.id = rc.source_id AND rs.college_id = rc.college_id " +
                        "LEFT JOIN student_enrollments se ON se.id = rc.enrollment_id AND se.college_id = rc.college_id " +
                        "LEFT JOIN students st ON st.id = rc.student_id AND st.college_id = rc.college_id " +
                        "LEFT JOIN result_exam_context rec ON rec.id = rc.exam_context_id AND rec.college_id = rc.college_id " +
                        "LEFT JOIN result_publication_release rel ON rel.id = rc.publication_release_id AND rel.college_id = rc.college_id " +
                        "LEFT JOIN result_policy_version rpv ON rpv.id = rc.policy_version_id AND rpv.college_id = rc.college_id " +
                        "LEFT JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                        "LEFT JOIN result_partition_readiness rpr ON rpr.college_id = cp.college_id " +
                        "  AND rpr.candidate_id = cp.candidate_id AND rpr.partition_key = cp.partition_key " +
                        "LEFT JOIN result_validation_run rvr ON rvr.id = rpr.validation_run_id AND rvr.college_id = rpr.college_id ";

        Long totalObj = jdbc.queryForObject("SELECT COUNT(*) " + fromClause + where, p, Long.class);
        long total = totalObj == null ? 0L : totalObj;
        if (total == 0) {
            return new Page<>(List.of(), page, size, 0L);
        }

        List<ReadinessQueueRowView> rows = jdbc.query(
                "SELECT cp.candidate_id, cp.partition_key, rc.source_kind, " +
                        "COALESCE(rs.original_filename, rs.origin_reference) AS source_ref, " +
                        "st.full_name, st.student_code, rec.session_code, rel.release_code, rp.name AS policy_name, " +
                        "COALESCE(rc.confirmed_revision, rc.current_revision) AS confirmed_rev, " +
                        "(SELECT COALESCE(MAX(corr.correction_revision), 0) FROM result_correction_revision corr " +
                        "  WHERE corr.college_id = cp.college_id AND corr.candidate_id = cp.candidate_id AND corr.partition_key = cp.partition_key) AS corr_rev, " +
                        "rpr.readiness_state, rvr.blocking_count, rvr.ack_required_warning_count, " +
                        "rpr.validation_run_id, rpr.validation_digest, rpr.dependency_digest, rpr.updated_at " +
                        fromClause + where +
                        "ORDER BY COALESCE(rpr.updated_at, rc.created_at) DESC, cp.candidate_id DESC, cp.partition_key ASC " +
                        "LIMIT :lim OFFSET :off",
                p,
                (rs, i) -> {
                    String rState = rs.getString("readiness_state");
                    return new ReadinessQueueRowView(
                            rs.getLong("candidate_id"),
                            rs.getString("partition_key"),
                            rs.getString("source_kind"),
                            rs.getString("source_ref"),
                            rs.getString("full_name"),
                            rs.getString("student_code"),
                            rs.getString("session_code"),
                            rs.getString("release_code"),
                            rs.getString("policy_name"),
                            rs.getInt("confirmed_rev"),
                            rs.getInt("corr_rev"),
                            rState == null ? null : ReadinessState.valueOf(rState),
                            rs.getObject("blocking_count", Integer.class),
                            rs.getObject("ack_required_warning_count", Integer.class),
                            rs.getObject("validation_run_id", Long.class),
                            rs.getString("validation_digest"),
                            rs.getString("dependency_digest"),
                            instant(rs, "updated_at"));
                });
        return new Page<>(rows, page, size, total);
    }

    public Page<ValidationOutboxView> listOutbox(
            long collegeId, ValidationOutboxStatus statusFilter, Long candidateIdFilter,
            String partitionKeyFilter, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE college_id = :c ");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("c", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (statusFilter != null) {
            where.append(" AND status = :st ");
            p.addValue("st", statusFilter.name());
        }
        if (candidateIdFilter != null) {
            where.append(" AND candidate_id = :candId ");
            p.addValue("candId", candidateIdFilter);
        }
        if (partitionKeyFilter != null && !partitionKeyFilter.isBlank()) {
            where.append(" AND partition_key = :part ");
            p.addValue("part", partitionKeyFilter.trim());
        }
        Long totalObj = jdbc.queryForObject("SELECT COUNT(*) FROM result_validation_outbox " + where, p, Long.class);
        long total = totalObj == null ? 0L : totalObj;
        if (total == 0) {
            return new Page<>(List.of(), page, size, 0L);
        }
        List<ValidationOutboxView> rows = jdbc.query(
                "SELECT * FROM result_validation_outbox " + where +
                        "ORDER BY updated_at DESC, id DESC LIMIT :lim OFFSET :off",
                p,
                OUTBOX_MAPPER);
        return new Page<>(rows, page, size, total);
    }

    public void upsertReadiness(
            long collegeId, long candidateId, String partitionKey, int candidateRevision,
            int correctionRevision, long requestGeneration, long validationRunId,
            long policyVersionId, String validationDigest, String dependencyDigest,
            ReadinessState state, Instant now) {
        jdbc.update(
                "INSERT INTO result_partition_readiness " +
                        "(college_id, candidate_id, partition_key, candidate_revision, correction_revision, " +
                        "request_generation, validation_run_id, policy_version_id, validation_digest, dependency_digest, " +
                        "readiness_state, updated_at) " +
                        "VALUES (:c, :cand, :part, :crev, :corrRev, :gen, :runId, :pvId, :vDig, :dDig, :state, :now) " +
                        "ON DUPLICATE KEY UPDATE " +
                        "candidate_revision = VALUES(candidate_revision), " +
                        "correction_revision = VALUES(correction_revision), " +
                        "request_generation = VALUES(request_generation), " +
                        "validation_run_id = VALUES(validation_run_id), " +
                        "policy_version_id = VALUES(policy_version_id), " +
                        "validation_digest = VALUES(validation_digest), " +
                        "dependency_digest = VALUES(dependency_digest), " +
                        "readiness_state = VALUES(readiness_state), " +
                        "updated_at = VALUES(updated_at), " +
                        "version = version + 1",
                new MapSqlParameterSource()
                        .addValue("c", collegeId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("crev", candidateRevision)
                        .addValue("corrRev", correctionRevision)
                        .addValue("gen", requestGeneration)
                        .addValue("runId", validationRunId)
                        .addValue("pvId", policyVersionId)
                        .addValue("vDig", validationDigest)
                        .addValue("dDig", dependencyDigest)
                        .addValue("state", state.name())
                        .addValue("now", ts(now)));
    }

    private static final RowMapper<PartitionReadinessView> READINESS_MAPPER = (rs, i) -> new PartitionReadinessView(
            rs.getLong("id"),
            rs.getLong("college_id"),
            rs.getLong("candidate_id"),
            rs.getString("partition_key"),
            rs.getInt("candidate_revision"),
            rs.getInt("correction_revision"),
            rs.getLong("request_generation"),
            rs.getLong("validation_run_id"),
            rs.getLong("policy_version_id"),
            rs.getString("validation_digest"),
            rs.getString("dependency_digest"),
            ReadinessState.valueOf(rs.getString("readiness_state")),
            instant(rs, "updated_at"),
            rs.getLong("version"));

    private static final RowMapper<ValidationRunView> VALIDATION_RUN_MAPPER = (rs, i) -> new ValidationRunView(
            rs.getLong("id"),
            rs.getLong("college_id"),
            rs.getLong("candidate_id"),
            rs.getString("partition_key"),
            rs.getInt("candidate_revision"),
            rs.getInt("correction_revision"),
            rs.getLong("request_generation"),
            rs.getObject("outbox_id", Long.class),
            rs.getLong("policy_version_id"),
            rs.getString("dependency_digest"),
            rs.getString("validation_digest"),
            ValidationRunStatus.valueOf(rs.getString("status")),
            rs.getInt("blocking_count"),
            rs.getInt("ack_required_warning_count"),
            rs.getInt("advisory_warning_count"),
            rs.getInt("info_count"),
            instant(rs, "executed_at"),
            rs.getLong("version"));

    private static final RowMapper<ValidationIssueView> ISSUE_MAPPER = (rs, i) -> {
        String wk = rs.getString("warning_kind");
        return new ValidationIssueView(
                rs.getLong("id"),
                rs.getLong("validation_run_id"),
                rs.getLong("candidate_id"),
                rs.getString("partition_key"),
                rs.getString("observation_ref"),
                rs.getString("issue_code"),
                ValidationIssueSeverity.valueOf(rs.getString("severity")),
                wk == null ? null : WarningKind.valueOf(wk),
                rs.getString("warning_fingerprint"),
                rs.getString("affected_scope"),
                rs.getString("message"),
                instant(rs, "created_at"));
    };

    private static final RowMapper<CorrectionRevisionView> CORRECTION_REVISION_MAPPER = (rs, i) -> new CorrectionRevisionView(
            rs.getLong("id"),
            rs.getLong("college_id"),
            rs.getLong("candidate_id"),
            rs.getString("partition_key"),
            rs.getInt("correction_revision"),
            rs.getObject("parent_correction_revision", Integer.class),
            CorrectionSourceKind.valueOf(rs.getString("source_kind")),
            rs.getString("reason"),
            rs.getLong("actor_user_id"),
            rs.getString("idempotency_key"),
            rs.getString("preview_digest"),
            rs.getString("dependency_digest"),
            instant(rs, "created_at"),
            rs.getLong("version"));

    private static final RowMapper<CorrectionEntryView> CORRECTION_ENTRY_MAPPER = (rs, i) -> {
        String metric = rs.getString("metric_code");
        return new CorrectionEntryView(
                rs.getLong("id"),
                rs.getLong("correction_revision_id"),
                rs.getLong("candidate_id"),
                rs.getString("partition_key"),
                CorrectionOperation.valueOf(rs.getString("operation")),
                rs.getString("effective_observation_key"),
                rs.getObject("original_observation_id", Long.class),
                rs.getObject("prior_correction_entry_id", Long.class),
                ObservationScope.valueOf(rs.getString("observation_scope")),
                rs.getObject("curriculum_subject_id", Long.class),
                rs.getString("subject_code"),
                rs.getString("component_code"),
                metric == null ? null : MetricCode.valueOf(metric),
                rs.getString("raw_token"),
                DecimalText.fromSql(rs.getBigDecimal("normalized_decimal")),
                DecimalText.fromSql(rs.getBigDecimal("normalized_max_decimal")),
                rs.getString("grade_code"),
                rs.getString("exceptional_status"),
                DecimalText.fromSql(rs.getBigDecimal("assigned_credits")),
                DecimalText.fromSql(rs.getBigDecimal("earned_credits")),
                DecimalText.fromSql(rs.getBigDecimal("eligible_credits")),
                instant(rs, "created_at"));
    };

    private static final RowMapper<WarningAcknowledgmentView> ACKNOWLEDGMENT_MAPPER = (rs, i) -> new WarningAcknowledgmentView(
            rs.getLong("id"),
            rs.getLong("college_id"),
            rs.getLong("candidate_id"),
            rs.getString("partition_key"),
            rs.getString("warning_fingerprint"),
            rs.getLong("policy_version_id"),
            AcknowledgmentStatus.valueOf(rs.getString("status")),
            rs.getString("reason"),
            rs.getLong("actor_user_id"),
            rs.getString("revoked_reason"),
            rs.getObject("revoked_by_user_id", Long.class),
            rs.getString("idempotency_key"),
            instant(rs, "created_at"),
            instant(rs, "revoked_at"),
            rs.getLong("version"));
}
