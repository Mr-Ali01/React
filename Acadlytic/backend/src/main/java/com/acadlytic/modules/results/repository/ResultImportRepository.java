package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultImportDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

@Repository
public class ResultImportRepository {
    public record JobRow(
            long id,
            long collegeId,
            long sourceId,
            Long previousJobId,
            ImportFileFormat fileFormat,
            JobStatus jobStatus,
            int jobRevision,
            Long mappingProfileVersionId,
            String oneTimeMappingDigest,
            LayoutKind layoutKind,
            InspectionResult inspection,
            MappingConfig mapping,
            ImportPreviewSummary previewSummary,
            List<Long> candidateIds,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record EnrollmentLookup(
            long enrollmentId,
            long studentId,
            String studentCode,
            String hallTicketNumber,
            long courseId,
            long batchId,
            long curriculumId,
            long academicYearId) {}

    public record SubjectLookup(
            long curriculumSubjectId,
            String effectiveCode,
            String unitType,
            String requirementType) {}

    private static final TypeReference<List<Long>> LONG_LIST = new TypeReference<>() {};
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public ResultImportRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public long insertProfile(long collegeId, String code, String normalizedName, String name,
                              LayoutKind layoutKind, ImportFileFormat fileFormat, Long courseId,
                              Long authorityScopeId, long actorId, Instant now) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("code", code);
        fields.put("normalized_name", normalizedName);
        fields.put("name", name);
        fields.put("layout_kind", layoutKind.name());
        fields.put("file_format", fileFormat.name());
        fields.put("course_id", courseId);
        fields.put("authority_scope_id", authorityScopeId);
        fields.put("status", ProfileStatus.ACTIVE.name());
        fields.put("current_version", 1);
        fields.put("created_by_user_id", actorId);
        fields.put("created_at", time(now));
        fields.put("updated_at", time(now));
        return insert("result_mapping_profile", fields);
    }

