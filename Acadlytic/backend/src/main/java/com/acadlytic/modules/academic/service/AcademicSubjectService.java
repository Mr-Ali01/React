package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AcademicSubjectService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final SubjectRepository subjectRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final CentralSubjectContributionService contributionService;
    private final AcademicMapper mapper;

    public AcademicSubjectService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            SubjectRepository subjectRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            CentralSubjectContributionService contributionService,
            AcademicMapper mapper) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.subjectRepository = subjectRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.contributionService = contributionService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<SubjectResponse> listSubjects(
            String search,
            AcademicUnitType unitType,
            AcademicRecordStatus status,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.asc("code"), Sort.Order.asc("id")));

        Specification<Subject> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
            if (unitType != null) {
                predicates.add(cb.equal(root.get("defaultUnitType"), unitType));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<SubjectResponse> result = subjectRepository.findAll(spec, pageable).map(mapper::toSubjectResponse);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SubjectResponse getSubject(Long subjectId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Subject subject = subjectRepository.findByIdAndCollegeId(subjectId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject not found.", HttpStatus.NOT_FOUND));
        return mapper.toSubjectResponse(subject);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public SubjectResponse createSubject(CreateSubjectRequest request, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        if (courseRepository.countByCollegeIdAndStatus(college.getId(), AcademicRecordStatus.ACTIVE) == 0
                && !courseRepository.existsByCollegeIdAndCentralCourseIdIsNotNull(college.getId())) {
            throw new AppException(
                    "COLLEGE_COURSE_ADOPTION_REQUIRED",
                    "Please select or create at least one active course before creating local subjects or labs.",
                    HttpStatus.CONFLICT);
        }
        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());

        if (subjectRepository.existsByCollegeIdAndCode(college.getId(), code)) {
            throw new AppException(
                    "SUBJECT_CODE_ALREADY_EXISTS",
                    "A subject with code '" + code + "' already exists in your college.",
                    HttpStatus.CONFLICT);
        }

        Subject subject = new Subject();
        subject.setCollegeId(college.getId());
        subject.setCode(code);
        subject.setName(name);
        subject.setDefaultUnitType(request.defaultUnitType());
        subject.setStatus(AcademicRecordStatus.ACTIVE);

        Subject saved = subjectRepository.saveAndFlush(subject);

        contributionService.suggestGlobalSubjectIfAbsent(saved, httpRequest);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("subjectId", saved.getId());
        meta.put("code", saved.getCode());
        meta.put("defaultUnitType", saved.getDefaultUnitType().name());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_CREATED, college.getId(), httpRequest, meta);

        return mapper.toSubjectResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public SubjectResponse updateSubject(
            Long subjectId,
            UpdateSubjectRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Subject subject = subjectRepository.findByIdAndCollegeIdWithLock(subjectId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                subject.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Subject has been modified by another administrator. Please refresh and retry.");

        String newCode = tenantSupport.normalizeRequiredCode(request.code());
        String newName = tenantSupport.normalizeRequiredText(request.name());

        if (!subject.getCode().equals(newCode)) {
            if (curriculumSubjectRepository.existsBySubjectIdAndCollegeId(subject.getId(), college.getId())) {
                throw new AppException(
                        "SUBJECT_IN_USE",
                        "Catalog subject code cannot be changed while curriculum assignments reference it.",
                        HttpStatus.CONFLICT);
            }
            if (subjectRepository.existsByCollegeIdAndCodeAndIdNot(college.getId(), newCode, subject.getId())) {
                throw new AppException(
                        "SUBJECT_CODE_ALREADY_EXISTS",
                        "A subject with code '" + newCode + "' already exists in your college.",
                        HttpStatus.CONFLICT);
            }
        }

        subject.setCode(newCode);
        subject.setName(newName);
        subject.setDefaultUnitType(request.defaultUnitType());

        Subject saved = subjectRepository.saveAndFlush(subject);

        contributionService.suggestGlobalSubjectIfAbsent(saved, httpRequest);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("subjectId", saved.getId());
        meta.put("code", saved.getCode());
        meta.put("version", saved.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_UPDATED, college.getId(), httpRequest, meta);

        return mapper.toSubjectResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public SubjectResponse updateSubjectStatus(
            Long subjectId,
            UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Subject subject = subjectRepository.findByIdAndCollegeIdWithLock(subjectId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                subject.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Subject has been modified by another administrator. Please refresh and retry.");

        if (subject.getStatus() == request.status()) {
            throw new AppException(
                    "SAME_STATUS_NOOP",
                    "Subject is already in status " + request.status() + ".",
                    HttpStatus.BAD_REQUEST);
        }

        AcademicRecordStatus previous = subject.getStatus();
        subject.setStatus(request.status());
        Subject saved = subjectRepository.saveAndFlush(subject);

        contributionService.suggestGlobalSubjectIfAbsent(saved, httpRequest);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("subjectId", saved.getId());
        meta.put("fromStatus", previous.name());
        meta.put("toStatus", saved.getStatus().name());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_STATUS_CHANGED, college.getId(), httpRequest, meta);

        return mapper.toSubjectResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deleteSubject(Long subjectId, Long expectedVersion, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Subject subject = subjectRepository.findByIdAndCollegeIdWithLock(subjectId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                subject.getVersion(),
                expectedVersion,
                "STALE_ACADEMIC_VERSION",
                "Subject has been modified by another administrator. Please refresh and retry.");

        if (curriculumSubjectRepository.existsBySubjectIdAndCollegeId(subject.getId(), college.getId())) {
            throw new AppException(
                    "SUBJECT_IN_USE",
                    "Subject cannot be deleted while curriculum assignments reference it.",
                    HttpStatus.CONFLICT);
        }

        String deletedCode = subject.getCode();
        subjectRepository.delete(subject);
        subjectRepository.flush();

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("subjectId", subjectId);
        meta.put("code", deletedCode);
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_DELETED, college.getId(), httpRequest, meta);
    }
}
