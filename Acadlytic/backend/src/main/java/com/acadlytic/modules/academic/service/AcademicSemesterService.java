package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CurriculumCreditSummary;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.SemesterCreditSummary;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.UpdateSemesterRequest;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AcademicSemesterService {

    private final AcademicTenantSupport tenantSupport;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final ElectiveGroupRepository electiveGroupRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final AcademicCurriculumService curriculumService;

    public AcademicSemesterService(
            AcademicTenantSupport tenantSupport,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            ElectiveGroupRepository electiveGroupRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            AcademicCurriculumService curriculumService) {
        this.tenantSupport = tenantSupport;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.electiveGroupRepository = electiveGroupRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.curriculumService = curriculumService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<SemesterDetailResponse> createSemester(
            Long curriculumId,
            CreateSemesterRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Curriculum curriculum = lockEditableDraftCurriculum(
                curriculumId, college.getId(), request.expectedCurriculumVersion());

        validateSemesterNumberInBounds(request.semesterNumber(), curriculum.getDurationSemesters());
        if (semesterRepository.existsByCurriculumIdAndSemesterNumberAndCollegeId(
                curriculum.getId(), request.semesterNumber(), college.getId())) {
            throw new AppException(
                    "SEMESTER_NUMBER_ALREADY_EXISTS",
                    "Semester " + request.semesterNumber() + " already exists in this curriculum.",
                    HttpStatus.CONFLICT);
        }

        Semester semester = new Semester();
        semester.setCollegeId(college.getId());
        semester.setCurriculumId(curriculum.getId());
        semester.setSemesterNumber(request.semesterNumber());
        semester.setName(tenantSupport.normalizeRequiredText(request.name()));

        Semester savedSemester = semesterRepository.saveAndFlush(semester);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("semesterId", savedSemester.getId());
        meta.put("action", "SEMESTER_CREATED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        SemesterDetailResponse dto = new SemesterDetailResponse(
                savedSemester.getId(),
                savedSemester.getCurriculumId(),
                savedSemester.getSemesterNumber(),
                savedSemester.getName(),
                savedSemester.getVersion(),
                savedSemester.getCreatedAt(),
                savedSemester.getUpdatedAt(),
                List.of(),
                List.of(),
                new SemesterCreditSummary(
                        new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), new BigDecimal("0.00")));

        return new CurriculumMutationResponse<>(updatedCurriculum.getId(), updatedCurriculum.getVersion(), dto, summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<SemesterDetailResponse> updateSemester(
            Long curriculumId,
            Long semesterId,
            UpdateSemesterRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Curriculum curriculum = lockEditableDraftCurriculum(
                curriculumId, college.getId(), request.expectedCurriculumVersion());

        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .filter(s -> s.getCurriculumId().equals(curriculum.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                semester.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Semester has been modified. Please refresh and retry.");

        validateSemesterNumberInBounds(request.semesterNumber(), curriculum.getDurationSemesters());
        if (semesterRepository.existsByCurriculumIdAndSemesterNumberAndCollegeIdAndIdNot(
                curriculum.getId(), request.semesterNumber(), college.getId(), semester.getId())) {
            throw new AppException(
                    "SEMESTER_NUMBER_ALREADY_EXISTS",
                    "Semester " + request.semesterNumber() + " already exists in this curriculum.",
                    HttpStatus.CONFLICT);
        }

        semester.setSemesterNumber(request.semesterNumber());
        semester.setName(tenantSupport.normalizeRequiredText(request.name()));

        Semester savedSemester = semesterRepository.saveAndFlush(semester);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("semesterId", savedSemester.getId());
        meta.put("action", "SEMESTER_UPDATED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        SemesterDetailResponse dto = new SemesterDetailResponse(
                savedSemester.getId(),
                savedSemester.getCurriculumId(),
                savedSemester.getSemesterNumber(),
                savedSemester.getName(),
                savedSemester.getVersion(),
                savedSemester.getCreatedAt(),
                savedSemester.getUpdatedAt(),
                List.of(),
                List.of(),
                null);

        return new CurriculumMutationResponse<>(updatedCurriculum.getId(), updatedCurriculum.getVersion(), dto, summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<Void> deleteSemester(
            Long curriculumId,
            Long semesterId,
            Long expectedCurriculumVersion,
            Long expectedVersion,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Curriculum curriculum = lockEditableDraftCurriculum(
                curriculumId, college.getId(), expectedCurriculumVersion);

        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .filter(s -> s.getCurriculumId().equals(curriculum.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                semester.getVersion(),
                expectedVersion,
                "STALE_ACADEMIC_VERSION",
                "Semester has been modified. Please refresh and retry.");

        if (curriculum.getSourceCentralCurriculumId() != null) {
            throw new AppException(
                    "MANDATORY_OFFICIAL_REQUIREMENT",
                    "Semesters of a centrally adopted curriculum cannot be deleted.",
                    HttpStatus.CONFLICT);
        }

        if (curriculumSubjectRepository.existsBySemesterIdAndCollegeId(semester.getId(), college.getId())
                || electiveGroupRepository.existsBySemesterIdAndCollegeId(semester.getId(), college.getId())) {
            throw new AppException(
                    "SEMESTER_IN_USE",
                    "Semester cannot be deleted while elective groups or subject assignments exist.",
                    HttpStatus.CONFLICT);
        }

        semesterRepository.delete(semester);
        semesterRepository.flush();
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("semesterId", semesterId);
        meta.put("action", "SEMESTER_DELETED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(updatedCurriculum.getId(), updatedCurriculum.getVersion(), null, summary);
    }

    private Curriculum lockEditableDraftCurriculum(Long curriculumId, Long collegeId, Long expectedVersion) {
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(curriculumId, collegeId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum not found.", HttpStatus.NOT_FOUND));
        if (curriculum.getStatus() != CurriculumStatus.DRAFT) {
            throw new AppException(
                    "CURRICULUM_IMMUTABLE",
                    "Only DRAFT curricula can be modified.",
                    HttpStatus.CONFLICT);
        }
        tenantSupport.verifyExpectedVersion(
                curriculum.getVersion(),
                expectedVersion,
                "STALE_CURRICULUM_VERSION",
                "Curriculum has been modified by another administrator. Please refresh and retry.");
        return curriculum;
    }

    private static void validateSemesterNumberInBounds(Integer semesterNumber, Integer durationSemesters) {
        if (semesterNumber < 1 || semesterNumber > durationSemesters) {
            throw new AppException(
                    "VALIDATION_ERROR",
                    "Semester number must be between 1 and curriculum duration (" + durationSemesters + ").",
                    HttpStatus.BAD_REQUEST);
        }
    }
}
