package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.AssociateUniversityCourseRequest;
import com.acadlytic.modules.academic.dto.CentralCourseResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumReadinessResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.CentralElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.CentralSemesterDetailResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectResponse;
import com.acadlytic.modules.academic.dto.CloneCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateUniversityCourseAssociationRequest;
import com.acadlytic.modules.academic.dto.UniversityCentralCourseResponse;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralCourse;
import com.acadlytic.modules.academic.entity.CentralCurriculum;
import com.acadlytic.modules.academic.entity.CentralCurriculumSubject;
import com.acadlytic.modules.academic.entity.CentralElectiveGroup;
import com.acadlytic.modules.academic.entity.CentralSemester;
import com.acadlytic.modules.academic.entity.CentralSubject;
import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.University;
import com.acadlytic.modules.academic.entity.UniversityCentralCourse;
import com.acadlytic.modules.academic.repository.CentralCourseRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.CentralElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.CentralSemesterRepository;
import com.acadlytic.modules.academic.repository.CentralSubjectRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.UniversityCentralCourseRepository;
import com.acadlytic.modules.academic.repository.UniversityRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CentralAcademicCatalogService {

    private final UniversityRepository universityRepository;
    private final CentralCourseRepository centralCourseRepository;
    private final CentralSubjectRepository centralSubjectRepository;
    private final CentralCurriculumRepository centralCurriculumRepository;
    private final CentralSemesterRepository centralSemesterRepository;
    private final CentralElectiveGroupRepository centralElectiveGroupRepository;
    private final CentralCurriculumSubjectRepository centralCurriculumSubjectRepository;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final UniversityCentralCourseRepository universityCentralCourseRepository;
    private final ElectiveFeasibilityValidator feasibilityValidator;
    private final AuditEventService auditEventService;
    private final SecurityContextService securityContextService;
    private final ClientIpResolver clientIpResolver;

    public CentralAcademicCatalogService(
            UniversityRepository universityRepository,
            CentralCourseRepository centralCourseRepository,
            CentralSubjectRepository centralSubjectRepository,
            CentralCurriculumRepository centralCurriculumRepository,
            CentralSemesterRepository centralSemesterRepository,
            CentralElectiveGroupRepository centralElectiveGroupRepository,
            CentralCurriculumSubjectRepository centralCurriculumSubjectRepository,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            UniversityCentralCourseRepository universityCentralCourseRepository,
            ElectiveFeasibilityValidator feasibilityValidator,
            AuditEventService auditEventService,
            SecurityContextService securityContextService,
            ClientIpResolver clientIpResolver) {
        this.universityRepository = universityRepository;
        this.centralCourseRepository = centralCourseRepository;
        this.centralSubjectRepository = centralSubjectRepository;
        this.centralCurriculumRepository = centralCurriculumRepository;
        this.centralSemesterRepository = centralSemesterRepository;
        this.centralElectiveGroupRepository = centralElectiveGroupRepository;
        this.centralCurriculumSubjectRepository = centralCurriculumSubjectRepository;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.universityCentralCourseRepository = universityCentralCourseRepository;
        this.feasibilityValidator = feasibilityValidator;
        this.auditEventService = auditEventService;
        this.securityContextService = securityContextService;
        this.clientIpResolver = clientIpResolver;
    }

    @Transactional(readOnly = true)
    public PageResponse<CentralCourseResponse> listCentralCourses(
            Long universityId, AcademicRecordStatus status, CourseDegreeType degreeType,
            String courseFamily, String search, int page, int size) {
        String cleanFamily = (courseFamily != null && !courseFamily.isBlank()) ? courseFamily.trim() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        var res = centralCourseRepository.search(
                universityId, status, degreeType, cleanFamily, null, cleanSearch,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("name").ascending()));
        List<Long> courseIds = res.getContent().stream().map(CentralCourse::getId).toList();
        Map<Long, String> mappedUniversities = resolveMappedUniversities(courseIds);
        return PageResponse.from(res.map(c -> toCourseResponse(c, isCourseCurriculumReady(c.getId()), mappedUniversities.get(c.getId()))));
    }

    @Transactional(readOnly = true)
    public CentralCourseResponse getCentralCourse(Long id) {
        CentralCourse cc = centralCourseRepository.findById(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        Map<Long, String> mappedUniversities = resolveMappedUniversities(List.of(cc.getId()));
        return toCourseResponse(cc, isCourseCurriculumReady(cc.getId()), mappedUniversities.get(cc.getId()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCourseResponse createCentralCourse(CreateCentralCourseRequest req, HttpServletRequest httpRequest) {
        University univ = null;
        if (req.universityId() != null) {
            univ = universityRepository.findByIdWithLock(req.universityId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
            if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("UNIVERSITY_INACTIVE", "Cannot associate course under an inactive university.", HttpStatus.CONFLICT);
            }
        }
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (centralCourseRepository.existsByCode(code)) {
            throw new AppException("CENTRAL_COURSE_CODE_ALREADY_EXISTS", "A central course with this code already exists in the global catalog.", HttpStatus.CONFLICT);
        }
        CentralCourse cc = new CentralCourse();
        cc.setUniversityId(null);
        cc.setCode(code);
        cc.setName(req.name().trim());
        cc.setDegreeType(req.degreeType());
        cc.setCourseFamily(req.courseFamily().trim().toUpperCase(Locale.ROOT));
        cc.setVariantName(req.variantName() != null && !req.variantName().isBlank() ? req.variantName().trim() : null);
        cc.setOfferingScope(req.offeringScope());
        cc.setDurationSemesters(req.durationSemesters());
        cc.setStatus(AcademicRecordStatus.ACTIVE);
        CentralCourse saved = centralCourseRepository.saveAndFlush(cc);

        if (univ != null) {
            UniversityCentralCourse assoc = new UniversityCentralCourse();
            assoc.setUniversityId(univ.getId());
            assoc.setCentralCourseId(saved.getId());
            assoc.setSourceCourseCode(saved.getCode());
            assoc.setStatus(AcademicRecordStatus.ACTIVE);
            universityCentralCourseRepository.saveAndFlush(assoc);
        }

        Map<String, Object> auditMeta = new HashMap<>();
        auditMeta.put("centralCourseId", saved.getId());
        auditMeta.put("code", saved.getCode());
        if (univ != null) auditMeta.put("universityId", univ.getId());
        audit(AuditEventType.CENTRAL_COURSE_CREATED, httpRequest, auditMeta);
        return toCourseResponse(saved, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCourseResponse updateCentralCourse(Long id, UpdateCentralCourseRequest req, HttpServletRequest httpRequest) {
        CentralCourse cc = centralCourseRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (!cc.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_CENTRAL_COURSE_VERSION", "Central course has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        if (centralCurriculumRepository.existsByCentralCourseId(id) && !cc.getDurationSemesters().equals(req.durationSemesters())) {
            throw new AppException("CENTRAL_COURSE_IN_USE", "Cannot change duration after curriculum templates exist.", HttpStatus.CONFLICT);
        }
        cc.setName(req.name().trim());
        cc.setVariantName(req.variantName() != null && !req.variantName().isBlank() ? req.variantName().trim() : null);
        cc.setOfferingScope(req.offeringScope());
        cc.setDurationSemesters(req.durationSemesters());
        CentralCourse saved = centralCourseRepository.saveAndFlush(cc);

        audit(AuditEventType.CENTRAL_COURSE_UPDATED, httpRequest, Map.of("centralCourseId", saved.getId(), "version", saved.getVersion()));
        return toCourseResponse(saved, isCourseCurriculumReady(saved.getId()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCourseResponse updateCentralCourseStatus(Long id, UpdateAcademicStatusRequest req, HttpServletRequest httpRequest) {
        CentralCourse preCheck = centralCourseRepository.findById(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (preCheck.getUniversityId() != null) {
            universityRepository.findByIdWithLock(preCheck.getUniversityId());
        }
        CentralCourse cc = centralCourseRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (!cc.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_CENTRAL_COURSE_VERSION", "Central course has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        cc.setStatus(req.status());
        CentralCourse saved = centralCourseRepository.saveAndFlush(cc);
        audit(AuditEventType.CENTRAL_COURSE_STATUS_CHANGED, httpRequest, Map.of("centralCourseId", saved.getId(), "status", saved.getStatus().name()));
        return toCourseResponse(saved, isCourseCurriculumReady(saved.getId()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deleteCentralCourse(Long id, Long expectedVersion, HttpServletRequest httpRequest) {
        CentralCourse cc = centralCourseRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (!cc.getVersion().equals(expectedVersion)) {
            throw new AppException("STALE_CENTRAL_COURSE_VERSION", "Central course has been modified.", HttpStatus.CONFLICT);
        }
        if (centralCurriculumRepository.existsByCentralCourseId(id) || courseRepository.existsByCentralCourseId(id)) {
            throw new AppException("CENTRAL_COURSE_IN_USE", "Central course cannot be deleted because templates or college adoptions exist.", HttpStatus.CONFLICT);
        }
        universityCentralCourseRepository.deleteAll(
                universityCentralCourseRepository.findAllByCentralCourseIdOrderByIdAsc(id));
        centralCourseRepository.delete(cc);
        audit(AuditEventType.CENTRAL_COURSE_DELETED, httpRequest, Map.of("centralCourseId", id, "code", cc.getCode()));
    }

    @Transactional(readOnly = true)
    public List<UniversityCentralCourseResponse> listUniversityCourses(Long universityId) {
        if (!universityRepository.existsById(universityId)) {
            throw new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND);
        }
        List<UniversityCentralCourse> links = universityCentralCourseRepository.findAllByUniversityIdOrderByIdAsc(universityId);
        if (links.isEmpty()) return List.of();
        Map<Long, CentralCourse> courseMap = centralCourseRepository
                .findAllById(links.stream().map(UniversityCentralCourse::getCentralCourseId).toList())
                .stream().collect(Collectors.toMap(CentralCourse::getId, c -> c));
        return links.stream().map(l -> toAssociationResponse(l, courseMap.get(l.getCentralCourseId()))).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public UniversityCentralCourseResponse associateUniversityCourse(
            Long universityId, AssociateUniversityCourseRequest req, HttpServletRequest httpRequest) {
        University univ = universityRepository.findByIdWithLock(universityId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        CentralCourse cc = centralCourseRepository.findByIdWithLock(req.centralCourseId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (universityCentralCourseRepository.existsByUniversityIdAndCentralCourseId(univ.getId(), cc.getId())) {
            throw new AppException("UNIVERSITY_COURSE_ALREADY_ASSOCIATED", "This global course is already associated with the university.", HttpStatus.CONFLICT);
        }
        String srcCode = (req.sourceCourseCode() != null && !req.sourceCourseCode().isBlank())
                ? req.sourceCourseCode().trim().toUpperCase(Locale.ROOT)
                : null;
        if (srcCode != null && universityCentralCourseRepository.existsByUniversityIdAndSourceCourseCodeAndCentralCourseIdNot(univ.getId(), srcCode, cc.getId())) {
            throw new AppException("SOURCE_COURSE_CODE_CONFLICT", "Source course code already mapped in this university.", HttpStatus.CONFLICT);
        }
        validateDefaultCurriculumReference(univ.getId(), cc.getId(), req.defaultCentralCurriculumId());

        UniversityCentralCourse ucc = new UniversityCentralCourse();
        ucc.setUniversityId(univ.getId());
        ucc.setCentralCourseId(cc.getId());
        ucc.setSourceCourseCode(srcCode);
        ucc.setStatus(AcademicRecordStatus.ACTIVE);
        ucc.setDefaultCentralCurriculumId(req.defaultCentralCurriculumId());
        UniversityCentralCourse saved = universityCentralCourseRepository.saveAndFlush(ucc);

        audit(AuditEventType.UNIVERSITY_COURSE_ASSOCIATED, httpRequest, Map.of(
                "universityId", univ.getId(), "centralCourseId", cc.getId(), "associationId", saved.getId()));
        return toAssociationResponse(saved, cc);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public UniversityCentralCourseResponse updateUniversityCourseAssociation(
            Long universityId, Long associationId, UpdateUniversityCourseAssociationRequest req, HttpServletRequest httpRequest) {
        UniversityCentralCourse ucc = universityCentralCourseRepository.findById(associationId)
                .filter(a -> a.getUniversityId().equals(universityId))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University course association not found.", HttpStatus.NOT_FOUND));
        if (!ucc.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_ACADEMIC_VERSION", "University course association has been modified.", HttpStatus.CONFLICT);
        }
        CentralCourse cc = centralCourseRepository.findById(ucc.getCentralCourseId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        String srcCode = (req.sourceCourseCode() != null && !req.sourceCourseCode().isBlank())
                ? req.sourceCourseCode().trim().toUpperCase(Locale.ROOT)
                : null;
        if (srcCode != null && universityCentralCourseRepository.existsByUniversityIdAndSourceCourseCodeAndCentralCourseIdNot(universityId, srcCode, cc.getId())) {
            throw new AppException("SOURCE_COURSE_CODE_CONFLICT", "Source course code already mapped in this university.", HttpStatus.CONFLICT);
        }
        validateDefaultCurriculumReference(universityId, cc.getId(), req.defaultCentralCurriculumId());
        ucc.setStatus(req.status());
        ucc.setSourceCourseCode(srcCode);
        ucc.setDefaultCentralCurriculumId(req.defaultCentralCurriculumId());
        UniversityCentralCourse saved = universityCentralCourseRepository.saveAndFlush(ucc);
        audit(AuditEventType.UNIVERSITY_COURSE_UPDATED, httpRequest, Map.of(
                "universityId", universityId, "centralCourseId", cc.getId(), "status", saved.getStatus().name()));
        return toAssociationResponse(saved, cc);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void removeUniversityCourseAssociation(Long universityId, Long associationId, HttpServletRequest httpRequest) {
        UniversityCentralCourse ucc = universityCentralCourseRepository.findById(associationId)
                .filter(a -> a.getUniversityId().equals(universityId))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University course association not found.", HttpStatus.NOT_FOUND));
        universityCentralCourseRepository.delete(ucc);
        audit(AuditEventType.UNIVERSITY_COURSE_UPDATED, httpRequest, Map.of(
                "universityId", universityId, "centralCourseId", ucc.getCentralCourseId(), "action", "REMOVED"));
    }

    @Transactional(readOnly = true)
    public PageResponse<CentralSubjectResponse> listCentralSubjects(
            Long universityId, AcademicRecordStatus status, AcademicUnitType unitType, String search, int page, int size) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        var res = centralSubjectRepository.search(
                universityId, status, unitType, cleanSearch,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("officialCode").ascending()));
        return PageResponse.from(res.map(CentralAcademicCatalogService::toSubjectResponse));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectResponse createCentralSubject(CreateCentralSubjectRequest req, HttpServletRequest httpRequest) {
        Long univId = null;
        if (req.universityId() != null) {
            University univ = universityRepository.findByIdWithLock(req.universityId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
            if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("UNIVERSITY_INACTIVE", "Cannot create central subject under an inactive university.", HttpStatus.CONFLICT);
            }
            univId = univ.getId();
        }
        String code = req.officialCode().trim().toUpperCase(Locale.ROOT);
        String ctx = req.contextKey().trim().toUpperCase(Locale.ROOT);
        if (centralSubjectRepository.existsByOfficialCodeAndContextKey(code, ctx)) {
            throw new AppException("CENTRAL_SUBJECT_CODE_ALREADY_EXISTS", "A central subject with this official code and context already exists.", HttpStatus.CONFLICT);
        }
        CentralSubject cs = new CentralSubject();
        cs.setUniversityId(null);
        cs.setOfficialCode(code);
        cs.setOfficialName(req.officialName().trim());
        cs.setContextKey(ctx);
        cs.setDefaultUnitType(req.defaultUnitType());
        cs.setStatus(AcademicRecordStatus.ACTIVE);
        CentralSubject saved = centralSubjectRepository.saveAndFlush(cs);

        audit(AuditEventType.CENTRAL_SUBJECT_CREATED, httpRequest, Map.of("centralSubjectId", saved.getId(), "officialCode", saved.getOfficialCode(), "contextKey", saved.getContextKey()));
        return toSubjectResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectResponse updateCentralSubject(Long id, UpdateCentralSubjectRequest req, HttpServletRequest httpRequest) {
        CentralSubject cs = centralSubjectRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject not found.", HttpStatus.NOT_FOUND));
        if (!cs.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_CENTRAL_SUBJECT_VERSION", "Central subject has been modified.", HttpStatus.CONFLICT);
        }
        cs.setOfficialName(req.officialName().trim());
        cs.setDefaultUnitType(req.defaultUnitType());
        CentralSubject saved = centralSubjectRepository.saveAndFlush(cs);
        audit(AuditEventType.CENTRAL_SUBJECT_UPDATED, httpRequest, Map.of("centralSubjectId", saved.getId(), "version", saved.getVersion()));
        return toSubjectResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectResponse updateCentralSubjectStatus(Long id, UpdateAcademicStatusRequest req, HttpServletRequest httpRequest) {
        CentralSubject cs = centralSubjectRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject not found.", HttpStatus.NOT_FOUND));
        if (!cs.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_CENTRAL_SUBJECT_VERSION", "Central subject has been modified.", HttpStatus.CONFLICT);
        }
        cs.setStatus(req.status());
        CentralSubject saved = centralSubjectRepository.saveAndFlush(cs);
        audit(AuditEventType.CENTRAL_SUBJECT_STATUS_CHANGED, httpRequest, Map.of("centralSubjectId", saved.getId(), "status", saved.getStatus().name()));
        return toSubjectResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CentralCurriculumSummaryResponse> listCentralCurricula(Long centralCourseId) {
        return centralCurriculumRepository.findAllByCentralCourseIdOrderByVersionNumberDesc(centralCourseId)
                .stream()
                .map(CentralAcademicCatalogService::toCurriculumSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public CentralCurriculumDetailResponse getCentralCurriculumDetail(Long curriculumId) {
        CentralCurriculum c = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse createCentralCurriculum(
            Long centralCourseId, CreateCentralCurriculumRequest req, HttpServletRequest httpRequest) {
        CentralCourse cc = centralCourseRepository.findByIdWithLock(centralCourseId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        Long templateUnivId = req.universityId();
        if (Boolean.TRUE.equals(req.platformDefault()) && templateUnivId != null) {
            throw new AppException("VALIDATION_ERROR", "Platform default templates must be global (universityId must be null).", HttpStatus.BAD_REQUEST);
        }
        if (templateUnivId != null) {
            University univ = universityRepository.findByIdWithLock(templateUnivId)
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
            if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("UNIVERSITY_INACTIVE", "Cannot create curriculum template under an inactive university.", HttpStatus.CONFLICT);
            }
        }
        if (cc.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("CENTRAL_COURSE_INACTIVE", "Cannot create curriculum template under an inactive central course.", HttpStatus.CONFLICT);
        }
        int nextVer = centralCurriculumRepository.findMaxVersionNumber(centralCourseId) + 1;
        CentralCurriculum c = new CentralCurriculum();
        c.setUniversityId(templateUnivId);
        c.setCentralCourseId(centralCourseId);
        c.setVersionNumber(nextVer);
        c.setVersionLabel(req.versionLabel().trim());
        c.setSchemeLabel(req.schemeLabel().trim());
        c.setAcademicYearRef(req.academicYearRef() != null && !req.academicYearRef().isBlank() ? req.academicYearRef().trim() : null);
        c.setDurationSemesters(req.durationSemesters());
        c.setSyllabusSourceTitle(req.syllabusSourceTitle() != null && !req.syllabusSourceTitle().isBlank() ? req.syllabusSourceTitle().trim() : null);
        c.setSyllabusSourceUrl(req.syllabusSourceUrl() != null && !req.syllabusSourceUrl().isBlank() ? req.syllabusSourceUrl().trim() : null);
        c.setVerificationStatus(Boolean.TRUE.equals(req.platformDefault())
                ? CentralTemplateVerificationStatus.PLATFORM_DEFAULT
                : CentralTemplateVerificationStatus.UNVERIFIED);
        c.setStatus(CurriculumStatus.DRAFT);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);

        // BR-04: Automatically generate 1..durationSemesters CentralSemester rows
        for (int sNum = 1; sNum <= saved.getDurationSemesters(); sNum++) {
            CentralSemester sem = new CentralSemester();
            sem.setUniversityId(saved.getUniversityId());
            sem.setCentralCurriculumId(saved.getId());
            sem.setSemesterNumber(sNum);
            sem.setName("Semester " + sNum);
            centralSemesterRepository.save(sem);
        }
        centralSemesterRepository.flush();

        audit(AuditEventType.CENTRAL_CURRICULUM_CREATED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "centralCourseId", centralCourseId, "versionNumber", nextVer));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse updateCentralCurriculum(
            Long curriculumId, UpdateCentralCurriculumRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        if (req.universityId() != null) {
            University univ = universityRepository.findByIdWithLock(req.universityId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
            if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("UNIVERSITY_INACTIVE", "Target university is inactive.", HttpStatus.CONFLICT);
            }
        }
        int oldDur = c.getDurationSemesters();
        int newDur = req.durationSemesters();
        if (newDur < oldDur) {
            List<CentralSemester> extra = centralSemesterRepository
                    .findAllByCentralCurriculumIdOrderBySemesterNumberAsc(c.getId()).stream()
                    .filter(s -> s.getSemesterNumber() > newDur)
                    .toList();
            for (CentralSemester s : extra) {
                if (centralCurriculumSubjectRepository.countByCentralSemesterId(s.getId()) > 0
                        || !centralElectiveGroupRepository.findAllByCentralSemesterIdOrderByIdAsc(s.getId()).isEmpty()) {
                    throw new AppException("SEMESTER_IN_USE", "Cannot shrink duration: Semester " + s.getSemesterNumber() + " contains assignments or elective groups.", HttpStatus.CONFLICT);
                }
            }
            centralSemesterRepository.deleteAll(extra);
        } else if (newDur > oldDur) {
            for (int sNum = oldDur + 1; sNum <= newDur; sNum++) {
                if (!centralSemesterRepository.existsByCentralCurriculumIdAndSemesterNumber(c.getId(), sNum)) {
                    CentralSemester sem = new CentralSemester();
                    sem.setUniversityId(req.universityId());
                    sem.setCentralCurriculumId(c.getId());
                    sem.setSemesterNumber(sNum);
                    sem.setName("Semester " + sNum);
                    centralSemesterRepository.save(sem);
                }
            }
        }
        c.setUniversityId(req.universityId());
        c.setVersionLabel(req.versionLabel().trim());
        c.setSchemeLabel(req.schemeLabel().trim());
        c.setAcademicYearRef(req.academicYearRef() != null && !req.academicYearRef().isBlank() ? req.academicYearRef().trim() : null);
        c.setDurationSemesters(newDur);
        c.setSyllabusSourceTitle(req.syllabusSourceTitle() != null && !req.syllabusSourceTitle().isBlank() ? req.syllabusSourceTitle().trim() : null);
        c.setSyllabusSourceUrl(req.syllabusSourceUrl() != null && !req.syllabusSourceUrl().isBlank() ? req.syllabusSourceUrl().trim() : null);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_UPDATED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "version", saved.getVersion()));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deleteDraftCentralCurriculum(Long curriculumId, Long expectedVersion, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, expectedVersion);
        if (curriculumRepository.existsBySourceCentralCurriculumId(c.getId())) {
            throw new AppException("CENTRAL_CURRICULUM_IN_USE", "Cannot delete template referenced by college curricula.", HttpStatus.CONFLICT);
        }
        centralCurriculumSubjectRepository.deleteAllByCentralCurriculumId(c.getId());
        centralElectiveGroupRepository.deleteAllByCentralCurriculumId(c.getId());
        centralSemesterRepository.deleteAllByCentralCurriculumId(c.getId());
        centralCurriculumRepository.delete(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_DELETED, httpRequest, Map.of("centralCurriculumId", curriculumId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse cloneCentralCurriculum(
            Long sourceCurriculumId, CloneCentralCurriculumRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum source = centralCurriculumRepository.findByIdWithLock(sourceCurriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        CentralCourse cc = centralCourseRepository.findByIdWithLock(source.getCentralCourseId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        if (cc.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("CENTRAL_COURSE_INACTIVE", "Cannot clone template under an inactive central course.", HttpStatus.CONFLICT);
        }
        Long targetUnivId = req.universityId() != null ? req.universityId() : source.getUniversityId();
        if (Boolean.TRUE.equals(req.platformDefault()) && req.universityId() == null) {
            targetUnivId = null;
        }
        if (Boolean.TRUE.equals(req.platformDefault()) && targetUnivId != null) {
            throw new AppException("VALIDATION_ERROR", "Platform default templates must be global (universityId must be null).", HttpStatus.BAD_REQUEST);
        }
        if (targetUnivId != null) {
            University univ = universityRepository.findByIdWithLock(targetUnivId)
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
            if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("UNIVERSITY_INACTIVE", "Target university is inactive.", HttpStatus.CONFLICT);
            }
        }
        int nextVer = centralCurriculumRepository.findMaxVersionNumber(cc.getId()) + 1;
        CentralCurriculum clone = new CentralCurriculum();
        clone.setUniversityId(targetUnivId);
        clone.setCentralCourseId(cc.getId());
        clone.setClonedFromCentralCurriculumId(source.getId());
        clone.setVersionNumber(nextVer);
        clone.setVersionLabel(req.versionLabel().trim());
        clone.setSchemeLabel(source.getSchemeLabel());
        clone.setAcademicYearRef(source.getAcademicYearRef());
        clone.setDurationSemesters(source.getDurationSemesters());
        clone.setSyllabusSourceTitle(source.getSyllabusSourceTitle());
        clone.setSyllabusSourceUrl(source.getSyllabusSourceUrl());
        clone.setVerificationStatus(Boolean.TRUE.equals(req.platformDefault())
                ? CentralTemplateVerificationStatus.PLATFORM_DEFAULT
                : (source.getVerificationStatus() == CentralTemplateVerificationStatus.PLATFORM_DEFAULT
                        && Objects.equals(targetUnivId, source.getUniversityId())
                        ? CentralTemplateVerificationStatus.PLATFORM_DEFAULT
                        : CentralTemplateVerificationStatus.UNVERIFIED));
        clone.setStatus(CurriculumStatus.DRAFT);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(clone);

        List<CentralSemester> srcSems = centralSemesterRepository.findAllByCentralCurriculumIdOrderBySemesterNumberAsc(source.getId());
        Map<Long, CentralSemester> semMap = new HashMap<>();
        for (CentralSemester ss : srcSems) {
            CentralSemester ns = new CentralSemester();
            ns.setUniversityId(saved.getUniversityId());
            ns.setCentralCurriculumId(saved.getId());
            ns.setSemesterNumber(ss.getSemesterNumber());
            ns.setName(ss.getName());
            ns = centralSemesterRepository.saveAndFlush(ns);
            semMap.put(ss.getId(), ns);
        }

        List<CentralElectiveGroup> srcGroups = centralElectiveGroupRepository.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(source.getId());
        Map<Long, CentralElectiveGroup> groupMap = new HashMap<>();
        for (CentralElectiveGroup sg : srcGroups) {
            CentralSemester ns = semMap.get(sg.getCentralSemesterId());
            CentralElectiveGroup ng = new CentralElectiveGroup();
            ng.setUniversityId(saved.getUniversityId());
            ng.setCentralCurriculumId(saved.getId());
            ng.setCentralSemesterId(ns.getId());
            ng.setCode(sg.getCode());
            ng.setName(sg.getName());
            ng.setMinSelectCount(sg.getMinSelectCount());
            ng.setMaxSelectCount(sg.getMaxSelectCount());
            ng.setRequiredCredits(sg.getRequiredCredits());
            ng = centralElectiveGroupRepository.saveAndFlush(ng);
            groupMap.put(sg.getId(), ng);
        }

        List<CentralCurriculumSubject> srcAssigns = centralCurriculumSubjectRepository
                .findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(source.getId());
        for (CentralCurriculumSubject sa : srcAssigns) {
            CentralSemester ns = semMap.get(sa.getCentralSemesterId());
            CentralElectiveGroup ng = sa.getCentralElectiveGroupId() != null ? groupMap.get(sa.getCentralElectiveGroupId()) : null;
            CentralCurriculumSubject na = new CentralCurriculumSubject();
            na.setUniversityId(saved.getUniversityId());
            na.setCentralCurriculumId(saved.getId());
            na.setCentralSemesterId(ns.getId());
            na.setCentralSubjectId(sa.getCentralSubjectId());
            na.setCentralElectiveGroupId(ng != null ? ng.getId() : null);
            na.setOfficialAssignmentCode(sa.getOfficialAssignmentCode());
            na.setOfficialSubjectCode(sa.getOfficialSubjectCode());
            na.setOfficialSubjectName(sa.getOfficialSubjectName());
            na.setUnitType(sa.getUnitType());
            na.setRequirementType(sa.getRequirementType());
            na.setIsMandatoryOfficial(sa.getIsMandatoryOfficial());
            na.setCredits(sa.getCredits());
            na.setMaxMarks(sa.getMaxMarks());
            na.setPassingMarks(sa.getPassingMarks());
            na.setDisplayOrder(sa.getDisplayOrder());
            centralCurriculumSubjectRepository.save(na);
        }
        centralCurriculumSubjectRepository.flush();

        audit(AuditEventType.CENTRAL_CURRICULUM_CLONED, httpRequest, Map.of(
                "centralCurriculumId", saved.getId(), "clonedFromId", source.getId(), "versionNumber", nextVer));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse addCentralSemester(
            Long curriculumId, CreateCentralSemesterRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        if (req.semesterNumber() < 1 || req.semesterNumber() > c.getDurationSemesters()) {
            throw new AppException("VALIDATION_ERROR", "Semester number must be between 1 and " + c.getDurationSemesters() + ".", HttpStatus.BAD_REQUEST);
        }
        if (centralSemesterRepository.existsByCentralCurriculumIdAndSemesterNumber(c.getId(), req.semesterNumber())) {
            throw new AppException("SEMESTER_NUMBER_ALREADY_EXISTS", "Semester number already exists in this template.", HttpStatus.CONFLICT);
        }
        CentralSemester s = new CentralSemester();
        s.setUniversityId(c.getUniversityId());
        s.setCentralCurriculumId(c.getId());
        s.setSemesterNumber(req.semesterNumber());
        s.setName(req.name().trim());
        centralSemesterRepository.saveAndFlush(s);

        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "ADD_SEMESTER", "semesterNumber", req.semesterNumber()));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse updateCentralSemester(
            Long curriculumId, Long semesterId, UpdateCentralSemesterRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        sem.setName(req.name().trim());
        centralSemesterRepository.saveAndFlush(sem);
        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "UPDATE_SEMESTER", "semesterId", semesterId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse deleteCentralSemester(
            Long curriculumId, Long semesterId, Long expectedCurriculumVersion, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, expectedCurriculumVersion);
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        if (centralCurriculumSubjectRepository.countByCentralSemesterId(sem.getId()) > 0
                || !centralElectiveGroupRepository.findAllByCentralSemesterIdOrderByIdAsc(sem.getId()).isEmpty()) {
            throw new AppException("SEMESTER_IN_USE", "Remove assignments and elective groups before deleting semester.", HttpStatus.CONFLICT);
        }
        centralSemesterRepository.delete(sem);
        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "DELETE_SEMESTER", "semesterId", semesterId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse addCentralElectiveGroup(
            Long curriculumId, Long semesterId, CreateCentralElectiveGroupRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        if (req.maxSelectCount() < req.minSelectCount()) {
            throw new AppException("VALIDATION_ERROR", "maxSelectCount must be >= minSelectCount.", HttpStatus.BAD_REQUEST);
        }
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (centralElectiveGroupRepository.existsByCentralSemesterIdAndCode(sem.getId(), code)) {
            throw new AppException("ELECTIVE_GROUP_CODE_ALREADY_EXISTS", "Elective group code already exists in semester.", HttpStatus.CONFLICT);
        }
        CentralElectiveGroup eg = new CentralElectiveGroup();
        eg.setUniversityId(c.getUniversityId());
        eg.setCentralCurriculumId(c.getId());
        eg.setCentralSemesterId(sem.getId());
        eg.setCode(code);
        eg.setName(req.name().trim());
        eg.setMinSelectCount(req.minSelectCount());
        eg.setMaxSelectCount(req.maxSelectCount());
        eg.setRequiredCredits(req.requiredCredits());
        centralElectiveGroupRepository.saveAndFlush(eg);

        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "ADD_ELECTIVE_GROUP", "code", code));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse updateCentralElectiveGroup(
            Long curriculumId, Long semesterId, Long groupId, UpdateCentralElectiveGroupRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralElectiveGroup eg = centralElectiveGroupRepository.findByIdAndCentralSemesterId(groupId, sem.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central elective group not found in semester.", HttpStatus.NOT_FOUND));
        if (req.maxSelectCount() < req.minSelectCount()) {
            throw new AppException("VALIDATION_ERROR", "maxSelectCount must be >= minSelectCount.", HttpStatus.BAD_REQUEST);
        }
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (centralElectiveGroupRepository.existsByCentralSemesterIdAndCodeAndIdNot(sem.getId(), code, eg.getId())) {
            throw new AppException("ELECTIVE_GROUP_CODE_ALREADY_EXISTS", "Elective group code already exists in semester.", HttpStatus.CONFLICT);
        }
        eg.setCode(code);
        eg.setName(req.name().trim());
        eg.setMinSelectCount(req.minSelectCount());
        eg.setMaxSelectCount(req.maxSelectCount());
        eg.setRequiredCredits(req.requiredCredits());
        centralElectiveGroupRepository.saveAndFlush(eg);

        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "UPDATE_ELECTIVE_GROUP", "groupId", groupId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse deleteCentralElectiveGroup(
            Long curriculumId, Long semesterId, Long groupId, Long expectedCurriculumVersion, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, expectedCurriculumVersion);
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralElectiveGroup eg = centralElectiveGroupRepository.findByIdAndCentralSemesterId(groupId, sem.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central elective group not found in semester.", HttpStatus.NOT_FOUND));
        if (centralCurriculumSubjectRepository.existsByCentralElectiveGroupId(eg.getId())) {
            throw new AppException("ELECTIVE_GROUP_IN_USE", "Remove or reassign elective subjects before deleting this elective group.", HttpStatus.CONFLICT);
        }
        centralElectiveGroupRepository.delete(eg);
        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "DELETE_ELECTIVE_GROUP", "groupId", groupId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse assignCentralSubject(
            Long curriculumId, Long semesterId, CreateCentralCurriculumSubjectRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralSubject subj = centralSubjectRepository.findById(req.centralSubjectId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject not found.", HttpStatus.NOT_FOUND));
        if (subj.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("SUBJECT_INACTIVE", "Cannot assign an inactive central subject.", HttpStatus.CONFLICT);
        }
        if (centralCurriculumSubjectRepository.existsByCentralSemesterIdAndCentralSubjectId(sem.getId(), subj.getId())) {
            throw new AppException("SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER", "Central subject is already assigned to this semester.", HttpStatus.CONFLICT);
        }
        validateCreditsAndMarks(req.requirementType(), req.credits(), req.maxMarks(), req.passingMarks());
        if (req.requirementType() == CurriculumRequirementType.ELECTIVE) {
            if (req.centralElectiveGroupId() == null) {
                throw new AppException("VALIDATION_ERROR", "Elective assignments must specify centralElectiveGroupId.", HttpStatus.BAD_REQUEST);
            }
            centralElectiveGroupRepository.findByIdAndCentralSemesterId(req.centralElectiveGroupId(), sem.getId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central elective group not found in semester.", HttpStatus.NOT_FOUND));
        } else if (req.centralElectiveGroupId() != null) {
            throw new AppException("VALIDATION_ERROR", "Only ELECTIVE assignments may specify centralElectiveGroupId.", HttpStatus.BAD_REQUEST);
        }

        String assignCode = (req.officialAssignmentCode() != null && !req.officialAssignmentCode().isBlank())
                ? req.officialAssignmentCode().trim().toUpperCase(Locale.ROOT)
                : null;
        String effective = assignCode != null ? assignCode : subj.getOfficialCode();
        if (centralCurriculumSubjectRepository.existsByCentralSemesterIdAndEffectiveCode(sem.getId(), effective)) {
            throw new AppException("EFFECTIVE_SUBJECT_CODE_CONFLICT", "Effective official code conflicts with another assignment in this semester.", HttpStatus.CONFLICT);
        }

        CentralCurriculumSubject ccs = new CentralCurriculumSubject();
        ccs.setUniversityId(c.getUniversityId());
        ccs.setCentralCurriculumId(c.getId());
        ccs.setCentralSemesterId(sem.getId());
        ccs.setCentralSubjectId(subj.getId());
        ccs.setCentralElectiveGroupId(req.centralElectiveGroupId());
        ccs.setOfficialAssignmentCode(assignCode);
        ccs.setOfficialSubjectCode(subj.getOfficialCode());
        ccs.setOfficialSubjectName(subj.getOfficialName());
        ccs.setUnitType(req.unitType());
        ccs.setRequirementType(req.requirementType());
        ccs.setIsMandatoryOfficial(req.isMandatoryOfficial());
        ccs.setCredits(req.credits());
        ccs.setMaxMarks(req.maxMarks());
        ccs.setPassingMarks(req.passingMarks());
        ccs.setDisplayOrder(req.displayOrder());
        centralCurriculumSubjectRepository.saveAndFlush(ccs);

        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "ASSIGN_SUBJECT", "effectiveCode", effective));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse updateCentralAssignment(
            Long curriculumId, Long semesterId, Long assignmentId, UpdateCentralCurriculumSubjectRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralCurriculumSubject ccs = centralCurriculumSubjectRepository.findByIdAndCentralCurriculumId(assignmentId, c.getId())
                .filter(a -> a.getCentralSemesterId().equals(sem.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject assignment not found.", HttpStatus.NOT_FOUND));
        validateCreditsAndMarks(req.requirementType(), req.credits(), req.maxMarks(), req.passingMarks());
        if (req.requirementType() == CurriculumRequirementType.ELECTIVE) {
            if (req.centralElectiveGroupId() == null) {
                throw new AppException("VALIDATION_ERROR", "Elective assignments must specify centralElectiveGroupId.", HttpStatus.BAD_REQUEST);
            }
            centralElectiveGroupRepository.findByIdAndCentralSemesterId(req.centralElectiveGroupId(), sem.getId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central elective group not found in semester.", HttpStatus.NOT_FOUND));
        } else if (req.centralElectiveGroupId() != null) {
            throw new AppException("VALIDATION_ERROR", "Only ELECTIVE assignments may specify centralElectiveGroupId.", HttpStatus.BAD_REQUEST);
        }
        String assignCode = (req.officialAssignmentCode() != null && !req.officialAssignmentCode().isBlank())
                ? req.officialAssignmentCode().trim().toUpperCase(Locale.ROOT)
                : null;
        String effective = assignCode != null ? assignCode : ccs.getOfficialSubjectCode();
        if (centralCurriculumSubjectRepository.existsByCentralSemesterIdAndEffectiveCodeAndIdNot(sem.getId(), effective, ccs.getId())) {
            throw new AppException("EFFECTIVE_SUBJECT_CODE_CONFLICT", "Effective official code conflicts with another assignment in this semester.", HttpStatus.CONFLICT);
        }
        ccs.setCentralElectiveGroupId(req.centralElectiveGroupId());
        ccs.setOfficialAssignmentCode(assignCode);
        ccs.setUnitType(req.unitType());
        ccs.setRequirementType(req.requirementType());
        ccs.setIsMandatoryOfficial(req.isMandatoryOfficial());
        ccs.setCredits(req.credits());
        ccs.setMaxMarks(req.maxMarks());
        ccs.setPassingMarks(req.passingMarks());
        ccs.setDisplayOrder(req.displayOrder());
        centralCurriculumSubjectRepository.saveAndFlush(ccs);

        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "UPDATE_ASSIGNMENT", "assignmentId", assignmentId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse removeCentralAssignment(
            Long curriculumId, Long semesterId, Long assignmentId, Long expectedCurriculumVersion, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, expectedCurriculumVersion);
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralCurriculumSubject ccs = centralCurriculumSubjectRepository.findByIdAndCentralCurriculumId(assignmentId, c.getId())
                .filter(a -> a.getCentralSemesterId().equals(sem.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject assignment not found.", HttpStatus.NOT_FOUND));
        centralCurriculumSubjectRepository.delete(ccs);
        c.setVersion(c.getVersion() + 1);
        centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_STRUCTURE_UPDATED, httpRequest, Map.of("centralCurriculumId", c.getId(), "action", "REMOVE_ASSIGNMENT", "assignmentId", assignmentId));
        return assembleDetail(c);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse verifyCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        if (c.getUniversityId() == null) {
            throw new AppException("VALIDATION_ERROR", "Global templates without a specific university cannot be marked as Verified Official; mark as Platform Default instead.", HttpStatus.BAD_REQUEST);
        }
        c.setVerificationStatus(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_VERIFIED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "version", saved.getVersion()));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse markAsPlatformDefault(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        c.setVerificationStatus(CentralTemplateVerificationStatus.PLATFORM_DEFAULT);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_UPDATED, httpRequest, Map.of(
                "centralCurriculumId", saved.getId(),
                "verificationStatus", "PLATFORM_DEFAULT",
                "universityId", saved.getUniversityId() != null ? saved.getUniversityId() : "GLOBAL"));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse publishCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum preCheck = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        University univ = null;
        if (preCheck.getUniversityId() != null) {
            univ = universityRepository.findByIdWithLock(preCheck.getUniversityId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        }
        CentralCourse cc = centralCourseRepository.findByIdWithLock(preCheck.getCentralCourseId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        CentralCurriculum c = centralCurriculumRepository.findByIdWithLock(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));

        if ((univ != null && univ.getStatus() != AcademicRecordStatus.ACTIVE) || cc.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("CENTRAL_COURSE_INACTIVE", "Cannot publish template under an inactive university or central course.", HttpStatus.CONFLICT);
        }
        if (c.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException("CENTRAL_CURRICULUM_IMMUTABLE", "Only DRAFT central curriculum templates can be published.", HttpStatus.CONFLICT);
        }
        if (!c.getVersion().equals(req.expectedCurriculumVersion())) {
            throw new AppException("STALE_CENTRAL_CURRICULUM_VERSION", "Central curriculum has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        if (c.getVerificationStatus() == CentralTemplateVerificationStatus.UNVERIFIED) {
            throw new AppException("CENTRAL_TEMPLATE_UNVERIFIED", "Central curriculum template must be marked as PLATFORM_DEFAULT or VERIFIED_OFFICIAL before publication.", HttpStatus.CONFLICT);
        }

        validateCentralStructureComplete(c);

        c.setStatus(CurriculumStatus.PUBLISHED);
        c.setPublishedAt(Instant.now());
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        if (saved.getUniversityId() != null) {
            universityCentralCourseRepository
                    .findByUniversityIdAndCentralCourseId(saved.getUniversityId(), saved.getCentralCourseId())
                    .ifPresent(ucc -> {
                        Long currentDefaultId = ucc.getDefaultCentralCurriculumId();
                        boolean shouldPromote = currentDefaultId == null
                                || centralCurriculumRepository.findById(currentDefaultId)
                                        .map(prev -> prev.getStatus() != CurriculumStatus.PUBLISHED
                                                || prev.getVersionNumber() < saved.getVersionNumber())
                                        .orElse(true);
                        if (shouldPromote) {
                            ucc.setDefaultCentralCurriculumId(saved.getId());
                            universityCentralCourseRepository.saveAndFlush(ucc);
                        }
                    });
        }
        audit(AuditEventType.CENTRAL_CURRICULUM_PUBLISHED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "versionNumber", saved.getVersionNumber()));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse archiveCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum preCheck = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        if (preCheck.getUniversityId() != null) {
            universityRepository.findByIdWithLock(preCheck.getUniversityId());
        }
        centralCourseRepository.findByIdWithLock(preCheck.getCentralCourseId());
        CentralCurriculum c = centralCurriculumRepository.findByIdWithLock(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        if (c.getStatus() != CurriculumStatus.PUBLISHED) {
            throw new AppException("CENTRAL_CURRICULUM_ARCHIVE_FORBIDDEN", "Only PUBLISHED central curriculum templates can be archived.", HttpStatus.CONFLICT);
        }
        if (!c.getVersion().equals(req.expectedCurriculumVersion())) {
            throw new AppException("STALE_CENTRAL_CURRICULUM_VERSION", "Central curriculum has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        c.setStatus(CurriculumStatus.ARCHIVED);
        c.setArchivedAt(Instant.now());
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        if (saved.getUniversityId() != null) {
            universityCentralCourseRepository
                    .findByUniversityIdAndCentralCourseId(saved.getUniversityId(), saved.getCentralCourseId())
                    .filter(ucc -> saved.getId().equals(ucc.getDefaultCentralCurriculumId()))
                    .ifPresent(ucc -> {
                        Long replacementId = centralCurriculumRepository
                                .findAllByCentralCourseIdAndStatusAndVerificationStatusInOrderByVersionNumberDesc(
                                        saved.getCentralCourseId(),
                                        CurriculumStatus.PUBLISHED,
                                        List.of(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL, CentralTemplateVerificationStatus.PLATFORM_DEFAULT))
                                .stream()
                                .filter(t -> saved.getUniversityId().equals(t.getUniversityId()))
                                .map(CentralCurriculum::getId)
                                .findFirst()
                                .orElse(null);
                        ucc.setDefaultCentralCurriculumId(replacementId);
                        universityCentralCourseRepository.saveAndFlush(ucc);
                    });
        }
        audit(AuditEventType.CENTRAL_CURRICULUM_ARCHIVED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "versionNumber", saved.getVersionNumber()));
        return assembleDetail(saved);
    }

    public void validateCentralStructureComplete(CentralCurriculum c) {
        List<CentralSemester> semesters = centralSemesterRepository.findAllByCentralCurriculumIdOrderBySemesterNumberAsc(c.getId());
        if (semesters.size() != c.getDurationSemesters()) {
            throw new AppException("CURRICULUM_INCOMPLETE_SEMESTERS", "All " + c.getDurationSemesters() + " semesters must be configured before publication.", HttpStatus.BAD_REQUEST);
        }
        for (int i = 0; i < semesters.size(); i++) {
            if (!semesters.get(i).getSemesterNumber().equals(i + 1)) {
                throw new AppException("CURRICULUM_INCOMPLETE_SEMESTERS", "Semesters must be numbered contiguously from 1 to " + c.getDurationSemesters() + ".", HttpStatus.BAD_REQUEST);
            }
            if (centralCurriculumSubjectRepository.countByCentralSemesterId(semesters.get(i).getId()) == 0) {
                throw new AppException("CURRICULUM_EMPTY_SEMESTER", "Semester " + semesters.get(i).getSemesterNumber() + " must have at least one subject assignment.", HttpStatus.BAD_REQUEST);
            }
        }
        List<CentralElectiveGroup> groups = centralElectiveGroupRepository.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(c.getId());
        List<CentralCurriculumSubject> allSubjects = centralCurriculumSubjectRepository.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(c.getId());
        Map<Long, List<BigDecimal>> creditsByGroup = allSubjects.stream()
                .filter(s -> s.getRequirementType() == CurriculumRequirementType.ELECTIVE && s.getCentralElectiveGroupId() != null)
                .collect(Collectors.groupingBy(CentralCurriculumSubject::getCentralElectiveGroupId,
                        Collectors.mapping(CentralCurriculumSubject::getCredits, Collectors.toList())));
        List<ElectiveFeasibilityValidator.ElectiveGroupCheckInput> checkInputs = new ArrayList<>();
        Map<Long, String> semesterNames = semesters.stream()
                .collect(Collectors.toMap(CentralSemester::getId, s -> "Semester " + s.getSemesterNumber()));
        for (CentralElectiveGroup eg : groups) {
            List<BigDecimal> opts = creditsByGroup.getOrDefault(eg.getId(), List.of());
            checkInputs.add(new ElectiveFeasibilityValidator.ElectiveGroupCheckInput(
                    semesterNames.getOrDefault(eg.getCentralSemesterId(), "Semester"),
                    eg.getCode(),
                    eg.getMinSelectCount(),
                    eg.getMaxSelectCount(),
                    eg.getRequiredCredits(),
                    opts));
        }
        feasibilityValidator.validatePublicationGroups(checkInputs);
    }

    private CentralCurriculum lockDraftCurriculum(Long curriculumId, Long expectedVersion) {
        CentralCurriculum c = centralCurriculumRepository.findByIdWithLock(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        if (c.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException("CENTRAL_CURRICULUM_IMMUTABLE", "Published or archived central curriculum templates are immutable.", HttpStatus.CONFLICT);
        }
        if (!c.getVersion().equals(expectedVersion)) {
            throw new AppException("STALE_CENTRAL_CURRICULUM_VERSION", "Central curriculum has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        return c;
    }

    private static void validateCreditsAndMarks(
            CurriculumRequirementType reqType, BigDecimal credits, BigDecimal maxMarks, BigDecimal passingMarks) {
        if (credits.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException("VALIDATION_ERROR", "Credits cannot be negative.", HttpStatus.BAD_REQUEST);
        }
        if (reqType == CurriculumRequirementType.NON_CREDIT && credits.compareTo(BigDecimal.ZERO) != 0) {
            throw new AppException("VALIDATION_ERROR", "NON_CREDIT assignments must have 0.00 credits.", HttpStatus.BAD_REQUEST);
        }
        if (passingMarks != null && maxMarks == null) {
            throw new AppException("VALIDATION_ERROR", "Passing marks cannot be specified without maximum marks.", HttpStatus.BAD_REQUEST);
        }
        if (maxMarks != null && maxMarks.compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException("VALIDATION_ERROR", "Maximum marks must be greater than 0.", HttpStatus.BAD_REQUEST);
        }
        if (maxMarks != null && passingMarks != null
                && (passingMarks.compareTo(BigDecimal.ZERO) < 0 || passingMarks.compareTo(maxMarks) > 0)) {
            throw new AppException("VALIDATION_ERROR", "Passing marks must be between 0 and maximum marks.", HttpStatus.BAD_REQUEST);
        }
    }

    private boolean isCourseCurriculumReady(Long centralCourseId) {
        return !centralCurriculumRepository
                .findAllByCentralCourseIdAndStatusAndVerificationStatusInOrderByVersionNumberDesc(
                        centralCourseId,
                        CurriculumStatus.PUBLISHED,
                        List.of(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL, CentralTemplateVerificationStatus.PLATFORM_DEFAULT))
                .isEmpty();
    }

    private CentralCurriculumReadinessResponse evaluateReadiness(
            CentralCurriculum c,
            List<CentralSemester> sems,
            List<CentralElectiveGroup> groups,
            List<CentralCurriculumSubject> subjs) {
        List<CentralCurriculumReadinessResponse.ReadinessIssue> issues = new ArrayList<>();
        if (sems.size() != c.getDurationSemesters()) {
            issues.add(new CentralCurriculumReadinessResponse.ReadinessIssue(
                    "CURRICULUM_INCOMPLETE_SEMESTERS", null, null,
                    "All " + c.getDurationSemesters() + " semesters must be configured (" + sems.size() + " present)."));
        }
        Map<Long, List<CentralCurriculumSubject>> subjsBySem = subjs.stream()
                .collect(Collectors.groupingBy(CentralCurriculumSubject::getCentralSemesterId));
        Map<Long, Integer> semNumberById = sems.stream()
                .collect(Collectors.toMap(CentralSemester::getId, CentralSemester::getSemesterNumber));
        for (int i = 0; i < sems.size(); i++) {
            CentralSemester s = sems.get(i);
            if (!s.getSemesterNumber().equals(i + 1)) {
                issues.add(new CentralCurriculumReadinessResponse.ReadinessIssue(
                        "CURRICULUM_INCOMPLETE_SEMESTERS", s.getSemesterNumber(), null,
                        "Semesters must be numbered contiguously from 1 to " + c.getDurationSemesters() + "."));
            }
            if (subjsBySem.getOrDefault(s.getId(), List.of()).isEmpty()) {
                issues.add(new CentralCurriculumReadinessResponse.ReadinessIssue(
                        "CURRICULUM_EMPTY_SEMESTER", s.getSemesterNumber(), null,
                        "Semester " + s.getSemesterNumber() + " must have at least one subject assignment."));
            }
        }
        Map<Long, List<BigDecimal>> creditsByGroup = subjs.stream()
                .filter(s -> s.getRequirementType() == CurriculumRequirementType.ELECTIVE && s.getCentralElectiveGroupId() != null)
                .collect(Collectors.groupingBy(CentralCurriculumSubject::getCentralElectiveGroupId,
                        Collectors.mapping(CentralCurriculumSubject::getCredits, Collectors.toList())));
        long cumulativeWork = 0L;
        for (CentralElectiveGroup eg : groups) {
            Integer semNum = semNumberById.get(eg.getCentralSemesterId());
            String semLabel = semNum != null ? "Semester " + semNum : "Semester";
            List<BigDecimal> opts = creditsByGroup.getOrDefault(eg.getId(), List.of());
            try {
                cumulativeWork = feasibilityValidator.validateSingleGroup(
                        new ElectiveFeasibilityValidator.ElectiveGroupCheckInput(
                                semLabel, eg.getCode(), eg.getMinSelectCount(), eg.getMaxSelectCount(), eg.getRequiredCredits(), opts),
                        cumulativeWork);
            } catch (AppException ex) {
                issues.add(new CentralCurriculumReadinessResponse.ReadinessIssue(
                        ex.getErrorCode(), semNum, eg.getCode(), ex.getMessage()));
            }
        }
        if (c.getVerificationStatus() == CentralTemplateVerificationStatus.UNVERIFIED) {
            issues.add(new CentralCurriculumReadinessResponse.ReadinessIssue(
                    "CENTRAL_TEMPLATE_UNVERIFIED", null, null,
                    "Template must be marked as Platform Default or Verified Official before publishing."));
        }
        return new CentralCurriculumReadinessResponse(issues.isEmpty(), issues);
    }

    private void validateDefaultCurriculumReference(Long universityId, Long centralCourseId, Long defaultCurriculumId) {
        if (defaultCurriculumId == null) return;
        CentralCurriculum cur = centralCurriculumRepository.findById(defaultCurriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Default central curriculum not found.", HttpStatus.NOT_FOUND));
        if (!cur.getCentralCourseId().equals(centralCourseId)) {
            throw new AppException("VALIDATION_ERROR", "Default curriculum does not belong to the selected global course.", HttpStatus.BAD_REQUEST);
        }
        if (cur.getUniversityId() != null && !cur.getUniversityId().equals(universityId)) {
            throw new AppException("VALIDATION_ERROR", "Default curriculum belongs to a different university.", HttpStatus.BAD_REQUEST);
        }
        if (cur.getStatus() != CurriculumStatus.PUBLISHED
                || cur.getVerificationStatus() == CentralTemplateVerificationStatus.UNVERIFIED) {
            throw new AppException("CENTRAL_TEMPLATE_NOT_ELIGIBLE", "Default curriculum must be PUBLISHED and eligible.", HttpStatus.CONFLICT);
        }
    }

    private CentralCurriculumDetailResponse assembleDetail(CentralCurriculum c) {
        List<CentralSemester> sems = centralSemesterRepository.findAllByCentralCurriculumIdOrderBySemesterNumberAsc(c.getId());
        List<CentralElectiveGroup> groups = centralElectiveGroupRepository.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(c.getId());
        List<CentralCurriculumSubject> subjs = centralCurriculumSubjectRepository.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(c.getId());

        Map<Long, List<CentralElectiveGroupResponse>> groupsBySem = groups.stream().collect(Collectors.groupingBy(
                CentralElectiveGroup::getCentralSemesterId,
                Collectors.mapping(g -> new CentralElectiveGroupResponse(
                        g.getId(), g.getCode(), g.getName(), g.getMinSelectCount(), g.getMaxSelectCount(), g.getRequiredCredits()),
                        Collectors.toList())));
        Map<Long, List<CentralCurriculumSubjectResponse>> subjsBySem = subjs.stream().collect(Collectors.groupingBy(
                CentralCurriculumSubject::getCentralSemesterId,
                Collectors.mapping(s -> new CentralCurriculumSubjectResponse(
                        s.getId(), s.getCentralSubjectId(), s.getOfficialAssignmentCode(), s.getOfficialSubjectCode(),
                        s.getOfficialSubjectName(), s.getEffectiveCode(), s.getUnitType(), s.getRequirementType(),
                        Boolean.TRUE.equals(s.getIsMandatoryOfficial()), s.getCredits(), s.getMaxMarks(),
                        s.getPassingMarks(), s.getDisplayOrder()), Collectors.toList())));

        List<CentralSemesterDetailResponse> semDtos = sems.stream()
                .map(s -> new CentralSemesterDetailResponse(
                        s.getId(), s.getSemesterNumber(), s.getName(),
                        groupsBySem.getOrDefault(s.getId(), List.of()),
                        subjsBySem.getOrDefault(s.getId(), List.of())))
                .toList();

        CentralCurriculumReadinessResponse readiness = evaluateReadiness(c, sems, groups, subjs);

        return new CentralCurriculumDetailResponse(
                c.getId(), c.getUniversityId(), c.getCentralCourseId(), c.getVersionNumber(),
                c.getVersionLabel(), c.getSchemeLabel(), c.getAcademicYearRef(), c.getDurationSemesters(),
                c.getSyllabusSourceTitle(), c.getSyllabusSourceUrl(), c.getVerificationStatus(),
                c.getStatus(), c.getVersion(), semDtos, c.getClonedFromCentralCurriculumId(), readiness);
    }

    private static UniversityCentralCourseResponse toAssociationResponse(UniversityCentralCourse ucc, CentralCourse cc) {
        return new UniversityCentralCourseResponse(
                ucc.getId(),
                ucc.getUniversityId(),
                ucc.getCentralCourseId(),
                cc != null ? cc.getCode() : null,
                cc != null ? cc.getName() : null,
                cc != null ? cc.getDegreeType() : null,
                cc != null ? cc.getCourseFamily() : null,
                cc != null ? cc.getVariantName() : null,
                cc != null ? cc.getDurationSemesters() : null,
                ucc.getSourceCourseCode(),
                ucc.getStatus(),
                ucc.getDefaultCentralCurriculumId(),
                ucc.getVersion());
    }

    private void audit(AuditEventType type, HttpServletRequest httpRequest, Map<String, Object> meta) {
        Long actorId = securityContextService.requireCurrentUserId();
        String ip = httpRequest != null ? clientIpResolver.resolve(httpRequest) : "system";
        auditEventService.record(type, actorId, Role.SUPER_ADMIN, null, null, AuditOutcome.SUCCESS, ip, meta);
    }

    private Map<Long, String> resolveMappedUniversities(Collection<Long> centralCourseIds) {
        if (centralCourseIds == null || centralCourseIds.isEmpty()) {
            return Map.of();
        }
        List<UniversityCentralCourse> links = universityCentralCourseRepository
                .findAllByCentralCourseIdInOrderByIdAsc(centralCourseIds);
        if (links.isEmpty()) {
            return Map.of();
        }
        Set<Long> univIds = links.stream()
                .map(UniversityCentralCourse::getUniversityId)
                .collect(Collectors.toSet());
        Map<Long, String> univNames = universityRepository.findAllById(univIds).stream()
                .collect(Collectors.toMap(University::getId, University::getName));
        Map<Long, List<String>> grouped = new HashMap<>();
        for (UniversityCentralCourse link : links) {
            if (link.getStatus() != AcademicRecordStatus.ACTIVE) {
                continue;
            }
            String name = univNames.get(link.getUniversityId());
            if (name != null && !name.isBlank()) {
                grouped.computeIfAbsent(link.getCentralCourseId(), k -> new ArrayList<>()).add(name);
            }
        }
        Map<Long, String> result = new HashMap<>();
        grouped.forEach((courseId, names) -> {
            List<String> distinct = names.stream().distinct().toList();
            if (!distinct.isEmpty()) {
                result.put(courseId, String.join(", ", distinct));
            }
        });
        return result;
    }

    public static CentralCourseResponse toCourseResponse(CentralCourse c, boolean curriculumReady) {
        return toCourseResponse(c, curriculumReady, false, null);
    }

    public static CentralCourseResponse toCourseResponse(CentralCourse c, boolean curriculumReady, String mappedUniversityName) {
        boolean mapped = mappedUniversityName != null && !mappedUniversityName.isBlank();
        return toCourseResponse(c, curriculumReady, false, mapped ? mappedUniversityName : null);
    }

    public static CentralCourseResponse toCourseResponse(CentralCourse c, boolean curriculumReady, boolean adopted) {
        return toCourseResponse(c, curriculumReady, adopted, null);
    }

    public static CentralCourseResponse toCourseResponse(
            CentralCourse c, boolean curriculumReady, boolean adopted, String mappedUniversityName) {
        boolean mapped = mappedUniversityName != null && !mappedUniversityName.isBlank();
        return new CentralCourseResponse(
                c.getId(), c.getUniversityId(), c.getCode(), c.getName(), c.getDegreeType(),
                c.getCourseFamily(), c.getVariantName(), c.getOfferingScope(), c.getDurationSemesters(),
                c.getStatus(), curriculumReady, adopted, c.getVersion(), mapped, mapped ? mappedUniversityName : null);
    }

    public static CentralSubjectResponse toSubjectResponse(CentralSubject s) {
        return new CentralSubjectResponse(
                s.getId(), s.getUniversityId(), s.getOfficialCode(), s.getOfficialName(),
                s.getContextKey(), s.getDefaultUnitType(), s.getStatus(), s.getVersion());
    }

    public static CentralCurriculumSummaryResponse toCurriculumSummary(CentralCurriculum c) {
        return new CentralCurriculumSummaryResponse(
                c.getId(), c.getUniversityId(), c.getCentralCourseId(), c.getVersionNumber(),
                c.getVersionLabel(), c.getSchemeLabel(), c.getAcademicYearRef(), c.getDurationSemesters(),
                c.getSyllabusSourceTitle(), c.getSyllabusSourceUrl(), c.getVerificationStatus(),
                c.getStatus(), c.getVersion());
    }
}
