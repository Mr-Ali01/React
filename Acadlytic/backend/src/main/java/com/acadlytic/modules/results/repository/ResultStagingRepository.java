package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

@Repository
public class ResultStagingRepository {
    public record SourceRecord(
            long id,
            long collegeId,
            SourceKind sourceKind,
            SourceStatus sourceStatus,
            String originReference,
            String originalFilename,
            String mimeType,
            Long fileSizeBytes,
            String storageKey,
            String fileDigest,
            String mappingVersion,
            String mappingDigest,
            RetentionClass retentionClass,
            Instant lastActivityAt,
            Instant expiresAt,
            Instant bytesPurgedAt,
            long activeHoldCount,
            Instant createdAt,
            long version) {}

    public record CandidateRow(
            long id,
            long collegeId,
            long sourceId,
            SourceKind sourceKind,
            CandidateState lifecycleState,
            int currentRevision,
            Integer confirmedRevision,
            String currentPreviewDigest,
            String provisionalKey,
            Long enrollmentId,
            Long studentId,
            Long courseId,
            Long batchId,
            Long curriculumId,
            Long semesterId,
            Long academicYearId,
            Long authorityId,
            Long regulationId,
            Long authorityScopeId,
            Long examContextId,
            Long publicationReleaseId,
            Long policyVersionId,
            Instant lastActivityAt,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record ReceiptRow(
            long id,
            long candidateId,
            long candidateRevisionId,
            int revisionNumber,
            String partitionKey,
            String idempotencyKey,
            String requestDigest,
            String previewDigest,
            ReceiptOutcome outcome,
            int confirmedCount,
            int blockedCount,
            int skippedCount,
            ConfirmationReceiptView receiptView,
            Instant confirmedAt) {}

    public record EnrollmentRow(
            long id,
            long studentId,
            long courseId,
            long batchId,
            long curriculumId,
            long academicYearId,
            String lifecycleStatus) {}

    public record ExamContextRow(
            long id,
            long authorityScopeId,
            long batchId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            String sessionCode,
            String kind,
            LocalDate examDate) {}

    public record PublicationReleaseRow(
            long id,
            long examContextId,
            String releaseCode,
            LocalDate publishedOn,
            String coverageKind,
            String declaredCoverage) {}

    public record AllocatedSubjectDetail(
            long curriculumSubjectId,
            String subjectCode,
            String subjectName,
            String unitType,
            String requirementType,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passingMarks) {}

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public ResultStagingRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public long insertSource(long collegeId, SourceKind sourceKind, SourceStatus sourceStatus, String originReference,
                             String originalFilename, String mimeType, Long fileSizeBytes, String storageKey,
                             String fileDigest, String mappingVersion, String mappingDigest,
                             RetentionClass retentionClass, Instant lastActivityAt, Instant expiresAt,
                             Map<String, Object> metadata, long actorUserId, Instant createdAt) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("source_kind", sourceKind.name());
        fields.put("source_status", sourceStatus.name());
        fields.put("origin_reference", originReference);
        fields.put("original_filename", originalFilename);
        fields.put("mime_type", mimeType);
        fields.put("file_size_bytes", fileSizeBytes);
        fields.put("storage_key", storageKey);
        fields.put("file_digest", fileDigest);
        fields.put("mapping_version", mappingVersion);
        fields.put("mapping_digest", mappingDigest);
        fields.put("retention_class", retentionClass.name());
        fields.put("last_activity_at", time(lastActivityAt));
        fields.put("expires_at", time(expiresAt));
        fields.put("metadata_json", metadata == null ? null : encode(metadata));
        fields.put("created_by_user_id", actorUserId);
        fields.put("created_at", time(createdAt));
        return insert("result_source", fields);
    }

    public SourceRecord findSourceRecord(long collegeId, long sourceId) {
        return jdbc.query("""
                SELECT s.*,
                       (SELECT COUNT(*) FROM result_evidence_hold h
                        WHERE h.college_id=s.college_id AND h.source_id=s.id AND h.hold_status='ACTIVE'
                          AND (h.hold_until IS NULL OR h.hold_until > :now)) AS active_hold_count
                FROM result_source s
                WHERE s.college_id=:c AND s.id=:id
                """, params("c", collegeId, "id", sourceId, "now", time(Instant.now())), sourceMapper())
                .stream().findFirst().orElseThrow(() -> missing("Result source"));
    }

    public boolean touchSourceRetention(long collegeId, long sourceId, long expectedVersion,
                                        RetentionClass retentionClass, SourceStatus status,
                                        Instant lastActivityAt, Instant expiresAt) {
        return jdbc.update("""
                UPDATE result_source
                SET retention_class=:retention, source_status=:status,
                    last_activity_at=:activity, expires_at=:expires, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v
                """, params("c", collegeId, "id", sourceId, "v", expectedVersion,
                "retention", retentionClass.name(), "status", status.name(),
                "activity", time(lastActivityAt), "expires", time(expiresAt))) == 1;
    }

