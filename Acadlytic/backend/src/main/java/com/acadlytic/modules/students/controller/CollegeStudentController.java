package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.students.dto.CorrectHallTicketRequest;
import com.acadlytic.modules.students.dto.StudentDirectoryItemResponse;
import com.acadlytic.modules.students.dto.StudentDirectorySummaryResponse;
import com.acadlytic.modules.students.dto.StudentDocumentResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentProfileResponse;
import com.acadlytic.modules.students.dto.UpdateStudentProfileRequest;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.service.HallTicketService;
import com.acadlytic.modules.students.service.StudentDocumentService;
import com.acadlytic.modules.students.service.StudentProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/college")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Students", description = "College-scoped Student Directory, Profile, Hall Ticket, and Document APIs")
public class CollegeStudentController {

    private final StudentProfileService profileService;
    private final HallTicketService hallTicketService;
    private final StudentDocumentService documentService;

    public CollegeStudentController(
            StudentProfileService profileService,
            HallTicketService hallTicketService,
            StudentDocumentService documentService) {
        this.profileService = profileService;
        this.hallTicketService = hallTicketService;
        this.documentService = documentService;
    }

    @GetMapping("/students/summary")
    @Operation(summary = "Get student directory summary counts for the authenticated college")
    public ApiResponse<StudentDirectorySummaryResponse> getSummary() {
        return ApiResponse.success("Student summary retrieved successfully.", profileService.getSummary());
    }

    @GetMapping("/students")
    @Operation(summary = "List students for the authenticated college")
    public ApiResponse<PageResponse<StudentDirectoryItemResponse>> listStudents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) StudentStatus status,
            @RequestParam(required = false) StudentLifecycleStatus lifecycleStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(
                "Students retrieved successfully.",
                profileService.listStudents(search, courseId, batchId, sectionId, status, lifecycleStatus, page, size));
    }

    @GetMapping("/students/{studentId}")
    @Operation(summary = "Get comprehensive student profile")
    public ApiResponse<StudentProfileResponse> getStudentProfile(@PathVariable Long studentId) {
        return ApiResponse.success("Student profile retrieved successfully.", profileService.getStudentProfile(studentId));
    }

    @PutMapping("/students/{studentId}")
    @Operation(summary = "Update student personal, contact, guardian, and address details")
    public ApiResponse<StudentProfileResponse> updateStudentProfile(
            @PathVariable Long studentId,
            @Valid @RequestBody UpdateStudentProfileRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Student profile updated successfully.",
                profileService.updateStudentProfile(studentId, request, httpRequest));
    }

    @PostMapping("/enrollments/{enrollmentId}/hall-ticket")
    @Operation(summary = "Perform an audited enrollment-specific Hall Ticket Number correction")
    public ApiResponse<StudentEnrollmentSummaryResponse> correctHallTicket(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody CorrectHallTicketRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Hall ticket number corrected successfully.",
                hallTicketService.correctHallTicket(enrollmentId, request, httpRequest));
    }

    @GetMapping("/students/{studentId}/documents")
    @Operation(summary = "List student documents")
    public ApiResponse<List<StudentDocumentResponse>> listDocuments(@PathVariable Long studentId) {
        return ApiResponse.success("Student documents retrieved successfully.", documentService.listDocuments(studentId));
    }

    @PostMapping(value = "/students/{studentId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a student document")
    public ApiResponse<StudentDocumentResponse> uploadDocument(
            @PathVariable Long studentId,
            @RequestParam("documentType") String documentType,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Student document uploaded successfully.",
                documentService.uploadDocument(studentId, documentType, file, httpRequest));
    }

    @GetMapping("/students/{studentId}/documents/{documentId}/download")
    @Operation(summary = "Download a student document")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long studentId,
            @PathVariable Long documentId) {
        var downloaded = documentService.downloadDocument(studentId, documentId);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            mediaType = MediaType.parseMediaType(downloaded.mimeType());
        } catch (Exception ignored) {
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(downloaded.originalFilename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(downloaded.resource());
    }

    @DeleteMapping("/students/{studentId}/documents/{documentId}")
    @Operation(summary = "Remove a student document")
    public ApiResponse<Void> deleteDocument(
            @PathVariable Long studentId,
            @PathVariable Long documentId,
            HttpServletRequest httpRequest) {
        documentService.deleteDocument(studentId, documentId, httpRequest);
        return ApiResponse.success("Student document removed successfully.", null);
    }
}
