package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEvent;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.ImportJobStatus;
import com.acadlytic.modules.students.entity.ImportRowExecutionStatus;
import com.acadlytic.modules.students.entity.ImportRowValidationStatus;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentImportJob;
import com.acadlytic.modules.students.entity.StudentImportRow;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentImportJobRepository;
import com.acadlytic.modules.students.repository.StudentImportRowRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class StudentImportRowExecutor {

    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {};

    private final Set<Long> activeInJvmJobs = ConcurrentHashMap.newKeySet();

    private final StudentImportJobRepository jobRepository;
    private final StudentImportRowRepository rowRepository;
    private final CourseRepository courseRepository;
    private final CourseBatchRepository batchRepository;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentAdmissionAndEnrollmentService admissionService;
    private final AcademicTenantSupport tenantSupport;
    private final AuditEventRepository auditEventRepository;
    private final TransactionTemplate requiresNewTx;
    private final ObjectMapper objectMapper;

    public StudentImportRowExecutor(
            StudentImportJobRepository jobRepository,
            StudentImportRowRepository rowRepository,
            CourseRepository courseRepository,
            CourseBatchRepository batchRepository,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            BatchSectionRepository sectionRepository,
            StudentAdmissionAndEnrollmentService admissionService,
            AcademicTenantSupport tenantSupport,
            AuditEventRepository auditEventRepository,
            PlatformTransactionManager transactionManager,
            ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.rowRepository = rowRepository;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.sectionRepository = sectionRepository;
        this.admissionService = admissionService;
        this.tenantSupport = tenantSupport;
        this.auditEventRepository = auditEventRepository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.requiresNewTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.objectMapper = objectMapper;
    }

    public boolean tryAcquireJvmOwnership(Long jobId) {
        return activeInJvmJobs.add(jobId);
    }

    public void releaseJvmOwnership(Long jobId) {
        activeInJvmJobs.remove(jobId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public RegistrationMode claimJobForExecution(
            Long collegeId,
            Long jobId,
            RegistrationMode requestedMode,
            Long expectedVersion,
            boolean isResume,
            HttpServletRequest httpRequest) {
        StudentImportJob job = jobRepository.findByIdAndCollegeIdWithLock(jobId, collegeId)
                .orElseThrow(() -> new AppException("IMPORT_JOB_NOT_FOUND", "Import job not found.", HttpStatus.NOT_FOUND));

        if (expectedVersion != null) {
            tenantSupport.verifyExpectedVersion(
                    job.getVersion(),
                    expectedVersion,
                    "STALE_IMPORT_JOB_VERSION",
                    "Import job was modified concurrently. Refresh and retry.");
        }

        if (Instant.now().isAfter(job.getExpiresAt()) && job.getStatus() == ImportJobStatus.PREVIEWED) {
            job.setStatus(ImportJobStatus.EXPIRED);
            jobRepository.saveAndFlush(job);
            rowRepository.scrubPayloadsByJobIdIn(List.of(job.getId()));
            return null;
        }

        RegistrationMode effectiveMode = requestedMode;
        if (isResume) {
            if (job.getStatus() != ImportJobStatus.EXECUTING) {
                throw new AppException("IMPORT_JOB_NOT_RESUMABLE",
                        "Only interrupted EXECUTING import jobs can be resumed.", HttpStatus.CONFLICT);
            }
            RegistrationMode confirmedMode = resolveConfirmedMode(collegeId, jobId);
            if (confirmedMode != null) {
                if (requestedMode != confirmedMode) {
                    throw new AppException("IMPORT_RESUME_MODE_MISMATCH",
                            "Resume must preserve the originally confirmed admission mode (" + confirmedMode + ").",
                            HttpStatus.CONFLICT);
                }
                effectiveMode = confirmedMode;
            }
        } else {
            if (job.getStatus() != ImportJobStatus.PREVIEWED) {
                throw new AppException("IMPORT_JOB_ALREADY_STARTED",
                        "Import job has already been started or finalized (status: " + job.getStatus() + ").",
                        HttpStatus.CONFLICT);
            }
            job.setStatus(ImportJobStatus.EXECUTING);
            job.setStartedAt(Instant.now());
            job = jobRepository.saveAndFlush(job);
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("jobId", job.getId());
        meta.put("mode", effectiveMode.name());
        meta.put("totalRows", job.getTotalRows());
        meta.put("validRows", job.getValidRows());
        tenantSupport.recordAudit(
                isResume ? AuditEventType.STUDENT_IMPORT_RESUMED : AuditEventType.STUDENT_IMPORT_CONFIRMED,
                collegeId,
                httpRequest,
                meta);
        return effectiveMode;
    }

    public boolean executeSingleRow(
            Long collegeId,
            Long jobId,
            Long rowId,
            RegistrationMode mode,
            HttpServletRequest httpRequest) {
        return executeSingleRow(collegeId, jobId, rowId, mode, httpRequest, null);
    }

    public boolean executeSingleRow(
            Long collegeId,
            Long jobId,
            Long rowId,
            RegistrationMode mode,
            HttpServletRequest httpRequest,
            Runnable afterAdmissionBeforeStatusHook) {
        Boolean processed = requiresNewTx.execute(txStatus -> {
            // Preserve College-first serialization before acquiring the durable row fence.
            College college = tenantSupport.requireLockedEligibleCollege();
            if (!college.getId().equals(collegeId)) {
                throw new AppException("IMPORT_ROW_NOT_FOUND", "Import row not found.", HttpStatus.NOT_FOUND);
            }
            StudentImportRow row = rowRepository.findByIdAndJobIdAndCollegeIdWithLock(rowId, jobId, collegeId)
                    .orElseThrow(() -> new AppException("IMPORT_ROW_NOT_FOUND", "Import row not found.", HttpStatus.NOT_FOUND));

            if (row.getValidationStatus() != ImportRowValidationStatus.VALID
                    || row.getExecutionStatus() != ImportRowExecutionStatus.PENDING) {
                return false;
            }

            Map<String, String> fields = parsePayload(row.getRawPayloadJson());
            StudentRegistrationRequest regRequest = buildRegistrationRequest(collegeId, fields, mode);
            StudentRegistrationResponse response = admissionService.submitImportedRegistration(regRequest, httpRequest);

            if (afterAdmissionBeforeStatusHook != null) {
                afterAdmissionBeforeStatusHook.run();
            }

            row.setExecutionStatus(ImportRowExecutionStatus.SUCCEEDED);
            row.setCreatedStudentId(response.student().id());
            row.setCreatedEnrollmentId(response.enrollment().id());
            row.setErrorCode(null);
            row.setErrorMessage(null);
            row.setExecutedAt(Instant.now());
            rowRepository.saveAndFlush(row);
            return true;
        });
        return Boolean.TRUE.equals(processed);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public boolean markRowFailedIfPending(
            Long collegeId,
            Long jobId,
            Long rowId,
            String errorCode,
            String errorMessage) {
        StudentImportRow row = rowRepository.findByIdAndJobIdAndCollegeIdWithLock(rowId, jobId, collegeId)
                .orElse(null);
        if (row == null || row.getExecutionStatus() != ImportRowExecutionStatus.PENDING) {
            return false;
        }
        int updated = rowRepository.markFailedIfPending(
                rowId,
                jobId,
                collegeId,
                truncate(errorCode, 64),
                truncate(errorMessage, 500),
                Instant.now());
        return updated == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void finalizeJob(Long collegeId, Long jobId, HttpServletRequest httpRequest) {
        StudentImportJob job = jobRepository.findByIdAndCollegeIdWithLock(jobId, collegeId)
                .orElseThrow(() -> new AppException("IMPORT_JOB_NOT_FOUND", "Import job not found.", HttpStatus.NOT_FOUND));

        int succeeded = (int) rowRepository.countByJobIdAndCollegeIdAndExecutionStatus(
                jobId, collegeId, ImportRowExecutionStatus.SUCCEEDED);
        int failed = (int) rowRepository.countByJobIdAndCollegeIdAndExecutionStatus(
                jobId, collegeId, ImportRowExecutionStatus.FAILED);
        int pendingValid = rowRepository
                .findByJobIdAndCollegeIdAndValidationStatusAndExecutionStatusOrderByImportRowNumberAsc(
                        jobId, collegeId, ImportRowValidationStatus.VALID, ImportRowExecutionStatus.PENDING)
                .size();

        boolean wasExecuting = job.getStatus() == ImportJobStatus.EXECUTING;
        job.setSucceededRows(succeeded);
        job.setFailedRows(failed);
        if (pendingValid == 0 && wasExecuting) {
            job.setCompletedAt(Instant.now());
            if (failed == 0 && job.getInvalidRows() == 0) {
                job.setStatus(ImportJobStatus.COMPLETED);
            } else if (succeeded > 0 || job.getInvalidRows() > 0) {
                job.setStatus(ImportJobStatus.COMPLETED_WITH_ERRORS);
            } else {
                job.setStatus(ImportJobStatus.FAILED);
            }
        }
        jobRepository.saveAndFlush(job);

        if (pendingValid == 0 && wasExecuting) {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("jobId", job.getId());
            meta.put("status", job.getStatus().name());
            meta.put("succeededRows", succeeded);
            meta.put("failedRows", failed);
            tenantSupport.recordAudit(AuditEventType.STUDENT_IMPORT_COMPLETED, collegeId, httpRequest, meta);
        }
    }

    private RegistrationMode resolveConfirmedMode(Long collegeId, Long jobId) {
        List<AuditEvent> events = auditEventRepository.findByCollegeIdAndEventTypeOrderByCreatedAtDescIdDesc(
                collegeId, AuditEventType.STUDENT_IMPORT_CONFIRMED);
        for (AuditEvent event : events) {
            if (event.getMetadataJson() == null) continue;
            try {
                Map<String, Object> meta = objectMapper.readValue(event.getMetadataJson(),
                        new TypeReference<Map<String, Object>>() {});
                Object evJobId = meta.get("jobId");
                if (evJobId != null && Long.parseLong(String.valueOf(evJobId)) == jobId) {
                    Object modeObj = meta.get("mode");
                    if (modeObj != null) {
                        return RegistrationMode.valueOf(String.valueOf(modeObj));
                    }
                }
            } catch (Exception ignored) {
                // ignore malformed legacy audit row
            }
        }
        return null;
    }

    private StudentRegistrationRequest buildRegistrationRequest(
            Long collegeId,
            Map<String, String> fields,
            RegistrationMode mode) {
        String courseCode = trimToNull(fields.get("courseCode"));
        String batchCode = trimToNull(fields.get("batchCode"));
        if (courseCode == null || batchCode == null) {
            throw new AppException("COURSE_OR_BATCH_MISSING",
                    "Course Code or Batch Code is missing from this staged import row. Upload the source file again and create a fresh preview before importing.",
                    HttpStatus.BAD_REQUEST);
        }

        Course course = courseRepository.findByCollegeIdAndCodeIgnoreCase(collegeId, courseCode)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND",
                        "Course '" + courseCode + "' not found.", HttpStatus.BAD_REQUEST));

        CourseBatch batch = batchRepository.findByCollegeIdAndCodeIgnoreCase(collegeId, batchCode)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND",
                        "Batch '" + batchCode + "' not found.", HttpStatus.BAD_REQUEST));

        if (!batch.getCourseId().equals(course.getId())) {
            throw new AppException("BATCH_COURSE_MISMATCH",
                    "Batch '" + batchCode + "' does not belong to course '" + courseCode + "'.", HttpStatus.BAD_REQUEST);
        }

        Long sectionId = null;
        String sectionCode = trimToNull(fields.get("sectionCode"));
        if (sectionCode != null) {
            BatchSection section = sectionRepository.findByBatchIdAndCollegeIdOrderByCodeAsc(batch.getId(), collegeId)
                    .stream()
                    .filter(s -> s.getCode().equalsIgnoreCase(sectionCode))
                    .findFirst()
                    .orElseThrow(() -> new AppException("SECTION_NOT_FOUND",
                            "Section '" + sectionCode + "' not found in batch '" + batchCode + "'.",
                            HttpStatus.BAD_REQUEST));
            sectionId = section.getId();
        }

        Integer rollNumber = parsePositiveInt(fields.get("sectionRollNumber"), "sectionRollNumber");
        Integer startingSem = parsePositiveInt(fields.get("startingSemesterNumber"), "startingSemesterNumber");
        int semNumber = startingSem != null ? startingSem : 1;

        List<Long> electiveIds = null;
        String electiveRaw = trimToNull(fields.get("electiveSubjectCodes"));
        if (mode == RegistrationMode.REGISTER_AND_ENROLL && electiveRaw != null) {
            electiveIds = resolveElectiveSubjectIds(collegeId, batch.getCurriculumId(), semNumber, electiveRaw);
        }

        return new StudentRegistrationRequest(
                mode,
                null,
                null,
                null,
                null,
                fields.getOrDefault("fullName", "").trim(),
                parseIsoDate(fields.get("dateOfBirth"), "dateOfBirth"),
                parseGender(fields.get("gender")),
                trimToNull(fields.get("email")),
                trimToNull(fields.get("phone")),
                trimToNull(fields.get("guardianName")),
                trimToNull(fields.get("guardianPhone")),
                trimToNull(fields.get("addressLine")),
                trimToNull(fields.get("universityRegistrationNumber")),
                course.getId(),
                batch.getId(),
                sectionId,
                fields.get("hallTicketNumber"),
                rollNumber,
                parseIsoDate(fields.get("admissionDate"), "admissionDate"),
                semNumber,
                electiveIds);
    }

    private List<Long> resolveElectiveSubjectIds(
            Long collegeId,
            Long curriculumId,
            int semesterNumber,
            String electiveRaw) {
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(curriculumId, collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND", "Pinned curriculum not found.", HttpStatus.NOT_FOUND));
        Semester semester = semesterRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(curriculum.getId(), collegeId)
                .stream()
                .filter(s -> s.getSemesterNumber() == semesterNumber)
                .findFirst()
                .orElseThrow(() -> new AppException("INVALID_SEMESTER_NUMBER",
                        "Semester " + semesterNumber + " not found in curriculum.", HttpStatus.BAD_REQUEST));
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(semester.getId(), collegeId);

        List<Long> ids = new ArrayList<>();
        for (String token : electiveRaw.split("[,;]")) {
            String code = token.trim();
            if (code.isEmpty()) continue;
            CurriculumSubject match = subjects.stream()
                    .filter(s -> s.getElectiveGroupId() != null && s.getEffectiveCode().equalsIgnoreCase(code))
                    .findFirst()
                    .orElseThrow(() -> new AppException("ELECTIVE_SUBJECT_NOT_FOUND",
                            "Elective subject '" + code + "' not found in Semester " + semesterNumber + ".",
                            HttpStatus.BAD_REQUEST));
            ids.add(match.getId());
        }
        return ids;
    }

    boolean hasExplicitRoll(StudentImportRow row) {
        try {
            return trimToNull(parsePayload(row.getRawPayloadJson()).get("sectionRollNumber")) != null;
        } catch (AppException ex) {
            // The guarded execution path reports malformed staged payloads per row.
            return false;
        }
    }

    private Map<String, String> parsePayload(String json) {
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (Exception ex) {
            throw new AppException("IMPORT_ROW_PAYLOAD_INVALID",
                    "Stored import row payload is corrupted.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private static LocalDate parseIsoDate(String raw, String field) {
        String s = trimToNull(raw);
        if (s == null) return null;
        return StudentImportSpreadsheetHelper.parseImportDate(s, field);
    }

    private static StudentGender parseGender(String raw) {
        String s = trimToNull(raw);
        if (s == null) return null;
        try {
            return StudentGender.valueOf(s.toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (Exception ex) {
            throw new AppException("INVALID_GENDER",
                    "Invalid gender '" + s + "'. Expected MALE, FEMALE, OTHER, or PREFER_NOT_TO_SAY.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static Integer parsePositiveInt(String raw, String field) {
        String s = trimToNull(raw);
        if (s == null) return null;
        try {
            int val = Integer.parseInt(s);
            if (val < 1) {
                throw new IllegalArgumentException();
            }
            return val;
        } catch (Exception ex) {
            throw new AppException("INVALID_NUMBER",
                    field + " must be a positive integer.", HttpStatus.BAD_REQUEST);
        }
    }

    private static String trimToNull(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        return t.isEmpty() ? null : t;
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
