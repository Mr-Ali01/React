package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.ConfirmStudentImportRequest;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentImportJobResponse;
import com.acadlytic.modules.students.dto.StudentImportRowPreviewResponse;
import com.acadlytic.modules.students.dto.StudentImportTemplateMetadataResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.ImportFileFormat;
import com.acadlytic.modules.students.entity.ImportJobStatus;
import com.acadlytic.modules.students.entity.ImportRowExecutionStatus;
import com.acadlytic.modules.students.entity.ImportRowValidationStatus;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentImportJob;
import com.acadlytic.modules.students.entity.StudentImportRow;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentImportJobRepository;
import com.acadlytic.modules.students.repository.StudentImportRowRepository;
import com.acadlytic.security.SecurityContextService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class StudentImportService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {};

    private final AcademicTenantSupport tenantSupport;
    private final SecurityContextService securityContextService;
    private final StudentImportSpreadsheetHelper spreadsheetHelper;
    private final StudentImportJobRepository jobRepository;
    private final StudentImportRowRepository rowRepository;
    private final StudentImportRowExecutor rowExecutor;
    private final CourseRepository courseRepository;
    private final CourseBatchRepository batchRepository;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final AcademicYearRepository academicYearRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final ObjectMapper objectMapper;

    private final SectionRollAllocator rollAllocator;

    public StudentImportService(
            SectionRollAllocator rollAllocator,
            AcademicTenantSupport tenantSupport,
            SecurityContextService securityContextService,
            StudentImportSpreadsheetHelper spreadsheetHelper,
            StudentImportJobRepository jobRepository,
            StudentImportRowRepository rowRepository,
            StudentImportRowExecutor rowExecutor,
            CourseRepository courseRepository,
            CourseBatchRepository batchRepository,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            AcademicYearRepository academicYearRepository,
            BatchSectionRepository sectionRepository,
            StudentEnrollmentRepository enrollmentRepository,
            ObjectMapper objectMapper) {
        this.rollAllocator = rollAllocator;
        this.tenantSupport = tenantSupport;
        this.securityContextService = securityContextService;
        this.spreadsheetHelper = spreadsheetHelper;
        this.jobRepository = jobRepository;
        this.rowRepository = rowRepository;
        this.rowExecutor = rowExecutor;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.academicYearRepository = academicYearRepository;
        this.sectionRepository = sectionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public StudentImportTemplateMetadataResponse getTemplateMetadata() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        List<Course> courses = courseRepository.findAll(
                (root, q, cb) -> cb.and(
                        cb.equal(root.get("collegeId"), collegeId),
                        cb.equal(root.get("status"), AcademicRecordStatus.ACTIVE)),
                PageRequest.of(0, 200)).getContent();
        Map<Long, Course> courseMap = new HashMap<>();
        courses.forEach(c -> courseMap.put(c.getId(), c));

        List<CourseBatch> batches = batchRepository.findAll(
                (root, q, cb) -> cb.and(
                        cb.equal(root.get("collegeId"), collegeId),
                        cb.equal(root.get("status"), CourseBatchStatus.ACTIVE)),
                PageRequest.of(0, 200)).getContent();
        Map<Long, CourseBatch> batchMap = new HashMap<>();
        batches.forEach(b -> batchMap.put(b.getId(), b));

        List<BatchSection> sections = sectionRepository.findAll(
                (root, q, cb) -> cb.and(
                        cb.equal(root.get("collegeId"), collegeId),
                        cb.equal(root.get("status"), BatchSectionStatus.ACTIVE)),
                PageRequest.of(0, 500)).getContent();

        return new StudentImportTemplateMetadataResponse(
                StudentImportSpreadsheetHelper.COLUMNS,
                courses.stream()
                        .map(c -> new StudentImportTemplateMetadataResponse.CourseOption(
                                c.getId(), c.getCode(), c.getName(), c.getDurationSemesters()))
                        .toList(),
                batches.stream()
                        .map(b -> {
                            Course c = courseMap.get(b.getCourseId());
                            AcademicYear ay = academicYearRepository.findByIdAndCollegeId(b.getAcademicYearId(), collegeId).orElse(null);
                            return new StudentImportTemplateMetadataResponse.BatchOption(
                                    b.getId(), b.getCode(), b.getName(),
                                    c != null ? c.getCode() : "",
                                    ay != null ? ay.getCode() : "",
                                    b.isSectionRequired());
                        })
                        .toList(),
                sections.stream()
                        .map(s -> {
                            CourseBatch b = batchMap.get(s.getBatchId());
                            return new StudentImportTemplateMetadataResponse.SectionOption(
                                    s.getId(), s.getCode(), s.getName(),
                                    b != null ? b.getCode() : "",
                                    s.getCapacity());
                        })
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public byte[] downloadTemplate(ImportFileFormat format) {
        StudentImportTemplateMetadataResponse metadata = getTemplateMetadata();
        return switch (format) {
            case CSV -> spreadsheetHelper.generateCsvTemplate();
            case XLSX -> spreadsheetHelper.generateXlsxTemplate(metadata);
        };
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentImportJobResponse previewImport(
            MultipartFile file,
            Map<String, String> customColumnMapping,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();
        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();

        purgeExpiredStagingJobs(collegeId);

        StudentImportSpreadsheetHelper.ParsedSpreadsheet parsed =
                spreadsheetHelper.parseFile(file, customColumnMapping);

        StudentImportJob job = new StudentImportJob();
        job.setCollegeId(collegeId);
        job.setUploadedByUserId(actorUserId);
        job.setSourceFilename(truncate(file.getOriginalFilename(), 255));
        job.setFileFormat(parsed.format());
        job.setFileSha256(parsed.sha256());
        job.setStatus(ImportJobStatus.PREVIEWED);
        job.setTotalRows(parsed.rows().size());
        job.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        job = jobRepository.saveAndFlush(job);

        // Hall Ticket duplicate precedence follows spreadsheet order even though rolls are staged explicit-first.
        Map<String, Integer> firstHallTicketRow = new HashMap<>();
        for (var row : parsed.rows()) {
            String ticket = trimToNull(row.fields().get("hallTicketNumber"));
            if (!row.ambiguousHallTicketCell() && ticket != null && ticket.length() <= 64) {
                firstHallTicketRow.putIfAbsent(ticket.toLowerCase(Locale.ROOT), row.importRowNumber());
            }
        }
        Map<Long, Set<Integer>> projectedRolls = new HashMap<>();
        Map<Long, Integer> projectedBatchAdditions = new HashMap<>();
        Map<Long, Integer> projectedSectionAdditions = new HashMap<>();

        int validCount = 0;
        int invalidCount = 0;
        List<StudentImportRow> savedRows = new ArrayList<>();

        var rowsInAllocationOrder = parsed.rows().stream()
                .sorted(Comparator.comparing(row -> trimToNull(row.fields().get("sectionRollNumber")) == null))
                .toList();
        for (var pRow : rowsInAllocationOrder) {
            ValidationResult vr = validatePreviewRow(
                    collegeId,
                    pRow,
                    firstHallTicketRow,
                    projectedRolls,
                    projectedBatchAdditions,
                    projectedSectionAdditions);

            StudentImportRow rowEntity = new StudentImportRow();
            rowEntity.setCollegeId(collegeId);
            rowEntity.setJobId(job.getId());
            rowEntity.setImportRowNumber(pRow.importRowNumber());
            rowEntity.setRawPayloadJson(serializeFields(pRow.fields()));
            rowEntity.setNormalizedHallTicket(vr.normalizedHallTicket);
            if (vr.valid) {
                validCount++;
                rowEntity.setValidationStatus(ImportRowValidationStatus.VALID);
                rowEntity.setExecutionStatus(ImportRowExecutionStatus.PENDING);
            } else {
                invalidCount++;
                rowEntity.setValidationStatus(ImportRowValidationStatus.INVALID);
                rowEntity.setExecutionStatus(ImportRowExecutionStatus.SKIPPED);
                rowEntity.setErrorCode(truncate(vr.errorCode, 64));
                rowEntity.setErrorMessage(truncate(vr.errorMessage, 500));
            }
            savedRows.add(rowRepository.save(rowEntity));
        }

        job.setValidRows(validCount);
        job.setInvalidRows(invalidCount);
        job = jobRepository.saveAndFlush(job);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("jobId", job.getId());
        auditMeta.put("format", job.getFileFormat().name());
        auditMeta.put("totalRows", job.getTotalRows());
        auditMeta.put("validRows", validCount);
        auditMeta.put("invalidRows", invalidCount);
        tenantSupport.recordAudit(AuditEventType.STUDENT_IMPORT_PREVIEWED, collegeId, httpRequest, auditMeta);

        savedRows.sort(Comparator.comparingInt(StudentImportRow::getImportRowNumber));
        return toJobResponse(job, savedRows);
    }

    public StudentImportJobResponse confirmImport(
            Long jobId,
            ConfirmStudentImportRequest request,
            HttpServletRequest httpRequest) {
        return executeJob(jobId, request, false, httpRequest);
    }

    public StudentImportJobResponse resumeImport(
            Long jobId,
            ConfirmStudentImportRequest request,
            HttpServletRequest httpRequest) {
        return executeJob(jobId, request, true, httpRequest);
    }

    @Transactional(readOnly = true)
    public List<StudentImportJobResponse> listJobs() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        return jobRepository.findTop20ByCollegeIdOrderByCreatedAtDescIdDesc(college.getId())
                .stream()
                .map(j -> toJobResponse(j, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentImportJobResponse getJob(Long jobId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        StudentImportJob job = jobRepository.findByIdAndCollegeId(jobId, college.getId())
                .orElseThrow(() -> new AppException("IMPORT_JOB_NOT_FOUND", "Import job not found.", HttpStatus.NOT_FOUND));
        List<StudentImportRow> rows = rowRepository.findByJobIdAndCollegeIdOrderByImportRowNumberAsc(jobId, college.getId());
        return toJobResponse(job, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportReport(Long jobId, ImportFileFormat format) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        jobRepository.findByIdAndCollegeId(jobId, college.getId())
                .orElseThrow(() -> new AppException("IMPORT_JOB_NOT_FOUND", "Import job not found.", HttpStatus.NOT_FOUND));
        List<StudentImportRow> rows = rowRepository.findByJobIdAndCollegeIdOrderByImportRowNumberAsc(jobId, college.getId());
        return switch (format) {
            case CSV -> spreadsheetHelper.exportRowsReportCsv(rows);
            case XLSX -> spreadsheetHelper.exportRowsReportXlsx(rows);
        };
    }

    private StudentImportJobResponse executeJob(
            Long jobId,
            ConfirmStudentImportRequest request,
            boolean isResume,
            HttpServletRequest httpRequest) {
        if (request.mode() != RegistrationMode.REGISTER && request.mode() != RegistrationMode.REGISTER_AND_ENROLL) {
            throw new AppException("INVALID_BULK_ADMISSION_MODE",
                    "Bulk import execution only supports REGISTER or REGISTER_AND_ENROLL modes.",
                    HttpStatus.BAD_REQUEST);
        }
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        if (!rowExecutor.tryAcquireJvmOwnership(jobId)) {
            throw new AppException("IMPORT_JOB_CURRENTLY_EXECUTING",
                    "This import job is currently being executed by another request.",
                    HttpStatus.CONFLICT);
        }
        try {
            RegistrationMode effectiveMode = rowExecutor.claimJobForExecution(
                    collegeId, jobId, request.mode(), request.expectedVersion(), isResume, httpRequest);
            if (effectiveMode == null) {
                throw new AppException("IMPORT_JOB_EXPIRED",
                        "This import preview has expired. Please upload the file again.", HttpStatus.CONFLICT);
            }

            List<StudentImportRow> pendingRows = rowRepository
                    .findByJobIdAndCollegeIdAndValidationStatusAndExecutionStatusOrderByImportRowNumberAsc(
                            jobId, collegeId, ImportRowValidationStatus.VALID, ImportRowExecutionStatus.PENDING);

            // Persist explicit rows first so earlier blank rows cannot consume their numbers.
            var rowsInAllocationOrder = pendingRows.stream()
                    .sorted(Comparator.comparing(row -> !rowExecutor.hasExplicitRoll(row)))
                    .toList();
            for (StudentImportRow row : rowsInAllocationOrder) {
                try {
                    rowExecutor.executeSingleRow(collegeId, jobId, row.getId(), effectiveMode, httpRequest);
                } catch (AppException ex) {
                    rowExecutor.markRowFailedIfPending(
                            collegeId, jobId, row.getId(), ex.getErrorCode(), ex.getMessage());
                } catch (Exception ex) {
                    rowExecutor.markRowFailedIfPending(
                            collegeId, jobId, row.getId(), "ROW_EXECUTION_ERROR", "Unable to admit student row.");
                }
            }

            rowExecutor.finalizeJob(collegeId, jobId, httpRequest);
            return getJob(jobId);
        } finally {
            rowExecutor.releaseJvmOwnership(jobId);
        }
    }

    private ValidationResult validatePreviewRow(
            Long collegeId,
            StudentImportSpreadsheetHelper.ParsedRow pRow,
            Map<String, Integer> firstHallTicketRow,
            Map<Long, Set<Integer>> projectedRolls,
            Map<Long, Integer> projectedBatchAdditions,
            Map<Long, Integer> projectedSectionAdditions) {
        Map<String, String> f = pRow.fields();
        if (pRow.ambiguousHallTicketCell()) {
            return ValidationResult.invalid(null, "AMBIGUOUS_HALL_TICKET_CELL",
                    "Hall Ticket Number cell must be text-formatted; numeric or formula cells are rejected.");
        }

        String rawHt = trimToNull(f.get("hallTicketNumber"));
        if (rawHt == null) {
            return ValidationResult.invalid(null, "HALL_TICKET_REQUIRED", "Hall Ticket Number is required.");
        }
        if (rawHt.length() > 64) {
            return ValidationResult.invalid(null, "HALL_TICKET_TOO_LONG", "Hall Ticket Number exceeds 64 characters.");
        }

        String htKey = rawHt.toLowerCase(Locale.ROOT);
        if (!Integer.valueOf(pRow.importRowNumber()).equals(firstHallTicketRow.get(htKey))) {
            return ValidationResult.invalid(rawHt, "DUPLICATE_HALL_TICKET_IN_FILE",
                    "Duplicate Hall Ticket Number '" + rawHt + "' within uploaded file.");
        }
        if (enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(collegeId, rawHt)) {
            return ValidationResult.invalid(rawHt, "HALL_TICKET_ALREADY_EXISTS",
                    "Hall Ticket Number '" + rawHt + "' already exists in this college.");
        }

        List<String> missing = new ArrayList<>();
        if (isBlank(f.get("fullName"))) missing.add("fullName");
        if (isBlank(f.get("gender"))) missing.add("gender");
        if (isBlank(f.get("dateOfBirth"))) missing.add("dateOfBirth");
        if (isBlank(f.get("phone"))) missing.add("phone");
        if (isBlank(f.get("email"))) missing.add("email");
        if (isBlank(f.get("courseCode"))) missing.add("courseCode");
        if (isBlank(f.get("batchCode"))) missing.add("batchCode");
        if (isBlank(f.get("admissionDate"))) missing.add("admissionDate");
        if (isBlank(f.get("guardianName"))) missing.add("guardianName");
        if (isBlank(f.get("guardianPhone"))) missing.add("guardianPhone");
        if (isBlank(f.get("addressLine"))) missing.add("addressLine");
        if (!missing.isEmpty()) {
            return ValidationResult.invalid(rawHt, "MANDATORY_FIELDS_MISSING",
                    "Missing mandatory fields: " + String.join(", ", missing) + ".");
        }

        String email = f.get("email").trim();
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return ValidationResult.invalid(rawHt, "INVALID_EMAIL", "Email format is invalid.");
        }

        try {
            StudentGender.valueOf(f.get("gender").trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (Exception ex) {
            return ValidationResult.invalid(rawHt, "INVALID_GENDER",
                    "Gender must be MALE, FEMALE, OTHER, or PREFER_NOT_TO_SAY.");
        }

        try {
            StudentImportSpreadsheetHelper.parseImportDate(f.get("dateOfBirth"), "Date of Birth");
            StudentImportSpreadsheetHelper.parseImportDate(f.get("admissionDate"), "Admission Date");
        } catch (AppException ex) {
            return ValidationResult.invalid(rawHt, ex.getErrorCode(), ex.getMessage());
        }

        String courseCode = f.get("courseCode").trim();
        Course course = courseRepository.findByCollegeIdAndCodeIgnoreCase(collegeId, courseCode).orElse(null);
        if (course == null) {
            return ValidationResult.invalid(rawHt, "COURSE_NOT_FOUND",
                    "Course '" + courseCode + "' not found.");
        }
        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            return ValidationResult.invalid(rawHt, "COURSE_NOT_ACTIVE",
                    "Course '" + courseCode + "' is not active.");
        }

        String batchCode = f.get("batchCode").trim();
        CourseBatch batch = batchRepository.findByCollegeIdAndCodeIgnoreCase(collegeId, batchCode).orElse(null);
        if (batch == null) {
            return ValidationResult.invalid(rawHt, "BATCH_NOT_FOUND",
                    "Batch '" + batchCode + "' not found.");
        }
        if (!batch.getCourseId().equals(course.getId())) {
            return ValidationResult.invalid(rawHt, "BATCH_COURSE_MISMATCH",
                    "Batch '" + batchCode + "' does not belong to course '" + courseCode + "'.");
        }
        if (batch.getStatus() != CourseBatchStatus.ACTIVE) {
            return ValidationResult.invalid(rawHt, "BATCH_NOT_ACTIVE",
                    "Batch '" + batchCode + "' is closed.");
        }

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(batch.getCurriculumId(), collegeId).orElse(null);
        if (curriculum == null || curriculum.getStatus() != CurriculumStatus.PUBLISHED) {
            return ValidationResult.invalid(rawHt, "CURRICULUM_NOT_PUBLISHED",
                    "Batch pinned curriculum is not published.");
        }
        AcademicYear ay = academicYearRepository.findByIdAndCollegeId(batch.getAcademicYearId(), collegeId).orElse(null);
        if (ay == null || ay.getStatus() != AcademicYearStatus.ACTIVE) {
            return ValidationResult.invalid(rawHt, "ACADEMIC_YEAR_CLOSED",
                    "Batch admission academic year is not active.");
        }

        int semNumber = 1;
        String semRaw = trimToNull(f.get("startingSemesterNumber"));
        if (semRaw != null) {
            try {
                semNumber = Integer.parseInt(semRaw);
                if (semNumber < 1 || semNumber > curriculum.getDurationSemesters()) {
                    return ValidationResult.invalid(rawHt, "INVALID_STARTING_SEMESTER",
                            "Starting semester must be between 1 and " + curriculum.getDurationSemesters() + ".");
                }
            } catch (Exception ex) {
                return ValidationResult.invalid(rawHt, "INVALID_STARTING_SEMESTER",
                        "Starting semester must be a valid integer.");
            }
        }
        final int targetSem = semNumber;
        Semester sem = semesterRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(curriculum.getId(), collegeId)
                .stream()
                .filter(s -> s.getSemesterNumber() == targetSem)
                .findFirst()
                .orElse(null);
        if (sem == null) {
            return ValidationResult.invalid(rawHt, "INVALID_SEMESTER_NUMBER",
                    "Semester " + targetSem + " does not exist in pinned curriculum.");
        }

        String electiveRaw = trimToNull(f.get("electiveSubjectCodes"));
        if (electiveRaw != null) {
            List<CurriculumSubject> subjects = curriculumSubjectRepository
                    .findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(sem.getId(), collegeId);
            for (String token : electiveRaw.split("[,;]")) {
                String code = token.trim();
                if (code.isEmpty()) continue;
                boolean found = subjects.stream()
                        .anyMatch(s -> s.getElectiveGroupId() != null && s.getEffectiveCode().equalsIgnoreCase(code));
                if (!found) {
                    return ValidationResult.invalid(rawHt, "ELECTIVE_SUBJECT_NOT_FOUND",
                            "Elective subject '" + code + "' not found in Semester " + targetSem + ".");
                }
            }
        }

        long activeBatchCount = batchRepository.countActiveEnrollmentsByBatchId(collegeId, batch.getId());
        int projectedBatch = projectedBatchAdditions.getOrDefault(batch.getId(), 0) + 1;
        if (activeBatchCount + projectedBatch > batch.getIntakeCapacity()) {
            return ValidationResult.invalid(rawHt, "BATCH_CAPACITY_EXCEEDED",
                    "Batch '" + batchCode + "' intake capacity (" + batch.getIntakeCapacity() + ") exceeded.");
        }

        String sectionCode = trimToNull(f.get("sectionCode"));
        BatchSection section = null;
        if (sectionCode != null) {
            section = sectionRepository.findByBatchIdAndCollegeIdOrderByCodeAsc(batch.getId(), collegeId)
                    .stream()
                    .filter(s -> s.getCode().equalsIgnoreCase(sectionCode))
                    .findFirst()
                    .orElse(null);
            if (section == null || section.getStatus() != BatchSectionStatus.ACTIVE) {
                return ValidationResult.invalid(rawHt, "SECTION_NOT_FOUND",
                        "Active section '" + sectionCode + "' not found in batch '" + batchCode + "'.");
            }
            long activeSecCount = sectionRepository.countActiveEnrollmentsBySectionId(collegeId, section.getId());
            int projectedSec = projectedSectionAdditions.getOrDefault(section.getId(), 0) + 1;
            if (activeSecCount + projectedSec > section.getCapacity()) {
                return ValidationResult.invalid(rawHt, "SECTION_CAPACITY_EXCEEDED",
                        "Section '" + sectionCode + "' capacity (" + section.getCapacity() + ") exceeded.");
            }
        } else if (batch.isSectionRequired()) {
            return ValidationResult.invalid(rawHt, "SECTION_REQUIRED",
                    "Section is required for batch '" + batchCode + "'.");
        }

        String rollRaw = trimToNull(f.get("sectionRollNumber"));
        if (section == null && rollRaw != null) {
            return ValidationResult.invalid(rawHt, "SECTION_REQUIRED_FOR_ROLL_NUMBER",
                    "Section must be specified when providing a Section Roll Number.");
        }
        if (section != null) {
            BatchSection target = section;
            Set<Integer> occupied = projectedRolls.computeIfAbsent(section.getId(),
                    ignored -> rollAllocator.occupiedRolls(target, null));
            try {
                Integer explicit = rollRaw == null ? null : Integer.valueOf(rollRaw);
                occupied.add(rollAllocator.allocateFromOccupied(section, explicit, occupied));
            } catch (NumberFormatException ex) {
                return ValidationResult.invalid(rawHt, "INVALID_SECTION_ROLL_NUMBER",
                        "Section Roll Number must be a positive integer.");
            } catch (AppException ex) {
                return ValidationResult.invalid(rawHt, ex.getErrorCode(), ex.getMessage());
            }
        }

        projectedBatchAdditions.put(batch.getId(), projectedBatch);
        if (section != null) {
            projectedSectionAdditions.put(section.getId(),
                    projectedSectionAdditions.getOrDefault(section.getId(), 0) + 1);
        }
        return ValidationResult.valid(rawHt);
    }

    private void purgeExpiredStagingJobs(Long collegeId) {
        Instant now = Instant.now();
        // 1. Mark unconfirmed PREVIEWED jobs past expires_at as EXPIRED and scrub raw PII payloads
        List<StudentImportJob> newlyExpired = jobRepository.findByCollegeIdAndStatusAndExpiresAtBefore(
                collegeId, ImportJobStatus.PREVIEWED, now);
        if (!newlyExpired.isEmpty()) {
            List<Long> expiredIds = newlyExpired.stream().map(StudentImportJob::getId).toList();
            for (StudentImportJob j : newlyExpired) {
                j.setStatus(ImportJobStatus.EXPIRED);
            }
            jobRepository.saveAll(newlyExpired);
            rowRepository.scrubPayloadsByJobIdIn(expiredIds);
        }

        // 2. Delete old non-EXECUTING staging jobs past retention window (protecting EXECUTING recovery evidence)
        Instant deleteCutoff = now.minus(7, ChronoUnit.DAYS);
        List<StudentImportJob> purgeable = jobRepository.findByCollegeIdAndStatusNotAndExpiresAtBefore(
                collegeId, ImportJobStatus.EXECUTING, deleteCutoff);
        if (!purgeable.isEmpty()) {
            List<Long> jobIds = purgeable.stream().map(StudentImportJob::getId).toList();
            rowRepository.deleteByJobIdIn(jobIds);
            jobRepository.deleteAllInBatch(purgeable);
        }
    }

    private StudentImportJobResponse toJobResponse(StudentImportJob job, List<StudentImportRow> rows) {
        int duplicateRows = 0;
        int skippedRows = 0;
        int pendingRows = 0;
        List<StudentImportRowPreviewResponse> rowDtos = new ArrayList<>();
        for (StudentImportRow r : rows) {
            Map<String, String> fields = deserializeFields(r.getRawPayloadJson());
            boolean dupFile = "DUPLICATE_HALL_TICKET_IN_FILE".equals(r.getErrorCode());
            boolean dupDb = "HALL_TICKET_ALREADY_EXISTS".equals(r.getErrorCode());
            if (dupFile || dupDb) duplicateRows++;
            if (r.getExecutionStatus() == ImportRowExecutionStatus.SKIPPED) skippedRows++;
            if (r.getExecutionStatus() == ImportRowExecutionStatus.PENDING) pendingRows++;

            rowDtos.add(new StudentImportRowPreviewResponse(
                    r.getId(),
                    r.getImportRowNumber(),
                    r.getNormalizedHallTicket(),
                    fields.getOrDefault("fullName", ""),
                    fields.getOrDefault("courseCode", ""),
                    fields.getOrDefault("batchCode", ""),
                    fields.getOrDefault("sectionCode", ""),
                    r.getValidationStatus(),
                    r.getExecutionStatus(),
                    dupFile,
                    dupDb,
                    r.getErrorCode(),
                    r.getErrorMessage(),
                    r.getCreatedStudentId(),
                    r.getCreatedEnrollmentId(),
                    r.getExecutedAt()));
        }
        return new StudentImportJobResponse(
                job.getId(),
                job.getSourceFilename(),
                job.getFileFormat(),
                job.getStatus(),
                job.getTotalRows(),
                job.getValidRows(),
                job.getInvalidRows(),
                duplicateRows,
                job.getSucceededRows(),
                job.getFailedRows(),
                skippedRows,
                pendingRows,
                job.getStartedAt(),
                job.getCompletedAt(),
                job.getExpiresAt(),
                job.getVersion(),
                job.getCreatedAt(),
                rowDtos);
    }

    private String serializeFields(Map<String, String> fields) {
        try {
            return objectMapper.writeValueAsString(fields);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Map<String, String> deserializeFields(String json) {
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private record ValidationResult(
            boolean valid,
            String normalizedHallTicket,
            String errorCode,
            String errorMessage
    ) {
        static ValidationResult valid(String ht) {
            return new ValidationResult(true, ht, null, null);
        }
        static ValidationResult invalid(String ht, String code, String msg) {
            return new ValidationResult(false, ht, code, msg);
        }
    }
}
