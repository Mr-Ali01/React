package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Resolution;
import com.acadlytic.modules.results.dto.ResultManualEntryDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.*;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

@Service
@Transactional(readOnly = true)
public class ResultManualEntryService {
    private static final Set<String> ABSENT_TOKENS = Set.of("AB", "ABS", "ABSENT");
    private static final Set<String> WITHHELD_TOKENS = Set.of("WH", "W/H", "WITHHELD");
    private static final Set<String> NA_TOKENS = Set.of("NA", "N/A", "NOT_APPLICABLE", "-");
    private static final Set<MetricCode> AGGREGATE_METRICS = Set.of(
            MetricCode.GPA, MetricCode.SGPA, MetricCode.CGPA, MetricCode.WAM,
            MetricCode.PERCENTAGE, MetricCode.CREDITS, MetricCode.ASSIGNED_CREDITS,
            MetricCode.EARNED_CREDITS, MetricCode.ELIGIBLE_CREDITS,
            MetricCode.ACADEMIC_OUTCOME, MetricCode.EXCEPTIONAL_STATUS);

    private final ResultStagingService stagingService;
    private final ResultStagingRepository stagingRepository;
    private final ResultPolicyRepository policyRepository;
    private final PolicyAssignmentService policyAssignmentService;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final NamedParameterJdbcTemplate jdbc;

    public ResultManualEntryService(
            ResultStagingService stagingService,
            ResultStagingRepository stagingRepository,
            ResultPolicyRepository policyRepository,
            PolicyAssignmentService policyAssignmentService,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            NamedParameterJdbcTemplate jdbc) {
        this.stagingService = stagingService;
        this.stagingRepository = stagingRepository;
        this.policyRepository = policyRepository;
        this.policyAssignmentService = policyAssignmentService;
        this.tenant = tenant;
        this.security = security;
        this.jdbc = jdbc;
    }