    public long insertProfileVersion(long collegeId, long profileId, int versionNumber,
                                     String headerSignature, String mappingDigest,
                                     MappingConfig config, long actorId, Instant now) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("profile_id", profileId);
        fields.put("version_number", versionNumber);
        fields.put("header_signature", headerSignature);
        fields.put("mapping_digest", mappingDigest);
        fields.put("config_json", encode(config));
        fields.put("created_by_user_id", actorId);
        fields.put("created_at", time(now));
        return insert("result_mapping_profile_version", fields);
    }

    public boolean bumpProfileVersion(long collegeId, long profileId, long expectedVersion, int nextVersion, Instant now) {
        return jdbc.update("""
                UPDATE result_mapping_profile
                SET current_version=:nextVer, updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND status='ACTIVE'
                """, params("c", collegeId, "id", profileId, "v", expectedVersion,
                "nextVer", nextVersion, "now", time(now))) == 1;
    }

    public boolean archiveProfile(long collegeId, long profileId, long expectedVersion, Instant now) {
        return jdbc.update("""
                UPDATE result_mapping_profile
                SET status='ARCHIVED', updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v AND status='ACTIVE'
                """, params("c", collegeId, "id", profileId, "v", expectedVersion, "now", time(now))) == 1;
    }

    public ProfileSummary findProfile(long collegeId, long profileId) {
        return jdbc.query("SELECT * FROM result_mapping_profile WHERE college_id=:c AND id=:id",
                params("c", collegeId, "id", profileId), profileMapper())
                .stream().findFirst().orElseThrow(() -> missing("Mapping profile"));
    }

    public ProfileVersionView findProfileVersion(long collegeId, long profileId, int versionNumber) {
        return jdbc.query("""
                SELECT * FROM result_mapping_profile_version
                WHERE college_id=:c AND profile_id=:pid AND version_number=:ver
                """, params("c", collegeId, "pid", profileId, "ver", versionNumber), profileVersionMapper())
                .stream().findFirst().orElseThrow(() -> missing("Mapping profile version"));
    }

    public ProfileVersionView findProfileVersionById(long collegeId, long profileVersionId) {
        return jdbc.query("""
                SELECT * FROM result_mapping_profile_version
                WHERE college_id=:c AND id=:id
                """, params("c", collegeId, "id", profileVersionId), profileVersionMapper())
                .stream().findFirst().orElseThrow(() -> missing("Mapping profile version"));
    }

    public Page<ProfileSummary> listProfiles(long collegeId, ProfileStatus status, int page, int size) {
        StringBuilder filter = new StringBuilder(" FROM result_mapping_profile WHERE college_id=:c");
        Map<String, Object> bindings = params("c", collegeId);
        if (status != null) {
            filter.append(" AND status=:status");
            bindings.put("status", status.name());
        }
        long total = jdbc.queryForObject("SELECT COUNT(*)" + filter, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        List<ProfileSummary> items = jdbc.query("SELECT *" + filter + " ORDER BY updated_at DESC, id DESC LIMIT :limit OFFSET :offset",
                bindings, profileMapper());
        return new Page<>(items, page, size, total);
    }

    public long insertImportJob(long collegeId, long sourceId, Long previousJobId, ImportFileFormat format,
                                InspectionResult inspection, long actorId, Instant now) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("college_id", collegeId);
        fields.put("source_id", sourceId);
        fields.put("previous_job_id", previousJobId);
        fields.put("file_format", format.name());
        fields.put("job_status", JobStatus.UPLOADED.name());
        fields.put("job_revision", 1);
        fields.put("inspection_json", encode(inspection));
        fields.put("created_by_user_id", actorId);
        fields.put("created_at", time(now));
        fields.put("updated_at", time(now));
        return insert("result_import_job", fields);
    }

    public JobRow findJob(long collegeId, long jobId) {
        return jdbc.query("SELECT * FROM result_import_job WHERE college_id=:c AND id=:id",
                params("c", collegeId, "id", jobId), jobMapper())
                .stream().findFirst().orElseThrow(() -> missing("Import job"));
    }

    public Page<ImportJobSummary> listJobs(long collegeId, JobStatus status, int page, int size) {
        StringBuilder filter = new StringBuilder(" FROM result_import_job WHERE college_id=:c");
        Map<String, Object> bindings = params("c", collegeId);
        if (status != null) {
            filter.append(" AND job_status=:status");
            bindings.put("status", status.name());
        }
        long total = jdbc.queryForObject("SELECT COUNT(*)" + filter, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        List<ImportJobSummary> items = jdbc.query("SELECT *" + filter + " ORDER BY updated_at DESC, id DESC LIMIT :limit OFFSET :offset",
                bindings, (row, i) -> toJobSummary(jobMapper().mapRow(row, i)));
        return new Page<>(items, page, size, total);
    }

    public boolean updateJobPreview(long collegeId, long jobId, long expectedVersion, int nextRevision,
                                    JobStatus status, Long mappingProfileVersionId, String oneTimeMappingDigest,
                                    LayoutKind layoutKind, MappingConfig mapping, ImportPreviewSummary previewSummary,
                                    List<Long> candidateIds, Instant now) {
        Map<String, Object> bindings = new LinkedHashMap<>();
        bindings.put("c", collegeId);
        bindings.put("id", jobId);
        bindings.put("v", expectedVersion);
        bindings.put("rev", nextRevision);
        bindings.put("status", status.name());
        bindings.put("mpv", mappingProfileVersionId);
        bindings.put("digest", oneTimeMappingDigest);
        bindings.put("layout", layoutKind.name());
        bindings.put("mapping", encode(mapping));
        bindings.put("summary", encode(previewSummary));
        bindings.put("cids", encode(candidateIds));
        bindings.put("now", time(now));
        return jdbc.update("""
                UPDATE result_import_job
                SET job_status=:status, job_revision=:rev, mapping_profile_version_id=:mpv,
                    one_time_mapping_digest=:digest, layout_kind=:layout, mapping_json=:mapping,
                    preview_summary_json=:summary, candidate_ids_json=:cids, updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v
                  AND job_status IN ('UPLOADED','PREVIEWED','PARTIALLY_CONFIRMED')
                """, bindings) == 1;
    }

    public boolean updateJobStatus(long collegeId, long jobId, long expectedVersion, JobStatus status, Instant now) {
        return jdbc.update("""
                UPDATE result_import_job
                SET job_status=:status, updated_at=:now, version=version+1
                WHERE college_id=:c AND id=:id AND version=:v
                """, params("c", collegeId, "id", jobId, "v", expectedVersion,
                "status", status.name(), "now", time(now))) == 1;
    }

    public List<EnrollmentLookup> findEnrollmentsByStudentCode(long collegeId, String studentCode) {
        return jdbc.query("""
                SELECT se.id AS enrollment_id, s.id AS student_id, s.student_code, se.hall_ticket_number,
                       se.course_id, se.batch_id, se.curriculum_id, se.academic_year_id
                FROM student_enrollments se
                JOIN students s ON s.id=se.student_id AND s.college_id=se.college_id
                WHERE se.college_id=:c AND s.student_code=:code AND se.lifecycle_status <> 'DRAFT'
                ORDER BY se.id
                """, params("c", collegeId, "code", studentCode), enrollmentMapper());
    }

    public List<EnrollmentLookup> findEnrollmentsByHallTicket(long collegeId, String hallTicket) {
        return jdbc.query("""
                SELECT se.id AS enrollment_id, s.id AS student_id, s.student_code, se.hall_ticket_number,
                       se.course_id, se.batch_id, se.curriculum_id, se.academic_year_id
                FROM student_enrollments se
                JOIN students s ON s.id=se.student_id AND s.college_id=se.college_id
                WHERE se.college_id=:c AND se.hall_ticket_number=:ht AND se.lifecycle_status <> 'DRAFT'
                ORDER BY se.id
                """, params("c", collegeId, "ht", hallTicket), enrollmentMapper());
    }

    public List<EnrollmentLookup> findEnrollmentsByExternalId(long collegeId, String namespace, String value) {
        return jdbc.query("""
                SELECT DISTINCT se.id AS enrollment_id, s.id AS student_id, s.student_code, se.hall_ticket_number,
                       se.course_id, se.batch_id, se.curriculum_id, se.academic_year_id
                FROM result_external_identifier rei
                JOIN student_enrollments se ON se.college_id=rei.college_id AND se.id=rei.enrollment_id
                JOIN students s ON s.college_id=se.college_id AND s.id=se.student_id
                WHERE rei.college_id=:c AND rei.namespace=:ns AND rei.normalized_value=:val
                  AND se.lifecycle_status <> 'DRAFT'
                ORDER BY se.id
                """, params("c", collegeId, "ns", namespace, "val", value), enrollmentMapper());
    }

    public SubjectLookup findCurriculumSubjectByCode(long collegeId, long curriculumId, long semesterId, String code) {
        return jdbc.query("""
                SELECT id, effective_code, unit_type, requirement_type
                FROM curriculum_subjects
                WHERE college_id=:c AND curriculum_id=:curr AND semester_id=:sem
                  AND (UPPER(effective_code)=UPPER(:code) OR UPPER(snapshot_subject_code)=UPPER(:code))
                LIMIT 1
                """, params("c", collegeId, "curr", curriculumId, "sem", semesterId, "code", code),
                (row, i) -> new SubjectLookup(
                        row.getLong("id"),
                        row.getString("effective_code"),
                        row.getString("unit_type"),
                        row.getString("requirement_type")))
                .stream().findFirst().orElse(null);
    }

    public SubjectLookup findEquivalentSubjectBySourceCode(long collegeId, long authorityScopeId,
                                                           java.time.LocalDate examDate, long curriculumId,
                                                           long semesterId, String sourceCode) {
        return jdbc.query("""
                SELECT tgt.id, tgt.effective_code, tgt.unit_type, tgt.requirement_type
                FROM result_subject_equivalence eq
                JOIN curriculum_subjects src
                  ON src.college_id=eq.college_id AND src.id=eq.source_assignment_id
                JOIN curriculum_subjects tgt
                  ON tgt.college_id=eq.college_id AND tgt.id=eq.target_assignment_id
                WHERE eq.college_id=:c AND eq.authority_scope_id=:scope
                  AND eq.valid_from <= :examDate AND (eq.valid_to IS NULL OR eq.valid_to >= :examDate)
                  AND tgt.curriculum_id=:curr AND tgt.semester_id=:sem
                  AND (UPPER(src.effective_code)=UPPER(:code) OR UPPER(src.snapshot_subject_code)=UPPER(:code))
                LIMIT 1
                """, params("c", collegeId, "scope", authorityScopeId, "examDate", examDate,
                "curr", curriculumId, "sem", semesterId, "code", sourceCode),
                (row, i) -> new SubjectLookup(
                        row.getLong("id"),
                        row.getString("effective_code"),
                        row.getString("unit_type"),
                        row.getString("requirement_type")))
                .stream().findFirst().orElse(null);
    }

    public static ImportJobSummary toJobSummary(JobRow r) {
        return new ImportJobSummary(r.id(), r.sourceId(), r.previousJobId(), r.fileFormat(),
                r.jobStatus(), r.jobRevision(), r.mappingProfileVersionId(), r.oneTimeMappingDigest(),
                r.layoutKind(), r.createdAt(), r.updatedAt(), r.version());
    }

    private RowMapper<ProfileSummary> profileMapper() {
        return (row, i) -> new ProfileSummary(
                row.getLong("id"),
                row.getString("code"),
                row.getString("name"),
                LayoutKind.valueOf(row.getString("layout_kind")),
                ImportFileFormat.valueOf(row.getString("file_format")),
                row.getObject("course_id", Long.class),
                row.getObject("authority_scope_id", Long.class),
                ProfileStatus.valueOf(row.getString("status")),
                row.getInt("current_version"),
                instant(row, "created_at"),
                instant(row, "updated_at"),
                row.getLong("version"));
    }

    private RowMapper<ProfileVersionView> profileVersionMapper() {
        return (row, i) -> new ProfileVersionView(
                row.getLong("id"),
                row.getLong("profile_id"),
                row.getInt("version_number"),
                row.getString("header_signature"),
                row.getString("mapping_digest"),
                decode(row.getString("config_json"), MappingConfig.class),
                instant(row, "created_at"));
    }

    private RowMapper<JobRow> jobMapper() {
        return (row, i) -> new JobRow(
                row.getLong("id"),
                row.getLong("college_id"),
                row.getLong("source_id"),
                row.getObject("previous_job_id", Long.class),
                ImportFileFormat.valueOf(row.getString("file_format")),
                JobStatus.valueOf(row.getString("job_status")),
                row.getInt("job_revision"),
                row.getObject("mapping_profile_version_id", Long.class),
                row.getString("one_time_mapping_digest"),
                row.getString("layout_kind") == null ? null : LayoutKind.valueOf(row.getString("layout_kind")),
                decode(row.getString("inspection_json"), InspectionResult.class),
                row.getString("mapping_json") == null ? null : decode(row.getString("mapping_json"), MappingConfig.class),
                row.getString("preview_summary_json") == null ? null
                        : decode(row.getString("preview_summary_json"), ImportPreviewSummary.class),
                row.getString("candidate_ids_json") == null ? List.of()
                        : decode(row.getString("candidate_ids_json"), LONG_LIST),
                instant(row, "created_at"),
                instant(row, "updated_at"),
                row.getLong("version"));
    }

    private RowMapper<EnrollmentLookup> enrollmentMapper() {
        return (row, i) -> new EnrollmentLookup(
                row.getLong("enrollment_id"),
                row.getLong("student_id"),
                row.getString("student_code"),
                row.getString("hall_ticket_number"),
                row.getLong("course_id"),
                row.getLong("batch_id"),
                row.getLong("curriculum_id"),
                row.getLong("academic_year_id"));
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
            throw new IllegalStateException("Cannot serialize import record.", ex);
        }
    }

    private <T> T decode(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted import record.", ex);
        }
    }

    private <T> T decode(String value, TypeReference<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted import record.", ex);
        }
    }

    private static LocalDateTime time(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static AppException missing(String resource) {
        return new AppException("RESULT_IMPORT_NOT_FOUND", resource + " not found in this College.", HttpStatus.NOT_FOUND);
    }
}
