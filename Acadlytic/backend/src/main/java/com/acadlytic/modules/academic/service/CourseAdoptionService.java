package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.AdoptCourseRequest;
import com.acadlytic.modules.academic.dto.AdoptTemplateRequest;
import com.acadlytic.modules.academic.dto.CentralCatalogDiscoveryResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumSummaryResponse;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CentralCourse;
import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CentralCurriculum;
import com.acadlytic.modules.academic.entity.CentralCurriculumSubject;
import com.acadlytic.modules.academic.entity.CentralElectiveGroup;
import com.acadlytic.modules.academic.entity.CentralSemester;
import com.acadlytic.modules.academic.entity.CentralSubject;
import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.entity.University;
import com.acadlytic.modules.academic.repository.CentralCourseRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumRepository;
import com.acadlytic.modules.academic.repository.CentralCurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.CentralElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.CentralSemesterRepository;
import com.acadlytic.modules.academic.repository.CentralSubjectRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.academic.repository.UniversityRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CourseAdoptionService {

    private static final int MAX_SUBJECT_CODE_LENGTH = 32;

    private final AcademicTenantSupport tenantSupport;
    private final CentralAcademicCatalogService centralCatalogService;
    private final AcademicMapper academicMapper;
    private final UniversityRepository universityRepository;
    private final CentralCourseRepository centralCourseRepository;
    private final CentralSubjectRepository centralSubjectRepository;
    private final CentralCurriculumRepository centralCurriculumRepository;
    private final CentralSemesterRepository centralSemesterRepository;
    private final CentralElectiveGroupRepository centralElectiveGroupRepository;
    private final CentralCurriculumSubjectRepository centralCurriculumSubjectRepository;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final ElectiveGroupRepository electiveGroupRepository;
    private final SubjectRepository subjectRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;

    public CourseAdoptionService(
            AcademicTenantSupport tenantSupport,
            CentralAcademicCatalogService centralCatalogService,
            AcademicMapper academicMapper,
            UniversityRepository universityRepository,
            CentralCourseRepository centralCourseRepository,
            CentralSubjectRepository centralSubjectRepository,
            CentralCurriculumRepository centralCurriculumRepository,
            CentralSemesterRepository centralSemesterRepository,
            CentralElectiveGroupRepository centralElectiveGroupRepository,
            CentralCurriculumSubjectRepository centralCurriculumSubjectRepository,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            ElectiveGroupRepository electiveGroupRepository,
            SubjectRepository subjectRepository,
            CurriculumSubjectRepository curriculumSubjectRepository) {
        this.tenantSupport = tenantSupport;
        this.centralCatalogService = centralCatalogService;
        this.academicMapper = academicMapper;
        this.universityRepository = universityRepository;
        this.centralCourseRepository = centralCourseRepository;
        this.centralSubjectRepository = centralSubjectRepository;
        this.centralCurriculumRepository = centralCurriculumRepository;
        this.centralSemesterRepository = centralSemesterRepository;
        this.centralElectiveGroupRepository = centralElectiveGroupRepository;
        this.centralCurriculumSubjectRepository = centralCurriculumSubjectRepository;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.electiveGroupRepository = electiveGroupRepository;
        this.subjectRepository = subjectRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<CentralCatalogDiscoveryResponse> listAdoptableCentralCourses(
            String search, CourseDegreeType degreeType, String courseFamily) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        if (college.getUniversityId() == null) {
            throw new AppException(
                    "COLLEGE_UNIVERSITY_NOT_RECONCILED",
                    "Your college is not yet reconciled to an official university. Contact Acadlytic support.",
                    HttpStatus.CONFLICT);
        }
        University university = universityRepository.findById(college.getUniversityId())
                .orElseThrow(() -> new AppException(
                        "UNIVERSITY_NOT_FOUND",
                        "Assigned university was not found.",
                        HttpStatus.CONFLICT));
        if (university.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "UNIVERSITY_INACTIVE",
                    "Assigned university is currently inactive.",
                    HttpStatus.CONFLICT);
        }

        String cleanFamily = (courseFamily != null && !courseFamily.isBlank()) ? courseFamily.trim() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        List<CentralCourseOfferingScope> collegeScopes = List.of(
                CentralCourseOfferingScope.AFFILIATED_COLLEGE,
                CentralCourseOfferingScope.ALL);

        List<CentralCourse> courses = centralCourseRepository.search(
                        university.getId(),
                        AcademicRecordStatus.ACTIVE,
                        degreeType,
                        cleanFamily,
                        collegeScopes,
                        cleanSearch,
                        PageRequest.of(0, 500, Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"))))
                .getContent();

        List<CentralCatalogDiscoveryResponse> result = new ArrayList<>();
        for (CentralCourse course : courses) {
            List<CentralCurriculum> templates = centralCurriculumRepository
                    .findAllByCentralCourseIdAndStatusAndVerificationStatusOrderByVersionNumberDesc(
                            course.getId(),
                            CurriculumStatus.PUBLISHED,
                            CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);
            List<CentralCurriculumSummaryResponse> eligibleTemplates = new ArrayList<>();
            for (CentralCurriculum template : templates) {
                if (isStructurallyComplete(template)) {
                    eligibleTemplates.add(CentralAcademicCatalogService.toCurriculumSummary(template));
                }
            }
            boolean curriculumReady = !eligibleTemplates.isEmpty();
            boolean adopted = courseRepository.existsByCollegeIdAndCentralCourseId(
                    college.getId(), course.getId());
            result.add(new CentralCatalogDiscoveryResponse(
                    CentralAcademicCatalogService.toCourseResponse(course, curriculumReady, adopted),
                    eligibleTemplates));
        }
        return result;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CentralCurriculumDetailResponse previewCentralCurriculum(Long curriculumId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        if (college.getUniversityId() == null) {
            throw new AppException(
                    "COLLEGE_UNIVERSITY_NOT_RECONCILED",
                    "Your college is not yet reconciled to an official university. Contact Acadlytic support.",
                    HttpStatus.CONFLICT);
        }
        University university = universityRepository.findById(college.getUniversityId())
                .orElseThrow(() -> new AppException(
                        "UNIVERSITY_NOT_FOUND",
                        "Assigned university was not found.",
                        HttpStatus.CONFLICT));
        if (university.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "UNIVERSITY_INACTIVE",
                    "Assigned university is currently inactive.",
                    HttpStatus.CONFLICT);
        }

        CentralCurriculum centralCurriculum = centralCurriculumRepository.findById(curriculumId)
                .orElseThrow(() -> new AppException(
                        "CENTRAL_CURRICULUM_NOT_FOUND",
                        "Central curriculum template not found.",
                        HttpStatus.NOT_FOUND));
        CentralCourse centralCourse = centralCourseRepository.findById(centralCurriculum.getCentralCourseId())
                .orElseThrow(() -> new AppException(
                        "CENTRAL_COURSE_NOT_FOUND",
                        "Central course not found.",
                        HttpStatus.NOT_FOUND));

        if (!centralCourse.getUniversityId().equals(university.getId())) {
            throw new AppException(
                    "CENTRAL_COURSE_UNIVERSITY_MISMATCH",
                    "You can only preview curriculum templates belonging to your college's affiliated university.",
                    HttpStatus.FORBIDDEN);
        }
        if (centralCourse.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "CENTRAL_COURSE_INACTIVE",
                    "Only active central courses can be previewed for adoption.",
                    HttpStatus.CONFLICT);
        }
        if (!centralCourse.getOfferingScope().isCollegeAdoptable()) {
            throw new AppException(
                    "CENTRAL_COURSE_SCOPE_NOT_ADOPTABLE",
                    "This central course offering scope is not adoptable by affiliated colleges.",
                    HttpStatus.FORBIDDEN);
        }
        validateEligibleCentralTemplate(centralCourse, centralCurriculum);
        return centralCatalogService.getCentralCurriculumDetail(curriculumId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CourseDetailResponse adoptCourse(AdoptCourseRequest request, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        University university = requireActiveCollegeUniversityWithLock(college);

        CentralCourse centralCourse = centralCourseRepository.findByIdWithLock(request.centralCourseId())
                .orElseThrow(() -> new AppException(
                        "CENTRAL_COURSE_NOT_FOUND",
                        "Central course not found.",
                        HttpStatus.NOT_FOUND));
        if (!centralCourse.getUniversityId().equals(university.getId())) {
            throw new AppException(
                    "CENTRAL_COURSE_UNIVERSITY_MISMATCH",
                    "You can only adopt courses belonging to your college's affiliated university.",
                    HttpStatus.FORBIDDEN);
        }
        if (centralCourse.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "CENTRAL_COURSE_INACTIVE",
                    "Only active central courses can be adopted.",
                    HttpStatus.CONFLICT);
        }
        if (!centralCourse.getOfferingScope().isCollegeAdoptable()) {
            throw new AppException(
                    "CENTRAL_COURSE_SCOPE_NOT_ADOPTABLE",
                    "This central course offering scope is not adoptable by affiliated colleges.",
                    HttpStatus.FORBIDDEN);
        }

        CentralCurriculum centralCurriculum = centralCurriculumRepository.findByIdWithLock(request.centralCurriculumId())
                .orElseThrow(() -> new AppException(
                        "CENTRAL_CURRICULUM_NOT_FOUND",
                        "Central curriculum template not found.",
                        HttpStatus.NOT_FOUND));
        validateEligibleCentralTemplate(centralCourse, centralCurriculum);

        if (courseRepository.existsByCollegeIdAndCentralCourseId(college.getId(), centralCourse.getId())) {
            throw new AppException(
                    "CENTRAL_COURSE_ALREADY_ADOPTED",
                    "This central course has already been adopted by your college.",
                    HttpStatus.CONFLICT);
        }
        if (courseRepository.existsByCollegeIdAndCode(college.getId(), centralCourse.getCode())) {
            throw new AppException(
                    "COURSE_CODE_CONFLICT",
                    "A course with code '" + centralCourse.getCode() + "' already exists in this college.",
                    HttpStatus.CONFLICT);
        }

        Course course = new Course();
        course.setCollegeId(college.getId());
        course.setCode(centralCourse.getCode());
        course.setName(centralCourse.getName());
        course.setDegreeType(centralCourse.getDegreeType());
        course.setDurationSemesters(centralCourse.getDurationSemesters());
        course.setStatus(AcademicRecordStatus.ACTIVE);
        course.setCentralCourseId(centralCourse.getId());
        course.setSourceUniversityId(university.getId());
        course.setAdoptedAt(Instant.now());
        course = courseRepository.saveAndFlush(course);

        Curriculum adoptedCurriculum = materializeCentralCurriculum(
                college,
                course,
                centralCurriculum,
                centralCurriculum.getSchemeLabel());

        tenantSupport.recordAudit(
                AuditEventType.ACADEMIC_COURSE_ADOPTED,
                college.getId(),
                httpRequest,
                Map.of(
                        "courseId", course.getId(),
                        "centralCourseId", centralCourse.getId(),
                        "centralCurriculumId", centralCurriculum.getId(),
                        "curriculumId", adoptedCurriculum.getId(),
                        "universityId", university.getId()));

        List<Curriculum> curricula = curriculumRepository.findByCourseIdAndCollegeIdOrderByVersionNumberDesc(
                course.getId(), college.getId());
        return academicMapper.toCourseDetail(course, university, curricula);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumSummaryResponse adoptTemplate(
            Long courseId,
            AdoptTemplateRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        University university = requireActiveCollegeUniversityWithLock(college);

        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException(
                        "COURSE_NOT_FOUND",
                        "Course not found.",
                        HttpStatus.NOT_FOUND));
        if (course.getCentralCourseId() == null) {
            throw new AppException(
                    "COURSE_NOT_CENTRALLY_ADOPTED",
                    "Additional official templates can only be adopted into a centrally adopted course.",
                    HttpStatus.CONFLICT);
        }
        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "COURSE_INACTIVE",
                    "Cannot adopt a template into an inactive course.",
                    HttpStatus.CONFLICT);
        }

        CentralCourse centralCourse = centralCourseRepository.findByIdWithLock(course.getCentralCourseId())
                .orElseThrow(() -> new AppException(
                        "CENTRAL_COURSE_NOT_FOUND",
                        "Source central course not found.",
                        HttpStatus.NOT_FOUND));
        if (!centralCourse.getUniversityId().equals(university.getId())) {
            throw new AppException(
                    "CENTRAL_COURSE_UNIVERSITY_MISMATCH",
                    "Course source university does not match your college's affiliated university.",
                    HttpStatus.FORBIDDEN);
        }
        if (centralCourse.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "CENTRAL_COURSE_INACTIVE",
                    "Only active central courses can have templates adopted.",
                    HttpStatus.CONFLICT);
        }
        if (!centralCourse.getOfferingScope().isCollegeAdoptable()) {
            throw new AppException(
                    "CENTRAL_COURSE_SCOPE_NOT_ADOPTABLE",
                    "This central course offering scope is not adoptable by affiliated colleges.",
                    HttpStatus.FORBIDDEN);
        }

        CentralCurriculum centralCurriculum = centralCurriculumRepository.findByIdWithLock(request.centralCurriculumId())
                .orElseThrow(() -> new AppException(
                        "CENTRAL_CURRICULUM_NOT_FOUND",
                        "Central curriculum template not found.",
                        HttpStatus.NOT_FOUND));
        validateEligibleCentralTemplate(centralCourse, centralCurriculum);

        if (curriculumRepository.existsByCourseIdAndSourceCentralCurriculumIdAndClonedFromCurriculumIdIsNull(
                course.getId(), centralCurriculum.getId())) {
            throw new AppException(
                    "CENTRAL_TEMPLATE_ALREADY_ADOPTED",
                    "This central curriculum template has already been adopted for this course.",
                    HttpStatus.CONFLICT);
        }

        String label = request.versionLabel() != null && !request.versionLabel().trim().isEmpty()
                ? tenantSupport.normalizeRequiredText(request.versionLabel())
                : centralCurriculum.getSchemeLabel();

        Curriculum adoptedCurriculum = materializeCentralCurriculum(college, course, centralCurriculum, label);

        tenantSupport.recordAudit(
                AuditEventType.ACADEMIC_TEMPLATE_ADOPTED,
                college.getId(),
                httpRequest,
                Map.of(
                        "courseId", course.getId(),
                        "centralCourseId", centralCourse.getId(),
                        "centralCurriculumId", centralCurriculum.getId(),
                        "curriculumId", adoptedCurriculum.getId()));

        return academicMapper.toCurriculumSummary(adoptedCurriculum);
    }

    private University requireActiveCollegeUniversityWithLock(College college) {
        if (college.getUniversityId() == null) {
            throw new AppException(
                    "COLLEGE_UNIVERSITY_NOT_RECONCILED",
                    "Your college is not yet reconciled to an official university. Contact Acadlytic support.",
                    HttpStatus.CONFLICT);
        }
        University university = universityRepository.findByIdWithLock(college.getUniversityId())
                .orElseThrow(() -> new AppException(
                        "UNIVERSITY_NOT_FOUND",
                        "Assigned university was not found.",
                        HttpStatus.CONFLICT));
        if (university.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "UNIVERSITY_INACTIVE",
                    "Assigned university is currently inactive.",
                    HttpStatus.CONFLICT);
        }
        return university;
    }

    private void validateEligibleCentralTemplate(CentralCourse centralCourse, CentralCurriculum centralCurriculum) {
        if (!centralCurriculum.getCentralCourseId().equals(centralCourse.getId())) {
            throw new AppException(
                    "CENTRAL_TEMPLATE_COURSE_MISMATCH",
                    "The selected central curriculum template does not belong to the selected central course.",
                    HttpStatus.CONFLICT);
        }
        if (centralCurriculum.getStatus() != CurriculumStatus.PUBLISHED
                || centralCurriculum.getVerificationStatus() != CentralTemplateVerificationStatus.VERIFIED_OFFICIAL) {
            throw new AppException(
                    "CENTRAL_TEMPLATE_NOT_ELIGIBLE",
                    "Only verified and published central curriculum templates can be adopted.",
                    HttpStatus.CONFLICT);
        }
        centralCatalogService.validateCentralStructureComplete(centralCurriculum);
    }

    private boolean isStructurallyComplete(CentralCurriculum template) {
        try {
            centralCatalogService.validateCentralStructureComplete(template);
            return true;
        } catch (AppException ex) {
            return false;
        }
    }

    private Curriculum materializeCentralCurriculum(
            College college,
            Course course,
            CentralCurriculum centralCurriculum,
            String versionLabel) {
        int nextVersionNumber = curriculumRepository.findMaxVersionNumberByCourseIdAndCollegeId(
                course.getId(), college.getId()) + 1;

        Curriculum curriculum = new Curriculum();
        curriculum.setCollegeId(college.getId());
        curriculum.setCourseId(course.getId());
        curriculum.setVersionNumber(nextVersionNumber);
        curriculum.setVersionLabel(versionLabel);
        curriculum.setSnapshotCourseCode(course.getCode());
        curriculum.setSnapshotCourseName(course.getName());
        curriculum.setSnapshotDegreeType(course.getDegreeType());
        curriculum.setDurationSemesters(centralCurriculum.getDurationSemesters());
        curriculum.setStatus(CurriculumStatus.DRAFT);
        curriculum.setSourceCentralCurriculumId(centralCurriculum.getId());
        curriculum.setSourceSchemeLabel(centralCurriculum.getSchemeLabel());
        curriculum = curriculumRepository.saveAndFlush(curriculum);

        List<CentralSemester> centralSemesters = centralSemesterRepository
                .findAllByCentralCurriculumIdOrderBySemesterNumberAsc(centralCurriculum.getId());
        Map<Long, Semester> semesterMap = new HashMap<>();
        for (CentralSemester cs : centralSemesters) {
            Semester sem = new Semester();
            sem.setCollegeId(college.getId());
            sem.setCurriculumId(curriculum.getId());
            sem.setSemesterNumber(cs.getSemesterNumber());
            sem.setName(cs.getName());
            sem = semesterRepository.saveAndFlush(sem);
            semesterMap.put(cs.getId(), sem);
        }

        List<CentralElectiveGroup> centralGroups = centralElectiveGroupRepository
                .findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(centralCurriculum.getId());
        Map<Long, ElectiveGroup> groupMap = new HashMap<>();
        for (CentralElectiveGroup ceg : centralGroups) {
            Semester targetSem = semesterMap.get(ceg.getCentralSemesterId());
            if (targetSem == null) {
                throw new AppException(
                        "CENTRAL_TEMPLATE_CORRUPT",
                        "Central elective group references missing semester.",
                        HttpStatus.CONFLICT);
            }
            ElectiveGroup eg = new ElectiveGroup();
            eg.setCollegeId(college.getId());
            eg.setCurriculumId(curriculum.getId());
            eg.setSemesterId(targetSem.getId());
            eg.setCode(ceg.getCode());
            eg.setName(ceg.getName());
            eg.setMinSelectCount(ceg.getMinSelectCount());
            eg.setMaxSelectCount(ceg.getMaxSelectCount());
            eg.setRequiredCredits(ceg.getRequiredCredits());
            eg = electiveGroupRepository.saveAndFlush(eg);
            groupMap.put(ceg.getId(), eg);
        }

        List<CentralCurriculumSubject> centralAssignments = centralCurriculumSubjectRepository
                .findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(centralCurriculum.getId());
        for (CentralCurriculumSubject ccs : centralAssignments) {
            Semester targetSem = semesterMap.get(ccs.getCentralSemesterId());
            if (targetSem == null) {
                throw new AppException(
                        "CENTRAL_TEMPLATE_CORRUPT",
                        "Central subject assignment references missing semester.",
                        HttpStatus.CONFLICT);
            }
            ElectiveGroup targetGroup = ccs.getCentralElectiveGroupId() != null
                    ? groupMap.get(ccs.getCentralElectiveGroupId())
                    : null;

            CentralSubject centralSubject = centralSubjectRepository.findById(ccs.getCentralSubjectId())
                    .orElseThrow(() -> new AppException(
                            "CENTRAL_SUBJECT_NOT_FOUND",
                            "Referenced central subject " + ccs.getCentralSubjectId() + " was not found.",
                            HttpStatus.CONFLICT));

            Subject collegeSubject = resolveOrCreateCollegeSubject(college, centralSubject);

            CurriculumSubject cs = new CurriculumSubject();
            cs.setCollegeId(college.getId());
            cs.setCurriculumId(curriculum.getId());
            cs.setSemesterId(targetSem.getId());
            cs.setSubjectId(collegeSubject.getId());
            cs.setElectiveGroupId(targetGroup != null ? targetGroup.getId() : null);
            cs.setAssignmentCode(ccs.getOfficialAssignmentCode());
            cs.setSnapshotSubjectCode(collegeSubject.getCode());
            cs.setSnapshotSubjectName(collegeSubject.getName());
            cs.setUnitType(ccs.getUnitType());
            cs.setRequirementType(ccs.getRequirementType());
            cs.setCredits(ccs.getCredits());
            cs.setMaxMarks(ccs.getMaxMarks());
            cs.setPassingMarks(ccs.getPassingMarks());
            cs.setDisplayOrder(ccs.getDisplayOrder());
            cs.setSourceCentralCsId(ccs.getId());
            cs.setOfficialSubjectCode(centralSubject.getOfficialCode());
            cs.setOfficialSubjectName(centralSubject.getOfficialName());
            cs.setOfficialCredits(ccs.getCredits());
            cs.setOfficialMaxMarks(ccs.getMaxMarks());
            cs.setOfficialPassingMarks(ccs.getPassingMarks());
            cs.setIsMandatoryOfficial(Boolean.TRUE.equals(ccs.getIsMandatoryOfficial()));
            cs.setCustomizationOrigin(CustomizationOrigin.OFFICIAL_ADOPTED);
            curriculumSubjectRepository.save(cs);
        }

        return curriculumRepository.saveAndFlush(curriculum);
    }

    private Subject resolveOrCreateCollegeSubject(College college, CentralSubject centralSubject) {
        return subjectRepository.findByCollegeIdAndCentralSubjectId(college.getId(), centralSubject.getId())
                .orElseGet(() -> {
                    String candidateCode = centralSubject.getOfficialCode();
                    if (subjectRepository.existsByCollegeIdAndCode(college.getId(), candidateCode)) {
                        candidateCode = buildDeterministicAliasCode(college.getId(), centralSubject);
                    }
                    Subject subject = new Subject();
                    subject.setCollegeId(college.getId());
                    subject.setCode(candidateCode);
                    subject.setName(centralSubject.getOfficialName());
                    subject.setDefaultUnitType(centralSubject.getDefaultUnitType());
                    subject.setStatus(AcademicRecordStatus.ACTIVE);
                    subject.setCentralSubjectId(centralSubject.getId());
                    subject.setOfficialSubjectCode(centralSubject.getOfficialCode());
                    return subjectRepository.saveAndFlush(subject);
                });
    }

    private String buildDeterministicAliasCode(Long collegeId, CentralSubject centralSubject) {
        String suffix = "_" + centralSubject.getId();
        String base = centralSubject.getOfficialCode();
        int maxBaseLen = Math.max(1, MAX_SUBJECT_CODE_LENGTH - suffix.length());
        if (base.length() > maxBaseLen) {
            base = base.substring(0, maxBaseLen);
        }
        String candidate = base + suffix;
        int counter = 1;
        while (subjectRepository.existsByCollegeIdAndCode(collegeId, candidate)) {
            String seqSuffix = suffix + "_" + counter;
            int baseLen = Math.max(1, MAX_SUBJECT_CODE_LENGTH - seqSuffix.length());
            String trimmedBase = centralSubject.getOfficialCode().length() > baseLen
                    ? centralSubject.getOfficialCode().substring(0, baseLen)
                    : centralSubject.getOfficialCode();
            candidate = trimmedBase + seqSuffix;
            counter++;
        }
        return candidate;
    }
}