    public Page<StudentEnrollmentOption> lookupStudentEnrollments(String search, Long examContextId, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        Long semesterId = null;
        if (examContextId != null) {
            ExamContextRow exam = stagingRepository.findExamContext(collegeId, examContextId);
            if (exam == null) {
                throw new AppException("RESULT_STAGING_NOT_FOUND",
                        "Examination context not found in this College.", HttpStatus.NOT_FOUND);
            }
            semesterId = exam.semesterId();
        }
        String trimmed = search == null || search.isBlank() ? null : search.trim();
        Map<String, Object> bindings = params("c", collegeId, "search", trimmed, "sem", semesterId);
        String from = """
                FROM student_enrollments se
                JOIN students s ON s.id=se.student_id AND s.college_id=se.college_id
                WHERE se.college_id=:c AND se.lifecycle_status <> 'DRAFT'
                  AND (:search IS NULL OR s.student_code=:search OR se.hall_ticket_number=:search
                       OR EXISTS (SELECT 1 FROM result_external_identifier rei
                                  WHERE rei.college_id=se.college_id AND rei.enrollment_id=se.id
                                    AND rei.normalized_value=:search))
                """;
        long total = jdbc.queryForObject("SELECT COUNT(*) " + from, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        List<StudentEnrollmentOption> items = jdbc.query("""
                SELECT se.id AS enrollment_id, s.id AS student_id, s.student_code, s.full_name,
                       se.hall_ticket_number, se.course_id, se.batch_id, se.curriculum_id,
                       se.academic_year_id, se.lifecycle_status,
                       (:sem IS NOT NULL AND EXISTS (
                           SELECT 1 FROM student_semester_enrollments sse
                           WHERE sse.college_id=se.college_id AND sse.enrollment_id=se.id AND sse.semester_id=:sem
                       )) AS has_placement
                """ + from + " ORDER BY se.id LIMIT :limit OFFSET :offset", bindings,
                (row, i) -> new StudentEnrollmentOption(
                        row.getLong("enrollment_id"),
                        row.getLong("student_id"),
                        row.getString("student_code"),
                        row.getString("full_name"),
                        row.getString("hall_ticket_number"),
                        row.getLong("course_id"),
                        row.getLong("batch_id"),
                        row.getLong("curriculum_id"),
                        row.getLong("academic_year_id"),
                        row.getString("lifecycle_status"),
                        row.getBoolean("has_placement")));
        return new Page<>(items, page, size, total);
    }

    public ManualFieldPlan buildFieldPlan(long enrollmentId, long examContextId, Long publicationReleaseId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return buildFieldPlanInternal(collegeId, enrollmentId, examContextId, publicationReleaseId, null);
    }

    public Page<CandidateSummary> listDrafts(CandidateState state, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return stagingRepository.listManualDrafts(collegeId, state, page, size);
    }

    public ManualDraftResumeView resumeDraft(long candidateId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        CandidateDetail detail = stagingService.getCandidate(candidateId);
        if (detail.candidate().sourceKind() != SourceKind.MANUAL) {
            throw new AppException("RESULT_MANUAL_DRAFT_INVALID_SOURCE",
                    "Candidate #" + candidateId + " is not a manual entry draft.", HttpStatus.BAD_REQUEST);
        }

        List<String> warnings = new ArrayList<>();
        ManualFieldPlan livePlan = null;
        boolean dependencyChanged = false;

        Long eid = detail.candidate().enrollmentId();
        Long xid = detail.candidate().examContextId();
        Long rid = detail.candidate().publicationReleaseId();
        if (eid != null && xid != null) {
            PolicyBinding storedBinding = detail.currentRevision().policyBinding();
            livePlan = buildFieldPlanInternal(collegeId, eid, xid, rid, null);
            if (!"RESOLVED".equals(livePlan.resolutionStatus())) {
                dependencyChanged = true;
                warnings.add("Live academic context or policy resolution status is " + livePlan.resolutionStatus() + ".");
            } else if (storedBinding != null && livePlan.policyBinding() != null
                    && !Objects.equals(storedBinding.policyVersionId(), livePlan.policyBinding().policyVersionId())) {
                dependencyChanged = true;
                warnings.add("Applicable policy version changed from #" + storedBinding.policyVersionId()
                        + " to #" + livePlan.policyBinding().policyVersionId() + "; stored binding preserved for review.");
            }
        } else {
            warnings.add("Incomplete draft: enrollment or examination context is not yet resolved.");
        }

        return new ManualDraftResumeView(detail, livePlan, dependencyChanged, warnings);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ManualDraftResumeView createDraft(ManualDraftCreateCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();

        SourceSummary source = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL,
                "manual-entry",
                null,
                null,
                null,
                "manual-v1",
                null,
                RetentionClass.MANUAL_DRAFT,
                false,
                Map.of("evidenceReference", command.evidenceReference().trim(), "actorId", actorId)), http);

        NormalizedManualEntries normalized = normalizeEntries(collegeId, command.enrollmentId(),
                command.examContextId(), command.entries());

        AcademicContextInput ctx = buildContext(collegeId, command.enrollmentId(), command.examContextId(),
                command.publicationReleaseId(), command.sittingCode(), command.evidenceReference(), null);

        CandidateDetail detail = stagingService.stageCandidate(new CandidateStageCommand(
                null, null, source.id(), CandidateState.DRAFT,
                command.declaredCoverage(), "manual-v1", null, ctx,
                normalized.observations(), normalized.issues()), http);

        tenant.recordAudit(AuditEventType.RESULT_MANUAL_DRAFT_CREATED, collegeId, http,
                Map.of("candidateId", detail.candidate().id(), "sourceId", source.id()));

        return resumeDraft(detail.candidate().id());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ManualDraftResumeView updateDraft(long candidateId, ManualDraftUpdateCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        CandidateDetail existing = stagingService.getCandidate(candidateId);
        if (existing.candidate().sourceKind() != SourceKind.MANUAL) {
            throw new AppException("RESULT_MANUAL_DRAFT_INVALID_SOURCE",
                    "Candidate #" + candidateId + " is not a manual entry draft.", HttpStatus.BAD_REQUEST);
        }
        if (existing.candidate().lifecycleState() == CandidateState.CONFIRMED) {
            throw new AppException("RESULT_CANDIDATE_CONFIRMED_IMMUTABLE",
                    "Confirmed candidate revisions cannot be overwritten through draft editing.", HttpStatus.CONFLICT);
        }

        Long eid = command.enrollmentId() != null ? command.enrollmentId() : existing.candidate().enrollmentId();
        Long xid = command.examContextId() != null ? command.examContextId() : existing.candidate().examContextId();
        Long rid = command.publicationReleaseId() != null ? command.publicationReleaseId() : existing.candidate().publicationReleaseId();

        NormalizedManualEntries normalized = normalizeEntries(collegeId, eid, xid, command.entries());
        AcademicContextInput ctx = buildContext(collegeId, eid, xid, rid,
                command.sittingCode(), command.evidenceReference(), existing.currentRevision().policyBinding());

        CandidateDetail updated = stagingService.stageCandidate(new CandidateStageCommand(
                candidateId, command.expectedVersion(), existing.source().id(), CandidateState.DRAFT,
                command.declaredCoverage(), "manual-v1", null, ctx,
                normalized.observations(), normalized.issues()), http);

        tenant.recordAudit(AuditEventType.RESULT_MANUAL_DRAFT_UPDATED, collegeId, http,
                Map.of("candidateId", candidateId, "revision", updated.candidate().currentRevision()));

        return resumeDraft(candidateId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ManualDraftResumeView previewDraft(long candidateId, ManualDraftPreviewCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        CandidateDetail existing = stagingService.getCandidate(candidateId);
        if (existing.candidate().sourceKind() != SourceKind.MANUAL) {
            throw new AppException("RESULT_MANUAL_DRAFT_INVALID_SOURCE",
                    "Candidate #" + candidateId + " is not a manual entry draft.", HttpStatus.BAD_REQUEST);
        }
        if (existing.candidate().lifecycleState() == CandidateState.CONFIRMED) {
            throw new AppException("RESULT_CANDIDATE_CONFIRMED_IMMUTABLE",
                    "Confirmed candidate revisions cannot be re-previewed through draft editing.", HttpStatus.CONFLICT);
        }

        List<ObservationInput> obsInputs = existing.observations().stream()
                .map(ov -> new ObservationInput(
                        ov.partitionKey(), ov.scope(), ov.unitType(), ov.curriculumSubjectId(),
                        ov.subjectCode(), ov.componentCode(), ov.metricCode(), ov.sourceCoordinate(),
                        ov.rawToken(), ov.rawValueType(), ov.valueDisposition(),
                        ov.normalizedDecimal(), ov.normalizedMaxDecimal(), ov.normalizedText(),
                        ov.assignedCredits(), ov.earnedCredits(), ov.eligibleCredits(),
                        ov.derivedIntent(), ov.academicScopeKey()))
                .toList();

        String sitting = existing.currentRevision().context().get("sittingCode") != null
                ? String.valueOf(existing.currentRevision().context().get("sittingCode")) : null;
        AcademicContextInput ctx = new AcademicContextInput(
                existing.candidate().enrollmentId(), existing.candidate().examContextId(),
                existing.candidate().publicationReleaseId(), existing.candidate().authorityScopeId(),
                null, null, sitting, null, existing.currentRevision().policyBinding(), null);

        CandidateDetail previewed = stagingService.stageCandidate(new CandidateStageCommand(
                candidateId, command.expectedVersion(), existing.source().id(), CandidateState.PREVIEW,
                existing.currentRevision().declaredCoverage(), "manual-v1", null, ctx,
                obsInputs, List.of()), http);

        tenant.recordAudit(AuditEventType.RESULT_MANUAL_DRAFT_PREVIEWED, collegeId, http,
                Map.of("candidateId", candidateId, "revision", previewed.candidate().currentRevision()));

        return resumeDraft(candidateId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CandidateSummary discardDraft(long candidateId, long expectedVersion, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        CandidateRow row = stagingRepository.findCandidate(collegeId, candidateId);
        if (row.sourceKind() != SourceKind.MANUAL) {
            throw new AppException("RESULT_MANUAL_DRAFT_INVALID_SOURCE",
                    "Candidate #" + candidateId + " is not a manual entry draft.", HttpStatus.BAD_REQUEST);
        }
        if (row.lifecycleState() == CandidateState.CONFIRMED || row.lifecycleState() == CandidateState.PARTIALLY_CONFIRMED) {
            throw new AppException("RESULT_CANDIDATE_CONFIRMED_IMMUTABLE",
                    "Confirmed or partially confirmed candidates cannot be discarded.", HttpStatus.CONFLICT);
        }
        if (!stagingRepository.markCandidateDiscarded(collegeId, candidateId, expectedVersion,
                Instant.now().truncatedTo(ChronoUnit.MICROS))) {
            throw new AppException("RESULT_CANDIDATE_STALE",
                    "Draft was modified concurrently or already discarded.", HttpStatus.CONFLICT);
        }
        tenant.recordAudit(AuditEventType.RESULT_MANUAL_DRAFT_DISCARDED, collegeId, http,
                Map.of("candidateId", candidateId));
        return stagingRepository.findCandidateSummary(collegeId, candidateId);
    }

    private ManualFieldPlan buildFieldPlanInternal(long collegeId, long enrollmentId, long examContextId,
                                                   Long publicationReleaseId, PolicyBinding established) {
        EnrollmentRow enrollment = stagingRepository.findEnrollment(collegeId, enrollmentId);
        if (enrollment == null || "DRAFT".equals(enrollment.lifecycleStatus())) {
            throw new AppException("RESULT_STAGING_NOT_FOUND",
                    "Finalized student enrollment not found in this College.", HttpStatus.NOT_FOUND);
        }
        ExamContextRow exam = stagingRepository.findExamContext(collegeId, examContextId);
        if (exam == null) {
            throw new AppException("RESULT_STAGING_NOT_FOUND",
                    "Examination context not found in this College.", HttpStatus.NOT_FOUND);
        }

        List<String> warnings = new ArrayList<>();
        if (enrollment.batchId() != exam.batchId() || enrollment.curriculumId() != exam.curriculumId()) {
            return unresolvedPlan("CONTEXT_BATCH_CURRICULUM_MISMATCH", enrollment, exam, null,
                    List.of("Enrollment batch or curriculum does not match the examination context."));
        }
        PublicationReleaseRow release = null;
        if (publicationReleaseId != null) {
            release = stagingRepository.findPublicationRelease(collegeId, examContextId, publicationReleaseId);
            if (release == null) {
                return unresolvedPlan("RELEASE_INVALID", enrollment, exam, null,
                        List.of("Publication release does not belong to the examination context."));
            }
        }
        if (!stagingRepository.hasHistoricalPlacement(collegeId, enrollmentId, exam.semesterId())) {
            return unresolvedPlan("MISSING_SEMESTER_PLACEMENT", enrollment, exam, release,
                    List.of("Historical semester placement is missing for this enrollment and semester."));
        }

        Resolution resolution = policyAssignmentService.resolveExam(examContextId, established);
        if (!"RESOLVED".equals(resolution.status()) || resolution.binding() == null) {
            return unresolvedPlan(resolution.status(), enrollment, exam, release,
                    List.of("Exact policy resolution failed with status: " + resolution.status()));
        }

        PolicyBinding binding = resolution.binding();
        Configuration config = policyRepository.configuration(collegeId, binding.policyVersionId());
        List<AllocatedSubjectDetail> allocated = stagingRepository.findAllocatedSubjectsWithDetails(
                collegeId, enrollmentId, exam.semesterId());

        Set<String> partialReleaseSubjects = parsePartialReleaseSubjects(release);
        boolean hasOfficialMarks = hasOfficialMetric(config, MetricCode.MARKS);
        boolean hasOfficialGrade = hasOfficialMetric(config, MetricCode.GRADE);
        boolean hasOfficialGradePoints = hasOfficialMetric(config, MetricCode.GRADE_POINTS);
        boolean hasOfficialOutcome = hasOfficialMetric(config, MetricCode.ACADEMIC_OUTCOME);
        boolean hasOfficialStatus = hasOfficialMetric(config, MetricCode.EXCEPTIONAL_STATUS);

        List<SubjectFieldDef> subjectFields = new ArrayList<>();
        for (int sIdx = 0; sIdx < allocated.size(); sIdx++) {
            AllocatedSubjectDetail sub = allocated.get(sIdx);
            boolean covered = partialReleaseSubjects == null
                    || partialReleaseSubjects.contains(sub.subjectCode().toUpperCase(Locale.ROOT));
            UnitType unitType = UnitType.valueOf(sub.unitType());
            RequirementType reqType = RequirementType.valueOf(sub.requirementType());

            List<ComponentFieldDef> compDefs = new ArrayList<>();
            int cIdx = 0;
            for (Component comp : config.components()) {
                if ((comp.unitType() == null || comp.unitType() == unitType)
                        && (comp.requirementType() == null || comp.requirementType() == reqType)) {
                    FieldRequirement compReq = !covered ? FieldRequirement.INAPPLICABLE
                            : (comp.required() && config.mode() != Mode.IMPORT_OFFICIAL
                            ? FieldRequirement.REQUIRED : FieldRequirement.OPTIONAL);
                    compDefs.add(new ComponentFieldDef(
                            "subjects[" + sIdx + "].components[" + cIdx + "]",
                            comp.code(), comp.label(), comp.type(), compReq,
                            comp.minimum(), comp.maximum(), comp.passThreshold(), comp.creditEligible()));
                    cIdx++;
                }
            }

            FieldRequirement marksReq = !covered ? FieldRequirement.INAPPLICABLE
                    : (!hasOfficialMarks && config.mode() == Mode.IMPORT_OFFICIAL ? FieldRequirement.INAPPLICABLE
                    : (config.mode() == Mode.CALCULATE_FROM_DATA && !compDefs.isEmpty() ? FieldRequirement.OPTIONAL
                    : (hasOfficialMarks ? FieldRequirement.REQUIRED : FieldRequirement.OPTIONAL)));
            FieldRequirement gradeReq = !covered ? FieldRequirement.INAPPLICABLE
                    : (hasOfficialGrade ? FieldRequirement.OPTIONAL : FieldRequirement.INAPPLICABLE);
            FieldRequirement gpReq = !covered ? FieldRequirement.INAPPLICABLE
                    : (hasOfficialGradePoints ? FieldRequirement.OPTIONAL : FieldRequirement.INAPPLICABLE);
            FieldRequirement outcomeReq = !covered ? FieldRequirement.INAPPLICABLE
                    : (hasOfficialOutcome ? FieldRequirement.OPTIONAL : FieldRequirement.INAPPLICABLE);
            FieldRequirement statusReq = !covered ? FieldRequirement.INAPPLICABLE
                    : (hasOfficialStatus || !config.exceptionalStatuses().isEmpty()
                    ? FieldRequirement.OPTIONAL : FieldRequirement.INAPPLICABLE);

            subjectFields.add(new SubjectFieldDef(
                    sub.curriculumSubjectId(), sub.subjectCode(), sub.subjectName(), unitType, reqType,
                    DecimalText.fromSql(sub.credits()), DecimalText.fromSql(sub.maxMarks()),
                    DecimalText.fromSql(sub.passingMarks()), covered,
                    marksReq, gradeReq, gpReq, outcomeReq, statusReq, compDefs));
        }

        List<AggregateFieldDef> aggFields = config.metrics().stream()
                .filter(m -> m.officialReported() && AGGREGATE_METRICS.contains(m.code()))
                .map(m -> new AggregateFieldDef(
                        "aggregates." + m.code().name(), m.code(), m.code().name(), FieldRequirement.OPTIONAL))
                .toList();

        List<String> gradeCodes = new ArrayList<>();
        config.gradeBands().forEach(g -> gradeCodes.add(g.code()));
        config.gradeAliases().forEach(a -> gradeCodes.add(a.code()));
        List<String> statusCodes = config.exceptionalStatuses().stream().map(ExceptionalStatus::code).toList();

        String depToken = ResultSpreadsheetParser.sha256Hex((enrollmentId + "|" + examContextId + "|"
                + releaseIdOrNull(release) + "|" + binding.policyVersionId() + "|"
                + allocated.stream().map(a -> String.valueOf(a.curriculumSubjectId())).toList())
                .getBytes(StandardCharsets.UTF_8));

        return new ManualFieldPlan(
                "RESOLVED", enrollment.id(), enrollment.studentId(), enrollment.courseId(),
                exam.batchId(), exam.curriculumId(), exam.semesterId(), exam.academicYearId(),
                exam.id(), release != null ? release.id() : null,
                release != null ? release.coverageKind() : null,
                release != null ? release.declaredCoverage() : null,
                binding, config.mode(), depToken, subjectFields, aggFields,
                gradeCodes, statusCodes, warnings);
    }

    private static ManualFieldPlan unresolvedPlan(String status, EnrollmentRow enrollment, ExamContextRow exam,
                                                  PublicationReleaseRow release, List<String> warnings) {
        return new ManualFieldPlan(
                status, enrollment.id(), enrollment.studentId(), enrollment.courseId(),
                exam.batchId(), exam.curriculumId(), exam.semesterId(), exam.academicYearId(),
                exam.id(), release != null ? release.id() : null,
                release != null ? release.coverageKind() : null,
                release != null ? release.declaredCoverage() : null,
                null, null, null, List.of(), List.of(), List.of(), List.of(), warnings);
    }

    private NormalizedManualEntries normalizeEntries(long collegeId, Long enrollmentId, Long examContextId,
                                                     List<ManualObservationEntry> entries) {
        List<ObservationInput> observations = new ArrayList<>();
        List<PreliminaryIssueInput> issues = new ArrayList<>();

        for (ManualObservationEntry entry : entries) {
            String partitionKey = entry.partitionKey() != null && !entry.partitionKey().isBlank()
                    ? entry.partitionKey().trim()
                    : (entry.scope() == ObservationScope.AGGREGATE
                    ? "AGGREGATE:" + (entry.metricCode() != null ? entry.metricCode().name() : "DEFAULT")
                    : "SUBJECT:" + (entry.curriculumSubjectId() != null ? entry.curriculumSubjectId() : "UNRESOLVED"));

            if (entry.explicitlyOmitted() && (entry.rawValue() == null || entry.rawValue().isBlank())) {
                observations.add(new ObservationInput(
                        partitionKey, entry.scope(), null, entry.curriculumSubjectId(),
                        entry.subjectCode(), entry.componentCode(), entry.metricCode(),
                        entry.fieldPath(), "", RawValueType.BLANK, ValueDisposition.BLANK,
                        null, entry.maxMarks(), null, entry.assignedCredits(),
                        entry.earnedCredits(), entry.eligibleCredits(), null, null));
                continue;
            }

            String raw = entry.rawValue() == null ? "" : entry.rawValue().trim();
            if (raw.isEmpty()) {
                observations.add(new ObservationInput(
                        partitionKey, entry.scope(), null, entry.curriculumSubjectId(),
                        entry.subjectCode(), entry.componentCode(), entry.metricCode(),
                        entry.fieldPath(), "", RawValueType.BLANK, ValueDisposition.BLANK,
                        null, entry.maxMarks(), null, entry.assignedCredits(),
                        entry.earnedCredits(), entry.eligibleCredits(), null, null));
                continue;
            }

            String upper = raw.toUpperCase(Locale.ROOT);
            RawValueType rawType;
            ValueDisposition disposition;
            DecimalText decimalVal = null;
            String textVal = null;

            if (ABSENT_TOKENS.contains(upper)) {
                rawType = RawValueType.STATUS_TOKEN;
                disposition = ValueDisposition.ABSENT;
                textVal = upper;
            } else if (WITHHELD_TOKENS.contains(upper)) {
                rawType = RawValueType.STATUS_TOKEN;
                disposition = ValueDisposition.WITHHELD;
                textVal = upper;
            } else if (NA_TOKENS.contains(upper)) {
                rawType = RawValueType.NOT_APPLICABLE;
                disposition = ValueDisposition.NOT_APPLICABLE;
                textVal = upper;
            } else if (entry.metricCode() == MetricCode.GRADE) {
                rawType = RawValueType.GRADE_TEXT;
                disposition = ValueDisposition.GRADE_ONLY;
                textVal = raw;
            } else if (entry.metricCode() == MetricCode.ACADEMIC_OUTCOME
                    || entry.metricCode() == MetricCode.EXCEPTIONAL_STATUS) {
                rawType = RawValueType.STATUS_TOKEN;
                disposition = ValueDisposition.EXPLICIT_OUTCOME;
                textVal = raw;
            } else {
                try {
                    BigDecimal bd = new BigDecimal(raw);
                    DecimalText dt = new DecimalText(bd.stripTrailingZeros().toPlainString());
                    if (!dt.isValid()) {
                        rawType = RawValueType.UNKNOWN;
                        disposition = ValueDisposition.UNKNOWN_TOKEN;
                        textVal = raw;
                        issues.add(new PreliminaryIssueInput(partitionKey, "UNSUPPORTED_DECIMAL_PRECISION",
                                IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION,
                                "FIELD:" + entry.fieldPath(), entry.fieldPath(),
                                "Numeric value '" + raw + "' exceeds DECIMAL(24,10) precision.", null));
                    } else {
                        rawType = RawValueType.NUMERIC_TEXT;
                        disposition = bd.compareTo(BigDecimal.ZERO) == 0 ? ValueDisposition.ZERO : ValueDisposition.NUMERIC;
                        decimalVal = dt;
                    }
                } catch (NumberFormatException ex) {
                    rawType = RawValueType.UNKNOWN;
                    disposition = ValueDisposition.UNKNOWN_TOKEN;
                    textVal = raw;
                    issues.add(new PreliminaryIssueInput(partitionKey, "UNKNOWN_NUMERIC_TOKEN",
                            IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION,
                            "FIELD:" + entry.fieldPath(), entry.fieldPath(),
                            "Unrecognized numeric token '" + raw + "'.", null));
                }
            }

            observations.add(new ObservationInput(
                    partitionKey, entry.scope(), null, entry.curriculumSubjectId(),
                    entry.subjectCode(), entry.componentCode(), entry.metricCode(),
                    entry.fieldPath(), entry.rawValue(), rawType, disposition,
                    decimalVal, entry.maxMarks(), textVal, entry.assignedCredits(),
                    entry.earnedCredits(), entry.eligibleCredits(), null, null));
        }

        return new NormalizedManualEntries(observations, issues);
    }

    private AcademicContextInput buildContext(long collegeId, Long enrollmentId, Long examContextId,
                                              Long publicationReleaseId, String sittingCode,
                                              String evidenceReference, PolicyBinding establishedBinding) {
        ExamContextRow exam = examContextId != null ? stagingRepository.findExamContext(collegeId, examContextId) : null;
        return new AcademicContextInput(
                enrollmentId,
                examContextId,
                publicationReleaseId,
                exam != null ? exam.authorityScopeId() : null,
                null,
                null,
                sittingCode != null && !sittingCode.isBlank() ? sittingCode.trim() : "DEFAULT",
                null,
                establishedBinding,
                evidenceReference != null && !evidenceReference.isBlank()
                        ? Map.of("evidenceReference", evidenceReference.trim()) : null);
    }

    private static Set<String> parsePartialReleaseSubjects(PublicationReleaseRow release) {
        if (release == null || !"PARTIAL".equals(release.coverageKind())
                || release.declaredCoverage() == null || release.declaredCoverage().isBlank()) {
            return null;
        }
        String upper = release.declaredCoverage().toUpperCase(Locale.ROOT);
        if (!upper.contains("SUBJECTS:")) {
            return null;
        }
        String after = upper.substring(upper.indexOf("SUBJECTS:") + "SUBJECTS:".length());
        Set<String> codes = new HashSet<>();
        for (String token : after.split("[,;\\s]+")) {
            if (!token.isBlank()) {
                codes.add(token.trim());
            }
        }
        return codes.isEmpty() ? null : codes;
    }

    private static boolean hasOfficialMetric(Configuration config, MetricCode code) {
        return config.metrics().stream().anyMatch(m -> m.code() == code && m.officialReported());
    }

    private static Long releaseIdOrNull(PublicationReleaseRow release) {
        return release != null ? release.id() : null;
    }

    private record NormalizedManualEntries(List<ObservationInput> observations, List<PreliminaryIssueInput> issues) {}
}
