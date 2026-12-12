package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.storage.DocumentStorageCompensationHandler;
import com.acadlytic.modules.colleges.storage.DocumentStorageService;
import com.acadlytic.modules.colleges.storage.DocumentValidator;
import com.acadlytic.modules.colleges.storage.DocumentValidator.ValidatedDocument;
import com.acadlytic.modules.colleges.storage.StoredFileMetadata;
import com.acadlytic.modules.students.dto.StudentDocumentResponse;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentDocument;
import com.acadlytic.modules.students.repository.StudentDocumentRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StudentDocumentService {

    private final AcademicTenantSupport tenantSupport;
    private final StudentRepository studentRepository;
    private final StudentDocumentRepository documentRepository;
    private final DocumentValidator documentValidator;
    private final DocumentStorageService documentStorageService;
    private final DocumentStorageCompensationHandler compensationHandler;
    private final SecurityContextService securityContextService;
    private final StudentProfileMapper profileMapper;

    public StudentDocumentService(
            AcademicTenantSupport tenantSupport,
            StudentRepository studentRepository,
            StudentDocumentRepository documentRepository,
            DocumentValidator documentValidator,
            DocumentStorageService documentStorageService,
            DocumentStorageCompensationHandler compensationHandler,
            SecurityContextService securityContextService,
            StudentProfileMapper profileMapper) {
        this.tenantSupport = tenantSupport;
        this.studentRepository = studentRepository;
        this.documentRepository = documentRepository;
        this.documentValidator = documentValidator;
        this.documentStorageService = documentStorageService;
        this.compensationHandler = compensationHandler;
        this.securityContextService = securityContextService;
        this.profileMapper = profileMapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<StudentDocumentResponse> listDocuments(Long studentId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        studentRepository.findByIdAndCollegeId(studentId, college.getId())
                .orElseThrow(() -> new AppException(
                        "STUDENT_NOT_FOUND",
                        "Student profile not found.",
                        HttpStatus.NOT_FOUND));
        return documentRepository
                .findByCollegeIdAndStudentIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(college.getId(), studentId)
                .stream()
                .map(profileMapper::toDocumentResponse)
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentDocumentResponse uploadDocument(
            Long studentId,
            String documentType,
            MultipartFile file,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        Student student = studentRepository.findByIdAndCollegeIdWithLock(studentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "STUDENT_NOT_FOUND",
                        "Student profile not found.",
                        HttpStatus.NOT_FOUND));

        String normalizedType = tenantSupport.normalizeRequiredCode(documentType);
        if (normalizedType.isEmpty() || normalizedType.length() > 50) {
            throw new AppException(
                    "INVALID_DOCUMENT_TYPE",
                    "Document type is required and must be at most 50 characters.",
                    HttpStatus.BAD_REQUEST);
        }

        if (file == null || file.isEmpty()) {
            throw new AppException(
                    "INVALID_DOCUMENT_FORMAT",
                    "Uploaded document file cannot be empty.",
                    HttpStatus.BAD_REQUEST);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new AppException(
                    "DOCUMENT_READ_ERROR",
                    "Failed to read uploaded document content.",
                    HttpStatus.BAD_REQUEST);
        }

        ValidatedDocument validated = documentValidator.validate(
                bytes, file.getOriginalFilename(), file.getContentType());

        StoredFileMetadata stored = documentStorageService.store(
                validated.content(),
                validated.originalFilename(),
                validated.mimeType(),
                validated.sha256Checksum());
        compensationHandler.registerRollbackCleanup(stored.storageKey());

        StudentDocument doc = new StudentDocument();
        doc.setCollegeId(collegeId);
        doc.setStudentId(student.getId());
        doc.setDocumentType(normalizedType);
        doc.setOriginalFilename(validated.originalFilename());
        doc.setStorageKey(stored.storageKey());
        doc.setMimeType(validated.mimeType());
        doc.setFileSizeBytes(validated.fileSizeBytes());
        doc.setSha256Checksum(validated.sha256Checksum());
        doc.setUploadedByUserId(securityContextService.requireCurrentPrincipal().getUserId());

        StudentDocument saved = documentRepository.saveAndFlush(doc);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", student.getId());
        auditMeta.put("documentId", saved.getId());
        auditMeta.put("documentType", saved.getDocumentType());
        tenantSupport.recordAudit(AuditEventType.STUDENT_DOCUMENT_UPLOADED, collegeId, httpRequest, auditMeta);

        return profileMapper.toDocumentResponse(saved);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DownloadedStudentDocument downloadDocument(Long studentId, Long documentId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        StudentDocument doc = documentRepository
                .findByIdAndStudentIdAndCollegeIdAndDeletedAtIsNull(documentId, studentId, college.getId())
                .orElseThrow(() -> new AppException(
                        "DOCUMENT_NOT_FOUND",
                        "Student document not found.",
                        HttpStatus.NOT_FOUND));

        Resource resource = documentStorageService.loadAsResource(doc.getStorageKey());
        return new DownloadedStudentDocument(doc.getOriginalFilename(), doc.getMimeType(), resource);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteDocument(Long studentId, Long documentId, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentDocument doc = documentRepository
                .findByIdAndStudentIdAndCollegeIdAndDeletedAtIsNull(documentId, studentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "DOCUMENT_NOT_FOUND",
                        "Student document not found.",
                        HttpStatus.NOT_FOUND));

        doc.setDeletedAt(Instant.now());
        documentRepository.saveAndFlush(doc);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", studentId);
        auditMeta.put("documentId", documentId);
        auditMeta.put("documentType", doc.getDocumentType());
        tenantSupport.recordAudit(AuditEventType.STUDENT_DOCUMENT_REMOVED, collegeId, httpRequest, auditMeta);
    }

    public record DownloadedStudentDocument(String originalFilename, String mimeType, Resource resource) {
    }
}
