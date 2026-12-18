package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.storage.DocumentStorageService;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultImportDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.importing.ResultParserAdmissionControl;
import com.acadlytic.modules.results.importing.ResultParserProperties;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser.*;
import com.acadlytic.modules.results.repository.ResultImportRepository;
import com.acadlytic.modules.results.repository.ResultImportRepository.EnrollmentLookup;
import com.acadlytic.modules.results.repository.ResultImportRepository.JobRow;
import com.acadlytic.modules.results.repository.ResultImportRepository.SubjectLookup;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.ExamContextRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.SourceRecord;
import com.acadlytic.modules.results.service.ResultMappingService.HeaderReconciliation;
import com.acadlytic.security.SecurityContextService;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ResultImportService {
    private static final Set<String> ABSENT_TOKENS = Set.of("AB", "ABS", "ABSENT");
    private static final Set<String> WITHHELD_TOKENS = Set.of("WH", "W/H", "WITHHELD");
    private static final Set<String> NA_TOKENS = Set.of("NA", "N/A", "NOT_APPLICABLE", "-");

    private final ResultImportRepository importRepository;
    private final ResultStagingRepository stagingRepository;
    private final ResultStagingService stagingService;
    private final ResultMappingService mappingService;
    private final ResultSpreadsheetParser parser;
    private final ResultParserProperties parserProperties;
    private final ResultParserAdmissionControl admissionControl;
    private final DocumentStorageService storage;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;

    public ResultImportService(
            ResultImportRepository importRepository,
            ResultStagingRepository stagingRepository,
            ResultStagingService stagingService,
            ResultMappingService mappingService,
            ResultSpreadsheetParser parser,
            ResultParserProperties parserProperties,
            ResultParserAdmissionControl admissionControl,
            DocumentStorageService storage,
            AcademicTenantSupport tenant,
            SecurityContextService security) {
        this.importRepository = importRepository;
        this.stagingRepository = stagingRepository;
        this.stagingService = stagingService;
        this.mappingService = mappingService;
        this.parser = parser;
        this.parserProperties = parserProperties;
        this.admissionControl = admissionControl;
        this.storage = storage;
        this.tenant = tenant;
        this.security = security;
    }

    public byte[] generateTemplateCsv() {
        tenant.requireEligibleCollegeForRead();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.writeNext(new String[]{
                    "Hall Ticket Number", "Exam Context ID", "Publication Release ID",
                    "Subject Code", "Unit Type", "Component Code",
                    "Marks", "Max Marks", "Grade", "Exceptional Status"
            }, false);
            writer.writeNext(new String[]{
                    ResultSpreadsheetParser.sanitizeSpreadsheetCell("0026BCA001"),
                    "1", "1", "CS101", "THEORY", "EXT", "85", "100", "A+", ""
            }, false);
        } catch (Exception ex) {
            throw new AppException("RESULT_TEMPLATE_EXPORT_FAILED",
                    "Unable to generate CSV template.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return out.toByteArray();
    }

    public Page<ImportJobSummary> listJobs(JobStatus status, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return importRepository.listJobs(collegeId, status, page, size);
    }

    public ImportJobDetail getJob(long jobId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        JobRow job = importRepository.findJob(collegeId, jobId);
        return new ImportJobDetail(ResultImportRepository.toJobSummary(job),
                job.inspection(), job.mapping(), job.previewSummary());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportJobDetail upload(MultipartFile file, Long previousJobId, HttpServletRequest http) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        long actorId = security.requireCurrentUserId();
        if (file == null || file.isEmpty()) {
            throw new AppException("RESULT_IMPORT_EMPTY", "Uploaded import file is empty.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > parserProperties.getMaxUploadBytes()) {
            throw new AppException("RESULT_IMPORT_TOO_LARGE",
                    "Uploaded file exceeds maximum allowed size of " + parserProperties.getMaxUploadBytes() + " bytes.",
                    HttpStatus.BAD_REQUEST);
        }
        if (previousJobId != null) {
            importRepository.findJob(collegeId, previousJobId);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new AppException("RESULT_IMPORT_READ_FAILED", "Unable to read uploaded file.", HttpStatus.BAD_REQUEST);
        }

        String filename = file.getOriginalFilename() == null ? "results.bin" : file.getOriginalFilename().trim();
        InspectionResult inspection;
        try (var ignored = admissionControl.acquire(collegeId)) {
            inspection = parser.inspect(bytes, filename);
        } catch (AppException ex) {
            if (bytes.length > 0 && bytes.length <= 5L * 1024 * 1024) {
                stagingService.registerSource(new SourceRegistrationCommand(
                        SourceKind.FILE, "failed-import-upload", filename, file.getContentType(),
                        bytes, null, null, RetentionClass.FAILED_PARSE, true,
                        Map.of("errorCode", ex.getErrorCode())), http);
            }
            throw ex;
        }

        SourceSummary source = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.FILE,
                previousJobId != null ? "reimport-of-job-" + previousJobId : "bulk-import",
                filename,
                file.getContentType(),
                bytes,
                null,
                null,
                RetentionClass.TEMP_PREVIEW,
                false,
                Map.of("sheets", inspection.sheets().size(), "format", inspection.format().name())), http);

        Instant now = now();
        long jobId = importRepository.insertImportJob(collegeId, source.id(), previousJobId,
                inspection.format(), inspection, actorId, now);

        tenant.recordAudit(AuditEventType.RESULT_IMPORT_UPLOADED, collegeId, http,
                Map.of("jobId", jobId, "sourceId", source.id(), "format", inspection.format().name()));

        return getJob(jobId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportPreviewSummary generatePreview(long jobId, PreviewCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        JobRow job = importRepository.findJob(collegeId, jobId);
        if (job.jobStatus() == JobStatus.CONFIRMED || job.jobStatus() == JobStatus.DISCARDED
                || job.jobStatus() == JobStatus.FAILED) {
            throw new AppException("RESULT_IMPORT_NOT_EDITABLE",
                    "Import job is in status " + job.jobStatus() + " and cannot be re-previewed.",
                    HttpStatus.CONFLICT);
        }
        if (!command.expectedJobVersion().equals(job.version())) {
            throw new AppException("RESULT_IMPORT_JOB_STALE",
                    "Import job was modified concurrently; reload before previewing.", HttpStatus.CONFLICT);
        }

        ProfileVersionView profileVersion = null;
        MappingConfig mappingConfig;
        if (command.mappingProfileVersionId() != null) {
            profileVersion = importRepository.findProfileVersionById(collegeId, command.mappingProfileVersionId());
            mappingConfig = command.mapping() != null ? command.mapping() : profileVersion.config();
        } else if (command.mapping() != null) {
            mappingConfig = command.mapping();
        } else {
            throw new AppException("RESULT_MAPPING_REQUIRED",
                    "Either mappingProfileVersionId or mapping configuration is required.",
                    HttpStatus.BAD_REQUEST);
        }

        mappingService.validateConfig(mappingConfig);
        String mappingDigest = mappingService.computeMappingDigest(mappingConfig);

        SourceRecord source = stagingRepository.findSourceRecord(collegeId, job.sourceId());
        if (source.storageKey() == null || source.bytesPurgedAt() != null) {
            throw new AppException("RESULT_SOURCE_BYTES_UNAVAILABLE",
                    "Private source file bytes are unavailable for parsing.", HttpStatus.NOT_FOUND);
        }

        byte[] sourceBytes;
        try {
            Resource res = storage.loadAsResource(source.storageKey());
            sourceBytes = res.getInputStream().readAllBytes();
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("RESULT_SOURCE_READ_FAILED",
                    "Unable to read private source file.", HttpStatus.INTERNAL_SERVER_ERROR);
        }

        ParsedWorkbook workbook;
        try (var ignored = admissionControl.acquire(collegeId)) {
            workbook = parser.parseForMapping(sourceBytes, source.originalFilename(),
                    mappingConfig.selectedSheets(), mappingConfig.headerStartRow(), mappingConfig.headerRowCount());
        }

        // Group rows by provisional student/enrollment key -> observations + issues
        Map<String, CandidateAccumulator> accumulators = new LinkedHashMap<>();
        List<String> diagnostics = new ArrayList<>(workbook.diagnostics());
        int sourceRows = 0;
        int unresolvedIdentifierCount = 0;
        int unresolvedMappingCount = 0;
        String headerSignature = "";

        for (ParsedSheet sheet : workbook.parsedSheets()) {
            headerSignature = mappingService.computeHeaderSignature(sheet.headerPaths());
            HeaderReconciliation rec = mappingService.reconcileHeaders(mappingConfig, sheet.headerPaths(),
                    profileVersion != null ? profileVersion.headerSignature() : null);

            if (rec.headerSignatureMismatch()) {
                diagnostics.add("Sheet '" + sheet.sheetName() + "' header signature differs from saved mapping profile.");
            }
            for (String missingHeader : rec.missingMappedHeaders()) {
                unresolvedMappingCount++;
                diagnostics.add("Sheet '" + sheet.sheetName() + "' missing mapped column: " + missingHeader);
            }
            for (String unmapped : rec.unmappedFileHeaders()) {
                diagnostics.add("Sheet '" + sheet.sheetName() + "' has unmapped column: " + unmapped);
            }

            for (ParsedDataRow row : sheet.rows()) {
                sourceRows++;
                RowExtraction extracted = extractRow(collegeId, sheet.sheetName(), row, mappingConfig, rec);
                if (extracted.unresolvedIdentifier()) {
                    unresolvedIdentifierCount++;
                }
                CandidateAccumulator acc = accumulators.computeIfAbsent(
                        extracted.accumulatorKey(),
                        k -> new CandidateAccumulator(extracted.context(), new ArrayList<>(), new ArrayList<>()));
                acc.observations().addAll(extracted.observations());
                acc.issues().addAll(extracted.issues());
                for (String missingHeader : rec.missingMappedHeaders()) {
                    acc.issues().add(new PreliminaryIssueInput(
                            extracted.defaultPartition(),
                            "MISSING_COLUMN",
                            IssueSeverity.WARNING,
                            BlockingStage.PHASE_08_VALIDATION,
                            "COLUMN:" + missingHeader,
                            sheet.sheetName() + ",row=" + row.rowNumber(),
                            "Mapped column '" + missingHeader + "' is missing from sheet '" + sheet.sheetName() + "'.",
                            null));
                }
            }
        }

        // Stage or update candidates through Module 7.4 ResultStagingService
        List<Long> existingCandidateIds = job.candidateIds();
        List<Long> candidateIds = new ArrayList<>();
        List<CandidateDetail> stagedDetails = new ArrayList<>();
        Set<Long> distinctStudents = new HashSet<>();
        Set<Long> distinctEnrollments = new HashSet<>();
        int totalObservations = 0;
        int totalPartitions = 0;
        int eligiblePartitions = 0;
        int blockedPartitions = 0;
        int warningCount = 0;
        int duplicateCount = 0;
        int conflictCount = 0;

        int idx = 0;
        for (CandidateAccumulator acc : accumulators.values()) {
            Long existingCandId = idx < existingCandidateIds.size() ? existingCandidateIds.get(idx) : null;
            Long existingVersion = null;
            if (existingCandId != null) {
                CandidateDetail existingDetail = stagingService.getCandidate(existingCandId);
                if (existingDetail.candidate().lifecycleState() == CandidateState.CONFIRMED) {
                    // Preserve already-confirmed candidate immutably
                    candidateIds.add(existingCandId);
                    idx++;
                    continue;
                }
                existingVersion = existingDetail.candidate().version();
            }

            CandidateDetail staged = stagingService.stageCandidate(new CandidateStageCommand(
                    existingCandId,
                    existingVersion,
                    source.id(),
                    CandidateState.PREVIEW,
                    "PARTIAL",
                    profileVersion != null ? "v" + profileVersion.versionNumber() : "one-time",
                    mappingDigest,
                    acc.context(),
                    acc.observations(),
                    acc.issues()), http);

            candidateIds.add(staged.candidate().id());
            stagedDetails.add(staged);
            if (staged.candidate().studentId() != null) {
                distinctStudents.add(staged.candidate().studentId());
            }
            if (staged.candidate().enrollmentId() != null) {
                distinctEnrollments.add(staged.candidate().enrollmentId());
            }
            totalObservations += staged.observations().size();

            Set<String> partitions = new LinkedHashSet<>();
            for (ObservationView ov : staged.observations()) {
                partitions.add(ov.partitionKey());
            }
            if (partitions.isEmpty()) {
                partitions.add("DEFAULT");
            }
            totalPartitions += partitions.size();

            boolean hasSharedBlocker = staged.issues().stream()
                    .anyMatch(i -> i.severity() == IssueSeverity.BLOCKER
                            && i.blockingStage() == BlockingStage.CONFIRMATION
                            && ("SHARED".equals(i.partitionKey()) || "GLOBAL".equals(i.partitionKey())));
            for (String pk : partitions) {
                boolean partBlocked = hasSharedBlocker || staged.issues().stream()
                        .anyMatch(i -> i.severity() == IssueSeverity.BLOCKER
                                && i.blockingStage() == BlockingStage.CONFIRMATION
                                && pk.equals(i.partitionKey()));
                if (partBlocked) {
                    blockedPartitions++;
                } else {
                    eligiblePartitions++;
                }
            }
            warningCount += (int) staged.issues().stream().filter(i -> i.severity() == IssueSeverity.WARNING).count();
            duplicateCount += staged.duplicateReviews().size();
            conflictCount += (int) staged.duplicateReviews().stream().filter(DuplicateReviewItem::conflictingValues).count();
            idx++;
        }

        ReimportComparison reimportComparison = job.previousJobId() != null
                ? buildReimportComparison(collegeId, job.previousJobId(), stagedDetails)
                : null;

        int nextJobRev = job.jobRevision() + 1;
        ImportPreviewSummary summary = new ImportPreviewSummary(
                jobId, nextJobRev, JobStatus.PREVIEWED, source.id(), source.fileDigest(),
                sourceRows, distinctStudents.size(), distinctEnrollments.size(), totalObservations,
                totalPartitions, eligiblePartitions, blockedPartitions, warningCount,
                unresolvedIdentifierCount, unresolvedMappingCount, duplicateCount, conflictCount,
                mappingDigest, headerSignature, command.mappingProfileVersionId(), candidateIds,
                diagnostics, reimportComparison);

        if (!importRepository.updateJobPreview(collegeId, jobId, command.expectedJobVersion(), nextJobRev,
                JobStatus.PREVIEWED, command.mappingProfileVersionId(), mappingDigest,
                mappingConfig.layoutKind(), mappingConfig, summary, candidateIds, now())) {
            throw new AppException("RESULT_IMPORT_JOB_STALE",
                    "Import job was modified concurrently during preview.", HttpStatus.CONFLICT);
        }

        tenant.recordAudit(AuditEventType.RESULT_IMPORT_PREVIEWED, collegeId, http,
                Map.of("jobId", jobId, "jobRevision", nextJobRev, "sourceRows", sourceRows,
                        "candidates", candidateIds.size(), "eligiblePartitions", eligiblePartitions));

        return summary;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportConfirmationResult confirmImport(long jobId, ImportConfirmCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        JobRow job = importRepository.findJob(collegeId, jobId);
        if (job.jobStatus() != JobStatus.PREVIEWED && job.jobStatus() != JobStatus.PARTIALLY_CONFIRMED) {
            throw new AppException("RESULT_IMPORT_NOT_CONFIRMABLE",
                    "Import job must be previewed before confirmation.", HttpStatus.CONFLICT);
        }
        if (!command.expectedJobVersion().equals(job.version())) {
            throw new AppException("RESULT_IMPORT_JOB_STALE",
                    "Import job was modified concurrently; reload before confirming.", HttpStatus.CONFLICT);
        }

        List<CandidatePartitionSelection> selections = command.selections();
        if (selections == null || selections.isEmpty()) {
            selections = new ArrayList<>();
            for (Long cid : job.candidateIds()) {
                CandidateDetail detail = stagingService.getCandidate(cid);
                if (detail.candidate().lifecycleState() == CandidateState.CONFIRMED) {
                    continue;
                }
                List<String> eligibleParts = findEligiblePartitions(detail);
                if (!eligibleParts.isEmpty()) {
                    selections.add(new CandidatePartitionSelection(
                            cid, detail.candidate().currentRevision(), detail.candidate().version(),
                            detail.candidate().currentPreviewDigest(), eligibleParts));
                }
            }
        }
        if (selections.isEmpty()) {
            throw new AppException("RESULT_CONFIRMATION_BLOCKED",
                    "No eligible partitions are available to confirm in this import job.", HttpStatus.CONFLICT);
        }

        List<ConfirmationReceiptView> receipts = new ArrayList<>();
        int confirmedPartitions = 0;
        int blockedPartitions = 0;
        int skippedPartitions = 0;

        for (int i = 0; i < selections.size(); i++) {
            CandidatePartitionSelection sel = selections.get(i);
            String candidateIdemKey = command.idempotencyKey() + ":c" + sel.candidateId();
            ConfirmationReceiptView receipt = stagingService.confirmCandidate(sel.candidateId(),
                    new ConfirmCommand(sel.expectedRevision(), sel.previewDigest(),
                            sel.selectedPartitions(), candidateIdemKey, sel.expectedVersion()), http);
            receipts.add(receipt);
            confirmedPartitions += receipt.confirmedCount();
            blockedPartitions += receipt.blockedCount();
            skippedPartitions += receipt.skippedCount();
        }

        boolean allConfirmed = true;
        for (Long cid : job.candidateIds()) {
            if (stagingService.getCandidate(cid).candidate().lifecycleState() != CandidateState.CONFIRMED) {
                allConfirmed = false;
                break;
            }
        }
        JobStatus nextStatus = allConfirmed ? JobStatus.CONFIRMED : JobStatus.PARTIALLY_CONFIRMED;
        importRepository.updateJobStatus(collegeId, jobId, job.version(), nextStatus, now());

        tenant.recordAudit(AuditEventType.RESULT_IMPORT_CONFIRMED, collegeId, http,
                Map.of("jobId", jobId, "confirmedCandidates", receipts.size(),
                        "confirmedPartitions", confirmedPartitions, "jobStatus", nextStatus.name()));

        return new ImportConfirmationResult(jobId, nextStatus, receipts.size(),
                confirmedPartitions, blockedPartitions, skippedPartitions, receipts);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportJobSummary discardJob(long jobId, long expectedJobVersion, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        JobRow job = importRepository.findJob(collegeId, jobId);
        if (job.jobStatus() == JobStatus.CONFIRMED || job.jobStatus() == JobStatus.PARTIALLY_CONFIRMED) {
            throw new AppException("RESULT_IMPORT_CONFIRMED_IMMUTABLE",
                    "Confirmed or partially confirmed import jobs cannot be discarded.", HttpStatus.CONFLICT);
        }
        if (!importRepository.updateJobStatus(collegeId, jobId, expectedJobVersion, JobStatus.DISCARDED, now())) {
            throw new AppException("RESULT_IMPORT_JOB_STALE",
                    "Import job was modified concurrently.", HttpStatus.CONFLICT);
        }
        tenant.recordAudit(AuditEventType.RESULT_IMPORT_DISCARDED, collegeId, http, Map.of("jobId", jobId));
        return ResultImportRepository.toJobSummary(importRepository.findJob(collegeId, jobId));
    }

    public byte[] exportDiagnosticsCsv(long jobId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        JobRow job = importRepository.findJob(collegeId, jobId);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.writeNext(new String[]{
                    "Candidate ID", "Partition", "Issue Code", "Severity", "Blocking Stage",
                    "Affected Scope", "Source Coordinate", "Message"
            }, false);
            for (Long cid : job.candidateIds()) {
                List<IssueView> issues = stagingService.getCandidateIssues(cid);
                for (IssueView issue : issues) {
                    writer.writeNext(new String[]{
                            String.valueOf(cid),
                            ResultSpreadsheetParser.sanitizeSpreadsheetCell(issue.partitionKey()),
                            ResultSpreadsheetParser.sanitizeSpreadsheetCell(issue.issueCode()),
                            issue.severity().name(),
                            issue.blockingStage().name(),
                            ResultSpreadsheetParser.sanitizeSpreadsheetCell(issue.affectedScope()),
                            ResultSpreadsheetParser.sanitizeSpreadsheetCell(issue.sourceCoordinate()),
                            ResultSpreadsheetParser.sanitizeSpreadsheetCell(issue.message())
                    }, false);
                }
            }
        } catch (Exception ex) {
            throw new AppException("RESULT_DIAGNOSTIC_EXPORT_FAILED",
                    "Unable to export diagnostic report.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return out.toByteArray();
    }

    private RowExtraction extractRow(long collegeId, String sheetName, ParsedDataRow row,
                                     MappingConfig config, HeaderReconciliation rec) {
        Map<MappingTarget, String> scalarValues = new EnumMap<>(MappingTarget.class);
        Map<MappingTarget, ParsedCell> scalarCells = new EnumMap<>(MappingTarget.class);
        List<WideCell> wideCells = new ArrayList<>();
        List<PreliminaryIssueInput> issues = new ArrayList<>();

        for (Map.Entry<Integer, ColumnMapping> entry : rec.resolvedColumns().entrySet()) {
            int colIdx = entry.getKey();
            ColumnMapping mapping = entry.getValue();
            if (mapping.target() == MappingTarget.IGNORE) {
                continue;
            }
            ParsedCell cell = colIdx < row.cells().size()
                    ? row.cells().get(colIdx)
                    : new ParsedCell(colIdx, "col=" + (colIdx + 1), "", "BLANK", false);
            String val = cell.rawToken().trim();

            if (mapping.target() == MappingTarget.STUDENT_ID
                    || mapping.target() == MappingTarget.HALL_TICKET
                    || mapping.target() == MappingTarget.EXTERNAL_IDENTIFIER) {
                if (cell.potentialLeadingZeroLoss()) {
                    issues.add(new PreliminaryIssueInput("SHARED", "POTENTIAL_LEADING_ZERO_LOSS",
                            IssueSeverity.WARNING, BlockingStage.NONE, "IDENTIFIER:" + mapping.target().name(),
                            sheetName + ",row=" + row.rowNumber() + ",col=" + cell.columnRef(),
                            "Numeric spreadsheet cell used for identifier; verify leading zeros were not stripped.", null));
                }
            }

            if (config.layoutKind() == LayoutKind.WIDE
                    && (mapping.subjectCode() != null && !mapping.subjectCode().isBlank()
                    || mapping.target() == MappingTarget.AGGREGATE_METRIC)) {
                wideCells.add(new WideCell(mapping, cell));
            } else {
                scalarValues.put(mapping.target(), val);
                scalarCells.put(mapping.target(), cell);
            }
        }

        // Resolve Enrollment
        String studentIdVal = scalarValues.get(MappingTarget.STUDENT_ID);
        String hallTicketVal = scalarValues.get(MappingTarget.HALL_TICKET);
        String extVal = scalarValues.get(MappingTarget.EXTERNAL_IDENTIFIER);
        String extNs = config.defaultExternalNamespace() != null ? config.defaultExternalNamespace() : "DEFAULT";

        List<EnrollmentLookup> matches = List.of();
        if (hallTicketVal != null && !hallTicketVal.isEmpty()) {
            matches = importRepository.findEnrollmentsByHallTicket(collegeId, hallTicketVal);
        } else if (studentIdVal != null && !studentIdVal.isEmpty()) {
            matches = importRepository.findEnrollmentsByStudentCode(collegeId, studentIdVal);
        } else if (extVal != null && !extVal.isEmpty()) {
            matches = importRepository.findEnrollmentsByExternalId(collegeId, extNs, extVal);
        }

        boolean unresolvedId = matches.size() != 1;
        EnrollmentLookup enrollment = matches.size() == 1 ? matches.getFirst() : null;
        if (matches.size() > 1) {
            issues.add(new PreliminaryIssueInput("SHARED", "AMBIGUOUS_STUDENT_IDENTIFIER",
                    IssueSeverity.BLOCKER, BlockingStage.CONFIRMATION, "CONTEXT:ENROLLMENT",
                    sheetName + ",row=" + row.rowNumber(),
                    "Identifier matched multiple active enrollments.", null));
        }

        Long examContextId = parseLongOrNull(scalarValues.get(MappingTarget.EXAM_CONTEXT_ID));
        if (examContextId == null) {
            examContextId = config.defaultExamContextId();
        }
        Long releaseId = parseLongOrNull(scalarValues.get(MappingTarget.PUBLICATION_RELEASE_ID));
        if (releaseId == null) {
            releaseId = config.defaultPublicationReleaseId();
        }
        String sitting = scalarValues.get(MappingTarget.SITTING_CODE);
        if (sitting == null || sitting.isEmpty()) {
            sitting = config.defaultSittingCode() != null ? config.defaultSittingCode() : "DEFAULT";
        }

        ExamContextRow exam = examContextId != null ? stagingRepository.findExamContext(collegeId, examContextId) : null;
        String defaultPartition = "EXAM:" + (examContextId != null ? examContextId : "UNRESOLVED");
        String accKey = (enrollment != null ? "E:" + enrollment.enrollmentId()
                : "RAW:" + Objects.toString(hallTicketVal, Objects.toString(studentIdVal, "R" + row.rowNumber())))
                + "|S:" + sitting
                + (config.layoutKind() == LayoutKind.WIDE ? "|WIDE" : "|EXAM:" + examContextId);

        List<ObservationInput> observations = new ArrayList<>();
        if (config.layoutKind() == LayoutKind.LONG) {
            extractLongObservation(collegeId, sheetName, row, exam, enrollment, examContextId, releaseId,
                    defaultPartition, scalarValues, scalarCells, observations, issues);
        } else {
            for (WideCell wc : wideCells) {
                extractWideObservation(collegeId, sheetName, row, exam, enrollment, examContextId, releaseId,
                        wc.mapping(), wc.cell(), observations, issues);
            }
        }

        AcademicContextInput ctx = new AcademicContextInput(
                enrollment != null ? enrollment.enrollmentId() : null,
                examContextId,
                releaseId,
                exam != null ? exam.authorityScopeId() : null,
                extNs,
                extVal != null && !extVal.isEmpty() ? extVal : hallTicketVal,
                sitting,
                null,
                null,
                Map.of("sheet", sheetName, "row", row.rowNumber()));

        return new RowExtraction(accKey, defaultPartition, unresolvedId, ctx, observations, issues);
    }

    private void extractLongObservation(long collegeId, String sheetName, ParsedDataRow row, ExamContextRow exam,
                                        EnrollmentLookup enrollment, Long examContextId, Long releaseId,
                                        String partitionKey, Map<MappingTarget, String> values,
                                        Map<MappingTarget, ParsedCell> cells,
                                        List<ObservationInput> observations, List<PreliminaryIssueInput> issues) {
        String subjectCode = values.get(MappingTarget.SUBJECT_CODE);
        String componentCode = emptyToNull(values.get(MappingTarget.COMPONENT_CODE));
        UnitType unitType = parseUnitType(values.get(MappingTarget.UNIT_TYPE));
        SubjectLookup subject = resolveSubjectWithEquivalence(collegeId, exam, subjectCode, partitionKey,
                sheetName + ",row=" + row.rowNumber(), issues);
        Long csId = subject != null ? subject.curriculumSubjectId() : null;
        if (subjectCode != null && !subjectCode.isEmpty() && exam != null && subject == null) {
            issues.add(new PreliminaryIssueInput(partitionKey, "MISSING_ACADEMIC_SUBJECT",
                    IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION, "SUBJECT:" + subjectCode,
                    sheetName + ",row=" + row.rowNumber(),
                    "Subject code '" + subjectCode + "' not found in pinned curriculum semester.", null));
        }

        ParsedCell valueCell = cells.get(MappingTarget.MARKS);
        MetricCode metric = MetricCode.MARKS;
        if (valueCell == null || valueCell.rawToken().trim().isEmpty()) {
            if (cells.containsKey(MappingTarget.GRADE) && !cells.get(MappingTarget.GRADE).rawToken().trim().isEmpty()) {
                valueCell = cells.get(MappingTarget.GRADE);
                metric = MetricCode.GRADE;
            } else if (cells.containsKey(MappingTarget.EXCEPTIONAL_STATUS)
                    && !cells.get(MappingTarget.EXCEPTIONAL_STATUS).rawToken().trim().isEmpty()) {
                valueCell = cells.get(MappingTarget.EXCEPTIONAL_STATUS);
                metric = MetricCode.EXCEPTIONAL_STATUS;
            } else if (cells.containsKey(MappingTarget.AGGREGATE_METRIC)
                    && !cells.get(MappingTarget.AGGREGATE_METRIC).rawToken().trim().isEmpty()) {
                valueCell = cells.get(MappingTarget.AGGREGATE_METRIC);
                metric = MetricCode.SGPA;
            }
        }
        if (valueCell == null) {
            valueCell = new ParsedCell(0, "col=1", "", "BLANK", false);
        }

        NormalizedValue nv = normalizeValue(valueCell, metric, sheetName, row.rowNumber(), partitionKey, issues);
        ObservationScope scope = metric == MetricCode.SGPA ? ObservationScope.AGGREGATE
                : (componentCode != null ? ObservationScope.COMPONENT : ObservationScope.SUBJECT);

        observations.add(new ObservationInput(
                partitionKey,
                scope,
                unitType != null ? unitType : (subject != null ? UnitType.valueOf(subject.unitType()) : null),
                csId,
                emptyToNull(subjectCode),
                componentCode,
                metric,
                sheetName + ",row=" + row.rowNumber() + ",col=" + valueCell.columnRef(),
                valueCell.rawToken(),
                nv.rawValueType(),
                nv.disposition(),
                nv.decimalValue(),
                parseDecimalOrNull(values.get(MappingTarget.MAX_MARKS)),
                nv.textValue(),
                parseDecimalOrNull(values.get(MappingTarget.ASSIGNED_CREDITS)),
                parseDecimalOrNull(values.get(MappingTarget.EARNED_CREDITS)),
                parseDecimalOrNull(values.get(MappingTarget.ELIGIBLE_CREDITS)),
                null,
                null,
                examContextId,
                releaseId,
                null));
    }

    private void extractWideObservation(long collegeId, String sheetName, ParsedDataRow row, ExamContextRow exam,
                                        EnrollmentLookup enrollment, Long examContextId, Long releaseId,
                                        ColumnMapping mapping, ParsedCell cell,
                                        List<ObservationInput> observations, List<PreliminaryIssueInput> issues) {
        Long effExamId = mapping.examContextId() != null ? mapping.examContextId() : examContextId;
        Long effReleaseId = mapping.publicationReleaseId() != null ? mapping.publicationReleaseId() : releaseId;
        ExamContextRow effExam = (effExamId != null && !Objects.equals(effExamId, examContextId))
                ? stagingRepository.findExamContext(collegeId, effExamId) : exam;

        MetricCode metric = mapping.metricCode() != null ? mapping.metricCode() : switch (mapping.target()) {
            case GRADE -> MetricCode.GRADE;
            case GRADE_POINTS -> MetricCode.GRADE_POINTS;
            case EXCEPTIONAL_STATUS -> MetricCode.EXCEPTIONAL_STATUS;
            case ACADEMIC_OUTCOME -> MetricCode.ACADEMIC_OUTCOME;
            case AGGREGATE_METRIC -> MetricCode.SGPA;
            default -> MetricCode.MARKS;
        };
        String partitionKey = mapping.target() == MappingTarget.AGGREGATE_METRIC
                ? "AGG:" + metric.name()
                : "SUBJ:" + mapping.subjectCode() + (effExamId != null ? ":E" + effExamId : "");

        SubjectLookup subject = resolveSubjectWithEquivalence(collegeId, effExam, mapping.subjectCode(), partitionKey,
                sheetName + ",row=" + row.rowNumber() + ",col=" + cell.columnRef(), issues);
        Long csId = subject != null ? subject.curriculumSubjectId() : null;
        if (mapping.subjectCode() != null && !mapping.subjectCode().isBlank() && effExam != null && subject == null) {
            issues.add(new PreliminaryIssueInput(partitionKey, "MISSING_ACADEMIC_SUBJECT",
                    IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION, "SUBJECT:" + mapping.subjectCode(),
                    sheetName + ",row=" + row.rowNumber() + ",col=" + cell.columnRef(),
                    "Subject code '" + mapping.subjectCode() + "' not found in pinned curriculum semester.", null));
        }

        NormalizedValue nv = normalizeValue(cell, metric, sheetName, row.rowNumber(), partitionKey, issues);
        ObservationScope scope = mapping.target() == MappingTarget.AGGREGATE_METRIC ? ObservationScope.AGGREGATE
                : (mapping.componentCode() != null && !mapping.componentCode().isBlank()
                ? ObservationScope.COMPONENT : ObservationScope.SUBJECT);

        observations.add(new ObservationInput(
                partitionKey,
                scope,
                mapping.unitType() != null ? mapping.unitType() : (subject != null ? UnitType.valueOf(subject.unitType()) : null),
                csId,
                emptyToNull(mapping.subjectCode()),
                emptyToNull(mapping.componentCode()),
                metric,
                sheetName + ",row=" + row.rowNumber() + ",col=" + cell.columnRef(),
                cell.rawToken(),
                nv.rawValueType(),
                nv.disposition(),
                nv.decimalValue(),
                null,
                nv.textValue(),
                null, null, null, null, null,
                effExamId,
                effReleaseId,
                null));
    }

    private SubjectLookup resolveSubjectWithEquivalence(long collegeId, ExamContextRow exam, String subjectCode,
                                                        String partitionKey, String coord,
                                                        List<PreliminaryIssueInput> issues) {
        if (exam == null || subjectCode == null || subjectCode.isBlank()) {
            return null;
        }
        String trimmed = subjectCode.trim();
        SubjectLookup direct = importRepository.findCurriculumSubjectByCode(
                collegeId, exam.curriculumId(), exam.semesterId(), trimmed);
        if (direct != null) {
            return direct;
        }
        SubjectLookup equiv = importRepository.findEquivalentSubjectBySourceCode(
                collegeId, exam.authorityScopeId(), exam.examDate(),
                exam.curriculumId(), exam.semesterId(), trimmed);
        if (equiv != null) {
            issues.add(new PreliminaryIssueInput(partitionKey, "SUBJECT_RESOLVED_VIA_EQUIVALENCE",
                    IssueSeverity.INFO, BlockingStage.NONE, "SUBJECT:" + equiv.effectiveCode(), coord,
                    "Source subject '" + trimmed + "' resolved to '" + equiv.effectiveCode() + "' via directional equivalence.",
                    null));
        }
        return equiv;
    }

    private ReimportComparison buildReimportComparison(long collegeId, long previousJobId,
                                                     List<CandidateDetail> currentDetails) {
        JobRow prevJob = importRepository.findJob(collegeId, previousJobId);
        record PrevObs(ObservationView obs, boolean confirmed, String provisionalKey) {}
        Map<String, PrevObs> prevByIdentity = new LinkedHashMap<>();

        for (Long prevCid : prevJob.candidateIds()) {
            CandidateDetail prevDetail = stagingService.getCandidate(prevCid);
            String pk = prevDetail.candidate().provisionalKey() != null
                    ? prevDetail.candidate().provisionalKey()
                    : "CAND:" + prevCid;
            Set<String> confirmedParts = new HashSet<>(stagingRepository.findConfirmedPartitions(collegeId, prevCid));
            for (ObservationView ov : prevDetail.observations()) {
                String idKey = pk + "|" + ov.academicScopeKey();
                prevByIdentity.put(idKey, new PrevObs(ov, confirmedParts.contains(ov.partitionKey()), pk));
            }
        }

        int unchanged = 0;
        int changed = 0;
        int added = 0;
        int omitted = 0;
        int conflictingWithConfirmed = 0;
        List<ReimportDiffItem> items = new ArrayList<>();
        Set<String> seenPrevKeys = new HashSet<>();

        for (CandidateDetail cur : currentDetails) {
            String pk = cur.candidate().provisionalKey() != null
                    ? cur.candidate().provisionalKey()
                    : "CAND:" + cur.candidate().id();
            for (ObservationView ov : cur.observations()) {
                String idKey = pk + "|" + ov.academicScopeKey();
                String curVal = observationValueString(ov);
                PrevObs prev = prevByIdentity.get(idKey);
                if (prev == null) {
                    added++;
                    items.add(new ReimportDiffItem(pk, ov.academicScopeKey(), "ADDED", null, curVal, false));
                } else {
                    seenPrevKeys.add(idKey);
                    String prevVal = observationValueString(prev.obs());
                    if (Objects.equals(prevVal, curVal)) {
                        unchanged++;
                        items.add(new ReimportDiffItem(pk, ov.academicScopeKey(), "UNCHANGED", prevVal, curVal, prev.confirmed()));
                    } else if (prev.confirmed()) {
                        conflictingWithConfirmed++;
                        items.add(new ReimportDiffItem(pk, ov.academicScopeKey(), "CONFLICT_WITH_CONFIRMED", prevVal, curVal, true));
                    } else {
                        changed++;
                        items.add(new ReimportDiffItem(pk, ov.academicScopeKey(), "CHANGED", prevVal, curVal, false));
                    }
                }
            }
        }

        for (Map.Entry<String, PrevObs> entry : prevByIdentity.entrySet()) {
            if (!seenPrevKeys.contains(entry.getKey())) {
                omitted++;
                PrevObs prev = entry.getValue();
                items.add(new ReimportDiffItem(prev.provisionalKey(), prev.obs().academicScopeKey(),
                        "OMITTED", observationValueString(prev.obs()), null, prev.confirmed()));
            }
        }

        return new ReimportComparison(previousJobId, unchanged, changed, added, omitted, conflictingWithConfirmed, items);
    }

    private static String observationValueString(ObservationView ov) {
        return ov.valueDisposition().name() + ":"
                + (ov.normalizedDecimal() != null ? ov.normalizedDecimal().text()
                : Objects.toString(ov.normalizedText(), ""));
    }

    private NormalizedValue normalizeValue(ParsedCell cell, MetricCode metric, String sheetName, int rowNum,
                                           String partitionKey, List<PreliminaryIssueInput> issues) {
        String raw = cell.rawToken() == null ? "" : cell.rawToken().trim();
        String coord = sheetName + ",row=" + rowNum + ",col=" + cell.columnRef();

        if ("FORMULA_MISSING_CACHE".equals(cell.cellType())) {
            issues.add(new PreliminaryIssueInput(partitionKey, "FORMULA_MISSING_CACHED_VALUE",
                    IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION, "CELL:" + coord, coord,
                    "Formula cell has no cached value; cannot coerce to zero.", null));
            return new NormalizedValue(RawValueType.UNKNOWN, ValueDisposition.UNKNOWN_TOKEN, null, null);
        }
        if (raw.isEmpty() || "BLANK".equals(cell.cellType())) {
            return new NormalizedValue(RawValueType.BLANK, ValueDisposition.BLANK, null, null);
        }
        String upper = raw.toUpperCase(Locale.ROOT);
        if (ABSENT_TOKENS.contains(upper)) {
            return new NormalizedValue(RawValueType.STATUS_TOKEN, ValueDisposition.ABSENT, null, upper);
        }
        if (WITHHELD_TOKENS.contains(upper)) {
            return new NormalizedValue(RawValueType.STATUS_TOKEN, ValueDisposition.WITHHELD, null, upper);
        }
        if (NA_TOKENS.contains(upper)) {
            return new NormalizedValue(RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, upper);
        }
        if (metric == MetricCode.GRADE) {
            return new NormalizedValue(RawValueType.GRADE_TEXT, ValueDisposition.GRADE_ONLY, null, raw);
        }
        if (metric == MetricCode.ACADEMIC_OUTCOME || metric == MetricCode.EXCEPTIONAL_STATUS) {
            return new NormalizedValue(RawValueType.STATUS_TOKEN, ValueDisposition.EXPLICIT_OUTCOME, null, raw);
        }

        // Numeric target: validate exact BigDecimal within DECIMAL(24,10) without silent truncation
        try {
            BigDecimal bd = new BigDecimal(raw);
            String plain = bd.stripTrailingZeros().toPlainString();
            DecimalText dt = new DecimalText(plain);
            if (!dt.isValid()) {
                issues.add(new PreliminaryIssueInput(partitionKey, "UNSUPPORTED_DECIMAL_PRECISION",
                        IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION, "CELL:" + coord, coord,
                        "Numeric value '" + raw + "' exceeds DECIMAL(24,10) precision.", null));
                return new NormalizedValue(RawValueType.UNKNOWN, ValueDisposition.UNKNOWN_TOKEN, null, raw);
            }
            ValueDisposition disp = bd.compareTo(BigDecimal.ZERO) == 0 ? ValueDisposition.ZERO : ValueDisposition.NUMERIC;
            return new NormalizedValue(RawValueType.NUMERIC_TEXT, disp, dt, null);
        } catch (NumberFormatException ex) {
            issues.add(new PreliminaryIssueInput(partitionKey, "UNKNOWN_NUMERIC_TOKEN",
                    IssueSeverity.BLOCKER, BlockingStage.PHASE_08_VALIDATION, "CELL:" + coord, coord,
                    "Unrecognized numeric token '" + raw + "'.", null));
            return new NormalizedValue(RawValueType.UNKNOWN, ValueDisposition.UNKNOWN_TOKEN, null, raw);
        }
    }

    private static List<String> findEligiblePartitions(CandidateDetail detail) {
        Set<String> all = new LinkedHashSet<>();
        for (ObservationView ov : detail.observations()) {
            all.add(ov.partitionKey());
        }
        if (all.isEmpty()) {
            all.add("DEFAULT");
        }
        boolean sharedBlocked = detail.issues().stream().anyMatch(i ->
                i.severity() == IssueSeverity.BLOCKER && i.blockingStage() == BlockingStage.CONFIRMATION
                        && ("SHARED".equals(i.partitionKey()) || "GLOBAL".equals(i.partitionKey())));
        if (sharedBlocked) {
            return List.of();
        }
        List<String> eligible = new ArrayList<>();
        for (String pk : all) {
            boolean blocked = detail.issues().stream().anyMatch(i ->
                    i.severity() == IssueSeverity.BLOCKER && i.blockingStage() == BlockingStage.CONFIRMATION
                            && pk.equals(i.partitionKey()));
            if (!blocked) {
                eligible.add(pk);
            }
        }
        return eligible;
    }

    private static DecimalText parseDecimalOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            DecimalText dt = new DecimalText(new BigDecimal(raw.trim()).stripTrailingZeros().toPlainString());
            return dt.isValid() ? dt : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static Long parseLongOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static UnitType parseUnitType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return UnitType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private record WideCell(ColumnMapping mapping, ParsedCell cell) {}

    private record NormalizedValue(RawValueType rawValueType, ValueDisposition disposition,
                                   DecimalText decimalValue, String textValue) {}

    private record RowExtraction(String accumulatorKey, String defaultPartition, boolean unresolvedIdentifier,
                                 AcademicContextInput context, List<ObservationInput> observations,
                                 List<PreliminaryIssueInput> issues) {}

    private record CandidateAccumulator(AcademicContextInput context, List<ObservationInput> observations,
                                        List<PreliminaryIssueInput> issues) {}
}
