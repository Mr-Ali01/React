package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CloneCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CurriculumCreditSummary;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.ElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.SemesterCreditSummary;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.UpdateCurriculumRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;
import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.repository.AcademicDeviationAuthorizationRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AcademicCurriculumService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final ElectiveGroupRepository electiveGroupRepository;
    private final SubjectRepository subjectRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final AcademicDeviationAuthorizationRepository deviationAuthorizationRepository;
    private final ElectiveFeasibilityValidator feasibilityValidator;
    private final AcademicCreditCalculator creditCalculator;
    private final AcademicMapper mapper;

    public AcademicCurriculumService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            ElectiveGroupRepository electiveGroupRepository,
            SubjectRepository subjectRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            AcademicDeviationAuthorizationRepository deviationAuthorizationRepository,
            ElectiveFeasibilityValidator feasibilityValidator,
            AcademicCreditCalculator creditCalculator,
            AcademicMapper mapper) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.electiveGroupRepository = electiveGroupRepository;
        this.subjectRepository = subjectRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.deviationAuthorizationRepository = deviationAuthorizationRepository;
        this.feasibilityValidator = feasibilityValidator;
        this.creditCalculator = creditCalculator;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CurriculumDetailResponse getCurriculumDetail(Long curriculumId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));
        return assembleCurriculumDetail(curriculum, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse createCurriculum(
            Long courseId,
            CreateCurriculumRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "COURSE_INACTIVE",
                    "Cannot create a curriculum for an inactive course.",
                    HttpStatus.CONFLICT);
        }
        if (course.getCentralCourseId() != null) {
            throw new AppException(
                    "CENTRAL_TEMPLATE_ADOPTION_REQUIRED",
                    "Blank curriculum creation is not permitted for centrally adopted courses. Adopt an official university template or clone an existing curriculum version.",
                    HttpStatus.CONFLICT);
        }

        int nextVersionNumber = curriculumRepository.findMaxVersionNumberByCourseIdAndCollegeId(
                course.getId(), college.getId()) + 1;

        Curriculum curriculum = new Curriculum();
        curriculum.setCollegeId(college.getId());
        curriculum.setCourseId(course.getId());
        curriculum.setVersionNumber(nextVersionNumber);
        curriculum.setVersionLabel(tenantSupport.normalizeRequiredText(request.versionLabel()));
        curriculum.setSnapshotCourseCode(course.getCode());
        curriculum.setSnapshotCourseName(course.getName());
        curriculum.setSnapshotDegreeType(course.getDegreeType());
        curriculum.setDurationSemesters(course.getDurationSemesters());
        curriculum.setStatus(CurriculumStatus.DRAFT);

        Curriculum saved = curriculumRepository.saveAndFlush(curriculum);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", saved.getId());
        meta.put("courseId", course.getId());
        meta.put("versionNumber", saved.getVersionNumber());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_CREATED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(saved, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse updateDraftMetadata(
            Long curriculumId,
            UpdateCurriculumRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "CURRICULUM_IMMUTABLE",
                    "Only DRAFT curricula can be modified.",
                    HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                request.expectedCurriculumVersion(),
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");

        if (curriculum.getSourceCentralCurriculumId() != null
                && !curriculum.getDurationSemesters().equals(request.durationSemesters())) {
            throw new AppException(
                    "OFFICIAL_CURRICULUM_DURATION_LOCKED",
                    "Duration semesters of an adopted central curriculum cannot be modified.",
                    HttpStatus.CONFLICT);
        }

        List<Semester> semesters = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                curriculum.getId(), college.getId());
        int maxConfiguredSemester = semesters.stream()
                .mapToInt(Semester::getSemesterNumber)
                .max()
                .orElse(0);
        if (request.durationSemesters() < maxConfiguredSemester) {
            throw new AppException(
                    "CURRICULUM_DURATION_CONFLICT",
                    "Cannot reduce duration to " + request.durationSemesters()
                            + " semesters while semester " + maxConfiguredSemester + " exists.",
                    HttpStatus.CONFLICT);
        }

        curriculum.setVersionLabel(tenantSupport.normalizeRequiredText(request.versionLabel()));
        curriculum.setDurationSemesters(request.durationSemesters());

        Curriculum saved = curriculumRepository.saveAndFlush(curriculum);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", saved.getId());
        meta.put("version", saved.getVersion());
        meta.put("durationSemesters", saved.getDurationSemesters());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_UPDATED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(saved, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse cloneCurriculum(
            Long sourceCurriculumId,
            CloneCurriculumRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long courseId = curriculumRepository.findCourseIdByIdAndCollegeId(sourceCurriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "COURSE_INACTIVE",
                    "Cannot clone a curriculum for an inactive course.",
                    HttpStatus.CONFLICT);
        }

        Curriculum source = curriculumRepository.findByIdAndCollegeIdWithLock(sourceCurriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (source.getStatus() == CurriculumStatus.DRAFT) {
            if (request.expectedSourceVersion() == null) {
                throw new AppException(
                        "VALIDATION_ERROR",
                        "expectedSourceVersion is required when cloning a DRAFT curriculum.",
                        HttpStatus.BAD_REQUEST);
            }
            tenantSupport.verifyExpectedVersion(
                    source.getVersion(),
                    request.expectedSourceVersion(),
                    "STALE_CURRICULUM_VERSION",
                    "Source draft curriculum has been modified. Please refresh and retry.");
        }

        int nextVersionNumber = curriculumRepository.findMaxVersionNumberByCourseIdAndCollegeId(
                course.getId(), college.getId()) + 1;

        Curriculum target = new Curriculum();
        target.setCollegeId(college.getId());
        target.setCourseId(course.getId());
        target.setVersionNumber(nextVersionNumber);
        target.setVersionLabel(tenantSupport.normalizeRequiredText(request.versionLabel()));
        target.setSnapshotCourseCode(source.getSnapshotCourseCode());
        target.setSnapshotCourseName(source.getSnapshotCourseName());
        target.setSnapshotDegreeType(source.getSnapshotDegreeType());
        target.setDurationSemesters(source.getDurationSemesters());
        target.setStatus(CurriculumStatus.DRAFT);
        target.setClonedFromCurriculumId(source.getId());
        target.setSourceCentralCurriculumId(source.getSourceCentralCurriculumId());
        target.setSourceSchemeLabel(source.getSourceSchemeLabel());
        target = curriculumRepository.saveAndFlush(target);

        List<Semester> sourceSemesters = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                source.getId(), college.getId());
        List<ElectiveGroup> sourceGroups = electiveGroupRepository.findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(
                source.getId(), college.getId());
        List<CurriculumSubject> sourceSubjects = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(source.getId(), college.getId());

        Map<Long, Long> semesterIdMap = new HashMap<>();
        for (Semester srcSem : sourceSemesters) {
            Semester clonedSem = new Semester();
            clonedSem.setCollegeId(college.getId());
            clonedSem.setCurriculumId(target.getId());
            clonedSem.setSemesterNumber(srcSem.getSemesterNumber());
            clonedSem.setName(srcSem.getName());
            Semester savedSem = semesterRepository.saveAndFlush(clonedSem);
            semesterIdMap.put(srcSem.getId(), savedSem.getId());
        }

        Map<Long, Long> groupIdMap = new HashMap<>();
        for (ElectiveGroup srcGroup : sourceGroups) {
            ElectiveGroup clonedGroup = new ElectiveGroup();
            clonedGroup.setCollegeId(college.getId());
            clonedGroup.setCurriculumId(target.getId());
            clonedGroup.setSemesterId(semesterIdMap.get(srcGroup.getSemesterId()));
            clonedGroup.setCode(srcGroup.getCode());
            clonedGroup.setName(srcGroup.getName());
            clonedGroup.setMinSelectCount(srcGroup.getMinSelectCount());
            clonedGroup.setMaxSelectCount(srcGroup.getMaxSelectCount());
            clonedGroup.setRequiredCredits(srcGroup.getRequiredCredits());
            ElectiveGroup savedGroup = electiveGroupRepository.saveAndFlush(clonedGroup);
            groupIdMap.put(srcGroup.getId(), savedGroup.getId());
        }

        for (CurriculumSubject srcCs : sourceSubjects) {
            CurriculumSubject clonedCs = new CurriculumSubject();
            clonedCs.setCollegeId(college.getId());
            clonedCs.setCurriculumId(target.getId());
            clonedCs.setSemesterId(semesterIdMap.get(srcCs.getSemesterId()));
            clonedCs.setSubjectId(srcCs.getSubjectId());
            clonedCs.setElectiveGroupId(srcCs.getElectiveGroupId() == null ? null : groupIdMap.get(srcCs.getElectiveGroupId()));
            clonedCs.setAssignmentCode(srcCs.getAssignmentCode());
            clonedCs.setSnapshotSubjectCode(srcCs.getSnapshotSubjectCode());
            clonedCs.setSnapshotSubjectName(srcCs.getSnapshotSubjectName());
            clonedCs.setUnitType(srcCs.getUnitType());
            clonedCs.setRequirementType(srcCs.getRequirementType());
            if (srcCs.getSourceCentralCsId() != null
                    && (srcCs.getCustomizationOrigin() == CustomizationOrigin.DEVIATION_AUTHORIZED
                    || decimalChanged(srcCs.getOfficialCredits(), srcCs.getCredits())
                    || decimalChanged(srcCs.getOfficialMaxMarks(), srcCs.getMaxMarks())
                    || decimalChanged(srcCs.getOfficialPassingMarks(), srcCs.getPassingMarks()))) {
                clonedCs.setCredits(srcCs.getOfficialCredits());
                clonedCs.setMaxMarks(srcCs.getOfficialMaxMarks());
                clonedCs.setPassingMarks(srcCs.getOfficialPassingMarks());
                clonedCs.setCustomizationOrigin(CustomizationOrigin.OFFICIAL_ADOPTED);
            } else {
                clonedCs.setCredits(srcCs.getCredits());
                clonedCs.setMaxMarks(srcCs.getMaxMarks());
                clonedCs.setPassingMarks(srcCs.getPassingMarks());
                clonedCs.setCustomizationOrigin(srcCs.getCustomizationOrigin());
            }
            clonedCs.setDisplayOrder(srcCs.getDisplayOrder());
            clonedCs.setSourceCentralCsId(srcCs.getSourceCentralCsId());
            clonedCs.setOfficialSubjectCode(srcCs.getOfficialSubjectCode());
            clonedCs.setOfficialSubjectName(srcCs.getOfficialSubjectName());
            clonedCs.setOfficialCredits(srcCs.getOfficialCredits());
            clonedCs.setOfficialMaxMarks(srcCs.getOfficialMaxMarks());
            clonedCs.setOfficialPassingMarks(srcCs.getOfficialPassingMarks());
            clonedCs.setIsMandatoryOfficial(srcCs.getIsMandatoryOfficial());
            curriculumSubjectRepository.saveAndFlush(clonedCs);
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", target.getId());
        meta.put("sourceCurriculumId", source.getId());
        meta.put("courseId", course.getId());
        meta.put("versionNumber", target.getVersionNumber());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_CLONED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(target, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse refreshSnapshots(
            Long curriculumId,
            CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long courseId = curriculumRepository.findCourseIdByIdAndCollegeId(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "CURRICULUM_IMMUTABLE",
                    "Only DRAFT curricula can refresh snapshots.",
                    HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                request.expectedCurriculumVersion(),
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");

        boolean courseSnapshotChanged = !Objects.equals(curriculum.getSnapshotCourseCode(), course.getCode())
                || !Objects.equals(curriculum.getSnapshotCourseName(), course.getName())
                || curriculum.getSnapshotDegreeType() != course.getDegreeType();

        List<CurriculumSubject> assignments = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(curriculum.getId(), college.getId());

        Set<Long> subjectIds = assignments.stream().map(CurriculumSubject::getSubjectId).collect(Collectors.toSet());
        Map<Long, Subject> lockedSubjects = new HashMap<>();
        if (!subjectIds.isEmpty()) {
            for (Subject s : subjectRepository.findAllByIdInAndCollegeIdWithLock(subjectIds, college.getId())) {
                lockedSubjects.put(s.getId(), s);
            }
        }

        boolean subjectSnapshotChanged = false;
        Map<Long, Set<String>> semesterEffectiveCodes = new HashMap<>();

        for (CurriculumSubject cs : assignments) {
            Subject catalogSubject = lockedSubjects.get(cs.getSubjectId());
            if (catalogSubject == null) {
                throw new AppException("RESOURCE_NOT_FOUND", "Referenced catalog subject not found.", HttpStatus.NOT_FOUND);
            }
            String candidateEffective = cs.getAssignmentCode() != null ? cs.getAssignmentCode() : catalogSubject.getCode();
            Set<String> usedInSem = semesterEffectiveCodes.computeIfAbsent(cs.getSemesterId(), k -> new HashSet<>());
            if (!usedInSem.add(candidateEffective)) {
                throw new AppException(
                        "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                        "Refreshing snapshots causes duplicate effective code '" + candidateEffective + "' in semester " + cs.getSemesterId() + ".",
                        HttpStatus.CONFLICT);
            }
            if (!Objects.equals(cs.getSnapshotSubjectCode(), catalogSubject.getCode())
                    || !Objects.equals(cs.getSnapshotSubjectName(), catalogSubject.getName())) {
                cs.setSnapshotSubjectCode(catalogSubject.getCode());
                cs.setSnapshotSubjectName(catalogSubject.getName());
                curriculumSubjectRepository.saveAndFlush(cs);
                subjectSnapshotChanged = true;
            }
        }

        if (!courseSnapshotChanged && !subjectSnapshotChanged) {
            return assembleCurriculumDetail(curriculum, college.getId());
        }

        if (courseSnapshotChanged) {
            curriculum.setSnapshotCourseCode(course.getCode());
            curriculum.setSnapshotCourseName(course.getName());
            curriculum.setSnapshotDegreeType(course.getDegreeType());
            curriculum = curriculumRepository.saveAndFlush(curriculum);
        } else {
            curriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", curriculum.getId());
        meta.put("action", "SNAPSHOT_REFRESH");
        meta.put("version", curriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(curriculum, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse publishCurriculum(
            Long curriculumId,
            CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long courseId = curriculumRepository.findCourseIdByIdAndCollegeId(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "COURSE_INACTIVE",
                    "Cannot publish a curriculum for an inactive course.",
                    HttpStatus.CONFLICT);
        }

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "INVALID_CURRICULUM_LIFECYCLE",
                    "Only DRAFT curricula can be published.",
                    HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                request.expectedCurriculumVersion(),
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");

        validateForPublication(curriculum, college.getId());

        curriculum.setStatus(CurriculumStatus.PUBLISHED);
        curriculum.setPublishedAt(Instant.now());
        Curriculum saved = curriculumRepository.saveAndFlush(curriculum);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", saved.getId());
        meta.put("courseId", course.getId());
        meta.put("version", saved.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_PUBLISHED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(saved, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumDetailResponse archiveCurriculum(
            Long curriculumId,
            CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (curriculum.getStatus() != CurriculumStatus.PUBLISHED) {
            throw new AppException(
                    "INVALID_CURRICULUM_LIFECYCLE",
                    "Only PUBLISHED curricula can be archived.",
                    HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                request.expectedCurriculumVersion(),
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");

        curriculum.setStatus(CurriculumStatus.ARCHIVED);
        curriculum.setArchivedAt(Instant.now());
        Curriculum saved = curriculumRepository.saveAndFlush(curriculum);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", saved.getId());
        meta.put("courseId", saved.getCourseId());
        meta.put("version", saved.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_ARCHIVED, college.getId(), httpRequest, meta);

        return assembleCurriculumDetail(saved, college.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deleteDraftCurriculum(
            Long curriculumId,
            Long expectedCurriculumVersion,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long courseId = curriculumRepository.findCourseIdByIdAndCollegeId(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));

        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "CURRICULUM_DELETE_FORBIDDEN",
                    "Only DRAFT curricula can be deleted. Published or archived curricula must be preserved.",
                    HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                expectedCurriculumVersion,
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");

        if (curriculumRepository.existsByClonedFromCurriculumIdAndCollegeId(curriculum.getId(), college.getId())) {
            throw new AppException(
                    "CURRICULUM_CLONE_LINEAGE_IN_USE",
                    "Draft curriculum cannot be deleted because another curriculum was cloned from it.",
                    HttpStatus.CONFLICT);
        }

        Integer deletedVersionNumber = curriculum.getVersionNumber();
        String deletedVersionLabel = curriculum.getVersionLabel();

        curriculumSubjectRepository.deleteAllByCurriculumIdAndCollegeId(curriculumId, college.getId());
        electiveGroupRepository.deleteAllByCurriculumIdAndCollegeId(curriculumId, college.getId());
        semesterRepository.deleteAllByCurriculumIdAndCollegeId(curriculumId, college.getId());
        int deletedCount = curriculumRepository.deleteByIdAndCollegeId(curriculumId, college.getId());
        if (deletedCount != 1) {
            throw new AppException(
                    "RESOURCE_NOT_FOUND",
                    "Curriculum could not be deleted.",
                    HttpStatus.NOT_FOUND);
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", curriculumId);
        meta.put("courseId", courseId);
        meta.put("versionNumber", deletedVersionNumber);
        meta.put("versionLabel", deletedVersionLabel);
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_DELETED, college.getId(), httpRequest, meta);
    }

    public CurriculumCreditSummary buildCreditSummary(Long curriculumId, Long collegeId) {
        List<Semester> semesters = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                curriculumId, collegeId);
        List<ElectiveGroup> groups = electiveGroupRepository.findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(
                curriculumId, collegeId);
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(curriculumId, collegeId);

        Map<Long, List<ElectiveGroup>> groupsBySem = groups.stream()
                .collect(Collectors.groupingBy(ElectiveGroup::getSemesterId));
        Map<Long, List<CurriculumSubject>> subjectsBySem = subjects.stream()
                .collect(Collectors.groupingBy(CurriculumSubject::getSemesterId));

        List<SemesterCreditSummary> semesterSummaries = new ArrayList<>();
        for (Semester sem : semesters) {
            semesterSummaries.add(creditCalculator.calculateSemesterCredits(
                    groupsBySem.getOrDefault(sem.getId(), List.of()),
                    subjectsBySem.getOrDefault(sem.getId(), List.of())));
        }
        return creditCalculator.calculateCurriculumCredits(semesterSummaries);
    }

    private CurriculumDetailResponse assembleCurriculumDetail(Curriculum curriculum, Long collegeId) {
        List<Semester> semesters = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                curriculum.getId(), collegeId);
        List<ElectiveGroup> groups = electiveGroupRepository.findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(
                curriculum.getId(), collegeId);
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(curriculum.getId(), collegeId);

        List<Long> subjectIds = subjects.stream()
                .map(CurriculumSubject::getSubjectId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Long> centralSubjectIdMap = new HashMap<>();
        if (!subjectIds.isEmpty()) {
            for (Subject s : subjectRepository.findAllById(subjectIds)) {
                if (s.getCentralSubjectId() != null) {
                    centralSubjectIdMap.put(s.getId(), s.getCentralSubjectId());
                }
            }
        }

        Map<Long, List<ElectiveGroup>> groupsBySem = groups.stream()
                .collect(Collectors.groupingBy(ElectiveGroup::getSemesterId));
        Map<Long, List<CurriculumSubject>> subjectsBySem = subjects.stream()
                .collect(Collectors.groupingBy(CurriculumSubject::getSemesterId));

        List<SemesterDetailResponse> semesterDetails = new ArrayList<>();
        List<SemesterCreditSummary> semesterSummaries = new ArrayList<>();
        for (Semester sem : semesters) {
            List<ElectiveGroup> semGroups = groupsBySem.getOrDefault(sem.getId(), List.of());
            List<CurriculumSubject> semSubjects = subjectsBySem.getOrDefault(sem.getId(), List.of());
            SemesterCreditSummary semCredits = creditCalculator.calculateSemesterCredits(semGroups, semSubjects);
            semesterSummaries.add(semCredits);

            List<ElectiveGroupResponse> groupDtos = semGroups.stream().map(mapper::toElectiveGroupResponse).toList();
            List<CurriculumSubjectResponse> subjectDtos = semSubjects.stream()
                    .map(cs -> mapper.toCurriculumSubjectResponse(cs, centralSubjectIdMap.get(cs.getSubjectId())))
                    .toList();
            semesterDetails.add(new SemesterDetailResponse(
                    sem.getId(),
                    sem.getCurriculumId(),
                    sem.getSemesterNumber(),
                    sem.getName(),
                    sem.getVersion(),
                    sem.getCreatedAt(),
                    sem.getUpdatedAt(),
                    groupDtos,
                    subjectDtos,
                    semCredits));
        }

        CurriculumCreditSummary totalSummary = creditCalculator.calculateCurriculumCredits(semesterSummaries);
        return mapper.toCurriculumDetail(curriculum, semesterDetails, totalSummary);
    }

    private void validateForPublication(Curriculum curriculum, Long collegeId) {
        List<Semester> semesters = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                curriculum.getId(), collegeId);
        int expectedCount = curriculum.getDurationSemesters();
        if (semesters.size() != expectedCount) {
            throw new AppException(
                    "CURRICULUM_INCOMPLETE",
                    "Curriculum requires " + expectedCount + " configured semester(s), but has " + semesters.size() + ".",
                    HttpStatus.BAD_REQUEST);
        }
        for (int i = 0; i < expectedCount; i++) {
            if (!Objects.equals(semesters.get(i).getSemesterNumber(), i + 1)) {
                throw new AppException(
                        "CURRICULUM_INCOMPLETE",
                        "Semesters must form a contiguous sequence 1.." + expectedCount + ".",
                        HttpStatus.BAD_REQUEST);
            }
        }

        List<ElectiveGroup> groups = electiveGroupRepository.findByCurriculumIdAndCollegeIdOrderBySemesterIdAscCodeAsc(
                curriculum.getId(), collegeId);
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(curriculum.getId(), collegeId);

        Map<Long, List<CurriculumSubject>> subjectsBySem = subjects.stream()
                .collect(Collectors.groupingBy(CurriculumSubject::getSemesterId));
        Map<Long, List<CurriculumSubject>> subjectsByGroup = subjects.stream()
                .filter(cs -> cs.getElectiveGroupId() != null)
                .collect(Collectors.groupingBy(CurriculumSubject::getElectiveGroupId));
        Map<Long, Semester> semesterMap = semesters.stream()
                .collect(Collectors.toMap(Semester::getId, s -> s));

        for (Semester sem : semesters) {
            List<CurriculumSubject> semSubjects = subjectsBySem.getOrDefault(sem.getId(), List.of());
            if (semSubjects.isEmpty()) {
                throw new AppException(
                        "CURRICULUM_INCOMPLETE",
                        "Semester " + sem.getSemesterNumber() + " (" + sem.getName() + ") must have at least one subject assignment.",
                        HttpStatus.BAD_REQUEST);
            }
            Set<String> effectiveCodes = new HashSet<>();
            for (CurriculumSubject cs : semSubjects) {
                String eff = cs.getEffectiveCode();
                if (eff == null || eff.isBlank() || !effectiveCodes.add(eff)) {
                    throw new AppException(
                            "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                            "Semester " + sem.getSemesterNumber() + " has duplicate or missing effective subject code.",
                            HttpStatus.CONFLICT);
                }
                if (cs.getRequirementType() == CurriculumRequirementType.NON_CREDIT
                        && cs.getCredits().compareTo(BigDecimal.ZERO) != 0) {
                    throw new AppException(
                            "INVALID_NON_CREDIT_VALUE",
                            "Semester " + sem.getSemesterNumber() + " subject " + eff + " is NON_CREDIT and must have 0.00 credits.",
                            HttpStatus.BAD_REQUEST);
                }
                if (cs.getRequirementType() == CurriculumRequirementType.ELECTIVE && cs.getElectiveGroupId() == null) {
                    throw new AppException(
                            "ELECTIVE_GROUP_REQUIRED",
                            "Semester " + sem.getSemesterNumber() + " elective subject " + eff + " must belong to an elective group.",
                            HttpStatus.BAD_REQUEST);
                }
                if (cs.getRequirementType() != CurriculumRequirementType.ELECTIVE && cs.getElectiveGroupId() != null) {
                    throw new AppException(
                            "ELECTIVE_GROUP_NOT_ALLOWED",
                            "Semester " + sem.getSemesterNumber() + " non-elective subject " + eff + " cannot reference an elective group.",
                            HttpStatus.BAD_REQUEST);
                }
                if (cs.getSourceCentralCsId() != null
                        && (decimalChanged(cs.getOfficialCredits(), cs.getCredits())
                        || decimalChanged(cs.getOfficialMaxMarks(), cs.getMaxMarks())
                        || decimalChanged(cs.getOfficialPassingMarks(), cs.getPassingMarks()))) {
                    boolean hasProvenance = cs.getCustomizationOrigin() == CustomizationOrigin.DEVIATION_AUTHORIZED
                            && deviationAuthorizationRepository.existsByCollegeIdAndCurriculumIdAndCurriculumSubjectIdAndStatus(
                                    collegeId, curriculum.getId(), cs.getId(), DeviationAuthorizationStatus.CONSUMED);
                    if (!hasProvenance) {
                        throw new AppException(
                                "UNSUPPORTED_OFFICIAL_DEVIATION",
                                "Semester " + sem.getSemesterNumber() + " subject " + eff + " has official value deviations without valid authorization provenance.",
                                HttpStatus.CONFLICT);
                    }
                }
            }
        }

        List<ElectiveFeasibilityValidator.ElectiveGroupCheckInput> checkInputs = new ArrayList<>();
        for (ElectiveGroup group : groups) {
            Semester sem = semesterMap.get(group.getSemesterId());
            String semLabel = sem != null ? "Semester " + sem.getSemesterNumber() : "Semester " + group.getSemesterId();
            List<BigDecimal> optionCredits = subjectsByGroup.getOrDefault(group.getId(), List.of())
                    .stream()
                    .map(CurriculumSubject::getCredits)
                    .toList();
            checkInputs.add(new ElectiveFeasibilityValidator.ElectiveGroupCheckInput(
                    semLabel,
                    group.getCode(),
                    group.getMinSelectCount(),
                    group.getMaxSelectCount(),
                    group.getRequiredCredits(),
                    optionCredits));
        }
        feasibilityValidator.validatePublicationGroups(checkInputs);
    }

    private static boolean decimalChanged(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return false;
        }
        if (a == null || b == null) {
            return true;
        }
        return a.compareTo(b) != 0;
    }
}
