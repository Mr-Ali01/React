package com.acadlytic.common.exception;

import com.acadlytic.common.response.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Void>> handleAppException(AppException ex) {
        log.warn("Application exception [{}]: {}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity
                .status(ex.getStatus())
                .body(ApiResponse.errorWithCode(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleRateLimitExceeded(RateLimitExceededException ex) {
        log.warn("Rate limit exceeded: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header(org.springframework.http.HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(ApiResponse.errorWithCode(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        log.warn("Max upload size exceeded: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.errorWithCode("DOCUMENT_SIZE_EXCEEDED", "File size exceeds maximum allowed limit of 10 MB."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.errorWithCode("VALIDATION_ERROR", "Validation failed", fieldErrors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMalformedJson(HttpMessageNotReadableException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.errorWithCode("MALFORMED_REQUEST", "Malformed request payload."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String rootMessage = ex.getMostSpecificCause() != null && ex.getMostSpecificCause().getMessage() != null
                ? ex.getMostSpecificCause().getMessage().toLowerCase(Locale.ROOT)
                : "";

        if (rootMessage.contains("uk_users_single_active_college_admin")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS",
                            "This college already has an active College Administrator."));
        }
        if (rootMessage.contains("uq_users_active_email")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "EMAIL_ALREADY_EXISTS",
                            "An active account with this email address already exists."));
        }
        if (rootMessage.contains("uq_colleges_active_college_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "COLLEGE_CODE_ALREADY_EXISTS",
                            "An active college with this college code already exists."));
        }
        if (rootMessage.contains("uq_courses_college_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "COURSE_CODE_ALREADY_EXISTS",
                            "A course with this code already exists in your college."));
        }
        if (rootMessage.contains("uq_subjects_college_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "SUBJECT_CODE_ALREADY_EXISTS",
                            "A subject with this code already exists in your college."));
        }
        if (rootMessage.contains("uq_curricula_course_version")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "CURRICULUM_VERSION_CONFLICT",
                            "Curriculum version conflict. Please retry."));
        }
        if (rootMessage.contains("uq_semesters_curriculum_number")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "SEMESTER_NUMBER_ALREADY_EXISTS",
                            "A semester with this number already exists in the curriculum."));
        }
        if (rootMessage.contains("uq_eg_semester_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "ELECTIVE_GROUP_CODE_ALREADY_EXISTS",
                            "An elective group with this code already exists in the semester."));
        }
        if (rootMessage.contains("uq_cs_semester_subject")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER",
                            "This catalog subject is already assigned to the semester."));
        }
        if (rootMessage.contains("uq_cs_semester_effective_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                            "Effective subject code conflicts with another assignment in this semester."));
        }
        if (rootMessage.contains("uq_universities_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "UNIVERSITY_CODE_ALREADY_EXISTS",
                            "A university with this code already exists."));
        }
        if (rootMessage.contains("uq_cc_university_code")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "CENTRAL_COURSE_CODE_ALREADY_EXISTS",
                            "A central course with this code already exists in the university."));
        }
        if (rootMessage.contains("uq_csubj_univ_code_ctx")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "CENTRAL_SUBJECT_CODE_ALREADY_EXISTS",
                            "A central subject with this official code and context already exists in the university."));
        }
        if (rootMessage.contains("uq_courses_college_central_course")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "COURSE_ALREADY_ADOPTED",
                            "This central university course has already been adopted by your college."));
        }
        if (rootMessage.contains("uq_curricula_direct_template_adoption")) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.errorWithCode(
                            "TEMPLATE_ALREADY_ADOPTED",
                            "This central curriculum template has already been adopted for this course."));
        }

        log.warn("Data integrity violation encountered");
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.errorWithCode("DATA_CONFLICT", "The request conflicts with existing data."));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handlePessimisticLockFailure(PessimisticLockingFailureException ex) {
        log.warn("Pessimistic locking conflict encountered: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.errorWithCode(
                        "LOCK_CONFLICT",
                        "The resource is currently being modified by another request. Please retry."));
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLockFailure(org.springframework.orm.ObjectOptimisticLockingFailureException ex) {
        log.warn("Optimistic locking failure encountered: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.errorWithCode(
                        "STALE_COLLEGE_VERSION",
                        "The college record has been modified by another administrator. Please refresh and retry."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.errorWithCode("ACCESS_DENIED", "Access denied. Insufficient permissions."));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(AuthenticationException ex) {
        log.warn("Authentication failed: {}", ex.getClass().getSimpleName());
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.errorWithCode("AUTH_UNAUTHENTICATED", "Authentication required or invalid credentials."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex) {
        log.error("Unhandled internal server error: {}", ex.getClass().getSimpleName(), ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.errorWithCode("INTERNAL_ERROR", "An internal error occurred. Please contact support."));
    }
}
