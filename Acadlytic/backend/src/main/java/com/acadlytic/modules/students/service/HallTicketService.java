package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.CorrectHallTicketRequest;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class HallTicketService {

    private final AcademicTenantSupport tenantSupport;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentLifecycleEventRepository lifecycleEventRepository;
    private final SecurityContextService securityContextService;
    private final StudentProfileMapper profileMapper;

    public HallTicketService(
            AcademicTenantSupport tenantSupport,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentLifecycleEventRepository lifecycleEventRepository,
            SecurityContextService securityContextService,
            StudentProfileMapper profileMapper) {
        this.tenantSupport = tenantSupport;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.securityContextService = securityContextService;
        this.profileMapper = profileMapper;
    }

    /**
     * Trims leading/trailing whitespace and normalizes blank values to null.
     * Preserves original casing and leading zeros (IG-06-10).
     */
    public String normalizeHallTicket(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public String validateUniqueForFinalRegistration(Long collegeId, String rawHallTicket, Long excludeEnrollmentId) {
        String normalized = normalizeHallTicket(rawHallTicket);
        if (normalized == null) {
            throw new AppException(
                    "HALL_TICKET_REQUIRED",
                    "Hall Ticket Number is required for final student registration.",
                    HttpStatus.BAD_REQUEST);
        }
        boolean exists = excludeEnrollmentId == null
                ? enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(collegeId, normalized)
                : enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCaseAndIdNot(
                        collegeId, normalized, excludeEnrollmentId);
        if (exists) {
            throw new AppException(
                    "HALL_TICKET_ALREADY_EXISTS",
                    "Hall Ticket Number '" + normalized + "' is already assigned within this college.",
                    HttpStatus.CONFLICT);
        }
        return normalized;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentEnrollmentSummaryResponse correctHallTicket(
            Long enrollmentId,
            CorrectHallTicketRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentEnrollment existing = enrollmentRepository.findByIdAndCollegeId(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.",
                        HttpStatus.NOT_FOUND));

        Student student = studentRepository.findByIdAndCollegeIdWithLock(existing.getStudentId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "STUDENT_NOT_FOUND",
                        "Student profile not found.",
                        HttpStatus.NOT_FOUND));

        StudentEnrollment enrollment = enrollmentRepository.findByIdAndCollegeIdWithLock(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                enrollment.getVersion(),
                request.expectedVersion(),
                "STALE_STUDENT_VERSION",
                "Enrollment record was modified by another request. Please refresh and try again."
        );

        String normalizedNew = validateUniqueForFinalRegistration(collegeId, request.hallTicketNumber(), enrollment.getId());
        String reason = tenantSupport.normalizeRequiredText(request.reason());
        if (reason.isEmpty()) {
            throw new AppException(
                    "CORRECTION_REASON_REQUIRED",
                    "A reason is required for Hall Ticket Number corrections.",
                    HttpStatus.BAD_REQUEST);
        }

        String previous = enrollment.getHallTicketNumber();
        if (normalizedNew.equals(previous)) {
            throw new AppException(
                    "HALL_TICKET_UNCHANGED",
                    "New Hall Ticket Number matches the current value.",
                    HttpStatus.BAD_REQUEST);
        }

        enrollment.setHallTicketNumber(normalizedNew);
        StudentEnrollment saved = enrollmentRepository.saveAndFlush(enrollment);

        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();
        StudentLifecycleEvent event = new StudentLifecycleEvent();
        event.setCollegeId(collegeId);
        event.setStudentId(student.getId());
        event.setEnrollmentId(saved.getId());
        event.setEventType("HALL_TICKET_CORRECTED");
        event.setFromValue(previous);
        event.setToValue(normalizedNew);
        event.setReason(reason);
        event.setActorUserId(actorUserId);
        lifecycleEventRepository.saveAndFlush(event);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", student.getId());
        auditMeta.put("enrollmentId", saved.getId());
        auditMeta.put("reason", reason);
        tenantSupport.recordAudit(AuditEventType.STUDENT_HALL_TICKET_CORRECTED, collegeId, httpRequest, auditMeta);

        return profileMapper.toEnrollmentSummary(saved);
    }
}
