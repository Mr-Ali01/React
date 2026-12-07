package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CourseSummaryResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCourseRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.University;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.UniversityRepository;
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
public class AcademicCourseService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final UniversityRepository universityRepository;
    private final AcademicMapper mapper;

    public AcademicCourseService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            UniversityRepository universityRepository,
            AcademicMapper mapper) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.universityRepository = universityRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<CourseSummaryResponse> listCourses(
            String search,
            AcademicRecordStatus status,
            CourseDegreeType degreeType,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.asc("code"), Sort.Order.asc("id")));

        Specification<Course> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (degreeType != null) {
                predicates.add(cb.equal(root.get("degreeType"), degreeType));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Course> coursePage = courseRepository.findAll(spec, pageable);
        List<Long> univIds = coursePage.getContent().stream()
                .map(Course::getSourceUniversityId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, University> univMap = new LinkedHashMap<>();
        if (!univIds.isEmpty()) {
            for (University u : universityRepository.findAllById(univIds)) {
                univMap.put(u.getId(), u);
            }
        }
        Page<CourseSummaryResponse> result = coursePage.map(c ->
                mapper.toCourseSummary(c, c.getSourceUniversityId() != null ? univMap.get(c.getSourceUniversityId()) : null));
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CourseDetailResponse getCourseDetail(Long courseId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Course course = courseRepository.findByIdAndCollegeId(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));
        List<Curriculum> curricula = curriculumRepository.findByCourseIdAndCollegeIdOrderByVersionNumberDesc(
                course.getId(), college.getId());
        University sourceUniv = course.getSourceUniversityId() != null
                ? universityRepository.findById(course.getSourceUniversityId()).orElse(null)
                : null;
        return mapper.toCourseDetail(course, sourceUniv, curricula);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CourseDetailResponse createCourse(CreateCourseRequest request, HttpServletRequest httpRequest) {
        tenantSupport.requireLockedEligibleCollege();
        throw new AppException(
                "CENTRAL_COURSE_ADOPTION_REQUIRED",
                "Direct blank course creation is retired. Please adopt an eligible course from your university's central catalog.",
                HttpStatus.FORBIDDEN);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CourseDetailResponse updateCourse(
            Long courseId,
            UpdateCourseRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                course.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Course has been modified by another administrator. Please refresh and retry.");

        String newCode = tenantSupport.normalizeRequiredCode(request.code());
        String newName = tenantSupport.normalizeRequiredText(request.name());

        if (course.getCentralCourseId() != null) {
            if (!course.getCode().equals(newCode)
                    || !course.getName().equals(newName)
                    || course.getDegreeType() != request.degreeType()
                    || !course.getDurationSemesters().equals(request.durationSemesters())) {
                throw new AppException(
                        "CENTRAL_COURSE_IDENTITY_LOCKED",
                        "Official identity fields (code, name, degreeType, durationSemesters) of an adopted central course cannot be modified.",
                        HttpStatus.CONFLICT);
            }
        }

        if (!course.getCode().equals(newCode)) {
            if (curriculumRepository.existsByCourseIdAndCollegeId(course.getId(), college.getId())) {
                throw new AppException(
                        "COURSE_CODE_LOCKED",
                        "Course code cannot be changed after curricula exist for this course.",
                        HttpStatus.CONFLICT);
            }
            if (courseRepository.existsByCollegeIdAndCodeAndIdNot(college.getId(), newCode, course.getId())) {
                throw new AppException(
                        "COURSE_CODE_ALREADY_EXISTS",
                        "A course with code '" + newCode + "' already exists in your college.",
                        HttpStatus.CONFLICT);
            }
        }

        course.setCode(newCode);
        course.setName(newName);
        course.setDegreeType(request.degreeType());
        course.setDurationSemesters(request.durationSemesters());

        Course saved = courseRepository.saveAndFlush(course);
        List<Curriculum> curricula = curriculumRepository.findByCourseIdAndCollegeIdOrderByVersionNumberDesc(
                saved.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("courseId", saved.getId());
        meta.put("code", saved.getCode());
        meta.put("version", saved.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_COURSE_UPDATED, college.getId(), httpRequest, meta);

        University sourceUniv = saved.getSourceUniversityId() != null
                ? universityRepository.findById(saved.getSourceUniversityId()).orElse(null)
                : null;
        return mapper.toCourseDetail(saved, sourceUniv, curricula);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CourseDetailResponse updateCourseStatus(
            Long courseId,
            UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                course.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Course has been modified by another administrator. Please refresh and retry.");

        if (course.getStatus() == request.status()) {
            throw new AppException(
                    "SAME_STATUS_NOOP",
                    "Course is already in status " + request.status() + ".",
                    HttpStatus.BAD_REQUEST);
        }

        AcademicRecordStatus previous = course.getStatus();
        course.setStatus(request.status());
        Course saved = courseRepository.saveAndFlush(course);
        List<Curriculum> curricula = curriculumRepository.findByCourseIdAndCollegeIdOrderByVersionNumberDesc(
                saved.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("courseId", saved.getId());
        meta.put("fromStatus", previous.name());
        meta.put("toStatus", saved.getStatus().name());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_COURSE_STATUS_CHANGED, college.getId(), httpRequest, meta);

        University sourceUniv = saved.getSourceUniversityId() != null
                ? universityRepository.findById(saved.getSourceUniversityId()).orElse(null)
                : null;
        return mapper.toCourseDetail(saved, sourceUniv, curricula);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deleteCourse(Long courseId, Long expectedVersion, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Course course = courseRepository.findByIdAndCollegeIdWithLock(courseId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                course.getVersion(),
                expectedVersion,
                "STALE_ACADEMIC_VERSION",
                "Course has been modified by another administrator. Please refresh and retry.");

        if (curriculumRepository.existsByCourseIdAndCollegeId(course.getId(), college.getId())) {
            throw new AppException(
                    "COURSE_HAS_CURRICULA",
                    "Course cannot be deleted while curriculum versions exist.",
                    HttpStatus.CONFLICT);
        }

        String deletedCode = course.getCode();
        courseRepository.delete(course);
        courseRepository.flush();

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("courseId", courseId);
        meta.put("code", deletedCode);
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_COURSE_DELETED, college.getId(), httpRequest, meta);
    }
}
