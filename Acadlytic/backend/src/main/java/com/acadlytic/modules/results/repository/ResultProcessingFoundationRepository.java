package com.acadlytic.modules.results.repository;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

/**
 * Module 9.1 JDBC Repository Primitives for the 15 V24 Authoritative Result Tables.
 * Persistence primitives only; business execution engines belong to Modules 9.2-9.6.
 */
@Repository
public class ResultProcessingFoundationRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public ResultProcessingFoundationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insertPolicyProcessingRule(
            long collegeId,
            long policyVersionId,
            ProcessingRuleState state,
            AttemptSelectionRule attemptSelectionRule,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            DecimalText toleranceDecimal,
            PreferredSource preferredSource,
            EvidenceStatus evidenceStatus,
            String sourceEvidence,
            long createdByUserId,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_policy_processing_rule " +
                        "(college_id, policy_version_id, state, attempt_selection_rule, discrepancy_disposition_rule, " +
                        "tolerance_decimal, preferred_source, evidence_status, source_evidence, created_by_user_id, created_at, sealed_at) " +
                        "VALUES (:college, :pv, :state, :attemptRule, :discRule, :tol, :pref, :evStatus, :srcEv, :user, :now, :sealed)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("pv", policyVersionId)
                        .addValue("state", state.name())
                        .addValue("attemptRule", attemptSelectionRule.name())
                        .addValue("discRule", discrepancyDispositionRule.name())
                        .addValue("tol", toSqlDecimal(toleranceDecimal))
                        .addValue("pref", preferredSource == null ? null : preferredSource.name())
                        .addValue("evStatus", evidenceStatus.name())
                        .addValue("srcEv", sourceEvidence)
                        .addValue("user", createdByUserId)
                        .addValue("now", utc(now))
                        .addValue("sealed", state == ProcessingRuleState.SEALED ? utc(now) : null),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<PolicyProcessingRuleView> findPolicyProcessingRule(long collegeId, long policyVersionId) {
        return jdbc.query(
                "SELECT * FROM result_policy_processing_rule WHERE college_id=:college AND policy_version_id=:pv",
                params("college", collegeId, "pv", policyVersionId),
                RULE_MAPPER).stream().findFirst();
    }

    public int updateDraftPolicyProcessingRule(
            long collegeId,
            long policyVersionId,
            AttemptSelectionRule attemptSelectionRule,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            DecimalText toleranceDecimal,
            PreferredSource preferredSource,
            EvidenceStatus evidenceStatus,
            String sourceEvidence,
            long expectedVersion) {
        return jdbc.update(
                "UPDATE result_policy_processing_rule SET attempt_selection_rule=:attemptRule, " +
                        "discrepancy_disposition_rule=:discRule, tolerance_decimal=:tol, preferred_source=:pref, " +
                        "evidence_status=:evStatus, source_evidence=:srcEv, version=version+1 " +
                        "WHERE college_id=:college AND policy_version_id=:pv AND state='DRAFT' AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("pv", policyVersionId)
                        .addValue("attemptRule", attemptSelectionRule.name())
                        .addValue("discRule", discrepancyDispositionRule.name())
                        .addValue("tol", toSqlDecimal(toleranceDecimal))
                        .addValue("pref", preferredSource == null ? null : preferredSource.name())
                        .addValue("evStatus", evidenceStatus.name())
                        .addValue("srcEv", sourceEvidence)
                        .addValue("ver", expectedVersion));
    }

    public int sealPolicyProcessingRule(long collegeId, long policyVersionId, long expectedVersion, Instant now) {
        return jdbc.update(
                "UPDATE result_policy_processing_rule SET state='SEALED', sealed_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND policy_version_id=:pv AND state='DRAFT' AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("pv", policyVersionId)
                        .addValue("now", utc(now))
                        .addValue("ver", expectedVersion));
    }

    public Optional<Long> findRecalculationIntentCollegeId(long intentId) {
        return jdbc.query(
                "SELECT college_id FROM result_recalculation_intent WHERE id=:id",
                params("id", intentId),
                (rs, n) -> rs.getLong("college_id")).stream().findFirst();
    }

    public long insertProcessingRequest(
            long collegeId,
            String idempotencyKey,
            String requestScopeJson,
            String requestPayloadDigest,
            String previewDigest,
            String dependencyDigest,
            String claimToken,
            Instant leaseExpiresAt,
            long requestedByUserId,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_processing_request " +
                        "(college_id, idempotency_key, request_scope_json, request_payload_digest, preview_digest, dependency_digest, " +
                        "status, claim_token, claim_generation, lease_expires_at, requested_by_user_id, started_at) " +
                        "VALUES (:college, :key, :scope, :reqDig, :prevDig, :depDig, 'IN_PROGRESS', :token, 1, :lease, :user, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("key", idempotencyKey)
                        .addValue("scope", requestScopeJson)
                        .addValue("reqDig", requestPayloadDigest)
                        .addValue("prevDig", previewDigest)
                        .addValue("depDig", dependencyDigest)
                        .addValue("token", claimToken)
                        .addValue("lease", utc(leaseExpiresAt))
                        .addValue("user", requestedByUserId)
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<ProcessingRequestView> findProcessingRequestByIdempotencyKey(long collegeId, String idempotencyKey) {
        return jdbc.query(
                "SELECT * FROM result_processing_request WHERE college_id=:college AND idempotency_key=:key",
                params("college", collegeId, "key", idempotencyKey),
                REQUEST_MAPPER).stream().findFirst();
    }

    public Optional<ProcessingRequestView> findProcessingRequestById(long collegeId, long requestId) {
        return jdbc.query(
                "SELECT * FROM result_processing_request WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", requestId),
                REQUEST_MAPPER).stream().findFirst();
    }

    /**
     * IG-09-18: Atomic lease reclaim with claim_generation fencing.
     */
    public boolean tryReclaimExpiredRequest(
            long collegeId,
            long requestId,
            long expectedClaimGeneration,
            String newClaimToken,
            Instant newLeaseExpiresAt,
            Instant now) {
        int updated = jdbc.update(
                "UPDATE result_processing_request " +
                        "SET claim_token=:token, claim_generation=claim_generation+1, lease_expires_at=:lease, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND status='IN_PROGRESS' " +
                        "AND claim_generation=:gen AND lease_expires_at < :now",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", requestId)
                        .addValue("gen", expectedClaimGeneration)
                        .addValue("token", newClaimToken)
                        .addValue("lease", utc(newLeaseExpiresAt))
                        .addValue("now", utc(now)));
        return updated == 1;
    }

    public boolean reopenFailedOrPartialRequest(
            long collegeId,
            long requestId,
            long expectedClaimGeneration,
            String newClaimToken,
            Instant newLeaseExpiresAt) {
        int updated = jdbc.update(
                "UPDATE result_processing_request " +
                        "SET status='IN_PROGRESS', claim_token=:token, claim_generation=claim_generation+1, " +
                        "lease_expires_at=:lease, completed_at=NULL, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND status IN ('PARTIAL', 'FAILED') " +
                        "AND claim_generation=:gen",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", requestId)
                        .addValue("gen", expectedClaimGeneration)
                        .addValue("token", newClaimToken)
                        .addValue("lease", utc(newLeaseExpiresAt)));
        return updated == 1;
    }

    public boolean lockAndVerifyActiveClaim(
            long collegeId,
            long requestId,
            String expectedClaimToken,
            long expectedClaimGeneration) {
        List<Long> ids = jdbc.query(
                "SELECT id FROM result_processing_request " +
                        "WHERE college_id=:college AND id=:id AND status='IN_PROGRESS' " +
                        "AND claim_token=:token AND claim_generation=:gen FOR UPDATE",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", requestId)
                        .addValue("token", expectedClaimToken)
                        .addValue("gen", expectedClaimGeneration),
                (rs, n) -> rs.getLong("id"));
        return ids.size() == 1;
    }

    public boolean finalizeProcessingRequestWithFencing(
            long collegeId,
            long requestId,
            String expectedClaimToken,
            long expectedClaimGeneration,
            ProcessingRequestStatus status,
            Instant now) {
        int updated = jdbc.update(
                "UPDATE result_processing_request " +
                        "SET status=:status, completed_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND claim_token=:token AND claim_generation=:gen",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", requestId)
                        .addValue("token", expectedClaimToken)
                        .addValue("gen", expectedClaimGeneration)
                        .addValue("status", status.name())
                        .addValue("now", utc(now)));
        return updated == 1;
    }

    public long insertPartitionOutcome(
            long collegeId,
            long requestId,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            String dependencyGroupKey,
            PartitionProcessingOutcome outcome,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_processing_partition_outcome " +
                        "(college_id, request_id, candidate_id, candidate_revision, correction_revision, " +
                        "partition_key, dependency_group_key, outcome, updated_at) " +
                        "VALUES (:college, :req, :cand, :candRev, :corrRev, :part, :grp, :outcome, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("req", requestId)
                        .addValue("cand", candidateId)
                        .addValue("candRev", candidateRevision)
                        .addValue("corrRev", correctionRevision)
                        .addValue("part", partitionKey)
                        .addValue("grp", dependencyGroupKey)
                        .addValue("outcome", outcome.name())
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public List<ProcessingPartitionOutcomeView> listPartitionOutcomes(long collegeId, long requestId) {
        return jdbc.query(
                "SELECT * FROM result_processing_partition_outcome WHERE college_id=:college AND request_id=:req ORDER BY id",
                params("college", collegeId, "req", requestId),
                PARTITION_OUTCOME_MAPPER);
    }

    public long insertExamAttempt(
            long collegeId,
            long enrollmentId,
            long studentId,
            long courseId,
            long batchId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            long examContextId,
            ExamKind examKind,
            int attemptNumber,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_exam_attempt " +
                        "(college_id, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, " +
                        "academic_year_id, exam_context_id, exam_kind, attempt_number, created_at) " +
                        "VALUES (:college, :enr, :stu, :course, :batch, :curr, :sem, :ay, :ctx, :kind, :num, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("stu", studentId)
                        .addValue("course", courseId)
                        .addValue("batch", batchId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("ay", academicYearId)
                        .addValue("ctx", examContextId)
                        .addValue("kind", examKind.name())
                        .addValue("num", attemptNumber)
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<ExamAttemptView> findExamAttempt(long collegeId, long attemptId) {
        return jdbc.query(
                "SELECT * FROM result_exam_attempt WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", attemptId),
                ATTEMPT_MAPPER).stream().findFirst();
    }

    public int updateEffectiveRevisionPointer(long collegeId, long attemptId, long revisionId, long expectedVersion) {
        return jdbc.update(
                "UPDATE result_exam_attempt SET effective_revision_id=:rev, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", attemptId)
                        .addValue("rev", revisionId)
                        .addValue("ver", expectedVersion));
    }

    public long insertAuthoritativeRevision(
            long collegeId,
            long attemptId,
            int revisionNumber,
            Long predecessorRevisionId,
            long policyVersionId,
            Mode processingMode,
            long sourceRequestId,
            Long recalculationRunId,
            CoverageKind coverageKind,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            String reason,
            long createdByUserId,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_authoritative_revision " +
                        "(college_id, attempt_id, revision_number, predecessor_revision_id, policy_version_id, processing_mode, " +
                        "source_request_id, recalculation_run_id, coverage_kind, finality_state, discrepancy_state, reason, created_by_user_id, created_at) " +
                        "VALUES (:college, :att, :revNum, :pred, :pv, :mode, :req, :recalc, :cov, :fin, :disc, :reason, :user, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("att", attemptId)
                        .addValue("revNum", revisionNumber)
                        .addValue("pred", predecessorRevisionId)
                        .addValue("pv", policyVersionId)
                        .addValue("mode", processingMode.name())
                        .addValue("req", sourceRequestId)
                        .addValue("recalc", recalculationRunId)
                        .addValue("cov", coverageKind.name())
                        .addValue("fin", finalityState.name())
                        .addValue("disc", discrepancyState.name())
                        .addValue("reason", reason)
                        .addValue("user", createdByUserId)
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<AuthoritativeRevisionView> findAuthoritativeRevision(long collegeId, long revisionId) {
        return jdbc.query(
                "SELECT * FROM result_authoritative_revision WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", revisionId),
                REVISION_MAPPER).stream().findFirst();
    }

    public long insertRevisionSourcePartition(
            long collegeId,
            long revisionId,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            long confirmationReceiptId,
            long validationRunId,
            long publicationReleaseId,
            long policyVersionId,
            String validationDigest,
            String dependencyDigest,
            ContributionKind contributionKind,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_revision_source_partition " +
                        "(college_id, revision_id, candidate_id, candidate_revision, correction_revision, partition_key, " +
                        "confirmation_receipt_id, validation_run_id, publication_release_id, policy_version_id, " +
                        "validation_digest, dependency_digest, contribution_kind, created_at) " +
                        "VALUES (:college, :rev, :cand, :candRev, :corrRev, :part, :receipt, :valRun, :pubRel, :pv, :valDig, :depDig, :kind, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("rev", revisionId)
                        .addValue("cand", candidateId)
                        .addValue("candRev", candidateRevision)
                        .addValue("corrRev", correctionRevision)
                        .addValue("part", partitionKey)
                        .addValue("receipt", confirmationReceiptId)
                        .addValue("valRun", validationRunId)
                        .addValue("pubRel", publicationReleaseId)
                        .addValue("pv", policyVersionId)
                        .addValue("valDig", validationDigest)
                        .addValue("depDig", dependencyDigest)
                        .addValue("kind", contributionKind.name())
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public long insertSubjectOutcome(long collegeId, SubjectOutcomeCommand cmd) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_subject_outcome " +
                        "(college_id, revision_id, canonical_curriculum_subject_id, delivered_curriculum_subject_id, equivalence_id, " +
                        "source_partition_id, subject_code, unit_type, requirement_type, " +
                        "official_marks, calculated_marks, effective_marks, max_marks, " +
                        "official_grade, calculated_grade, effective_grade, " +
                        "official_grade_points, calculated_grade_points, effective_grade_points, " +
                        "official_assigned_credits, calculated_assigned_credits, effective_assigned_credits, " +
                        "official_earned_credits, calculated_earned_credits, effective_earned_credits, " +
                        "official_eligible_credits, calculated_eligible_credits, effective_eligible_credits, " +
                        "official_outcome, calculated_outcome, effective_outcome, " +
                        "exceptional_status_code, discrepancy_disposition, provenance_json) " +
                        "VALUES (:college, :rev, :canonSubj, :delivSubj, :equiv, :srcPart, :subjCode, :unitType, :reqType, " +
                        ":offMarks, :calcMarks, :effMarks, :maxMarks, :offGrade, :calcGrade, :effGrade, " +
                        ":offGp, :calcGp, :effGp, :offAssCr, :calcAssCr, :effAssCr, " +
                        ":offEarnCr, :calcEarnCr, :effEarnCr, :offEligCr, :calcEligCr, :effEligCr, " +
                        ":offOut, :calcOut, :effOut, :exStatus, :discDisp, :prov)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("rev", cmd.revisionId())
                        .addValue("canonSubj", cmd.canonicalCurriculumSubjectId())
                        .addValue("delivSubj", cmd.deliveredCurriculumSubjectId())
                        .addValue("equiv", cmd.equivalenceId())
                        .addValue("srcPart", cmd.sourcePartitionId())
                        .addValue("subjCode", cmd.subjectCode())
                        .addValue("unitType", cmd.unitType().name())
                        .addValue("reqType", cmd.requirementType().name())
                        .addValue("offMarks", toSqlDecimal(cmd.officialMarks()))
                        .addValue("calcMarks", toSqlDecimal(cmd.calculatedMarks()))
                        .addValue("effMarks", toSqlDecimal(cmd.effectiveMarks()))
                        .addValue("maxMarks", toSqlDecimal(cmd.maxMarks()))
                        .addValue("offGrade", cmd.officialGrade())
                        .addValue("calcGrade", cmd.calculatedGrade())
                        .addValue("effGrade", cmd.effectiveGrade())
                        .addValue("offGp", toSqlDecimal(cmd.officialGradePoints()))
                        .addValue("calcGp", toSqlDecimal(cmd.calculatedGradePoints()))
                        .addValue("effGp", toSqlDecimal(cmd.effectiveGradePoints()))
                        .addValue("offAssCr", toSqlDecimal(cmd.officialAssignedCredits()))
                        .addValue("calcAssCr", toSqlDecimal(cmd.calculatedAssignedCredits()))
                        .addValue("effAssCr", toSqlDecimal(cmd.effectiveAssignedCredits()))
                        .addValue("offEarnCr", toSqlDecimal(cmd.officialEarnedCredits()))
                        .addValue("calcEarnCr", toSqlDecimal(cmd.calculatedEarnedCredits()))
                        .addValue("effEarnCr", toSqlDecimal(cmd.effectiveEarnedCredits()))
                        .addValue("offEligCr", toSqlDecimal(cmd.officialEligibleCredits()))
                        .addValue("calcEligCr", toSqlDecimal(cmd.calculatedEligibleCredits()))
                        .addValue("effEligCr", toSqlDecimal(cmd.effectiveEligibleCredits()))
                        .addValue("offOut", cmd.officialOutcome())
                        .addValue("calcOut", cmd.calculatedOutcome())
                        .addValue("effOut", cmd.effectiveOutcome())
                        .addValue("exStatus", cmd.exceptionalStatusCode())
                        .addValue("discDisp", cmd.discrepancyDisposition())
                        .addValue("prov", cmd.provenanceJson()),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<SubjectOutcomeView> findSubjectOutcome(long collegeId, long subjectOutcomeId) {
        return jdbc.query(
                "SELECT * FROM result_subject_outcome WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", subjectOutcomeId),
                SUBJECT_OUTCOME_MAPPER).stream().findFirst();
    }

    public long insertComponentOutcome(long collegeId, ComponentOutcomeCommand cmd) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_component_outcome " +
                        "(college_id, subject_outcome_id, component_code, official_marks, calculated_marks, effective_marks, " +
                        "max_marks, pass_marks, official_outcome, calculated_outcome, effective_outcome, exceptional_status_code, provenance_json) " +
                        "VALUES (:college, :subjOut, :code, :offMarks, :calcMarks, :effMarks, :maxMarks, :passMarks, " +
                        ":offOut, :calcOut, :effOut, :exStatus, :prov)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("subjOut", cmd.subjectOutcomeId())
                        .addValue("code", cmd.componentCode())
                        .addValue("offMarks", toSqlDecimal(cmd.officialMarks()))
                        .addValue("calcMarks", toSqlDecimal(cmd.calculatedMarks()))
                        .addValue("effMarks", toSqlDecimal(cmd.effectiveMarks()))
                        .addValue("maxMarks", toSqlDecimal(cmd.maxMarks()))
                        .addValue("passMarks", toSqlDecimal(cmd.passMarks()))
                        .addValue("offOut", cmd.officialOutcome())
                        .addValue("calcOut", cmd.calculatedOutcome())
                        .addValue("effOut", cmd.effectiveOutcome())
                        .addValue("exStatus", cmd.exceptionalStatusCode())
                        .addValue("prov", cmd.provenanceJson()),
                keys);
        return keys.getKey().longValue();
    }

    public long insertEffectiveContribution(
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long canonicalCurriculumSubjectId,
            long activeAttemptId,
            long activeRevisionId,
            long activeSubjectOutcomeId,
            AttemptSelectionRule selectionRule,
            String selectionEvidenceJson,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_effective_contribution " +
                        "(college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id, " +
                        "active_attempt_id, active_revision_id, active_subject_outcome_id, selection_rule, selection_evidence_json, updated_at) " +
                        "VALUES (:college, :enr, :curr, :sem, :canonSubj, :att, :rev, :subjOut, :rule, :ev, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("canonSubj", canonicalCurriculumSubjectId)
                        .addValue("att", activeAttemptId)
                        .addValue("rev", activeRevisionId)
                        .addValue("subjOut", activeSubjectOutcomeId)
                        .addValue("rule", selectionRule.name())
                        .addValue("ev", selectionEvidenceJson)
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<EffectiveContributionView> findEffectiveContribution(
            long collegeId, long enrollmentId, long curriculumId, long semesterId, long canonicalCurriculumSubjectId) {
        return jdbc.query(
                "SELECT * FROM result_effective_contribution " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND semester_id=:sem AND canonical_curriculum_subject_id=:subj",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("subj", canonicalCurriculumSubjectId),
                CONTRIBUTION_MAPPER).stream().findFirst();
    }

    public int updateEffectiveContribution(
            long collegeId,
            long contributionId,
            long activeAttemptId,
            long activeRevisionId,
            long activeSubjectOutcomeId,
            AttemptSelectionRule selectionRule,
            String selectionEvidenceJson,
            long expectedVersion,
            Instant now) {
        return jdbc.update(
                "UPDATE result_effective_contribution " +
                        "SET active_attempt_id=:att, active_revision_id=:rev, active_subject_outcome_id=:subjOut, " +
                        "selection_rule=:rule, selection_evidence_json=:ev, updated_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", contributionId)
                        .addValue("att", activeAttemptId)
                        .addValue("rev", activeRevisionId)
                        .addValue("subjOut", activeSubjectOutcomeId)
                        .addValue("rule", selectionRule.name())
                        .addValue("ev", selectionEvidenceJson)
                        .addValue("now", utc(now))
                        .addValue("ver", expectedVersion));
    }

    public record AttemptCandidateRow(
            long attemptId,
            ExamKind examKind,
            int attemptNumber,
            java.time.LocalDate examDate,
            long revisionId,
            int revisionNumber,
            long policyVersionId,
            FinalityState finalityState,
            DiscrepancyState revisionDiscrepancyState,
            long subjectOutcomeId,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            DecimalText effectiveGradePoints,
            String effectiveGrade,
            String effectiveOutcome,
            String subjectDiscrepancyDisposition) {}

    public List<AttemptCandidateRow> listAttemptCandidatesForSubject(
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long canonicalCurriculumSubjectId) {
        return jdbc.query(
                "SELECT a.id AS attempt_id, a.exam_kind, a.attempt_number, ec.exam_date, " +
                        "r.id AS revision_id, r.revision_number, r.policy_version_id, r.finality_state, r.discrepancy_state AS rev_disc_state, " +
                        "so.id AS subject_outcome_id, so.effective_marks, so.max_marks, so.effective_grade_points, " +
                        "so.effective_grade, so.effective_outcome, so.discrepancy_disposition " +
                        "FROM result_exam_attempt a " +
                        "JOIN result_exam_context ec ON ec.id = a.exam_context_id AND ec.college_id = a.college_id " +
                        "JOIN result_authoritative_revision r ON r.attempt_id = a.id AND r.college_id = a.college_id " +
                        "JOIN result_subject_outcome so ON so.revision_id = r.id AND so.college_id = r.college_id " +
                        "WHERE a.college_id=:college AND a.enrollment_id=:enr AND a.curriculum_id=:curr " +
                        "AND a.semester_id=:sem AND so.canonical_curriculum_subject_id=:subj " +
                        "ORDER BY ec.exam_date ASC, a.attempt_number ASC, r.revision_number ASC, a.id ASC",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("subj", canonicalCurriculumSubjectId),
                (rs, n) -> new AttemptCandidateRow(
                        rs.getLong("attempt_id"),
                        ExamKind.valueOf(rs.getString("exam_kind")),
                        rs.getInt("attempt_number"),
                        rs.getDate("exam_date").toLocalDate(),
                        rs.getLong("revision_id"),
                        rs.getInt("revision_number"),
                        rs.getLong("policy_version_id"),
                        FinalityState.valueOf(rs.getString("finality_state")),
                        DiscrepancyState.valueOf(rs.getString("rev_disc_state")),
                        rs.getLong("subject_outcome_id"),
                        DecimalText.fromSql(rs.getBigDecimal("effective_marks")),
                        DecimalText.fromSql(rs.getBigDecimal("max_marks")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_grade_points")),
                        rs.getString("effective_grade"),
                        rs.getString("effective_outcome"),
                        rs.getString("discrepancy_disposition")));
    }

    public long nextCumulativeSnapshotSeq(long collegeId, long enrollmentId, long curriculumId, long upToSemesterId) {
        Long max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(snapshot_seq), 0) FROM result_cumulative_aggregate " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr AND up_to_semester_id=:sem",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", upToSemesterId),
                Long.class);
        return (max == null ? 0L : max) + 1L;
    }

    public record EffectiveAggregatePointerView(long id, long targetAggregateId, long version) {}

    public Optional<EffectiveAggregatePointerView> findEffectiveSemesterAggregatePointer(
            long collegeId, long enrollmentId, long curriculumId, long semesterId, MetricCode metricCode) {
        return jdbc.query(
                "SELECT id, semester_aggregate_id AS target_id, version FROM result_effective_semester_aggregate " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND semester_id=:sem AND metric_code=:metric",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("metric", metricCode.name()),
                (rs, n) -> new EffectiveAggregatePointerView(rs.getLong("id"), rs.getLong("target_id"), rs.getLong("version")))
                .stream().findFirst();
    }

    public int updateEffectiveSemesterAggregate(
            long collegeId, long pointerId, long activeRevisionId, long semesterAggregateId, long expectedVersion, Instant now) {
        return jdbc.update(
                "UPDATE result_effective_semester_aggregate " +
                        "SET active_revision_id=:rev, semester_aggregate_id=:agg, updated_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", pointerId)
                        .addValue("rev", activeRevisionId)
                        .addValue("agg", semesterAggregateId)
                        .addValue("now", utc(now))
                        .addValue("ver", expectedVersion));
    }

    public Optional<EffectiveAggregatePointerView> findEffectiveCumulativeAggregatePointer(
            long collegeId, long enrollmentId, long curriculumId, long upToSemesterId, MetricCode metricCode) {
        return jdbc.query(
                "SELECT id, cumulative_aggregate_id AS target_id, version FROM result_effective_cumulative_aggregate " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND up_to_semester_id=:sem AND metric_code=:metric",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", upToSemesterId)
                        .addValue("metric", metricCode.name()),
                (rs, n) -> new EffectiveAggregatePointerView(rs.getLong("id"), rs.getLong("target_id"), rs.getLong("version")))
                .stream().findFirst();
    }

    public int updateEffectiveCumulativeAggregate(
            long collegeId, long pointerId, long cumulativeAggregateId, long expectedVersion, Instant now) {
        return jdbc.update(
                "UPDATE result_effective_cumulative_aggregate " +
                        "SET cumulative_aggregate_id=:agg, updated_at=:now, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", pointerId)
                        .addValue("agg", cumulativeAggregateId)
                        .addValue("now", utc(now))
                        .addValue("ver", expectedVersion));
    }

    public void deleteEffectiveSemesterAggregatePointer(
            long collegeId, long enrollmentId, long curriculumId, long semesterId, MetricCode metricCode) {
        jdbc.update(
                "DELETE FROM result_effective_semester_aggregate " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND semester_id=:sem AND metric_code=:metric",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("metric", metricCode.name()));
    }

    public void deleteEffectiveCumulativeAggregatePointer(
            long collegeId, long enrollmentId, long curriculumId, long upToSemesterId, MetricCode metricCode) {
        jdbc.update(
                "DELETE FROM result_effective_cumulative_aggregate " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND up_to_semester_id=:sem AND metric_code=:metric",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", upToSemesterId)
                        .addValue("metric", metricCode.name()));
    }

    public record EffectiveContributionDetailRow(
            long contributionId,
            long semesterId,
            int semesterNumber,
            long canonicalCurriculumSubjectId,
            long activeAttemptId,
            long activeRevisionId,
            long activeSubjectOutcomeId,
            long policyVersionId,
            FinalityState finalityState,
            DiscrepancyState revisionDiscrepancyState,
            RequirementType requirementType,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            DecimalText effectiveGradePoints,
            DecimalText effectiveAssignedCredits,
            DecimalText effectiveEarnedCredits,
            DecimalText effectiveEligibleCredits,
            String effectiveOutcome,
            String subjectDiscrepancyDisposition) {}

    public List<EffectiveContributionDetailRow> listEffectiveContributionsUpToSemester(
            long collegeId, long enrollmentId, long curriculumId, int maxSemesterNumber) {
        return jdbc.query(
                "SELECT ec.id AS contribution_id, ec.semester_id, s.semester_number, ec.canonical_curriculum_subject_id, " +
                        "ec.active_attempt_id, ec.active_revision_id, ec.active_subject_outcome_id, " +
                        "r.policy_version_id, r.finality_state, r.discrepancy_state AS rev_disc_state, " +
                        "so.requirement_type, so.effective_marks, so.max_marks, so.effective_grade_points, " +
                        "so.effective_assigned_credits, so.effective_earned_credits, so.effective_eligible_credits, " +
                        "so.effective_outcome, so.discrepancy_disposition " +
                        "FROM result_effective_contribution ec " +
                        "JOIN semesters s ON s.id = ec.semester_id AND s.college_id = ec.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = ec.active_revision_id AND r.college_id = ec.college_id " +
                        "JOIN result_subject_outcome so ON so.id = ec.active_subject_outcome_id AND so.college_id = ec.college_id " +
                        "WHERE ec.college_id=:college AND ec.enrollment_id=:enr AND ec.curriculum_id=:curr " +
                        "AND s.semester_number <= :maxSem " +
                        "ORDER BY s.semester_number ASC, ec.canonical_curriculum_subject_id ASC",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("maxSem", maxSemesterNumber),
                (rs, n) -> new EffectiveContributionDetailRow(
                        rs.getLong("contribution_id"),
                        rs.getLong("semester_id"),
                        rs.getInt("semester_number"),
                        rs.getLong("canonical_curriculum_subject_id"),
                        rs.getLong("active_attempt_id"),
                        rs.getLong("active_revision_id"),
                        rs.getLong("active_subject_outcome_id"),
                        rs.getLong("policy_version_id"),
                        FinalityState.valueOf(rs.getString("finality_state")),
                        DiscrepancyState.valueOf(rs.getString("rev_disc_state")),
                        RequirementType.valueOf(rs.getString("requirement_type")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_marks")),
                        DecimalText.fromSql(rs.getBigDecimal("max_marks")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_grade_points")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_assigned_credits")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_earned_credits")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_eligible_credits")),
                        rs.getString("effective_outcome"),
                        rs.getString("discrepancy_disposition")));
    }

    public long insertSemesterAggregate(long collegeId, SemesterAggregateCommand cmd, Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_semester_aggregate " +
                        "(college_id, revision_id, enrollment_id, curriculum_id, semester_id, metric_code, " +
                        "official_value, calculated_value, effective_value, coverage_completeness, finality_state, " +
                        "discrepancy_disposition, input_contribution_digest, calculation_evidence_json, created_at) " +
                        "VALUES (:college, :rev, :enr, :curr, :sem, :metric, :offVal, :calcVal, :effVal, :cov, :fin, :disc, :dig, :ev, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("rev", cmd.revisionId())
                        .addValue("enr", cmd.enrollmentId())
                        .addValue("curr", cmd.curriculumId())
                        .addValue("sem", cmd.semesterId())
                        .addValue("metric", cmd.metricCode().name())
                        .addValue("offVal", toSqlDecimal(cmd.officialValue()))
                        .addValue("calcVal", toSqlDecimal(cmd.calculatedValue()))
                        .addValue("effVal", toSqlDecimal(cmd.effectiveValue()))
                        .addValue("cov", cmd.coverageCompleteness().name())
                        .addValue("fin", cmd.finalityState().name())
                        .addValue("disc", cmd.discrepancyDisposition())
                        .addValue("dig", cmd.inputContributionDigest())
                        .addValue("ev", cmd.calculationEvidenceJson())
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public void insertEffectiveSemesterAggregate(
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            MetricCode metricCode,
            long activeRevisionId,
            long semesterAggregateId,
            Instant now) {
        jdbc.update(
                "INSERT INTO result_effective_semester_aggregate " +
                        "(college_id, enrollment_id, curriculum_id, semester_id, metric_code, active_revision_id, semester_aggregate_id, updated_at) " +
                        "VALUES (:college, :enr, :curr, :sem, :metric, :rev, :agg, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("metric", metricCode.name())
                        .addValue("rev", activeRevisionId)
                        .addValue("agg", semesterAggregateId)
                        .addValue("now", utc(now)));
    }

    public long insertCumulativeAggregate(long collegeId, CumulativeAggregateCommand cmd, Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_cumulative_aggregate " +
                        "(college_id, enrollment_id, curriculum_id, up_to_semester_id, snapshot_seq, policy_version_id, source_revision_id, " +
                        "metric_code, official_value, calculated_value, effective_value, coverage_completeness, finality_state, " +
                        "discrepancy_disposition, input_contribution_digest, calculation_evidence_json, created_at) " +
                        "VALUES (:college, :enr, :curr, :sem, :seq, :pv, :rev, :metric, :offVal, :calcVal, :effVal, :cov, :fin, :disc, :dig, :ev, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", cmd.enrollmentId())
                        .addValue("curr", cmd.curriculumId())
                        .addValue("sem", cmd.upToSemesterId())
                        .addValue("seq", cmd.snapshotSeq())
                        .addValue("pv", cmd.policyVersionId())
                        .addValue("rev", cmd.sourceRevisionId())
                        .addValue("metric", cmd.metricCode().name())
                        .addValue("offVal", toSqlDecimal(cmd.officialValue()))
                        .addValue("calcVal", toSqlDecimal(cmd.calculatedValue()))
                        .addValue("effVal", toSqlDecimal(cmd.effectiveValue()))
                        .addValue("cov", cmd.coverageCompleteness().name())
                        .addValue("fin", cmd.finalityState().name())
                        .addValue("disc", cmd.discrepancyDisposition())
                        .addValue("dig", cmd.inputContributionDigest())
                        .addValue("ev", cmd.calculationEvidenceJson())
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public void insertEffectiveCumulativeAggregate(
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long upToSemesterId,
            MetricCode metricCode,
            long cumulativeAggregateId,
            Instant now) {
        jdbc.update(
                "INSERT INTO result_effective_cumulative_aggregate " +
                        "(college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code, cumulative_aggregate_id, updated_at) " +
                        "VALUES (:college, :enr, :curr, :sem, :metric, :agg, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", upToSemesterId)
                        .addValue("metric", metricCode.name())
                        .addValue("agg", cumulativeAggregateId)
                        .addValue("now", utc(now)));
    }

    public long insertDiscrepancyReview(
            long collegeId,
            long revisionId,
            DiscrepancyScopeKind scopeKind,
            Long subjectOutcomeId,
            MetricCode metricCode,
            String officialValueText,
            String calculatedValueText,
            String deltaText,
            String disposition,
            DiscrepancyDecision decision,
            String reason,
            long reviewedByUserId,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_discrepancy_review " +
                        "(college_id, revision_id, scope_kind, subject_outcome_id, metric_code, official_value_text, " +
                        "calculated_value_text, delta_text, disposition, decision, reason, reviewed_by_user_id, reviewed_at) " +
                        "VALUES (:college, :rev, :scope, :subjOut, :metric, :offVal, :calcVal, :delta, :disp, :dec, :reason, :user, :now)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("rev", revisionId)
                        .addValue("scope", scopeKind.name())
                        .addValue("subjOut", subjectOutcomeId)
                        .addValue("metric", metricCode == null ? null : metricCode.name())
                        .addValue("offVal", officialValueText)
                        .addValue("calcVal", calculatedValueText)
                        .addValue("delta", deltaText)
                        .addValue("disp", disposition)
                        .addValue("dec", decision.name())
                        .addValue("reason", reason)
                        .addValue("user", reviewedByUserId)
                        .addValue("now", utc(now)),
                keys);
        return keys.getKey().longValue();
    }

    public long insertRecalculationRun(
            long collegeId,
            Long intentId,
            long actorUserId,
            String idempotencyKey,
            String impactDigest,
            String impactJson,
            RecalculationRunStatus status,
            String reason,
            Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(
                "INSERT INTO result_recalculation_run " +
                        "(college_id, intent_id, actor_user_id, idempotency_key, impact_digest, impact_json, status, reason, created_at, confirmed_at) " +
                        "VALUES (:college, :intent, :actor, :key, :dig, :json, :status, :reason, :now, :conf)",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("intent", intentId)
                        .addValue("actor", actorUserId)
                        .addValue("key", idempotencyKey)
                        .addValue("dig", impactDigest)
                        .addValue("json", impactJson)
                        .addValue("status", status.name())
                        .addValue("reason", reason)
                        .addValue("now", utc(now))
                        .addValue("conf", status == RecalculationRunStatus.CONFIRMED ? utc(now) : null),
                keys);
        return keys.getKey().longValue();
    }

    public Optional<RecalculationRunView> findRecalculationRun(long collegeId, long runId) {
        return jdbc.query(
                "SELECT * FROM result_recalculation_run WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", runId),
                RECALC_RUN_MAPPER).stream().findFirst();
    }

    // --- Module 9.5 Orchestration & Discrepancy Query/Update Helpers ---

    public void updatePartitionOutcome(
            long collegeId,
            long requestId,
            long candidateId,
            String partitionKey,
            PartitionProcessingOutcome outcome,
            Long attemptId,
            Long resultRevisionId,
            String errorCode,
            String message,
            Instant now) {
        jdbc.update(
                "UPDATE result_processing_partition_outcome " +
                        "SET outcome=:outcome, attempt_id=:att, result_revision_id=:rev, " +
                        "error_code=:err, message=:msg, updated_at=:now " +
                        "WHERE college_id=:college AND request_id=:req AND candidate_id=:cand AND partition_key=:part AND outcome <> 'PROCESSED'",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("req", requestId)
                        .addValue("cand", candidateId)
                        .addValue("part", partitionKey)
                        .addValue("outcome", outcome.name())
                        .addValue("att", attemptId)
                        .addValue("rev", resultRevisionId)
                        .addValue("err", errorCode)
                        .addValue("msg", message != null && message.length() > 500 ? message.substring(0, 500) : message)
                        .addValue("now", utc(now)));
    }

    public boolean isRequestClaimActive(long collegeId, long requestId, String claimToken, long claimGeneration) {
        Integer cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_processing_request " +
                        "WHERE college_id=:college AND id=:id AND claim_token=:token AND claim_generation=:gen AND status='IN_PROGRESS'",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", requestId)
                        .addValue("token", claimToken)
                        .addValue("gen", claimGeneration),
                Integer.class);
        return cnt != null && cnt == 1;
    }

    public List<ProcessingRequestView> listProcessingRequests(long collegeId, int page, int size) {
        return jdbc.query(
                "SELECT * FROM result_processing_request WHERE college_id=:college ORDER BY started_at DESC, id DESC LIMIT :lim OFFSET :off",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("lim", size)
                        .addValue("off", page * size),
                REQUEST_MAPPER);
    }

    public long countProcessingRequests(long collegeId) {
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_processing_request WHERE college_id=:college",
                params("college", collegeId),
                Long.class);
        return cnt == null ? 0L : cnt;
    }

    public int countProcessedPartitions(long collegeId) {
        Integer cnt = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT candidate_id, partition_key) FROM result_processing_partition_outcome " +
                        "WHERE college_id=:college AND outcome='PROCESSED'",
                params("college", collegeId),
                Integer.class);
        return cnt == null ? 0 : cnt;
    }

    public int countFailedRequests(long collegeId) {
        Integer cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_processing_request WHERE college_id=:college AND status='FAILED'",
                params("college", collegeId),
                Integer.class);
        return cnt == null ? 0 : cnt;
    }

    public Optional<ExamAttemptView> findExamAttemptByContext(
            long collegeId, long enrollmentId, long curriculumId, long semesterId, long examContextId) {
        return jdbc.query(
                "SELECT * FROM result_exam_attempt " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr " +
                        "AND semester_id=:sem AND exam_context_id=:ctx",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId)
                        .addValue("ctx", examContextId),
                ATTEMPT_MAPPER).stream().findFirst();
    }

    public int nextAttemptNumber(long collegeId, long enrollmentId, long curriculumId, long semesterId) {
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(attempt_number), 0) FROM result_exam_attempt " +
                        "WHERE college_id=:college AND enrollment_id=:enr AND curriculum_id=:curr AND semester_id=:sem",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId),
                Integer.class);
        return (max == null ? 0 : max) + 1;
    }

    public int nextRevisionNumberForAttempt(long collegeId, long attemptId) {
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(revision_number), 0) FROM result_authoritative_revision " +
                        "WHERE college_id=:college AND attempt_id=:att",
                params("college", collegeId, "att", attemptId),
                Integer.class);
        return (max == null ? 0 : max) + 1;
    }

    public ExamKind findExamKind(long collegeId, long examContextId) {
        String kind = jdbc.queryForObject(
                "SELECT kind FROM result_exam_context WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", examContextId),
                String.class);
        return ExamKind.valueOf(kind);
    }

    public CoverageKind findPublicationCoverageKind(long collegeId, long publicationReleaseId) {
        String cov = jdbc.queryForObject(
                "SELECT coverage_kind FROM result_publication_release WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", publicationReleaseId),
                String.class);
        return CoverageKind.valueOf(cov);
    }

    public int findSemesterNumber(long collegeId, long semesterId) {
        Integer num = jdbc.queryForObject(
                "SELECT semester_number FROM semesters WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", semesterId),
                Integer.class);
        return num == null ? 1 : num;
    }

    public record AllocatedSubjectRow(
            long curriculumSubjectId,
            String subjectCode,
            com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType unitType,
            com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType requirementType,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passMarks) {}

    public List<AllocatedSubjectRow> listAllocatedSubjectsForSemester(long collegeId, long enrollmentId, long semesterId) {
        return jdbc.query(
                "SELECT ssa.curriculum_subject_id, ssa.snapshot_subject_code, ssa.snapshot_unit_type, " +
                        "ssa.snapshot_requirement_type, ssa.snapshot_credits, ssa.snapshot_max_marks, ssa.snapshot_passing_marks " +
                        "FROM student_subject_allocations ssa " +
                        "JOIN student_semester_enrollments sse ON sse.id = ssa.semester_enrollment_id AND sse.college_id = ssa.college_id " +
                        "WHERE ssa.college_id=:college AND sse.enrollment_id=:enr AND sse.semester_id=:sem AND ssa.status='ALLOCATED'",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("sem", semesterId),
                (rs, n) -> new AllocatedSubjectRow(
                        rs.getLong("curriculum_subject_id"),
                        rs.getString("snapshot_subject_code"),
                        com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType.valueOf(rs.getString("snapshot_unit_type")),
                        com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType.valueOf(rs.getString("snapshot_requirement_type")),
                        rs.getBigDecimal("snapshot_credits"),
                        rs.getBigDecimal("snapshot_max_marks"),
                        rs.getBigDecimal("snapshot_passing_marks")));
    }

    public void updateRevisionDiscrepancyState(long collegeId, long revisionId, DiscrepancyState state) {
        jdbc.update(
                "UPDATE result_authoritative_revision SET discrepancy_state=:state WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", revisionId, "state", state.name()));
    }

    public void resolveSubjectOutcomeDiscrepancy(
            long collegeId,
            long subjectOutcomeId,
            DecimalText effectiveMarks,
            String effectiveGrade,
            DecimalText effectiveGradePoints,
            DecimalText effectiveAssignedCredits,
            DecimalText effectiveEarnedCredits,
            DecimalText effectiveEligibleCredits,
            String effectiveOutcome,
            String disposition) {
        jdbc.update(
                "UPDATE result_subject_outcome SET effective_marks=:m, effective_grade=:g, effective_grade_points=:gp, " +
                        "effective_assigned_credits=:ac, effective_earned_credits=:ec, effective_eligible_credits=:elc, " +
                        "effective_outcome=:out, discrepancy_disposition=:disp " +
                        "WHERE college_id=:college AND id=:id",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", subjectOutcomeId)
                        .addValue("m", toSqlDecimal(effectiveMarks))
                        .addValue("g", effectiveGrade)
                        .addValue("gp", toSqlDecimal(effectiveGradePoints))
                        .addValue("ac", toSqlDecimal(effectiveAssignedCredits))
                        .addValue("ec", toSqlDecimal(effectiveEarnedCredits))
                        .addValue("elc", toSqlDecimal(effectiveEligibleCredits))
                        .addValue("out", effectiveOutcome)
                        .addValue("disp", disposition));
    }

    public List<DiscrepancyReviewView> listDiscrepancyReviews(long collegeId, long revisionId) {
        return jdbc.query(
                "SELECT * FROM result_discrepancy_review WHERE college_id=:college AND revision_id=:rev ORDER BY reviewed_at DESC, id DESC",
                params("college", collegeId, "rev", revisionId),
                (rs, n) -> new DiscrepancyReviewView(
                        rs.getLong("id"), rs.getLong("college_id"), rs.getLong("revision_id"),
                        DiscrepancyScopeKind.valueOf(rs.getString("scope_kind")),
                        rs.getObject("subject_outcome_id", Long.class),
                        rs.getString("metric_code") == null ? null : MetricCode.valueOf(rs.getString("metric_code")),
                        rs.getString("official_value_text"), rs.getString("calculated_value_text"),
                        rs.getString("delta_text"), rs.getString("disposition"),
                        DiscrepancyDecision.valueOf(rs.getString("decision")),
                        rs.getString("reason"), rs.getLong("reviewed_by_user_id"),
                        toInstant(rs, "reviewed_at")));
    }

    // --- Module 9.6 Historical Recalculation Query/Update Helpers ---

    public record RevisionSourcePartitionRow(
            long id,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            long confirmationReceiptId,
            long validationRunId,
            long publicationReleaseId,
            long policyVersionId,
            String validationDigest,
            String dependencyDigest,
            ContributionKind contributionKind) {}

    public List<RevisionSourcePartitionRow> listRevisionSourcePartitions(long collegeId, long revisionId) {
        return jdbc.query(
                "SELECT * FROM result_revision_source_partition WHERE college_id=:college AND revision_id=:rev ORDER BY id",
                params("college", collegeId, "rev", revisionId),
                (rs, n) -> new RevisionSourcePartitionRow(
                        rs.getLong("id"),
                        rs.getLong("candidate_id"),
                        rs.getInt("candidate_revision"),
                        rs.getInt("correction_revision"),
                        rs.getString("partition_key"),
                        rs.getLong("confirmation_receipt_id"),
                        rs.getLong("validation_run_id"),
                        rs.getLong("publication_release_id"),
                        rs.getLong("policy_version_id"),
                        rs.getString("validation_digest"),
                        rs.getString("dependency_digest"),
                        ContributionKind.valueOf(rs.getString("contribution_kind"))));
    }

    public Optional<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationIntentView> findRecalculationIntent(
            long collegeId, long intentId) {
        return jdbc.query(
                "SELECT * FROM result_recalculation_intent WHERE college_id=:college AND id=:id",
                params("college", collegeId, "id", intentId),
                (rs, n) -> new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationIntentView(
                        rs.getLong("id"), rs.getLong("college_id"), rs.getLong("activation_id"),
                        rs.getLong("course_id"), rs.getObject("authority_scope_id", Long.class),
                        rs.getLong("prior_policy_version_id"), rs.getLong("next_policy_version_id"),
                        rs.getString("state"))).stream().findFirst();
    }

    public List<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationIntentView> listRecalculationIntents(long collegeId) {
        return jdbc.query(
                "SELECT * FROM result_recalculation_intent WHERE college_id=:college ORDER BY id DESC",
                params("college", collegeId),
                (rs, n) -> new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationIntentView(
                        rs.getLong("id"), rs.getLong("college_id"), rs.getLong("activation_id"),
                        rs.getLong("course_id"), rs.getObject("authority_scope_id", Long.class),
                        rs.getLong("prior_policy_version_id"), rs.getLong("next_policy_version_id"),
                        rs.getString("state")));
    }

    public Optional<RecalculationRunView> findRecalculationRunByIdempotencyKey(long collegeId, String idempotencyKey) {
        return jdbc.query(
                "SELECT * FROM result_recalculation_run WHERE college_id=:college AND idempotency_key=:key",
                params("college", collegeId, "key", idempotencyKey),
                RECALC_RUN_MAPPER).stream().findFirst();
    }

    public List<RecalculationRunView> listRecalculationRuns(long collegeId, int page, int size) {
        return jdbc.query(
                "SELECT * FROM result_recalculation_run WHERE college_id=:college ORDER BY created_at DESC, id DESC LIMIT :lim OFFSET :off",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("lim", size)
                        .addValue("off", page * size),
                RECALC_RUN_MAPPER);
    }

    public long countRecalculationRuns(long collegeId) {
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_recalculation_run WHERE college_id=:college",
                params("college", collegeId),
                Long.class);
        return cnt == null ? 0L : cnt;
    }

    public boolean updateRecalculationRunStatus(
            long collegeId, long runId, RecalculationRunStatus status, Instant confirmedAt, long expectedVersion) {
        int updated = jdbc.update(
                "UPDATE result_recalculation_run SET status=:status, confirmed_at=:conf, version=version+1 " +
                        "WHERE college_id=:college AND id=:id AND version=:ver",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("id", runId)
                        .addValue("status", status.name())
                        .addValue("conf", status == RecalculationRunStatus.CONFIRMED ? utc(confirmedAt) : null)
                        .addValue("ver", expectedVersion));
        return updated == 1;
    }

    public List<Long> listDownstreamSemesterIdsWithEffectiveAggregates(
            long collegeId, long enrollmentId, long curriculumId, int fromSemesterNumber) {
        return jdbc.queryForList(
                "SELECT eca.up_to_semester_id " +
                        "FROM result_effective_cumulative_aggregate eca " +
                        "JOIN semesters s ON s.id = eca.up_to_semester_id AND s.college_id = eca.college_id " +
                        "WHERE eca.college_id=:college AND eca.enrollment_id=:enr AND eca.curriculum_id=:curr " +
                        "AND s.semester_number >= :semNum " +
                        "GROUP BY eca.up_to_semester_id, s.semester_number " +
                        "ORDER BY s.semester_number ASC",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("semNum", fromSemesterNumber),
                Long.class);
    }

    public record CumulativeAggregateSourceInfo(
            long policyVersionId,
            long sourceRevisionId,
            CoverageCompleteness coverageCompleteness
    ) {}

    public Optional<CumulativeAggregateSourceInfo> findEffectiveCumulativeSourceInfo(
            long collegeId, long enrollmentId, long curriculumId, long upToSemesterId) {
        List<CumulativeAggregateSourceInfo> rows = jdbc.query(
                "SELECT ca.policy_version_id, ca.source_revision_id, ca.coverage_completeness " +
                        "FROM result_effective_cumulative_aggregate eca " +
                        "JOIN result_cumulative_aggregate ca ON ca.id = eca.cumulative_aggregate_id AND ca.college_id = eca.college_id " +
                        "WHERE eca.college_id=:college AND eca.enrollment_id=:enr AND eca.curriculum_id=:curr " +
                        "AND eca.up_to_semester_id=:sem " +
                        "ORDER BY ca.snapshot_seq DESC, ca.id DESC LIMIT 1",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", upToSemesterId),
                (rs, rowNum) -> new CumulativeAggregateSourceInfo(
                        rs.getLong("policy_version_id"),
                        rs.getLong("source_revision_id"),
                        CoverageCompleteness.valueOf(rs.getString("coverage_completeness"))));
        return rows.stream().findFirst();
    }

    public List<SubjectOutcomeView> listSubjectOutcomesByRevision(long collegeId, long revisionId) {
        return jdbc.query(
                "SELECT * FROM result_subject_outcome WHERE college_id=:college AND revision_id=:rev ORDER BY id",
                params("college", collegeId, "rev", revisionId),
                SUBJECT_OUTCOME_MAPPER);
    }

    public java.util.Map<MetricCode, DecimalText> findEffectiveSemesterAggregateMap(
            long collegeId, long enrollmentId, long curriculumId, long semesterId) {
        java.util.Map<MetricCode, DecimalText> map = new java.util.LinkedHashMap<>();
        jdbc.query(
                "SELECT esa.metric_code, sa.effective_value " +
                        "FROM result_effective_semester_aggregate esa " +
                        "JOIN result_semester_aggregate sa ON sa.id = esa.semester_aggregate_id AND sa.college_id = esa.college_id " +
                        "WHERE esa.college_id=:college AND esa.enrollment_id=:enr AND esa.curriculum_id=:curr AND esa.semester_id=:sem",
                new MapSqlParameterSource()
                        .addValue("college", collegeId)
                        .addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId)
                        .addValue("sem", semesterId),
                rs -> {
                    MetricCode code = MetricCode.valueOf(rs.getString("metric_code"));
                    DecimalText val = DecimalText.fromSql(rs.getBigDecimal("effective_value"));
                    map.put(code, val);
                });
        return map;
    }

    // --- Stage 9.7-A BE-97-02 / BE-97-03 Discrepancy Queue & Detail Queries ---

    public List<DiscrepancyQueueRowView> listDiscrepancyQueue(
            long collegeId,
            DiscrepancyState stateFilter,
            Long courseId,
            Long semesterId,
            Boolean reviewableOnly,
            String search,
            int page,
            int size) {
        StringBuilder where = new StringBuilder(
                " WHERE r.college_id = :college AND r.discrepancy_state <> 'NONE' ");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("college", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (stateFilter != null) {
            where.append(" AND r.discrepancy_state = :dState ");
            p.addValue("dState", stateFilter.name());
        }
        if (courseId != null) {
            where.append(" AND a.course_id = :courseId ");
            p.addValue("courseId", courseId);
        }
        if (semesterId != null) {
            where.append(" AND a.semester_id = :semId ");
            p.addValue("semId", semesterId);
        }
        if (Boolean.TRUE.equals(reviewableOnly)) {
            where.append(" AND r.discrepancy_state = 'REVIEW_REQUIRED' ")
                    .append(" AND r.finality_state IN ('PROVISIONAL', 'FINAL') ")
                    .append(" AND (a.effective_revision_id IS NULL OR a.effective_revision_id = r.id) ")
                    .append(" AND pr.state = 'SEALED' AND pr.evidence_status = 'VERIFIED' ")
                    .append(" AND pr.discrepancy_disposition_rule = 'REVIEW_REQUIRED' ")
                    .append(" AND EXISTS (SELECT 1 FROM result_subject_outcome so_r WHERE so_r.college_id = r.college_id AND so_r.revision_id = r.id AND so_r.discrepancy_disposition = 'REVIEW_REQUIRED') ")
                    .append(" AND NOT EXISTS (SELECT 1 FROM result_subject_outcome so_b WHERE so_b.college_id = r.college_id AND so_b.revision_id = r.id AND so_b.discrepancy_disposition = 'BLOCKING') ");
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (COALESCE(se.hall_ticket_number, '') LIKE :q OR COALESCE(st.student_code, '') LIKE :q ")
                    .append("OR COALESCE(st.full_name, '') LIKE :q OR COALESCE(rec.session_code, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }
        String sql =
                "SELECT r.id AS revision_id, r.attempt_id, a.enrollment_id, a.student_id, " +
                        "se.hall_ticket_number, st.student_code, st.full_name, c.code AS course_code, " +
                        "sem.semester_number, rec.session_code, r.policy_version_id, rp.name AS policy_name, " +
                        "r.discrepancy_state, pr.discrepancy_disposition_rule, pr.state AS rule_state, pr.evidence_status AS rule_ev, " +
                        "r.finality_state, a.effective_revision_id, r.created_at, " +
                        "(SELECT COUNT(*) FROM result_subject_outcome so WHERE so.college_id = r.college_id AND so.revision_id = r.id) AS subj_cnt, " +
                        "(SELECT COUNT(*) FROM result_subject_outcome so_r WHERE so_r.college_id = r.college_id AND so_r.revision_id = r.id AND so_r.discrepancy_disposition = 'REVIEW_REQUIRED') AS rev_subj_cnt, " +
                        "(SELECT COUNT(*) FROM result_subject_outcome so_b WHERE so_b.college_id = r.college_id AND so_b.revision_id = r.id AND so_b.discrepancy_disposition = 'BLOCKING') AS blk_subj_cnt, " +
                        "(SELECT COUNT(*) FROM result_discrepancy_review rdr WHERE rdr.college_id = r.college_id AND rdr.revision_id = r.id) AS rev_cnt " +
                        "FROM result_authoritative_revision r " +
                        "JOIN result_exam_attempt a ON a.id = r.attempt_id AND a.college_id = r.college_id " +
                        "JOIN student_enrollments se ON se.id = a.enrollment_id AND se.college_id = a.college_id " +
                        "JOIN students st ON st.id = a.student_id AND st.college_id = a.college_id " +
                        "JOIN courses c ON c.id = a.course_id AND c.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        "JOIN result_policy_version rpv ON rpv.id = r.policy_version_id AND rpv.college_id = r.college_id " +
                        "JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                        "LEFT JOIN result_policy_processing_rule pr ON pr.college_id = r.college_id AND pr.policy_version_id = r.policy_version_id " +
                        where +
                        "ORDER BY r.created_at DESC, r.id DESC LIMIT :lim OFFSET :off";
        return jdbc.query(sql, p, (rs, n) -> {
            DiscrepancyState dState = DiscrepancyState.valueOf(rs.getString("discrepancy_state"));
            FinalityState finState = FinalityState.valueOf(rs.getString("finality_state"));
            long revId = rs.getLong("revision_id");
            Long effRevId = rs.getObject("effective_revision_id", Long.class);
            boolean isEffective = (effRevId == null || effRevId == revId);
            String ruleDispStr = rs.getString("discrepancy_disposition_rule");
            DiscrepancyDispositionRule ruleDisp = ruleDispStr == null ? null : DiscrepancyDispositionRule.valueOf(ruleDispStr);
            String ruleState = rs.getString("rule_state");
            String ruleEv = rs.getString("rule_ev");
            boolean hasRevSubj = rs.getInt("rev_subj_cnt") > 0;
            boolean hasBlkSubj = rs.getInt("blk_subj_cnt") > 0;
            String nonRevReason = computeNonReviewableReason(dState, finState, isEffective, ruleDisp, ruleState, ruleEv, hasRevSubj, hasBlkSubj);
            return new DiscrepancyQueueRowView(
                    revId, rs.getLong("attempt_id"), rs.getLong("enrollment_id"), rs.getLong("student_id"),
                    rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                    rs.getString("course_code"), rs.getInt("semester_number"), rs.getString("session_code"),
                    rs.getLong("policy_version_id"), rs.getString("policy_name"),
                    dState, ruleDisp, finState, isEffective, nonRevReason == null, nonRevReason,
                    rs.getInt("subj_cnt"), rs.getInt("rev_cnt"), toInstant(rs, "created_at"));
        });
    }

    public long countDiscrepancyQueue(
            long collegeId, DiscrepancyState stateFilter, Long courseId, Long semesterId, Boolean reviewableOnly, String search) {
        StringBuilder where = new StringBuilder(
                " WHERE r.college_id = :college AND r.discrepancy_state <> 'NONE' ");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("college", collegeId);
        if (stateFilter != null) {
            where.append(" AND r.discrepancy_state = :dState ");
            p.addValue("dState", stateFilter.name());
        }
        if (courseId != null) {
            where.append(" AND a.course_id = :courseId ");
            p.addValue("courseId", courseId);
        }
        if (semesterId != null) {
            where.append(" AND a.semester_id = :semId ");
            p.addValue("semId", semesterId);
        }
        if (Boolean.TRUE.equals(reviewableOnly)) {
            where.append(" AND r.discrepancy_state = 'REVIEW_REQUIRED' ")
                    .append(" AND r.finality_state IN ('PROVISIONAL', 'FINAL') ")
                    .append(" AND (a.effective_revision_id IS NULL OR a.effective_revision_id = r.id) ")
                    .append(" AND pr.state = 'SEALED' AND pr.evidence_status = 'VERIFIED' ")
                    .append(" AND pr.discrepancy_disposition_rule = 'REVIEW_REQUIRED' ")
                    .append(" AND EXISTS (SELECT 1 FROM result_subject_outcome so_r WHERE so_r.college_id = r.college_id AND so_r.revision_id = r.id AND so_r.discrepancy_disposition = 'REVIEW_REQUIRED') ")
                    .append(" AND NOT EXISTS (SELECT 1 FROM result_subject_outcome so_b WHERE so_b.college_id = r.college_id AND so_b.revision_id = r.id AND so_b.discrepancy_disposition = 'BLOCKING') ");
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (COALESCE(se.hall_ticket_number, '') LIKE :q OR COALESCE(st.student_code, '') LIKE :q ")
                    .append("OR COALESCE(st.full_name, '') LIKE :q OR COALESCE(rec.session_code, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }
        String sql =
                "SELECT COUNT(*) FROM result_authoritative_revision r " +
                        "JOIN result_exam_attempt a ON a.id = r.attempt_id AND a.college_id = r.college_id " +
                        "JOIN student_enrollments se ON se.id = a.enrollment_id AND se.college_id = a.college_id " +
                        "JOIN students st ON st.id = a.student_id AND st.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        "LEFT JOIN result_policy_processing_rule pr ON pr.college_id = r.college_id AND pr.policy_version_id = r.policy_version_id " +
                        where;
        Long cnt = jdbc.queryForObject(sql, p, Long.class);
        return cnt == null ? 0L : cnt;
    }

    public java.util.Map<Long, List<DiscrepancyComponentDetailView>> listComponentDetailsByRevision(long collegeId, long revisionId) {
        java.util.Map<Long, List<DiscrepancyComponentDetailView>> map = new java.util.LinkedHashMap<>();
        jdbc.query(
                "SELECT co.* FROM result_component_outcome co " +
                        "JOIN result_subject_outcome so ON so.id = co.subject_outcome_id AND so.college_id = co.college_id " +
                        "WHERE co.college_id = :college AND so.revision_id = :rev ORDER BY co.id",
                params("college", collegeId, "rev", revisionId),
                rs -> {
                    long soId = rs.getLong("subject_outcome_id");
                    map.computeIfAbsent(soId, k -> new java.util.ArrayList<>()).add(new DiscrepancyComponentDetailView(
                            rs.getLong("id"), rs.getString("component_code"),
                            DecimalText.fromSql(rs.getBigDecimal("official_marks")),
                            DecimalText.fromSql(rs.getBigDecimal("calculated_marks")),
                            DecimalText.fromSql(rs.getBigDecimal("effective_marks")),
                            DecimalText.fromSql(rs.getBigDecimal("max_marks")),
                            DecimalText.fromSql(rs.getBigDecimal("pass_marks")),
                            rs.getString("official_outcome"), rs.getString("calculated_outcome"),
                            rs.getString("effective_outcome"), rs.getString("exceptional_status_code")));
                });
        return map;
    }

    public Optional<DiscrepancyDetailView> findDiscrepancyDetail(long collegeId, long revisionId) {
        String sql =
                "SELECT r.id AS revision_id, r.revision_number, r.attempt_id, a.version AS attempt_version, " +
                        "a.enrollment_id, a.student_id, se.hall_ticket_number, st.student_code, st.full_name, " +
                        "c.code AS course_code, sem.semester_number, rec.session_code, r.policy_version_id, rp.name AS policy_name, " +
                        "r.processing_mode, pr.discrepancy_disposition_rule, pr.tolerance_decimal, pr.preferred_source, " +
                        "pr.state AS rule_state, pr.evidence_status AS rule_ev, " +
                        "r.coverage_kind, r.finality_state, r.discrepancy_state, a.effective_revision_id " +
                        "FROM result_authoritative_revision r " +
                        "JOIN result_exam_attempt a ON a.id = r.attempt_id AND a.college_id = r.college_id " +
                        "JOIN student_enrollments se ON se.id = a.enrollment_id AND se.college_id = a.college_id " +
                        "JOIN students st ON st.id = a.student_id AND st.college_id = a.college_id " +
                        "JOIN courses c ON c.id = a.course_id AND c.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        "JOIN result_policy_version rpv ON rpv.id = r.policy_version_id AND rpv.college_id = r.college_id " +
                        "JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                        "LEFT JOIN result_policy_processing_rule pr ON pr.college_id = r.college_id AND pr.policy_version_id = r.policy_version_id " +
                        "WHERE r.college_id = :college AND r.id = :rev";
        List<DiscrepancyDetailView> list = jdbc.query(sql, params("college", collegeId, "rev", revisionId), (rs, n) -> {
            DiscrepancyState dState = DiscrepancyState.valueOf(rs.getString("discrepancy_state"));
            FinalityState finState = FinalityState.valueOf(rs.getString("finality_state"));
            Long effRevId = rs.getObject("effective_revision_id", Long.class);
            boolean isEffective = (effRevId == null || effRevId == revisionId);
            String ruleDispStr = rs.getString("discrepancy_disposition_rule");
            DiscrepancyDispositionRule ruleDisp = ruleDispStr == null ? null : DiscrepancyDispositionRule.valueOf(ruleDispStr);
            java.util.Map<Long, List<DiscrepancyComponentDetailView>> compsBySubj = listComponentDetailsByRevision(collegeId, revisionId);
            List<SubjectOutcomeView> subjs = listSubjectOutcomesByRevision(collegeId, revisionId);
            boolean hasRevSubj = subjs.stream().anyMatch(so -> "REVIEW_REQUIRED".equals(so.discrepancyDisposition()));
            boolean hasBlkSubj = subjs.stream().anyMatch(so -> "BLOCKING".equals(so.discrepancyDisposition()));
            String nonRevReason = computeNonReviewableReason(
                    dState, finState, isEffective, ruleDisp, rs.getString("rule_state"), rs.getString("rule_ev"), hasRevSubj, hasBlkSubj);
            List<DiscrepancySubjectDetailView> subjViews = subjs.stream().map(so -> new DiscrepancySubjectDetailView(
                    so.id(), so.canonicalCurriculumSubjectId(), so.subjectCode(), so.unitType(), so.requirementType(),
                    so.officialMarks(), so.calculatedMarks(), so.effectiveMarks(), so.maxMarks(),
                    so.officialGrade(), so.calculatedGrade(), so.effectiveGrade(),
                    so.officialGradePoints(), so.calculatedGradePoints(), so.effectiveGradePoints(),
                    so.officialAssignedCredits(), so.calculatedAssignedCredits(), so.effectiveAssignedCredits(),
                    so.officialEarnedCredits(), so.calculatedEarnedCredits(), so.effectiveEarnedCredits(),
                    so.officialEligibleCredits(), so.calculatedEligibleCredits(), so.effectiveEligibleCredits(),
                    so.officialOutcome(), so.calculatedOutcome(), so.effectiveOutcome(),
                    so.exceptionalStatusCode(), so.discrepancyDisposition(),
                    compsBySubj.getOrDefault(so.id(), List.of()))).toList();
            List<DiscrepancyReviewView> reviews = listDiscrepancyReviews(collegeId, revisionId);
            String prefStr = rs.getString("preferred_source");
            return new DiscrepancyDetailView(
                    revisionId, rs.getInt("revision_number"), rs.getLong("attempt_id"), rs.getLong("attempt_version"),
                    rs.getLong("enrollment_id"), rs.getLong("student_id"),
                    rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                    rs.getString("course_code"), rs.getInt("semester_number"), rs.getString("session_code"),
                    rs.getLong("policy_version_id"), rs.getString("policy_name"),
                    Mode.valueOf(rs.getString("processing_mode")),
                    ruleDisp, DecimalText.fromSql(rs.getBigDecimal("tolerance_decimal")),
                    prefStr == null ? null : PreferredSource.valueOf(prefStr),
                    CoverageKind.valueOf(rs.getString("coverage_kind")),
                    finState, dState, isEffective, nonRevReason == null, nonRevReason, subjViews, reviews);
        });
        return list.stream().findFirst();
    }

    private static String computeNonReviewableReason(
            DiscrepancyState dState,
            FinalityState finState,
            boolean isEffective,
            DiscrepancyDispositionRule ruleDisp,
            String ruleState,
            String ruleEv,
            boolean hasReviewableSubject,
            boolean hasBlockingSubject) {
        if (dState != DiscrepancyState.REVIEW_REQUIRED) {
            return "Discrepancy state " + dState + " is not policy-reviewable.";
        }
        if (hasBlockingSubject) {
            return "Revision contains subject outcomes with BLOCKING discrepancy disposition.";
        }
        if (!hasReviewableSubject) {
            return "Revision contains no subject outcomes with REVIEW_REQUIRED discrepancy disposition.";
        }
        if (finState == FinalityState.SUPERSEDED || finState == FinalityState.CANCELLED) {
            return "Revision finality " + finState + " cannot be reviewed.";
        }
        if (!isEffective) {
            return "Historical non-effective revision requires Owner-only historical recalculation.";
        }
        if (!"SEALED".equals(ruleState) || !"VERIFIED".equals(ruleEv)) {
            return "Policy processing rule must be SEALED and VERIFIED.";
        }
        if (ruleDisp != DiscrepancyDispositionRule.REVIEW_REQUIRED) {
            return "Policy disposition rule " + ruleDisp + " does not permit review override.";
        }
        return null;
    }

    public List<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationRevisionOutcomeView> listRecalculationRunRevisions(
            long collegeId, long runId) {
        return jdbc.query(
                "SELECT r.id AS new_rev_id, r.attempt_id, r.predecessor_revision_id, r.policy_version_id AS target_pv, " +
                        "r.finality_state, r.discrepancy_state, pr.policy_version_id AS prior_pv, " +
                        "a.enrollment_id, se.hall_ticket_number, st.student_code, st.full_name, c.code AS course_code, sem.semester_number " +
                        "FROM result_authoritative_revision r " +
                        "JOIN result_exam_attempt a ON a.id = r.attempt_id AND a.college_id = r.college_id " +
                        "JOIN student_enrollments se ON se.id = a.enrollment_id AND se.college_id = a.college_id " +
                        "JOIN students st ON st.id = a.student_id AND st.college_id = a.college_id " +
                        "JOIN courses c ON c.id = a.course_id AND c.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "LEFT JOIN result_authoritative_revision pr ON pr.id = r.predecessor_revision_id AND pr.college_id = r.college_id " +
                        "WHERE r.college_id = :college AND r.recalculation_run_id = :runId ORDER BY r.id ASC",
                params("college", collegeId, "runId", runId),
                (rs, n) -> {
                    long newRevId = rs.getLong("new_rev_id");
                    Long predRevId = rs.getObject("predecessor_revision_id", Long.class);
                    java.util.Map<Long, SubjectOutcomeView> beforeSubjs = new java.util.LinkedHashMap<>();
                    if (predRevId != null) {
                        listSubjectOutcomesByRevision(collegeId, predRevId)
                                .forEach(s -> beforeSubjs.put(s.canonicalCurriculumSubjectId(), s));
                    }
                    List<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationSubjectDeltaView> subjDeltas =
                            listSubjectOutcomesByRevision(collegeId, newRevId).stream().map(after -> {
                                SubjectOutcomeView before = beforeSubjs.get(after.canonicalCurriculumSubjectId());
                                boolean chg = before == null
                                        || !java.util.Objects.equals(before.effectiveMarks(), after.effectiveMarks())
                                        || !java.util.Objects.equals(before.effectiveGrade(), after.effectiveGrade())
                                        || !java.util.Objects.equals(before.effectiveGradePoints(), after.effectiveGradePoints())
                                        || !java.util.Objects.equals(before.effectiveOutcome(), after.effectiveOutcome());
                                return new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationSubjectDeltaView(
                                        after.canonicalCurriculumSubjectId(), after.subjectCode(), chg, false, null,
                                        before != null ? before.effectiveMarks() : null, after.effectiveMarks(),
                                        before != null ? before.effectiveGrade() : null, after.effectiveGrade(),
                                        before != null ? before.effectiveGradePoints() : null, after.effectiveGradePoints(),
                                        before != null ? before.effectiveEarnedCredits() : null, after.effectiveEarnedCredits(),
                                        before != null ? before.effectiveEligibleCredits() : null, after.effectiveEligibleCredits(),
                                        before != null ? before.effectiveOutcome() : null, after.effectiveOutcome());
                            }).toList();

                    java.util.Map<MetricCode, DecimalText> beforeAggs = predRevId != null
                            ? findSemesterAggregateMapByRevision(collegeId, predRevId) : java.util.Map.of();
                    java.util.Map<MetricCode, DecimalText> afterAggs = findSemesterAggregateMapByRevision(collegeId, newRevId);
                    List<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationAggregateDeltaView> aggDeltas =
                            afterAggs.entrySet().stream().map(e -> {
                                DecimalText bVal = beforeAggs.get(e.getKey());
                                DecimalText aVal = e.getValue();
                                boolean chg = !java.util.Objects.equals(bVal, aVal);
                                return new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationAggregateDeltaView(
                                        e.getKey(), chg, bVal, aVal);
                            }).toList();

                    java.util.Map<MetricCode, DecimalText> beforeCumAggs = predRevId != null
                            ? findCumulativeAggregateMapByRevision(collegeId, predRevId) : java.util.Map.of();
                    java.util.Map<MetricCode, DecimalText> afterCumAggs = findCumulativeAggregateMapByRevision(collegeId, newRevId);
                    List<com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationAggregateDeltaView> cumDeltas =
                            afterCumAggs.entrySet().stream().map(e -> {
                                DecimalText bVal = beforeCumAggs.get(e.getKey());
                                DecimalText aVal = e.getValue();
                                boolean chg = !java.util.Objects.equals(bVal, aVal);
                                return new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationAggregateDeltaView(
                                        e.getKey(), chg, bVal, aVal);
                            }).toList();

                    return new com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationRevisionOutcomeView(
                            rs.getLong("attempt_id"), rs.getLong("enrollment_id"),
                            rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                            rs.getString("course_code"), rs.getInt("semester_number"),
                            predRevId, newRevId,
                            rs.getObject("prior_pv", Long.class), rs.getLong("target_pv"),
                            rs.getString("finality_state"), rs.getString("discrepancy_state"),
                            subjDeltas, aggDeltas, cumDeltas);
                });
    }

    private java.util.Map<MetricCode, DecimalText> findSemesterAggregateMapByRevision(long collegeId, long revisionId) {
        java.util.Map<MetricCode, DecimalText> map = new java.util.LinkedHashMap<>();
        jdbc.query(
                "SELECT metric_code, effective_value FROM result_semester_aggregate WHERE college_id=:college AND revision_id=:rev ORDER BY metric_code",
                params("college", collegeId, "rev", revisionId),
                rs -> { map.put(MetricCode.valueOf(rs.getString("metric_code")), DecimalText.fromSql(rs.getBigDecimal("effective_value"))); });
        return map;
    }

    private java.util.Map<MetricCode, DecimalText> findCumulativeAggregateMapByRevision(long collegeId, long revisionId) {
        java.util.Map<MetricCode, DecimalText> map = new java.util.LinkedHashMap<>();
        jdbc.query(
                "SELECT metric_code, effective_value FROM result_cumulative_aggregate WHERE college_id=:college AND source_revision_id=:rev ORDER BY metric_code",
                params("college", collegeId, "rev", revisionId),
                rs -> { map.put(MetricCode.valueOf(rs.getString("metric_code")), DecimalText.fromSql(rs.getBigDecimal("effective_value"))); });
        return map;
    }

    private static BigDecimal toSqlDecimal(DecimalText text) {
        return text == null ? null : text.value();
    }

    private static Timestamp utc(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant toInstant(ResultSet rs, String col) throws SQLException {
        Timestamp ts = rs.getTimestamp(col);
        return ts == null ? null : ts.toLocalDateTime().toInstant(ZoneOffset.UTC);
    }

    private static final RowMapper<PolicyProcessingRuleView> RULE_MAPPER = (rs, n) -> new PolicyProcessingRuleView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("policy_version_id"),
            ProcessingRuleState.valueOf(rs.getString("state")),
            AttemptSelectionRule.valueOf(rs.getString("attempt_selection_rule")),
            DiscrepancyDispositionRule.valueOf(rs.getString("discrepancy_disposition_rule")),
            DecimalText.fromSql(rs.getBigDecimal("tolerance_decimal")),
            rs.getString("preferred_source") == null ? null : PreferredSource.valueOf(rs.getString("preferred_source")),
            EvidenceStatus.valueOf(rs.getString("evidence_status")),
            rs.getString("source_evidence"), rs.getLong("created_by_user_id"),
            toInstant(rs, "created_at"), toInstant(rs, "sealed_at"), rs.getLong("version"));

    private static final RowMapper<ProcessingRequestView> REQUEST_MAPPER = (rs, n) -> new ProcessingRequestView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getString("idempotency_key"),
            rs.getString("request_scope_json"), rs.getString("request_payload_digest"),
            rs.getString("preview_digest"), rs.getString("dependency_digest"),
            ProcessingRequestStatus.valueOf(rs.getString("status")),
            rs.getString("claim_token"), rs.getLong("claim_generation"),
            toInstant(rs, "lease_expires_at"), rs.getLong("requested_by_user_id"),
            toInstant(rs, "started_at"), toInstant(rs, "completed_at"), rs.getLong("version"));

    private static final RowMapper<ProcessingPartitionOutcomeView> PARTITION_OUTCOME_MAPPER = (rs, n) -> new ProcessingPartitionOutcomeView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("request_id"),
            rs.getLong("candidate_id"), rs.getInt("candidate_revision"), rs.getInt("correction_revision"),
            rs.getString("partition_key"), rs.getString("dependency_group_key"),
            PartitionProcessingOutcome.valueOf(rs.getString("outcome")),
            rs.getObject("attempt_id", Long.class), rs.getObject("result_revision_id", Long.class),
            rs.getString("error_code"), rs.getString("message"), toInstant(rs, "updated_at"));

    private static final RowMapper<ExamAttemptView> ATTEMPT_MAPPER = (rs, n) -> new ExamAttemptView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("enrollment_id"),
            rs.getLong("student_id"), rs.getLong("course_id"), rs.getLong("batch_id"),
            rs.getLong("curriculum_id"), rs.getLong("semester_id"), rs.getLong("academic_year_id"),
            rs.getLong("exam_context_id"), ExamKind.valueOf(rs.getString("exam_kind")),
            rs.getInt("attempt_number"), rs.getObject("effective_revision_id", Long.class),
            toInstant(rs, "created_at"), rs.getLong("version"));

    private static final RowMapper<AuthoritativeRevisionView> REVISION_MAPPER = (rs, n) -> new AuthoritativeRevisionView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("attempt_id"),
            rs.getInt("revision_number"), rs.getObject("predecessor_revision_id", Long.class),
            rs.getLong("policy_version_id"), Mode.valueOf(rs.getString("processing_mode")),
            rs.getLong("source_request_id"), rs.getObject("recalculation_run_id", Long.class),
            CoverageKind.valueOf(rs.getString("coverage_kind")),
            FinalityState.valueOf(rs.getString("finality_state")),
            DiscrepancyState.valueOf(rs.getString("discrepancy_state")),
            rs.getString("reason"), rs.getLong("created_by_user_id"), toInstant(rs, "created_at"));

    private static final RowMapper<SubjectOutcomeView> SUBJECT_OUTCOME_MAPPER = (rs, n) -> new SubjectOutcomeView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("revision_id"),
            rs.getLong("canonical_curriculum_subject_id"), rs.getLong("delivered_curriculum_subject_id"),
            rs.getObject("equivalence_id", Long.class), rs.getLong("source_partition_id"),
            rs.getString("subject_code"), UnitType.valueOf(rs.getString("unit_type")),
            RequirementType.valueOf(rs.getString("requirement_type")),
            DecimalText.fromSql(rs.getBigDecimal("official_marks")),
            DecimalText.fromSql(rs.getBigDecimal("calculated_marks")),
            DecimalText.fromSql(rs.getBigDecimal("effective_marks")),
            DecimalText.fromSql(rs.getBigDecimal("max_marks")),
            rs.getString("official_grade"), rs.getString("calculated_grade"), rs.getString("effective_grade"),
            DecimalText.fromSql(rs.getBigDecimal("official_grade_points")),
            DecimalText.fromSql(rs.getBigDecimal("calculated_grade_points")),
            DecimalText.fromSql(rs.getBigDecimal("effective_grade_points")),
            DecimalText.fromSql(rs.getBigDecimal("official_assigned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("calculated_assigned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("effective_assigned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("official_earned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("calculated_earned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("effective_earned_credits")),
            DecimalText.fromSql(rs.getBigDecimal("official_eligible_credits")),
            DecimalText.fromSql(rs.getBigDecimal("calculated_eligible_credits")),
            DecimalText.fromSql(rs.getBigDecimal("effective_eligible_credits")),
            rs.getString("official_outcome"), rs.getString("calculated_outcome"), rs.getString("effective_outcome"),
            rs.getString("exceptional_status_code"), rs.getString("discrepancy_disposition"),
            rs.getString("provenance_json"));

    private static final RowMapper<EffectiveContributionView> CONTRIBUTION_MAPPER = (rs, n) -> new EffectiveContributionView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getLong("enrollment_id"),
            rs.getLong("curriculum_id"), rs.getLong("semester_id"), rs.getLong("canonical_curriculum_subject_id"),
            rs.getLong("active_attempt_id"), rs.getLong("active_revision_id"), rs.getLong("active_subject_outcome_id"),
            AttemptSelectionRule.valueOf(rs.getString("selection_rule")),
            rs.getString("selection_evidence_json"), toInstant(rs, "updated_at"), rs.getLong("version"));

    private static final RowMapper<RecalculationRunView> RECALC_RUN_MAPPER = (rs, n) -> new RecalculationRunView(
            rs.getLong("id"), rs.getLong("college_id"), rs.getObject("intent_id", Long.class),
            rs.getLong("actor_user_id"), rs.getString("idempotency_key"),
            rs.getString("impact_digest"), rs.getString("impact_json"),
            RecalculationRunStatus.valueOf(rs.getString("status")),
            rs.getString("reason"), toInstant(rs, "created_at"),
            toInstant(rs, "confirmed_at"), rs.getLong("version"));
}
