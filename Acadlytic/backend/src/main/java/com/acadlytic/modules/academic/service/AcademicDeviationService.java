package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.AuthorizeDeviationRequest;
import com.acadlytic.modules.academic.dto.DeviationAuthorizationResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationCurriculumResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationSubjectResponse;
import com.acadlytic.modules.academic.entity.AcademicDeviationAuthorization;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.DeviationTargetField;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.AcademicDeviationAuthorizationRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AcademicDeviationService {

    private final AcademicDeviationAuthorizationRepository deviationRepository;
    private final CollegeRepository collegeRepository;
    private final CurriculumRepository curriculumRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final SemesterRepository semesterRepository;
    private final AcademicTenantSupport tenantSupport;
    private final AuditEventService auditEventService;
    private final SecurityContextService securityContextService;
    private final ClientIpResolver clientIpResolver;

    public AcademicDeviationService(
            AcademicDeviationAuthorizationRepository deviationRepository,
            CollegeRepository collegeRepository,
            CurriculumRepository curriculumRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            SemesterRepository semesterRepository,
            AcademicTenantSupport tenantSupport,
            AuditEventService auditEventService,
            SecurityContextService securityContextService,
            ClientIpResolver clientIpResolver) {
        this.deviationRepository = deviationRepository;
        this.collegeRepository = collegeRepository;
        this.curriculumRepository = curriculumRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.semesterRepository = semesterRepository;
        this.tenantSupport = tenantSupport;
        this.auditEventService = auditEventService;
        this.securityContextService = securityContextService;
        this.clientIpResolver = clientIpResolver;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public DeviationAuthorizationResponse authorizeDeviation(
            Long collegeId,
            Long curriculumId,
            AuthorizeDeviationRequest req,
            HttpServletRequest httpRequest) {
        collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "College not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, collegeId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found for college.", HttpStatus.NOT_FOUND));
        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException("CURRICULUM_IMMUTABLE", "Deviations can only be authorized for DRAFT curricula.", HttpStatus.CONFLICT);
        }

        if (req.curriculumSubjectId() == null) {
            throw new AppException("VALIDATION_ERROR", "curriculumSubjectId is required for deviation authorization.", HttpStatus.BAD_REQUEST);
        }
        CurriculumSubject cs = curriculumSubjectRepository.findByIdAndCollegeId(req.curriculumSubjectId(), collegeId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum subject assignment not found.", HttpStatus.NOT_FOUND));
        if (!cs.getCurriculumId().equals(curriculumId)) {
            throw new AppException("VALIDATION_ERROR", "Assignment does not belong to the specified curriculum.", HttpStatus.BAD_REQUEST);
        }
        if (cs.getSourceCentralCsId() == null) {
            throw new AppException("VALIDATION_ERROR", "Deviations can only be authorized for official centrally adopted subject assignments.", HttpStatus.BAD_REQUEST);
        }

        String normalizedValue = validateAndNormalizeAuthorizedValue(req.targetField(), req.authorizedValue());
        Long actorId = securityContextService.requireCurrentUserId();

        AcademicDeviationAuthorization auth = new AcademicDeviationAuthorization();
        auth.setCollegeId(collegeId);
        auth.setCurriculumId(curriculumId);
        auth.setCurriculumSubjectId(req.curriculumSubjectId());
        auth.setTargetField(req.targetField());
        auth.setAuthorizedValue(normalizedValue);
        auth.setReason(req.reason().trim());
        auth.setProvenanceRef(req.provenanceRef().trim());
        auth.setAuthorizedByUserId(actorId);
        auth.setAuthorizedAt(Instant.now());
        auth.setStatus(DeviationAuthorizationStatus.ACTIVE);
        AcademicDeviationAuthorization saved = deviationRepository.saveAndFlush(auth);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("authorizationId", saved.getId());
        meta.put("curriculumId", curriculumId);
        meta.put("curriculumSubjectId", req.curriculumSubjectId());
        meta.put("targetField", req.targetField().name());
        meta.put("authorizedValue", normalizedValue);
        meta.put("provenanceRef", saved.getProvenanceRef());
        String ip = httpRequest != null ? clientIpResolver.resolve(httpRequest) : "system";
        auditEventService.record(
                AuditEventType.ACADEMIC_DEVIATION_AUTHORIZED,
                actorId,
                Role.SUPER_ADMIN,
                null,
                collegeId,
                AuditOutcome.SUCCESS,
                ip,
                meta);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SuperAdminDeviationCurriculumResponse> listEligibleDraftCurriculaForCollege(
            Long collegeId, CurriculumStatus status) {
        if (!collegeRepository.existsById(collegeId)) {
            throw new AppException("RESOURCE_NOT_FOUND", "College not found.", HttpStatus.NOT_FOUND);
        }
        if (status != null && status != CurriculumStatus.DRAFT) {
            return List.of();
        }
        return curriculumRepository
                .findByCollegeIdAndStatusAndSourceCentralCurriculumIdIsNotNullOrderBySnapshotCourseCodeAscVersionNumberDesc(
                        collegeId, CurriculumStatus.DRAFT)
                .stream()
                .map(c -> new SuperAdminDeviationCurriculumResponse(
                        c.getId(),
                        c.getCourseId(),
                        c.getSnapshotCourseCode(),
                        c.getSnapshotCourseName(),
                        c.getVersionNumber(),
                        c.getVersionLabel(),
                        c.getStatus(),
                        c.getVersion(),
                        c.getSourceCentralCurriculumId(),
                        c.getSourceSchemeLabel()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SuperAdminDeviationSubjectResponse> listOfficialAssignmentsForCurriculum(
            Long collegeId, Long curriculumId) {
        if (!collegeRepository.existsById(collegeId)) {
            throw new AppException("RESOURCE_NOT_FOUND", "College not found.", HttpStatus.NOT_FOUND);
        }
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(curriculumId, collegeId)
                .orElseThrow(() -> new AppException(
                        "RESOURCE_NOT_FOUND", "Curriculum not found for college.", HttpStatus.NOT_FOUND));
        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "CURRICULUM_IMMUTABLE",
                    "Deviations can only be authorized for DRAFT curricula.",
                    HttpStatus.CONFLICT);
        }

        Map<Long, Semester> semesterMap = new LinkedHashMap<>();
        for (Semester s : semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(curriculumId, collegeId)) {
            semesterMap.put(s.getId(), s);
        }

        return curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(curriculumId, collegeId)
                .stream()
                .filter(cs -> cs.getSourceCentralCsId() != null)
                .map(cs -> {
                    Semester sem = semesterMap.get(cs.getSemesterId());
                    return new SuperAdminDeviationSubjectResponse(
                            cs.getId(),
                            cs.getSemesterId(),
                            sem != null ? sem.getSemesterNumber() : null,
                            sem != null ? sem.getName() : null,
                            cs.getAssignmentCode(),
                            cs.getEffectiveCode(),
                            cs.getOfficialSubjectCode(),
                            cs.getOfficialSubjectName(),
                            cs.getSnapshotSubjectName(),
                            cs.getUnitType(),
                            cs.getRequirementType(),
                            cs.getOfficialCredits(),
                            cs.getCredits(),
                            cs.getOfficialMaxMarks(),
                            cs.getMaxMarks(),
                            cs.getOfficialPassingMarks(),
                            cs.getPassingMarks(),
                            Boolean.TRUE.equals(cs.getIsMandatoryOfficial()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeviationAuthorizationResponse> listForCurriculum(Long collegeId, Long curriculumId) {
        return deviationRepository.findAllByCollegeIdAndCurriculumIdOrderByIdDesc(collegeId, curriculumId)
                .stream()
                .map(AcademicDeviationService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeviationAuthorizationResponse> listActiveForCollegeCurriculum(Long curriculumId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        curriculumRepository.findByIdAndCollegeId(curriculumId, college.getId())
                .orElseThrow(() -> new AppException(
                        "RESOURCE_NOT_FOUND", "Curriculum not found for college.", HttpStatus.NOT_FOUND));
        return deviationRepository
                .findAllByCollegeIdAndCurriculumIdAndStatusOrderByIdDesc(
                        college.getId(), curriculumId, DeviationAuthorizationStatus.ACTIVE)
                .stream()
                .map(AcademicDeviationService::toResponse)
                .toList();
    }

    public boolean tryConsumeAuthorization(
            Long collegeId,
            Long curriculumId,
            Long curriculumSubjectId,
            DeviationTargetField field,
            String requestedValue,
            AcademicTenantSupport tenantSupport,
            HttpServletRequest httpRequest) {
        var opt = deviationRepository
                .findFirstByCollegeIdAndCurriculumIdAndCurriculumSubjectIdAndTargetFieldAndStatus(
                        collegeId, curriculumId, curriculumSubjectId, field, DeviationAuthorizationStatus.ACTIVE);
        if (opt.isEmpty()) {
            return false;
        }
        AcademicDeviationAuthorization auth = opt.get();
        if (!auth.getAuthorizedValue().equals(requestedValue)) {
            return false;
        }
        auth.setStatus(DeviationAuthorizationStatus.CONSUMED);
        auth.setConsumedAt(Instant.now());
        deviationRepository.saveAndFlush(auth);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("authorizationId", auth.getId());
        meta.put("curriculumId", curriculumId);
        meta.put("curriculumSubjectId", curriculumSubjectId);
        meta.put("targetField", field.name());
        meta.put("authorizedValue", requestedValue);
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_DEVIATION_CONSUMED, collegeId, httpRequest, meta);
        return true;
    }

    private static String validateAndNormalizeAuthorizedValue(DeviationTargetField field, String raw) {
        String val = raw.trim();
        return switch (field) {
            case CREDITS, MAX_MARKS, PASSING_MARKS -> {
                try {
                    BigDecimal bd = new BigDecimal(val).setScale(2);
                    if (bd.compareTo(BigDecimal.ZERO) < 0) {
                        throw new AppException("VALIDATION_ERROR", "Authorized numeric deviation must be >= 0.", HttpStatus.BAD_REQUEST);
                    }
                    yield bd.toPlainString();
                } catch (NumberFormatException ex) {
                    throw new AppException("VALIDATION_ERROR", "Invalid numeric deviation value.", HttpStatus.BAD_REQUEST);
                }
            }
        };
    }

    public static DeviationAuthorizationResponse toResponse(AcademicDeviationAuthorization a) {
        return new DeviationAuthorizationResponse(
                a.getId(), a.getCollegeId(), a.getCurriculumId(), a.getCurriculumSubjectId(),
                a.getTargetField(), a.getAuthorizedValue(), a.getReason(), a.getProvenanceRef(),
                a.getAuthorizedByUserId(), a.getAuthorizedAt(), a.getConsumedAt(), a.getStatus());
    }
}