    public List<SourceRecord> findExpiredPurgeableSources(long collegeId, Instant now, int limit) {
        return jdbc.query("""
                SELECT s.*, 0 AS active_hold_count
                FROM result_source s
                WHERE s.college_id=:c AND s.bytes_purged_at IS NULL AND s.expires_at <= :now
                  AND NOT EXISTS (
                      SELECT 1 FROM result_evidence_hold h
                      WHERE h.college_id=s.college_id AND h.source_id=s.id AND h.hold_status='ACTIVE'
                        AND (h.hold_until IS NULL OR h.hold_until > :now)
                  )
                  AND NOT EXISTS (
                      SELECT 1 FROM result_candidate rc
                      WHERE rc.college_id=s.college_id AND rc.source_id=s.id AND rc.lifecycle_state='CONFIRMED'
                        AND s.retention_class <> 'CONFIRMED_SOURCE'
                  )
                ORDER BY s.expires_at, s.id
                LIMIT :limit
                """, params("c", collegeId, "now", time(now), "limit", limit), sourceMapper());
    }

    public int countExpiredHeldSources(long collegeId, Instant now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM result_source s
                WHERE s.college_id=:c AND s.bytes_purged_at IS NULL AND s.expires_at <= :now
                  AND EXISTS (
                      SELECT 1 FROM result_evidence_hold h
                      WHERE h.college_id=s.college_id AND h.source_id=s.id AND h.hold_status='ACTIVE'
                        AND (h.hold_until IS NULL OR h.hold_until > :now)
                  )
                """, params("c", collegeId, "now", time(now)), Integer.class);
        return count == null ? 0 : count;
    }

    public boolean markSourcePurged(long collegeId, long sourceId, long expectedVersion, Instant purgedAt) {
        return jdbc.update("""
                UPDATE result_source
                SET source_status='PURGED', bytes_purged_at=:purged, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND bytes_purged_at IS NULL
                """, params("c", collegeId, "id", sourceId, "v", expectedVersion, "purged", time(purgedAt))) == 1;
    }

    public long insertCandidate(long collegeId, long sourceId, SourceKind sourceKind, CandidateState state,
                                int currentRevision, String previewDigest, String provisionalKey,
                                Long enrollmentId, Long studentId, Long courseId, Long batchId,
                                Long curriculumId, Long semesterId, Long academicYearId,
                                Long authorityId, Long regulationId, Long authorityScopeId,
                                Long examContextId, Long publicationReleaseId, Long policyVersionId,
                                Instant lastActivityAt, Instant expiresAt, long actorUserId, Instant now) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("source_id", sourceId);
        fields.put("source_kind", sourceKind.name());
        fields.put("lifecycle_state", state.name());
        fields.put("current_revision", currentRevision);
        fields.put("current_preview_digest", previewDigest);
        fields.put("provisional_key", provisionalKey);
        fields.put("enrollment_id", enrollmentId);
        fields.put("student_id", studentId);
        fields.put("course_id", courseId);
        fields.put("batch_id", batchId);
        fields.put("curriculum_id", curriculumId);
        fields.put("semester_id", semesterId);
        fields.put("academic_year_id", academicYearId);
        fields.put("authority_id", authorityId);
        fields.put("regulation_id", regulationId);
        fields.put("authority_scope_id", authorityScopeId);
        fields.put("exam_context_id", examContextId);
        fields.put("publication_release_id", publicationReleaseId);
        fields.put("policy_version_id", policyVersionId);
        fields.put("last_activity_at", time(lastActivityAt));
        fields.put("expires_at", time(expiresAt));
        fields.put("created_by_user_id", actorUserId);
        fields.put("created_at", time(now));
        fields.put("updated_at", time(now));
        return insert("result_candidate", fields);
    }

    public CandidateRow findCandidate(long collegeId, long candidateId) {
        return jdbc.query("SELECT * FROM result_candidate WHERE college_id=:c AND id=:id",
                params("c", collegeId, "id", candidateId), candidateMapper())
                .stream().findFirst().orElseThrow(() -> missing("Result candidate"));
    }

    public Page<CandidateSummary> listCandidates(long collegeId, CandidateState state, Long sourceId, int page, int size) {
        return listCandidatesFiltered(collegeId, state, sourceId, null, page, size);
    }

    public Page<CandidateSummary> listManualDrafts(long collegeId, CandidateState state, int page, int size) {
        return listCandidatesFiltered(collegeId, state, null, SourceKind.MANUAL, page, size);
    }

    private Page<CandidateSummary> listCandidatesFiltered(long collegeId, CandidateState state, Long sourceId,
                                                          SourceKind sourceKind, int page, int size) {
        StringBuilder filter = new StringBuilder(" FROM result_candidate c WHERE c.college_id=:c");
        Map<String, Object> bindings = params("c", collegeId);
        if (state != null) {
            filter.append(" AND c.lifecycle_state=:state");
            bindings.put("state", state.name());
        }
        if (sourceId != null) {
            filter.append(" AND c.source_id=:sourceId");
            bindings.put("sourceId", sourceId);
        }
        if (sourceKind != null) {
            filter.append(" AND c.source_kind=:sourceKind");
            bindings.put("sourceKind", sourceKind.name());
        }
        long total = jdbc.queryForObject("SELECT COUNT(*)" + filter, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        List<CandidateSummary> items = jdbc.query("""
                SELECT c.*,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER') AS blocker_count,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER' AND i.blocking_stage='CONFIRMATION') AS confirmation_blocker_count,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER' AND i.blocking_stage='PHASE_08_VALIDATION') AS phase08_blocker_count
                """ + filter + " ORDER BY c.updated_at DESC, c.id DESC LIMIT :limit OFFSET :offset",
                bindings, candidateSummaryMapper());
        return new Page<>(items, page, size, total);
    }

    public CandidateSummary findCandidateSummary(long collegeId, long candidateId) {
        return jdbc.query("""
                SELECT c.*,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER') AS blocker_count,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER' AND i.blocking_stage='CONFIRMATION') AS confirmation_blocker_count,
                       (SELECT COUNT(*) FROM result_candidate_revision r
                        JOIN result_issue i ON i.college_id=r.college_id AND i.candidate_revision_id=r.id
                        WHERE r.college_id=c.college_id AND r.candidate_id=c.id AND r.revision_number=c.current_revision
                          AND i.severity='BLOCKER' AND i.blocking_stage='PHASE_08_VALIDATION') AS phase08_blocker_count
                FROM result_candidate c
                WHERE c.college_id=:c AND c.id=:id
                """, params("c", collegeId, "id", candidateId), candidateSummaryMapper())
                .stream().findFirst().orElseThrow(() -> missing("Result candidate"));
    }

    public boolean updateCandidateHead(long collegeId, long candidateId, long expectedVersion,
                                       CandidateState state, int currentRevision, String previewDigest,
                                       String provisionalKey, Long enrollmentId, Long studentId, Long courseId,
                                       Long batchId, Long curriculumId, Long semesterId, Long academicYearId,
                                       Long authorityId, Long regulationId, Long authorityScopeId,
                                       Long examContextId, Long publicationReleaseId, Long policyVersionId,
                                       Instant lastActivityAt, Instant expiresAt, Instant updatedAt) {
        Map<String, Object> bindings = new LinkedHashMap<>();
        bindings.put("c", collegeId);
        bindings.put("id", candidateId);
        bindings.put("v", expectedVersion);
        bindings.put("state", state.name());
        bindings.put("rev", currentRevision);
        bindings.put("digest", previewDigest);
        bindings.put("prov", provisionalKey);
        bindings.put("enrollment", enrollmentId);
        bindings.put("student", studentId);
        bindings.put("course", courseId);
        bindings.put("batch", batchId);
        bindings.put("curriculum", curriculumId);
        bindings.put("semester", semesterId);
        bindings.put("year", academicYearId);
        bindings.put("authority", authorityId);
        bindings.put("regulation", regulationId);
        bindings.put("scope", authorityScopeId);
        bindings.put("exam", examContextId);
        bindings.put("release", publicationReleaseId);
        bindings.put("policy", policyVersionId);
        bindings.put("activity", time(lastActivityAt));
        bindings.put("expires", time(expiresAt));
        bindings.put("updated", time(updatedAt));
        return jdbc.update("""
                UPDATE result_candidate
                SET lifecycle_state=:state, current_revision=:rev, current_preview_digest=:digest,
                    provisional_key=:prov, enrollment_id=:enrollment, student_id=:student, course_id=:course,
                    batch_id=:batch, curriculum_id=:curriculum, semester_id=:semester, academic_year_id=:year,
                    authority_id=:authority, regulation_id=:regulation, authority_scope_id=:scope,
                    exam_context_id=:exam, publication_release_id=:release, policy_version_id=:policy,
                    last_activity_at=:activity, expires_at=:expires, updated_at=:updated, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND lifecycle_state IN ('DRAFT','PREVIEW','PARTIALLY_CONFIRMED')
                """, bindings) == 1;
    }

    public boolean markCandidateConfirmed(long collegeId, long candidateId, long expectedVersion,
                                          CandidateState targetState, int confirmedRevision, Instant now, Instant expiresAt) {
        return jdbc.update("""
                UPDATE result_candidate
                SET lifecycle_state=:state, confirmed_revision=:rev,
                    last_activity_at=:now, expires_at=:expires, updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND current_revision=:rev
                  AND lifecycle_state IN ('DRAFT','PREVIEW','PARTIALLY_CONFIRMED')
                """, params("c", collegeId, "id", candidateId, "v", expectedVersion,
                "state", targetState.name(), "rev", confirmedRevision, "now", time(now), "expires", time(expiresAt))) == 1;
    }

    public List<String> findConfirmedPartitions(long collegeId, long candidateId) {
        return jdbc.queryForList("""
                SELECT confirmed_partition_key
                FROM result_confirmation_receipt
                WHERE college_id=:c AND candidate_id=:cid AND confirmed_partition_key IS NOT NULL
                ORDER BY id
                """, params("c", collegeId, "cid", candidateId), String.class);
    }

    public boolean markCandidateExpired(long collegeId, long candidateId, long expectedVersion, Instant now) {
        return jdbc.update("""
                UPDATE result_candidate
                SET lifecycle_state='EXPIRED', updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND lifecycle_state IN ('DRAFT','PREVIEW')
                """, params("c", collegeId, "id", candidateId, "v", expectedVersion, "now", time(now))) == 1;
    }

    public boolean markCandidateDiscarded(long collegeId, long candidateId, long expectedVersion, Instant now) {
        return jdbc.update("""
                UPDATE result_candidate
                SET lifecycle_state='DISCARDED', updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND source_kind='MANUAL'
                  AND lifecycle_state IN ('DRAFT','PREVIEW')
                """, params("c", collegeId, "id", candidateId, "v", expectedVersion, "now", time(now))) == 1;
    }

    public List<AllocatedSubjectDetail> findAllocatedSubjectsWithDetails(long collegeId, long enrollmentId, long semesterId) {
        return jdbc.query("""
                SELECT ssa.curriculum_subject_id, ssa.snapshot_subject_code, ssa.snapshot_subject_name,
                       ssa.snapshot_unit_type, ssa.snapshot_requirement_type, ssa.snapshot_credits,
                       ssa.snapshot_max_marks, ssa.snapshot_passing_marks
                FROM student_subject_allocations ssa
                JOIN student_semester_enrollments sse
                  ON sse.college_id=ssa.college_id AND sse.id=ssa.semester_enrollment_id
                WHERE ssa.college_id=:c AND sse.enrollment_id=:eid AND sse.semester_id=:sid
                  AND ssa.status='ALLOCATED'
                ORDER BY ssa.curriculum_subject_id
                """, params("c", collegeId, "eid", enrollmentId, "sid", semesterId),
                (row, i) -> new AllocatedSubjectDetail(
                        row.getLong("curriculum_subject_id"),
                        row.getString("snapshot_subject_code"),
                        row.getString("snapshot_subject_name"),
                        row.getString("snapshot_unit_type"),
                        row.getString("snapshot_requirement_type"),
                        row.getBigDecimal("snapshot_credits"),
                        row.getBigDecimal("snapshot_max_marks"),
                        row.getBigDecimal("snapshot_passing_marks")));
    }

    public List<CandidateRow> findExpiredCandidates(long collegeId, Instant now, int limit) {
        return jdbc.query("""
                SELECT c.*
                FROM result_candidate c
                WHERE c.college_id=:c AND c.lifecycle_state IN ('DRAFT','PREVIEW') AND c.expires_at <= :now
                  AND NOT EXISTS (
                      SELECT 1 FROM result_evidence_hold h
                      WHERE h.college_id=c.college_id AND h.source_id=c.source_id AND h.hold_status='ACTIVE'
                        AND (h.hold_until IS NULL OR h.hold_until > :now)
                  )
                ORDER BY c.expires_at, c.id
                LIMIT :limit
                """, params("c", collegeId, "now", time(now), "limit", limit), candidateMapper());
    }

    public long insertRevision(long collegeId, long candidateId, int revisionNumber, long sourceId,
                               String previewDigest, String dependencyDigest, String mappingVersion,
                               String mappingDigest, String declaredCoverage, Map<String, Object> context,
                               PolicyBinding policyBinding, Map<String, Object> rawPayload,
                               Map<String, Object> normalizedPayload, long actorUserId, Instant createdAt) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("candidate_id", candidateId);
        fields.put("revision_number", revisionNumber);
        fields.put("source_id", sourceId);
        fields.put("preview_digest", previewDigest);
        fields.put("dependency_digest", dependencyDigest);
        fields.put("mapping_version", mappingVersion);
        fields.put("mapping_digest", mappingDigest);
        fields.put("declared_coverage", declaredCoverage);
        fields.put("context_json", encode(context));
        fields.put("policy_binding_json", policyBinding == null ? null : encode(policyBinding));
        fields.put("raw_payload_json", encode(rawPayload));
        fields.put("normalized_payload_json", encode(normalizedPayload));
        fields.put("frozen", false);
        fields.put("created_by_user_id", actorUserId);
        fields.put("created_at", time(createdAt));
        return insert("result_candidate_revision", fields);
    }

    public CandidateRevisionView findRevision(long collegeId, long candidateId, int revisionNumber) {
        return jdbc.query("""
                SELECT * FROM result_candidate_revision
                WHERE college_id=:c AND candidate_id=:cid AND revision_number=:rev
                """, params("c", collegeId, "cid", candidateId, "rev", revisionNumber),
                (row, i) -> new CandidateRevisionView(
                        row.getLong("id"),
                        row.getInt("revision_number"),
                        row.getLong("source_id"),
                        row.getString("preview_digest"),
                        row.getString("dependency_digest"),
                        row.getString("mapping_version"),
                        row.getString("mapping_digest"),
                        row.getString("declared_coverage"),
                        decode(row.getString("context_json"), MAP_TYPE),
                        row.getString("policy_binding_json") == null ? null
                                : decode(row.getString("policy_binding_json"), PolicyBinding.class),
                        row.getBoolean("frozen"),
                        instant(row, "created_at")))
                .stream().findFirst().orElseThrow(() -> missing("Candidate revision"));
    }

    public boolean freezeRevision(long collegeId, long candidateId, long revisionId) {
        return jdbc.update("""
                UPDATE result_candidate_revision
                SET frozen=TRUE
                WHERE college_id=:c AND candidate_id=:cid AND id=:rid
                """, params("c", collegeId, "cid", candidateId, "rid", revisionId)) == 1;
    }

    public List<CandidateRow> findByProvisionalKey(long collegeId, String provisionalKey, long excludeCandidateId) {
        if (provisionalKey == null || provisionalKey.isBlank()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT * FROM result_candidate
                WHERE college_id=:c AND provisional_key=:pk AND id <> :exclude
                  AND lifecycle_state NOT IN ('EXPIRED','DISCARDED')
                ORDER BY id DESC
                LIMIT 20
                """, params("c", collegeId, "pk", provisionalKey, "exclude", excludeCandidateId), candidateMapper());
    }

    public long insertObservation(long collegeId, long candidateId, long revisionId, String partitionKey,
                                  ObservationScope scope, UnitType unitType, Long curriculumSubjectId,
                                  String subjectCode, String componentCode, MetricCode metricCode,
                                  String sourceCoordinate, String rawToken, RawValueType rawValueType,
                                  ValueDisposition valueDisposition, BigDecimal normalizedDecimal,
                                  BigDecimal normalizedMaxDecimal, String normalizedText,
                                  BigDecimal assignedCredits, BigDecimal earnedCredits,
                                  BigDecimal eligibleCredits, Map<String, Object> derivedIntent,
                                  String academicScopeKey) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("candidate_id", candidateId);
        fields.put("candidate_revision_id", revisionId);
        fields.put("partition_key", partitionKey);
        fields.put("observation_scope", scope.name());
        fields.put("unit_type", unitType == null ? null : unitType.name());
        fields.put("curriculum_subject_id", curriculumSubjectId);
        fields.put("subject_code", subjectCode);
        fields.put("component_code", componentCode);
        fields.put("metric_code", metricCode == null ? null : metricCode.name());
        fields.put("source_coordinate", sourceCoordinate);
        fields.put("raw_token", rawToken);
        fields.put("raw_value_type", rawValueType.name());
        fields.put("value_disposition", valueDisposition.name());
        fields.put("normalized_decimal", normalizedDecimal);
        fields.put("normalized_max_decimal", normalizedMaxDecimal);
        fields.put("normalized_text", normalizedText);
        fields.put("assigned_credits", assignedCredits);
        fields.put("earned_credits", earnedCredits);
        fields.put("eligible_credits", eligibleCredits);
        fields.put("derived_intent_json", derivedIntent == null ? null : encode(derivedIntent));
        fields.put("academic_scope_key", academicScopeKey);
        return insert("result_observation", fields);
    }

    public List<ObservationView> listObservations(long collegeId, long revisionId) {
        return jdbc.query("""
                SELECT * FROM result_observation
                WHERE college_id=:c AND candidate_revision_id=:rid
                ORDER BY id
                """, params("c", collegeId, "rid", revisionId),
                (row, i) -> new ObservationView(
                        row.getLong("id"),
                        row.getString("partition_key"),
                        ObservationScope.valueOf(row.getString("observation_scope")),
                        row.getString("unit_type") == null ? null : UnitType.valueOf(row.getString("unit_type")),
                        row.getObject("curriculum_subject_id", Long.class),
                        row.getString("subject_code"),
                        row.getString("component_code"),
                        row.getString("metric_code") == null ? null : MetricCode.valueOf(row.getString("metric_code")),
                        row.getString("source_coordinate"),
                        row.getString("raw_token"),
                        RawValueType.valueOf(row.getString("raw_value_type")),
                        ValueDisposition.valueOf(row.getString("value_disposition")),
                        DecimalText.fromSql(row.getBigDecimal("normalized_decimal")),
                        DecimalText.fromSql(row.getBigDecimal("normalized_max_decimal")),
                        row.getString("normalized_text"),
                        DecimalText.fromSql(row.getBigDecimal("assigned_credits")),
                        DecimalText.fromSql(row.getBigDecimal("earned_credits")),
                        DecimalText.fromSql(row.getBigDecimal("eligible_credits")),
                        row.getString("derived_intent_json") == null ? null
                                : decode(row.getString("derived_intent_json"), MAP_TYPE),
                        row.getString("academic_scope_key")));
    }

    public long insertIssue(long collegeId, long candidateId, long revisionId, Long observationId,
                            String partitionKey, String issueCode, IssueSeverity severity,
                            BlockingStage blockingStage, String affectedScope, String sourceCoordinate,
                            String message, Map<String, Object> details, Instant createdAt) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("candidate_id", candidateId);
        fields.put("candidate_revision_id", revisionId);
        fields.put("observation_id", observationId);
        fields.put("partition_key", partitionKey);
        fields.put("issue_code", issueCode);
        fields.put("severity", severity.name());
        fields.put("blocking_stage", blockingStage.name());
        fields.put("affected_scope", affectedScope);
        fields.put("source_coordinate", sourceCoordinate);
        fields.put("message", message);
        fields.put("details_json", details == null ? null : encode(details));
        fields.put("issue_status", IssueStatus.OPEN.name());
        fields.put("created_at", time(createdAt));
        return insert("result_issue", fields);
    }

    public List<IssueView> listIssues(long collegeId, long revisionId) {
        return jdbc.query("""
                SELECT * FROM result_issue
                WHERE college_id=:c AND candidate_revision_id=:rid
                ORDER BY id
                """, params("c", collegeId, "rid", revisionId),
                (row, i) -> new IssueView(
                        row.getLong("id"),
                        row.getObject("observation_id", Long.class),
                        row.getString("partition_key"),
                        row.getString("issue_code"),
                        IssueSeverity.valueOf(row.getString("severity")),
                        BlockingStage.valueOf(row.getString("blocking_stage")),
                        row.getString("affected_scope"),
                        row.getString("source_coordinate"),
                        row.getString("message"),
                        row.getString("details_json") == null ? null
                                : decode(row.getString("details_json"), MAP_TYPE),
                        IssueStatus.valueOf(row.getString("issue_status")),
                        instant(row, "created_at")));
    }

    public List<ReceiptRow> findReceiptsByIdempotencyKey(long collegeId, String idempotencyKey) {
        return jdbc.query("""
                SELECT r.*, rv.revision_number
                FROM result_confirmation_receipt r
                JOIN result_candidate_revision rv ON rv.college_id=r.college_id AND rv.id=r.candidate_revision_id
                WHERE r.college_id=:c AND r.idempotency_key=:key
                ORDER BY r.is_primary_receipt DESC, r.id
                """, params("c", collegeId, "key", idempotencyKey), receiptMapper());
    }

    public List<ReceiptRow> findReceiptsByCandidate(long collegeId, long candidateId) {
        return jdbc.query("""
                SELECT r.*, rv.revision_number
                FROM result_confirmation_receipt r
                JOIN result_candidate_revision rv ON rv.college_id=r.college_id AND rv.id=r.candidate_revision_id
                WHERE r.college_id=:c AND r.candidate_id=:cid
                ORDER BY r.confirmed_at DESC, r.id DESC
                """, params("c", collegeId, "cid", candidateId), receiptMapper());
    }

    public long insertReceipt(long collegeId, long candidateId, long revisionId, String partitionKey,
                              String idempotencyKey, boolean isPrimaryReceipt, String requestDigest, String previewDigest,
                              ReceiptOutcome outcome, int confirmedCount, int blockedCount, int skippedCount,
                              ConfirmationReceiptView receiptView, long actorUserId, Instant confirmedAt) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("candidate_id", candidateId);
        fields.put("candidate_revision_id", revisionId);
        fields.put("partition_key", partitionKey);
        fields.put("idempotency_key", idempotencyKey);
        fields.put("is_primary_receipt", isPrimaryReceipt);
        fields.put("request_digest", requestDigest);
        fields.put("preview_digest", previewDigest);
        fields.put("outcome", outcome.name());
        fields.put("confirmed_count", confirmedCount);
        fields.put("blocked_count", blockedCount);
        fields.put("skipped_count", skippedCount);
        fields.put("receipt_json", encode(receiptView));
        fields.put("actor_user_id", actorUserId);
        fields.put("confirmed_at", time(confirmedAt));
        return insert("result_confirmation_receipt", fields);
    }

    public long insertHold(long collegeId, long sourceId, String reason, Instant holdUntil,
                           long actorUserId, Instant placedAt) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("source_id", sourceId);
        fields.put("hold_status", HoldStatus.ACTIVE.name());
        fields.put("reason", reason);
        fields.put("hold_until", holdUntil == null ? null : time(holdUntil));
        fields.put("placed_by_user_id", actorUserId);
        fields.put("placed_at", time(placedAt));
        return insert("result_evidence_hold", fields);
    }

    public EvidenceHoldView findHold(long collegeId, long holdId) {
        return jdbc.query("SELECT * FROM result_evidence_hold WHERE college_id=:c AND id=:id",
                params("c", collegeId, "id", holdId), holdMapper())
                .stream().findFirst().orElseThrow(() -> missing("Evidence hold"));
    }

    public List<EvidenceHoldView> listHoldsForSource(long collegeId, long sourceId) {
        return jdbc.query("SELECT * FROM result_evidence_hold WHERE college_id=:c AND source_id=:sid ORDER BY id DESC",
                params("c", collegeId, "sid", sourceId), holdMapper());
    }

    public boolean hasActiveHold(long collegeId, long sourceId, Instant now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM result_evidence_hold
                WHERE college_id=:c AND source_id=:sid AND hold_status='ACTIVE'
                  AND (hold_until IS NULL OR hold_until > :now)
                """, params("c", collegeId, "sid", sourceId, "now", time(now)), Integer.class);
        return count != null && count > 0;
    }

    public boolean releaseHold(long collegeId, long holdId, long expectedVersion, long actorUserId,
                               Instant releasedAt, String releaseReason) {
        return jdbc.update("""
                UPDATE result_evidence_hold
                SET hold_status='RELEASED', released_by_user_id=:actor, released_at=:now,
                    release_reason=:reason, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND hold_status='ACTIVE'
                """, params("c", collegeId, "id", holdId, "v", expectedVersion, "actor", actorUserId,
                "now", time(releasedAt), "reason", releaseReason)) == 1;
    }

    public EnrollmentRow findEnrollment(long collegeId, long enrollmentId) {
        return jdbc.query("""
                SELECT id, student_id, course_id, batch_id, curriculum_id, academic_year_id, lifecycle_status
                FROM student_enrollments
                WHERE college_id=:c AND id=:id
                """, params("c", collegeId, "id", enrollmentId),
                (row, i) -> new EnrollmentRow(
                        row.getLong("id"),
                        row.getLong("student_id"),
                        row.getLong("course_id"),
                        row.getLong("batch_id"),
                        row.getLong("curriculum_id"),
                        row.getLong("academic_year_id"),
                        row.getString("lifecycle_status")))
                .stream().findFirst().orElse(null);
    }

    public ExamContextRow findExamContext(long collegeId, long examContextId) {
        return jdbc.query("""
                SELECT id, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id,
                       session_code, kind, exam_date
                FROM result_exam_context
                WHERE college_id=:c AND id=:id
                """, params("c", collegeId, "id", examContextId),
                (row, i) -> new ExamContextRow(
                        row.getLong("id"),
                        row.getLong("authority_scope_id"),
                        row.getLong("batch_id"),
                        row.getLong("curriculum_id"),
                        row.getLong("semester_id"),
                        row.getLong("academic_year_id"),
                        row.getString("session_code"),
                        row.getString("kind"),
                        row.getObject("exam_date", LocalDate.class)))
                .stream().findFirst().orElse(null);
    }

    public PublicationReleaseRow findPublicationRelease(long collegeId, long examContextId, long releaseId) {
        return jdbc.query("""
                SELECT id, exam_context_id, release_code, published_on, coverage_kind, declared_coverage
                FROM result_publication_release
                WHERE college_id=:c AND exam_context_id=:exam AND id=:id
                """, params("c", collegeId, "exam", examContextId, "id", releaseId),
                (row, i) -> new PublicationReleaseRow(
                        row.getLong("id"),
                        row.getLong("exam_context_id"),
                        row.getString("release_code"),
                        row.getObject("published_on", LocalDate.class),
                        row.getString("coverage_kind"),
                        row.getString("declared_coverage")))
                .stream().findFirst().orElse(null);
    }

    public boolean hasHistoricalPlacement(long collegeId, long enrollmentId, long semesterId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM student_semester_enrollments
                WHERE college_id=:c AND enrollment_id=:eid AND semester_id=:sid
                """, params("c", collegeId, "eid", enrollmentId, "sid", semesterId), Integer.class);
        return count != null && count > 0;
    }

    public List<Long> findAllocatedSubjectIds(long collegeId, long enrollmentId, long semesterId) {
        return jdbc.queryForList("""
                SELECT ssa.curriculum_subject_id
                FROM student_subject_allocations ssa
                JOIN student_semester_enrollments sse
                  ON sse.college_id=ssa.college_id AND sse.id=ssa.semester_enrollment_id
                WHERE ssa.college_id=:c AND sse.enrollment_id=:eid AND sse.semester_id=:sid
                  AND ssa.status='ALLOCATED'
                ORDER BY ssa.curriculum_subject_id
                """, params("c", collegeId, "eid", enrollmentId, "sid", semesterId), Long.class);
    }

    public boolean isSubjectInCurriculum(long collegeId, long curriculumId, long semesterId, long curriculumSubjectId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM curriculum_subjects
                WHERE college_id=:c AND curriculum_id=:curr AND semester_id=:sem AND id=:csid
                """, params("c", collegeId, "curr", curriculumId, "sem", semesterId, "csid", curriculumSubjectId),
                Integer.class);
        return count != null && count > 0;
    }

    private RowMapper<SourceRecord> sourceMapper() {
        return (row, i) -> new SourceRecord(
                row.getLong("id"),
                row.getLong("college_id"),
                SourceKind.valueOf(row.getString("source_kind")),
                SourceStatus.valueOf(row.getString("source_status")),
                row.getString("origin_reference"),
                row.getString("original_filename"),
                row.getString("mime_type"),
                row.getObject("file_size_bytes", Long.class),
                row.getString("storage_key"),
                row.getString("file_digest"),
                row.getString("mapping_version"),
                row.getString("mapping_digest"),
                RetentionClass.valueOf(row.getString("retention_class")),
                instant(row, "last_activity_at"),
                instant(row, "expires_at"),
                nullableInstant(row, "bytes_purged_at"),
                row.getLong("active_hold_count"),
                instant(row, "created_at"),
                row.getLong("version"));
    }

    private RowMapper<CandidateRow> candidateMapper() {
        return (row, i) -> new CandidateRow(
                row.getLong("id"),
                row.getLong("college_id"),
                row.getLong("source_id"),
                SourceKind.valueOf(row.getString("source_kind")),
                CandidateState.valueOf(row.getString("lifecycle_state")),
                row.getInt("current_revision"),
                row.getObject("confirmed_revision", Integer.class),
                row.getString("current_preview_digest"),
                row.getString("provisional_key"),
                row.getObject("enrollment_id", Long.class),
                row.getObject("student_id", Long.class),
                row.getObject("course_id", Long.class),
                row.getObject("batch_id", Long.class),
                row.getObject("curriculum_id", Long.class),
                row.getObject("semester_id", Long.class),
                row.getObject("academic_year_id", Long.class),
                row.getObject("authority_id", Long.class),
                row.getObject("regulation_id", Long.class),
                row.getObject("authority_scope_id", Long.class),
                row.getObject("exam_context_id", Long.class),
                row.getObject("publication_release_id", Long.class),
                row.getObject("policy_version_id", Long.class),
                instant(row, "last_activity_at"),
                instant(row, "expires_at"),
                instant(row, "created_at"),
                instant(row, "updated_at"),
                row.getLong("version"));
    }

    private RowMapper<CandidateSummary> candidateSummaryMapper() {
        return (row, i) -> new CandidateSummary(
                row.getLong("id"),
                row.getLong("source_id"),
                SourceKind.valueOf(row.getString("source_kind")),
                CandidateState.valueOf(row.getString("lifecycle_state")),
                row.getInt("current_revision"),
                row.getObject("confirmed_revision", Integer.class),
                row.getString("current_preview_digest"),
                row.getString("provisional_key"),
                row.getObject("enrollment_id", Long.class),
                row.getObject("student_id", Long.class),
                row.getObject("course_id", Long.class),
                row.getObject("batch_id", Long.class),
                row.getObject("curriculum_id", Long.class),
                row.getObject("semester_id", Long.class),
                row.getObject("academic_year_id", Long.class),
                row.getObject("authority_scope_id", Long.class),
                row.getObject("exam_context_id", Long.class),
                row.getObject("publication_release_id", Long.class),
                row.getObject("policy_version_id", Long.class),
                row.getLong("blocker_count"),
                row.getLong("confirmation_blocker_count"),
                row.getLong("phase08_blocker_count"),
                instant(row, "last_activity_at"),
                instant(row, "expires_at"),
                instant(row, "created_at"),
                instant(row, "updated_at"),
                row.getLong("version"));
    }

    private RowMapper<ReceiptRow> receiptMapper() {
        return (row, i) -> new ReceiptRow(
                row.getLong("id"),
                row.getLong("candidate_id"),
                row.getLong("candidate_revision_id"),
                row.getInt("revision_number"),
                row.getString("partition_key"),
                row.getString("idempotency_key"),
                row.getString("request_digest"),
                row.getString("preview_digest"),
                ReceiptOutcome.valueOf(row.getString("outcome")),
                row.getInt("confirmed_count"),
                row.getInt("blocked_count"),
                row.getInt("skipped_count"),
                decode(row.getString("receipt_json"), ConfirmationReceiptView.class),
                instant(row, "confirmed_at"));
    }

    private RowMapper<EvidenceHoldView> holdMapper() {
        return (row, i) -> new EvidenceHoldView(
                row.getLong("id"),
                row.getLong("source_id"),
                HoldStatus.valueOf(row.getString("hold_status")),
                row.getString("reason"),
                nullableInstant(row, "hold_until"),
                row.getLong("placed_by_user_id"),
                instant(row, "placed_at"),
                row.getObject("released_by_user_id", Long.class),
                nullableInstant(row, "released_at"),
                row.getString("release_reason"),
                row.getLong("version"));
    }

    private long insert(String table, Map<String, Object> fields) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO " + table + " (" + String.join(", ", fields.keySet()) + ") VALUES (:"
                        + String.join(", :", fields.keySet()) + ")",
                new MapSqlParameterSource(fields), key, new String[]{"id"});
        return key.getKey().longValue();
    }

    public String encode(Object item) {
        try {
            return json.writeValueAsString(item);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize staging record.", ex);
        }
    }

    private <T> T decode(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted staging record.", ex);
        }
    }

    private <T> T decode(String value, TypeReference<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted staging record.", ex);
        }
    }

    private static LocalDateTime time(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static Instant nullableInstant(ResultSet row, String column) throws SQLException {
        LocalDateTime val = row.getObject(column, LocalDateTime.class);
        return val == null ? null : val.toInstant(ZoneOffset.UTC);
    }

    private static AppException missing(String resource) {
        return new AppException("RESULT_STAGING_NOT_FOUND", resource + " not found in this College.", HttpStatus.NOT_FOUND);
    }
}
