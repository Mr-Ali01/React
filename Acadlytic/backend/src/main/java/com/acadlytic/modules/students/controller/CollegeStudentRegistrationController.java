package com.acadlytic.modules.students.controller;

import com.acadlytic.modules.students.dto.AllocateSemesterSubjectsRequest;
import com.acadlytic.modules.students.dto.SemesterAllocationPreviewResponse;
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.service.StudentAdmissionAndEnrollmentService;
import com.acadlytic.modules.students.service.StudentSubjectAllocationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/college")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
public class CollegeStudentRegistrationController {

    private final StudentAdmissionAndEnrollmentService admissionAndEnrollmentService;
    private final StudentSubjectAllocationService subjectAllocationService;

    public CollegeStudentRegistrationController(
            StudentAdmissionAndEnrollmentService admissionAndEnrollmentService,
            StudentSubjectAllocationService subjectAllocationService) {
        this.admissionAndEnrollmentService = admissionAndEnrollmentService;
        this.subjectAllocationService = subjectAllocationService;
    }

    @PostMapping("/students/registrations")
    public ResponseEntity<StudentRegistrationResponse> submitRegistration(
            @Valid @RequestBody StudentRegistrationRequest request,
            HttpServletRequest httpRequest) {
        StudentRegistrationResponse response = admissionAndEnrollmentService.submitRegistration(request, httpRequest);
        HttpStatus status = request.draftEnrollmentId() == null ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/batches/{batchId}/semesters/{semesterNumber}/allocation-preview")
    public SemesterAllocationPreviewResponse previewSemesterAllocation(
            @PathVariable Long batchId,
            @PathVariable int semesterNumber) {
        return subjectAllocationService.previewSemesterAllocation(batchId, semesterNumber);
    }

    @GetMapping("/enrollments/{enrollmentId}/semesters")
    public List<StudentSemesterEnrollmentResponse> listEnrollmentSemesters(
            @PathVariable Long enrollmentId) {
        return subjectAllocationService.listEnrollmentSemesters(enrollmentId);
    }

    @PostMapping("/enrollments/{enrollmentId}/semesters/{semesterNumber}/subjects")
    public StudentSemesterEnrollmentResponse allocateSemesterElectives(
            @PathVariable Long enrollmentId,
            @PathVariable int semesterNumber,
            @Valid @RequestBody AllocateSemesterSubjectsRequest request,
            HttpServletRequest httpRequest) {
        return subjectAllocationService.updateSemesterElectives(enrollmentId, semesterNumber, request, httpRequest);
    }
}
