package com.acadlytic.modules.results.repository;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultRecordsDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.RevisionSourcePartitionRow;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;

/**
 * Stage 9.7-A BE-97-04–07 — Read-Only Authoritative Result Records Repository.
 * Queries only V24 authoritative tables (never unprocessed staging candidates).
 */
@Repository
public class ResultRecordsRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final ResultProcessingFoundationRepository procRepo;

    public ResultRecordsRepository(
            NamedParameterJdbcTemplate jdbc,
            ResultProcessingFoundationRepository procRepo) {
        this.jdbc = jdbc;
        this.procRepo = procRepo;
    }

    public Page<StudentResultDirectoryRowView> listStudentResults(
            long collegeId, Long courseId, Long batchId, Long semesterId, String search, int page, int size) {
        StringBuilder where = new StringBuilder(
                " WHERE se.college_id = :college AND EXISTS (" +
                        "SELECT 1 FROM result_exam_attempt a " +
                        "JOIN result_authoritative_revision r ON r.id = a.effective_revision_id AND r.college_id = a.college_id " +
                        "WHERE a.college_id = se.college_id AND a.enrollment_id = se.id AND a.effective_revision_id IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED')");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("college", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (semesterId != null) {
            where.append(" AND a.semester_id = :semId ");
            p.addValue("semId", semesterId);
        }
        where.append(") ");
        if (courseId != null) {
            where.append(" AND se.course_id = :courseId ");
            p.addValue("courseId", courseId);
        }
        if (batchId != null) {
            where.append(" AND se.batch_id = :batchId ");
            p.addValue("batchId", batchId);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (COALESCE(se.hall_ticket_number, '') LIKE :q OR COALESCE(st.student_code, '') LIKE :q ")
                    .append("OR COALESCE(st.full_name, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }

        String fromClause =
                "FROM student_enrollments se " +
                        "JOIN students st ON st.id = se.student_id AND st.college_id = se.college_id " +
                        "JOIN courses c ON c.id = se.course_id AND c.college_id = se.college_id " +
                        "JOIN course_batches cb ON cb.id = se.batch_id AND cb.college_id = se.college_id ";

        Long totalObj = jdbc.queryForObject("SELECT COUNT(*) " + fromClause + where, p, Long.class);
        long total = totalObj == null ? 0L : totalObj;
        if (total == 0) {
            return new Page<>(List.of(), page, size, 0L);
        }

        List<StudentResultDirectoryRowView> rows = jdbc.query(
                "SELECT se.id AS enrollment_id, se.student_id, se.hall_ticket_number, st.student_code, st.full_name, " +
                        "se.course_id, c.code AS course_code, c.name AS course_name, se.batch_id, cb.code AS batch_code, se.curriculum_id, " +
                        "(SELECT COUNT(DISTINCT a2.semester_id) FROM result_exam_attempt a2 " +
                        "  WHERE a2.college_id = se.college_id AND a2.enrollment_id = se.id AND a2.effective_revision_id IS NOT NULL) AS sem_cnt, " +
                        "(SELECT MAX(sem2.semester_number) FROM result_exam_attempt a3 " +
                        "  JOIN semesters sem2 ON sem2.id = a3.semester_id AND sem2.college_id = a3.college_id " +
                        "  WHERE a3.college_id = se.college_id AND a3.enrollment_id = se.id AND a3.effective_revision_id IS NOT NULL) AS max_sem, " +
                        "(SELECT r3.finality_state FROM result_exam_attempt a4 " +
                        "  JOIN result_authoritative_revision r3 ON r3.id = a4.effective_revision_id AND r3.college_id = a4.college_id " +
                        "  JOIN semesters sem3 ON sem3.id = a4.semester_id AND sem3.college_id = a4.college_id " +
                        "  WHERE a4.college_id = se.college_id AND a4.enrollment_id = se.id AND a4.effective_revision_id IS NOT NULL " +
                        "  ORDER BY sem3.semester_number DESC, a4.attempt_number DESC LIMIT 1) AS latest_fin, " +
                        "(SELECT COUNT(*) FROM result_exam_attempt a5 " +
                        "  JOIN result_authoritative_revision r5 ON r5.id = a5.effective_revision_id AND r5.college_id = a5.college_id " +
                        "  WHERE a5.college_id = se.college_id AND a5.enrollment_id = se.id " +
                        "  AND r5.discrepancy_state IN ('REVIEW_REQUIRED', 'BLOCKED')) AS disc_cnt " +
                        fromClause + where +
                        "ORDER BY st.full_name ASC, se.id ASC LIMIT :lim OFFSET :off",
                p,
                (rs, n) -> {
                    long enrId = rs.getLong("enrollment_id");
                    String finStr = rs.getString("latest_fin");
                    return new StudentResultDirectoryRowView(
                            enrId, rs.getLong("student_id"),
                            rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                            rs.getLong("course_id"), rs.getString("course_code"), rs.getString("course_name"),
                            rs.getLong("batch_id"), rs.getString("batch_code"), rs.getLong("curriculum_id"),
                            rs.getInt("sem_cnt"), rs.getInt("max_sem"),
                            finStr == null ? FinalityState.PROVISIONAL : FinalityState.valueOf(finStr),
                            rs.getInt("disc_cnt") > 0,
                            listLatestEnrollmentMetrics(collegeId, enrId));
                });
        return new Page<>(rows, page, size, total);
    }

    public Optional<StudentResultDetailView> findStudentResultDetail(long collegeId, long enrollmentId, Long requestedSemesterId) {
        List<StudentResultDetailView> headerList = jdbc.query(
                "SELECT se.id AS enrollment_id, se.student_id, se.hall_ticket_number, st.student_code, st.full_name, " +
                        "se.course_id, c.code AS course_code, c.name AS course_name, se.batch_id, cb.code AS batch_code, " +
                        "se.curriculum_id, cur.version_label " +
                        "FROM student_enrollments se " +
                        "JOIN students st ON st.id = se.student_id AND st.college_id = se.college_id " +
                        "JOIN courses c ON c.id = se.course_id AND c.college_id = se.college_id " +
                        "JOIN course_batches cb ON cb.id = se.batch_id AND cb.college_id = se.college_id " +
                        "JOIN curricula cur ON cur.id = se.curriculum_id AND cur.college_id = se.college_id " +
                        "WHERE se.college_id = :college AND se.id = :enr " +
                        "AND EXISTS (SELECT 1 FROM result_exam_attempt a WHERE a.college_id = se.college_id AND a.enrollment_id = se.id AND a.effective_revision_id IS NOT NULL)",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId),
                (rs, n) -> {
                    List<ProcessedSemesterTabView> tabs = listProcessedSemesterTabs(collegeId, enrollmentId);
                    StudentSemesterDetailView selected = null;
                    if (!tabs.isEmpty()) {
                        long targetSemId = requestedSemesterId != null
                                ? requestedSemesterId
                                : tabs.getLast().semesterId();
                        selected = buildSemesterDetail(collegeId, enrollmentId, rs.getLong("curriculum_id"), targetSemId);
                    }
                    return new StudentResultDetailView(
                            rs.getLong("enrollment_id"), rs.getLong("student_id"),
                            rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                            rs.getLong("course_id"), rs.getString("course_code"), rs.getString("course_name"),
                            rs.getLong("batch_id"), rs.getString("batch_code"),
                            rs.getLong("curriculum_id"), rs.getString("version_label"),
                            tabs, selected);
                });
        return headerList.stream().findFirst();
    }

    public Page<SemesterResultDirectoryRowView> listSemesterResults(
            long collegeId, Long academicYearId, Long courseId, Long batchId, Long semesterId, Long examContextId,
            Long publicationReleaseId, String search, int page, int size) {
        StringBuilder where = new StringBuilder(
                " WHERE a.college_id = :college AND a.effective_revision_id IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') ");
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("college", collegeId)
                .addValue("lim", size)
                .addValue("off", page * size);
        if (academicYearId != null) {
            where.append(" AND a.academic_year_id = :ayId ");
            p.addValue("ayId", academicYearId);
        }
        if (courseId != null) {
            where.append(" AND a.course_id = :courseId ");
            p.addValue("courseId", courseId);
        }
        if (batchId != null) {
            where.append(" AND a.batch_id = :batchId ");
            p.addValue("batchId", batchId);
        }
        if (semesterId != null) {
            where.append(" AND a.semester_id = :semId ");
            p.addValue("semId", semesterId);
        }
        if (examContextId != null) {
            where.append(" AND a.exam_context_id = :examId ");
            p.addValue("examId", examContextId);
        }
        if (publicationReleaseId != null) {
            where.append(" AND rsp.publication_release_id = :pubRelId ");
            p.addValue("pubRelId", publicationReleaseId);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (COALESCE(se.hall_ticket_number, '') LIKE :q OR COALESCE(st.student_code, '') LIKE :q ")
                    .append("OR COALESCE(st.full_name, '') LIKE :q OR COALESCE(rec.session_code, '') LIKE :q) ");
            p.addValue("q", "%" + search.trim() + "%");
        }

        String fromClause =
                "FROM result_exam_attempt a " +
                        "JOIN result_authoritative_revision r ON r.id = a.effective_revision_id AND r.college_id = a.college_id " +
                        "JOIN student_enrollments se ON se.id = a.enrollment_id AND se.college_id = a.college_id " +
                        "JOIN students st ON st.id = a.student_id AND st.college_id = a.college_id " +
                        "JOIN courses c ON c.id = a.course_id AND c.college_id = a.college_id " +
                        "JOIN course_batches cb ON cb.id = a.batch_id AND cb.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        "LEFT JOIN result_revision_source_partition rsp ON rsp.college_id = r.college_id AND rsp.revision_id = r.id " +
                        "LEFT JOIN result_publication_release rel ON rel.id = rsp.publication_release_id AND rel.college_id = r.college_id ";

        Long totalObj = jdbc.queryForObject("SELECT COUNT(DISTINCT a.id) " + fromClause + where, p, Long.class);
        long total = totalObj == null ? 0L : totalObj;
        if (total == 0) {
            return new Page<>(List.of(), page, size, 0L);
        }

        List<SemesterResultDirectoryRowView> rows = jdbc.query(
                "SELECT a.id AS attempt_id, a.enrollment_id, a.student_id, se.hall_ticket_number, st.student_code, st.full_name, " +
                        "c.code AS course_code, cb.code AS batch_code, a.semester_id, sem.semester_number, " +
                        "a.exam_context_id, rec.session_code, a.exam_kind, MAX(rel.release_code) AS release_code, " +
                        "r.coverage_kind, r.id AS revision_id, r.revision_number, r.finality_state, r.discrepancy_state " +
                        fromClause + where +
                        "GROUP BY a.id, a.enrollment_id, a.student_id, se.hall_ticket_number, st.student_code, st.full_name, " +
                        "c.code, cb.code, a.semester_id, sem.semester_number, a.exam_context_id, rec.session_code, a.exam_kind, " +
                        "r.coverage_kind, r.id, r.revision_number, r.finality_state, r.discrepancy_state " +
                        "ORDER BY sem.semester_number DESC, st.full_name ASC, a.id DESC LIMIT :lim OFFSET :off",
                p,
                (rs, n) -> new SemesterResultDirectoryRowView(
                        rs.getLong("attempt_id"), rs.getLong("enrollment_id"), rs.getLong("student_id"),
                        rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                        rs.getString("course_code"), rs.getString("batch_code"),
                        rs.getLong("semester_id"), rs.getInt("semester_number"),
                        rs.getLong("exam_context_id"), rs.getString("session_code"),
                        ExamKind.valueOf(rs.getString("exam_kind")), rs.getString("release_code"),
                        CoverageKind.valueOf(rs.getString("coverage_kind")),
                        rs.getLong("revision_id"), rs.getInt("revision_number"),
                        FinalityState.valueOf(rs.getString("finality_state")),
                        DiscrepancyState.valueOf(rs.getString("discrepancy_state")),
                        listEffectiveSemesterMetricsForRevision(collegeId, rs.getLong("revision_id"))));
        return new Page<>(rows, page, size, total);
    }

    public Optional<StudentAttemptHistoryView> findAttemptHistory(long collegeId, long enrollmentId, Long semesterId) {
        List<StudentAttemptHistoryView> res = jdbc.query(
                "SELECT se.id AS enrollment_id, se.student_id, se.hall_ticket_number, st.student_code, st.full_name " +
                        "FROM student_enrollments se " +
                        "JOIN students st ON st.id = se.student_id AND st.college_id = se.college_id " +
                        "WHERE se.college_id = :college AND se.id = :enr",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId),
                (rs, n) -> {
                    List<AttemptHistoryItemView> attempts = listAttemptsWithRevisions(collegeId, enrollmentId, semesterId);
                    List<EffectiveContributionSummaryView> contribs = listEffectiveContributionSummaries(collegeId, enrollmentId, semesterId);
                    return new StudentAttemptHistoryView(
                            rs.getLong("enrollment_id"), rs.getLong("student_id"),
                            rs.getString("hall_ticket_number"), rs.getString("student_code"), rs.getString("full_name"),
                            attempts, contribs);
                });
        return res.stream().findFirst();
    }

    private List<MetricValueView> listLatestEnrollmentMetrics(long collegeId, long enrollmentId) {
        return jdbc.query(
                "SELECT esa.metric_code, sa.effective_value " +
                        "FROM result_effective_semester_aggregate esa " +
                        "JOIN result_semester_aggregate sa ON sa.id = esa.semester_aggregate_id AND sa.college_id = esa.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = sa.revision_id AND r.college_id = sa.college_id " +
                        "JOIN semesters s ON s.id = esa.semester_id AND s.college_id = esa.college_id " +
                        "WHERE esa.college_id = :college AND esa.enrollment_id = :enr " +
                        "AND sa.effective_value IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "AND r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED') " +
                        "AND s.semester_number = (" +
                        "  SELECT MAX(s2.semester_number) FROM result_effective_semester_aggregate esa2 " +
                        "  JOIN result_semester_aggregate sa2 ON sa2.id = esa2.semester_aggregate_id AND sa2.college_id = esa2.college_id " +
                        "  JOIN result_authoritative_revision r2 ON r2.id = sa2.revision_id AND r2.college_id = sa2.college_id " +
                        "  JOIN semesters s2 ON s2.id = esa2.semester_id AND s2.college_id = esa2.college_id " +
                        "  WHERE esa2.college_id = :college AND esa2.enrollment_id = :enr " +
                        "  AND r2.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "  AND r2.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED')" +
                        ") ORDER BY esa.metric_code",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId),
                (rs, n) -> new MetricValueView(
                        MetricCode.valueOf(rs.getString("metric_code")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_value"))));
    }

    private List<MetricValueView> listEffectiveSemesterMetricsForRevision(long collegeId, long revisionId) {
        return jdbc.query(
                "SELECT sa.metric_code, sa.effective_value " +
                        "FROM result_effective_semester_aggregate esa " +
                        "JOIN result_semester_aggregate sa ON sa.id = esa.semester_aggregate_id AND sa.college_id = esa.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = sa.revision_id AND r.college_id = sa.college_id " +
                        "WHERE esa.college_id = :college AND sa.revision_id = :rev AND sa.effective_value IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "AND r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED') " +
                        "ORDER BY sa.metric_code",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("rev", revisionId),
                (rs, n) -> new MetricValueView(
                        MetricCode.valueOf(rs.getString("metric_code")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_value"))));
    }

    private List<ProcessedSemesterTabView> listProcessedSemesterTabs(long collegeId, long enrollmentId) {
        return jdbc.query(
                "SELECT a.semester_id, sem.semester_number, sem.name AS semester_name, " +
                        "r.finality_state, r.discrepancy_state, r.coverage_kind, r.policy_version_id, rp.name AS policy_name, r.processing_mode " +
                        "FROM result_exam_attempt a " +
                        "JOIN result_authoritative_revision r ON r.id = a.effective_revision_id AND r.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_policy_version rpv ON rpv.id = r.policy_version_id AND rpv.college_id = r.college_id " +
                        "JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                        "WHERE a.college_id = :college AND a.enrollment_id = :enr AND a.effective_revision_id IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "ORDER BY sem.semester_number ASC, (r.finality_state = 'FINAL') DESC, a.attempt_number DESC",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId),
                (rs, n) -> new ProcessedSemesterTabView(
                        rs.getLong("semester_id"), rs.getInt("semester_number"), rs.getString("semester_name"),
                        FinalityState.valueOf(rs.getString("finality_state")),
                        DiscrepancyState.valueOf(rs.getString("discrepancy_state")),
                        CoverageKind.valueOf(rs.getString("coverage_kind")) == CoverageKind.PARTIAL
                                ? CoverageCompleteness.PARTIAL : CoverageCompleteness.COMPLETE,
                        rs.getLong("policy_version_id"), rs.getString("policy_name"),
                        Mode.valueOf(rs.getString("processing_mode"))));
    }

    private StudentSemesterDetailView buildSemesterDetail(
            long collegeId, long enrollmentId, long curriculumId, long semesterId) {
        RevisionLineageView lineage = jdbc.query(
                "SELECT a.id AS attempt_id, a.exam_context_id, rec.session_code, a.exam_kind, " +
                        "r.id AS revision_id, r.revision_number, r.predecessor_revision_id, r.recalculation_run_id, " +
                        "MAX(rel.release_code) AS release_code, r.coverage_kind, r.created_at, sem.semester_number, sem.name AS semester_name " +
                        "FROM result_exam_attempt a " +
                        "JOIN result_authoritative_revision r ON r.id = a.effective_revision_id AND r.college_id = a.college_id " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        "LEFT JOIN result_revision_source_partition rsp ON rsp.college_id = r.college_id AND rsp.revision_id = r.id " +
                        "LEFT JOIN result_publication_release rel ON rel.id = rsp.publication_release_id AND rel.college_id = r.college_id " +
                        "WHERE a.college_id = :college AND a.enrollment_id = :enr AND a.semester_id = :sem AND a.effective_revision_id IS NOT NULL " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "GROUP BY a.id, a.exam_context_id, rec.session_code, a.exam_kind, r.id, r.revision_number, r.predecessor_revision_id, r.recalculation_run_id, r.coverage_kind, r.created_at, sem.semester_number, sem.name, r.finality_state, r.discrepancy_state " +
                        "ORDER BY (r.finality_state = 'FINAL') DESC, (r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED')) DESC, a.attempt_number DESC LIMIT 1",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId).addValue("sem", semesterId),
                (rs, n) -> new RevisionLineageView(
                        rs.getLong("attempt_id"), rs.getLong("exam_context_id"), rs.getString("session_code"),
                        ExamKind.valueOf(rs.getString("exam_kind")), rs.getLong("revision_id"), rs.getInt("revision_number"),
                        rs.getObject("predecessor_revision_id", Long.class), rs.getObject("recalculation_run_id", Long.class),
                        rs.getString("release_code"), CoverageKind.valueOf(rs.getString("coverage_kind")),
                        toInstant(rs, "created_at"))).stream().findFirst().orElse(null);
        if (lineage == null) return null;

        // OBS-97A-02: Prefer persisted result_effective_contribution (respecting BEST_ELIGIBLE / LATEST_ELIGIBLE & DV-08-11)
        List<SubjectOutcomeView> effectiveSubjects = jdbc.query(
                "SELECT so.* FROM result_effective_contribution ec " +
                        "JOIN result_subject_outcome so ON so.id = ec.active_subject_outcome_id AND so.college_id = ec.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = ec.active_revision_id AND r.college_id = ec.college_id " +
                        "WHERE ec.college_id = :college AND ec.enrollment_id = :enr AND ec.curriculum_id = :curr AND ec.semester_id = :sem " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "AND r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED') " +
                        "ORDER BY so.subject_code ASC, so.id ASC",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId).addValue("sem", semesterId),
                (rs, n) -> new SubjectOutcomeView(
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
                        rs.getString("provenance_json")));
        // OBS-97A-02: Never silently promote a historical/unselected revision when result_effective_contribution is missing;
        // only fall back to the attempt revision's unresolved outcomes when the revision itself has pending discrepancy review/block.
        List<SubjectOutcomeView> sourceOutcomes = !effectiveSubjects.isEmpty()
                ? effectiveSubjects
                : procRepo.listSubjectOutcomesByRevision(collegeId, lineage.revisionId()).stream()
                        .filter(so -> so.effectiveOutcome() == null && ("REVIEW_REQUIRED".equals(so.discrepancyDisposition()) || "BLOCKING".equals(so.discrepancyDisposition())))
                        .toList();
        List<RecordSubjectOutcomeView> subjects = sourceOutcomes.stream()
                .map(so -> {
                    Map<Long, List<DiscrepancyComponentDetailView>> revComps =
                            procRepo.listComponentDetailsByRevision(collegeId, so.revisionId());
                    return new RecordSubjectOutcomeView(
                            so.id(), so.canonicalCurriculumSubjectId(), so.subjectCode(), so.unitType(), so.requirementType(),
                            so.officialMarks(), so.calculatedMarks(), so.effectiveMarks(), so.maxMarks(),
                            so.officialGrade(), so.calculatedGrade(), so.effectiveGrade(),
                            so.officialGradePoints(), so.calculatedGradePoints(), so.effectiveGradePoints(),
                            so.officialAssignedCredits(), so.calculatedAssignedCredits(), so.effectiveAssignedCredits(),
                            so.officialEarnedCredits(), so.calculatedEarnedCredits(), so.effectiveEarnedCredits(),
                            so.officialEligibleCredits(), so.calculatedEligibleCredits(), so.effectiveEligibleCredits(),
                            so.officialOutcome(), so.calculatedOutcome(), so.effectiveOutcome(),
                            so.exceptionalStatusCode(), so.discrepancyDisposition(),
                            revComps.getOrDefault(so.id(), List.of()));
                })
                .toList();

        List<RecordAggregateMetricView> semMetrics = jdbc.query(
                "SELECT sa.metric_code, sa.official_value, sa.calculated_value, sa.effective_value, sa.coverage_completeness, sa.finality_state " +
                        "FROM result_effective_semester_aggregate esa " +
                        "JOIN result_semester_aggregate sa ON sa.id = esa.semester_aggregate_id AND sa.college_id = esa.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = sa.revision_id AND r.college_id = sa.college_id " +
                        "WHERE esa.college_id = :college AND esa.enrollment_id = :enr AND esa.curriculum_id = :curr AND esa.semester_id = :sem " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "AND r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED') " +
                        "ORDER BY sa.metric_code",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId).addValue("sem", semesterId),
                (rs, n) -> new RecordAggregateMetricView(
                        MetricCode.valueOf(rs.getString("metric_code")),
                        DecimalText.fromSql(rs.getBigDecimal("official_value")),
                        DecimalText.fromSql(rs.getBigDecimal("calculated_value")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_value")),
                        CoverageCompleteness.valueOf(rs.getString("coverage_completeness")),
                        FinalityState.valueOf(rs.getString("finality_state"))));

        List<RecordAggregateMetricView> cumMetrics = jdbc.query(
                "SELECT ca.metric_code, ca.official_value, ca.calculated_value, ca.effective_value, ca.coverage_completeness, ca.finality_state " +
                        "FROM result_effective_cumulative_aggregate eca " +
                        "JOIN result_cumulative_aggregate ca ON ca.id = eca.cumulative_aggregate_id AND ca.college_id = eca.college_id " +
                        "JOIN result_authoritative_revision r ON r.id = ca.source_revision_id AND r.college_id = ca.college_id " +
                        "WHERE eca.college_id = :college AND eca.enrollment_id = :enr AND eca.curriculum_id = :curr AND eca.up_to_semester_id = :sem " +
                        "AND r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED') " +
                        "AND r.discrepancy_state NOT IN ('REVIEW_REQUIRED', 'BLOCKED') " +
                        "ORDER BY ca.metric_code",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId)
                        .addValue("curr", curriculumId).addValue("sem", semesterId),
                (rs, n) -> new RecordAggregateMetricView(
                        MetricCode.valueOf(rs.getString("metric_code")),
                        DecimalText.fromSql(rs.getBigDecimal("official_value")),
                        DecimalText.fromSql(rs.getBigDecimal("calculated_value")),
                        DecimalText.fromSql(rs.getBigDecimal("effective_value")),
                        CoverageCompleteness.valueOf(rs.getString("coverage_completeness")),
                        FinalityState.valueOf(rs.getString("finality_state"))));

        Map<String, Object> semMeta = jdbc.queryForMap(
                "SELECT semester_number, name FROM semesters WHERE college_id = :college AND id = :sem",
                new MapSqlParameterSource().addValue("college", collegeId).addValue("sem", semesterId));
        return new StudentSemesterDetailView(
                semesterId, ((Number) semMeta.get("semester_number")).intValue(), (String) semMeta.get("name"),
                subjects, semMetrics, cumMetrics, lineage);
    }

    private List<AttemptHistoryItemView> listAttemptsWithRevisions(long collegeId, long enrollmentId, Long semesterId) {
        StringBuilder where = new StringBuilder(" WHERE a.college_id = :college AND a.enrollment_id = :enr ");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId);
        if (semesterId != null) {
            where.append(" AND a.semester_id = :sem ");
            p.addValue("sem", semesterId);
        }
        return jdbc.query(
                "SELECT a.*, sem.semester_number, rec.session_code FROM result_exam_attempt a " +
                        "JOIN semesters sem ON sem.id = a.semester_id AND sem.college_id = a.college_id " +
                        "JOIN result_exam_context rec ON rec.id = a.exam_context_id AND rec.college_id = a.college_id " +
                        where + "ORDER BY sem.semester_number ASC, a.attempt_number ASC",
                p,
                (rs, n) -> {
                    long attId = rs.getLong("id");
                    List<AttemptRevisionHistoryItemView> revs = jdbc.query(
                            "SELECT r.*, rp.name AS policy_name FROM result_authoritative_revision r " +
                                    "JOIN result_policy_version rpv ON rpv.id = r.policy_version_id AND rpv.college_id = r.college_id " +
                                    "JOIN result_policy rp ON rp.id = rpv.policy_id AND rp.college_id = rpv.college_id " +
                                    "WHERE r.college_id = :college AND r.attempt_id = :att ORDER BY r.revision_number ASC",
                            new MapSqlParameterSource().addValue("college", collegeId).addValue("att", attId),
                            (rr, rn) -> {
                                long rId = rr.getLong("id");
                                List<RevisionSourcePartitionRow> parts = procRepo.listRevisionSourcePartitions(collegeId, rId);
                                return new AttemptRevisionHistoryItemView(
                                        rId, rr.getInt("revision_number"), rr.getObject("predecessor_revision_id", Long.class),
                                        rr.getObject("recalculation_run_id", Long.class), rr.getLong("policy_version_id"),
                                        rr.getString("policy_name"), Mode.valueOf(rr.getString("processing_mode")),
                                        CoverageKind.valueOf(rr.getString("coverage_kind")),
                                        FinalityState.valueOf(rr.getString("finality_state")),
                                        DiscrepancyState.valueOf(rr.getString("discrepancy_state")),
                                        rr.getString("reason"), toInstant(rr, "created_at"), parts);
                            });
                    return new AttemptHistoryItemView(
                            attId, rs.getLong("semester_id"), rs.getInt("semester_number"),
                            rs.getLong("exam_context_id"), rs.getString("session_code"),
                            ExamKind.valueOf(rs.getString("exam_kind")), rs.getInt("attempt_number"),
                            rs.getObject("effective_revision_id", Long.class), revs);
                });
    }

    private List<EffectiveContributionSummaryView> listEffectiveContributionSummaries(
            long collegeId, long enrollmentId, Long semesterId) {
        StringBuilder where = new StringBuilder(" WHERE ec.college_id = :college AND ec.enrollment_id = :enr ");
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("college", collegeId).addValue("enr", enrollmentId);
        if (semesterId != null) {
            where.append(" AND ec.semester_id = :sem ");
            p.addValue("sem", semesterId);
        }
        return jdbc.query(
                "SELECT ec.canonical_curriculum_subject_id, so.subject_code, ec.active_attempt_id, " +
                        "ec.active_revision_id, ec.selection_rule, ec.selection_evidence_json " +
                        "FROM result_effective_contribution ec " +
                        "JOIN result_subject_outcome so ON so.id = ec.active_subject_outcome_id AND so.college_id = ec.college_id " +
                        where + "ORDER BY ec.semester_id ASC, so.subject_code ASC",
                p,
                (rs, n) -> new EffectiveContributionSummaryView(
                        rs.getLong("canonical_curriculum_subject_id"), rs.getString("subject_code"),
                        rs.getLong("active_attempt_id"), rs.getLong("active_revision_id"),
                        AttemptSelectionRule.valueOf(rs.getString("selection_rule")),
                        rs.getString("selection_evidence_json")));
    }

    private static Instant toInstant(ResultSet rs, String col) throws SQLException {
        Timestamp ts = rs.getTimestamp(col);
        return ts == null ? null : ts.toLocalDateTime().toInstant(ZoneOffset.UTC);
    }
}
