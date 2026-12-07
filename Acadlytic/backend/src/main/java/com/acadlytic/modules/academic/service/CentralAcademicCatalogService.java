package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CentralCourseResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.CentralElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.CentralSemesterDetailResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectResponse;
import com.acadlytic.modules.academic.dto.CreateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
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
import com.acadlytic.modules.academic.repository.CentralCourseRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.CentralElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.CentralSemesterRepository;
import com.acadlytic.modules.academic.repository.CentralSubjectRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        return PageResponse.from(res.map(c -> toCourseResponse(c, false)));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCourseResponse createCentralCourse(CreateCentralCourseRequest req, HttpServletRequest httpRequest) {
        University univ = universityRepository.findByIdWithLock(req.universityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("UNIVERSITY_INACTIVE", "Cannot create central course under an inactive university.", HttpStatus.CONFLICT);
        }
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (centralCourseRepository.existsByUniversityIdAndCode(univ.getId(), code)) {
            throw new AppException("CENTRAL_COURSE_CODE_ALREADY_EXISTS", "A central course with this code already exists in the university.", HttpStatus.CONFLICT);
        }
        CentralCourse cc = new CentralCourse();
        cc.setUniversityId(univ.getId());
        cc.setCode(code);
        cc.setName(req.name().trim());
        cc.setDegreeType(req.degreeType());
        cc.setCourseFamily(req.courseFamily().trim().toUpperCase(Locale.ROOT));
        cc.setVariantName(req.variantName() != null && !req.variantName().isBlank() ? req.variantName().trim() : null);
        cc.setOfferingScope(req.offeringScope());
        cc.setDurationSemesters(req.durationSemesters());
        cc.setStatus(AcademicRecordStatus.ACTIVE);
        CentralCourse saved = centralCourseRepository.saveAndFlush(cc);

        audit(AuditEventType.CENTRAL_COURSE_CREATED, httpRequest, Map.of("centralCourseId", saved.getId(), "universityId", univ.getId(), "code", saved.getCode()));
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
        universityRepository.findByIdWithLock(preCheck.getUniversityId());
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
        centralCourseRepository.delete(cc);
        audit(AuditEventType.CENTRAL_COURSE_DELETED, httpRequest, Map.of("centralCourseId", id, "code", cc.getCode()));
    }

    @Transactional(readOnly = true)
    public PageResponse<CentralSubjectResponse> listCentralSubjects(
            Long universityId, AcademicRecordStatus status, String search, int page, int size) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        var res = centralSubjectRepository.search(
                universityId, status, cleanSearch,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("officialCode").ascending()));
        return PageResponse.from(res.map(CentralAcademicCatalogService::toSubjectResponse));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectResponse createCentralSubject(CreateCentralSubjectRequest req, HttpServletRequest httpRequest) {
        University univ = universityRepository.findByIdWithLock(req.universityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        if (univ.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("UNIVERSITY_INACTIVE", "Cannot create central subject under an inactive university.", HttpStatus.CONFLICT);
        }
        String code = req.officialCode().trim().toUpperCase(Locale.ROOT);
        String ctx = req.contextKey().trim().toUpperCase(Locale.ROOT);
        if (centralSubjectRepository.existsByUniversityIdAndOfficialCodeAndContextKey(univ.getId(), code, ctx)) {
            throw new AppException("CENTRAL_SUBJECT_CODE_ALREADY_EXISTS", "A central subject with this official code and context already exists.", HttpStatus.CONFLICT);
        }
        CentralSubject cs = new CentralSubject();
        cs.setUniversityId(univ.getId());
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
        University univ = universityRepository.findByIdWithLock(cc.getUniversityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        if (univ.getStatus() != AcademicRecordStatus.ACTIVE || cc.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("CENTRAL_COURSE_INACTIVE", "Cannot create curriculum template under an inactive university or central course.", HttpStatus.CONFLICT);
        }
        int nextVer = centralCurriculumRepository.findMaxVersionNumber(centralCourseId) + 1;
        CentralCurriculum c = new CentralCurriculum();
        c.setUniversityId(cc.getUniversityId());
        c.setCentralCourseId(centralCourseId);
        c.setVersionNumber(nextVer);
        c.setVersionLabel(req.versionLabel().trim());
        c.setSchemeLabel(req.schemeLabel().trim());
        c.setAcademicYearRef(req.academicYearRef() != null && !req.academicYearRef().isBlank() ? req.academicYearRef().trim() : null);
        c.setDurationSemesters(req.durationSemesters());
        c.setSyllabusSourceTitle(req.syllabusSourceTitle() != null && !req.syllabusSourceTitle().isBlank() ? req.syllabusSourceTitle().trim() : null);
        c.setSyllabusSourceUrl(req.syllabusSourceUrl() != null && !req.syllabusSourceUrl().isBlank() ? req.syllabusSourceUrl().trim() : null);
        c.setVerificationStatus(CentralTemplateVerificationStatus.UNVERIFIED);
        c.setStatus(CurriculumStatus.DRAFT);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);

        audit(AuditEventType.CENTRAL_CURRICULUM_CREATED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "centralCourseId", centralCourseId, "versionNumber", nextVer));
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
    public CentralCurriculumDetailResponse assignCentralSubject(
            Long curriculumId, Long semesterId, CreateCentralCurriculumSubjectRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        CentralSemester sem = centralSemesterRepository.findByIdAndCentralCurriculumId(semesterId, c.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central semester not found in curriculum.", HttpStatus.NOT_FOUND));
        CentralSubject subj = centralSubjectRepository.findByIdAndUniversityId(req.centralSubjectId(), c.getUniversityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central subject not found for this university.", HttpStatus.NOT_FOUND));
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
    public CentralCurriculumDetailResponse verifyCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum c = lockDraftCurriculum(curriculumId, req.expectedCurriculumVersion());
        c.setVerificationStatus(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_VERIFIED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "version", saved.getVersion()));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse publishCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum preCheck = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        University univ = universityRepository.findByIdWithLock(preCheck.getUniversityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        CentralCourse cc = centralCourseRepository.findByIdWithLock(preCheck.getCentralCourseId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central course not found.", HttpStatus.NOT_FOUND));
        CentralCurriculum c = centralCurriculumRepository.findByIdWithLock(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));

        if (univ.getStatus() != AcademicRecordStatus.ACTIVE || cc.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("CENTRAL_COURSE_INACTIVE", "Cannot publish template under an inactive university or central course.", HttpStatus.CONFLICT);
        }
        if (c.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException("CENTRAL_CURRICULUM_IMMUTABLE", "Only DRAFT central curriculum templates can be published.", HttpStatus.CONFLICT);
        }
        if (!c.getVersion().equals(req.expectedCurriculumVersion())) {
            throw new AppException("STALE_CENTRAL_CURRICULUM_VERSION", "Central curriculum has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        if (c.getVerificationStatus() != CentralTemplateVerificationStatus.VERIFIED_OFFICIAL) {
            throw new AppException("CENTRAL_TEMPLATE_UNVERIFIED", "Central curriculum template must be VERIFIED_OFFICIAL before publication.", HttpStatus.CONFLICT);
        }

        validateCentralStructureComplete(c);

        c.setStatus(CurriculumStatus.PUBLISHED);
        c.setPublishedAt(Instant.now());
        CentralCurriculum saved = centralCurriculumRepository.saveAndFlush(c);
        audit(AuditEventType.CENTRAL_CURRICULUM_PUBLISHED, httpRequest, Map.of("centralCurriculumId", saved.getId(), "versionNumber", saved.getVersionNumber()));
        return assembleDetail(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralCurriculumDetailResponse archiveCentralCurriculum(
            Long curriculumId, CurriculumVersionRequest req, HttpServletRequest httpRequest) {
        CentralCurriculum preCheck = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Central curriculum template not found.", HttpStatus.NOT_FOUND));
        universityRepository.findByIdWithLock(preCheck.getUniversityId());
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
                .findAllByCentralCourseIdAndStatusAndVerificationStatusOrderByVersionNumberDesc(
                        centralCourseId, CurriculumStatus.PUBLISHED, CentralTemplateVerificationStatus.VERIFIED_OFFICIAL)
                .isEmpty();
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

        return new CentralCurriculumDetailResponse(
                c.getId(), c.getUniversityId(), c.getCentralCourseId(), c.getVersionNumber(),
                c.getVersionLabel(), c.getSchemeLabel(), c.getAcademicYearRef(), c.getDurationSemesters(),
                c.getSyllabusSourceTitle(), c.getSyllabusSourceUrl(), c.getVerificationStatus(),
                c.getStatus(), c.getVersion(), semDtos);
    }

    private void audit(AuditEventType type, HttpServletRequest httpRequest, Map<String, Object> meta) {
        Long actorId = securityContextService.requireCurrentUserId();
        String ip = httpRequest != null ? clientIpResolver.resolve(httpRequest) : "system";
        auditEventService.record(type, actorId, Role.SUPER_ADMIN, null, null, AuditOutcome.SUCCESS, ip, meta);
    }

    public static CentralCourseResponse toCourseResponse(CentralCourse c, boolean curriculumReady) {
        return toCourseResponse(c, curriculumReady, false);
    }

    public static CentralCourseResponse toCourseResponse(CentralCourse c, boolean curriculumReady, boolean adopted) {
        return new CentralCourseResponse(
                c.getId(), c.getUniversityId(), c.getCode(), c.getName(), c.getDegreeType(),
                c.getCourseFamily(), c.getVariantName(), c.getOfferingScope(), c.getDurationSemesters(),
                c.getStatus(), curriculumReady, adopted, c.getVersion());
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
