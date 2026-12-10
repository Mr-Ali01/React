package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CurriculumCreditSummary;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.ElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.InlineCreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.InlineReplaceCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateElectiveGroupRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;
import com.acadlytic.modules.academic.entity.DeviationTargetField;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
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
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AcademicCurriculumConfigService {

    private final AcademicTenantSupport tenantSupport;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final ElectiveGroupRepository electiveGroupRepository;
    private final SubjectRepository subjectRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final AcademicCurriculumService curriculumService;
    private final AcademicDeviationService deviationService;
    private final CentralSubjectContributionService contributionService;
    private final AcademicMapper mapper;

    public AcademicCurriculumConfigService(
            AcademicTenantSupport tenantSupport,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            ElectiveGroupRepository electiveGroupRepository,
            SubjectRepository subjectRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            AcademicCurriculumService curriculumService,
            AcademicDeviationService deviationService,
            CentralSubjectContributionService contributionService,
            AcademicMapper mapper) {
        this.tenantSupport = tenantSupport;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.electiveGroupRepository = electiveGroupRepository;
        this.subjectRepository = subjectRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.curriculumService = curriculumService;
        this.deviationService = deviationService;
        this.contributionService = contributionService;
        this.mapper = mapper;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<ElectiveGroupResponse> createElectiveGroup(
            Long semesterId,
            CreateElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        validateElectiveGroupBounds(request.minSelectCount(), request.maxSelectCount());
        String code = tenantSupport.normalizeRequiredCode(request.code());
        if (electiveGroupRepository.existsBySemesterIdAndCodeAndCollegeId(semester.getId(), code, college.getId())) {
            throw new AppException(
                    "ELECTIVE_GROUP_CODE_ALREADY_EXISTS",
                    "Elective group code '" + code + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        ElectiveGroup group = new ElectiveGroup();
        group.setCollegeId(college.getId());
        group.setCurriculumId(curriculum.getId());
        group.setSemesterId(semester.getId());
        group.setCode(code);
        group.setName(tenantSupport.normalizeRequiredText(request.name()));
        group.setMinSelectCount(request.minSelectCount());
        group.setMaxSelectCount(request.maxSelectCount());
        group.setRequiredCredits(request.requiredCredits());

        ElectiveGroup savedGroup = electiveGroupRepository.saveAndFlush(group);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("electiveGroupId", savedGroup.getId());
        meta.put("action", "ELECTIVE_GROUP_CREATED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toElectiveGroupResponse(savedGroup),
                summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<ElectiveGroupResponse> updateElectiveGroup(
            Long semesterId,
            Long groupId,
            UpdateElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        ElectiveGroup group = electiveGroupRepository.findByIdAndCollegeId(groupId, college.getId())
                .filter(g -> g.getSemesterId().equals(semester.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Elective group not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                group.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Elective group has been modified. Please refresh and retry.");

        validateElectiveGroupBounds(request.minSelectCount(), request.maxSelectCount());
        String code = tenantSupport.normalizeRequiredCode(request.code());
        if (electiveGroupRepository.existsBySemesterIdAndCodeAndCollegeIdAndIdNot(
                semester.getId(), code, college.getId(), group.getId())) {
            throw new AppException(
                    "ELECTIVE_GROUP_CODE_ALREADY_EXISTS",
                    "Elective group code '" + code + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        group.setCode(code);
        group.setName(tenantSupport.normalizeRequiredText(request.name()));
        group.setMinSelectCount(request.minSelectCount());
        group.setMaxSelectCount(request.maxSelectCount());
        group.setRequiredCredits(request.requiredCredits());

        ElectiveGroup savedGroup = electiveGroupRepository.saveAndFlush(group);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("electiveGroupId", savedGroup.getId());
        meta.put("action", "ELECTIVE_GROUP_UPDATED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toElectiveGroupResponse(savedGroup),
                summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<Void> deleteElectiveGroup(
            Long semesterId,
            Long groupId,
            Long expectedCurriculumVersion,
            Long expectedVersion,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), expectedCurriculumVersion);

        ElectiveGroup group = electiveGroupRepository.findByIdAndCollegeId(groupId, college.getId())
                .filter(g -> g.getSemesterId().equals(semester.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Elective group not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                group.getVersion(),
                expectedVersion,
                "STALE_ACADEMIC_VERSION",
                "Elective group has been modified. Please refresh and retry.");

        if (curriculumSubjectRepository.existsByElectiveGroupIdAndCollegeId(group.getId(), college.getId())) {
            throw new AppException(
                    "ELECTIVE_GROUP_IN_USE",
                    "Elective group cannot be deleted while subject assignments reference it.",
                    HttpStatus.CONFLICT);
        }

        electiveGroupRepository.delete(group);
        electiveGroupRepository.flush();
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("electiveGroupId", groupId);
        meta.put("action", "ELECTIVE_GROUP_DELETED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(updatedCurriculum.getId(), updatedCurriculum.getVersion(), null, summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<CurriculumSubjectResponse> assignSubject(
            Long semesterId,
            CreateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        // Canonical lock order: College -> Course (N/A) -> Curriculum -> Subject
        Subject catalogSubject = subjectRepository.findByIdAndCollegeIdWithLock(request.subjectId(), college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Catalog subject not found.", HttpStatus.NOT_FOUND));

        if (catalogSubject.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "SUBJECT_INACTIVE",
                    "Cannot assign an inactive catalog subject to a curriculum.",
                    HttpStatus.CONFLICT);
        }

        if (curriculumSubjectRepository.existsBySemesterIdAndSubjectIdAndCollegeId(
                semester.getId(), catalogSubject.getId(), college.getId())) {
            throw new AppException(
                    "SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER",
                    "Subject '" + catalogSubject.getCode() + "' is already assigned to this semester.",
                    HttpStatus.CONFLICT);
        }

        String assignmentCode = tenantSupport.normalizeNullableCode(request.assignmentCode());
        String assignmentName = tenantSupport.normalizeNullableText(request.assignmentName());
        String candidateEffectiveCode = assignmentCode != null ? assignmentCode : catalogSubject.getCode();
        if (curriculumSubjectRepository.existsBySemesterIdAndEffectiveCodeAndCollegeId(
                semester.getId(), candidateEffectiveCode, college.getId())) {
            throw new AppException(
                    "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                    "Effective subject code '" + candidateEffectiveCode + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        validateCreditsAndMarks(request.requirementType(), request.credits(), request.maxMarks(), request.passingMarks());
        Long validatedGroupId = validateAndResolveElectiveGroup(
                request.requirementType(), request.electiveGroupId(), semester.getId(), college.getId());

        CurriculumSubject cs = new CurriculumSubject();
        cs.setCollegeId(college.getId());
        cs.setCurriculumId(curriculum.getId());
        cs.setSemesterId(semester.getId());
        cs.setSubjectId(catalogSubject.getId());
        cs.setElectiveGroupId(validatedGroupId);
        cs.setAssignmentCode(assignmentCode);
        cs.setAssignmentName(assignmentName);
        cs.setSnapshotSubjectCode(catalogSubject.getCode());
        cs.setSnapshotSubjectName(catalogSubject.getName());
        cs.setUnitType(request.unitType());
        cs.setRequirementType(request.requirementType());
        cs.setCredits(request.credits());
        cs.setMaxMarks(request.maxMarks());
        cs.setPassingMarks(request.passingMarks());
        cs.setDisplayOrder(request.displayOrder());

        CurriculumSubject savedCs = curriculumSubjectRepository.saveAndFlush(cs);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("assignmentId", savedCs.getId());
        meta.put("subjectId", catalogSubject.getId());
        meta.put("effectiveCode", savedCs.getEffectiveCode());
        meta.put("action", "SUBJECT_ASSIGNED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toCurriculumSubjectResponse(savedCs),
                summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<CurriculumSubjectResponse> createAndAssignSubject(
            Long semesterId,
            InlineCreateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        String subjectCode = tenantSupport.normalizeRequiredCode(request.subjectCode());
        String subjectName = tenantSupport.normalizeRequiredText(request.subjectName());
        if (subjectRepository.existsByCollegeIdAndCode(college.getId(), subjectCode)) {
            throw new AppException(
                    "SUBJECT_CODE_ALREADY_EXISTS",
                    "A subject with code '" + subjectCode + "' already exists in your college.",
                    HttpStatus.CONFLICT);
        }

        String assignmentCode = tenantSupport.normalizeNullableCode(request.assignmentCode());
        String assignmentName = tenantSupport.normalizeNullableText(request.assignmentName());
        String candidateEffectiveCode = assignmentCode != null ? assignmentCode : subjectCode;
        if (curriculumSubjectRepository.existsBySemesterIdAndEffectiveCodeAndCollegeId(
                semester.getId(), candidateEffectiveCode, college.getId())) {
            throw new AppException(
                    "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                    "Effective subject code '" + candidateEffectiveCode + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        validateCreditsAndMarks(request.requirementType(), request.credits(), request.maxMarks(), request.passingMarks());
        Long validatedGroupId = validateAndResolveElectiveGroup(
                request.requirementType(), request.electiveGroupId(), semester.getId(), college.getId());

        Subject localSubject = new Subject();
        localSubject.setCollegeId(college.getId());
        localSubject.setCode(subjectCode);
        localSubject.setName(subjectName);
        localSubject.setDefaultUnitType(request.defaultUnitType());
        localSubject.setStatus(AcademicRecordStatus.ACTIVE);
        Subject savedSubject = subjectRepository.saveAndFlush(localSubject);

        CurriculumSubject cs = new CurriculumSubject();
        cs.setCollegeId(college.getId());
        cs.setCurriculumId(curriculum.getId());
        cs.setSemesterId(semester.getId());
        cs.setSubjectId(savedSubject.getId());
        cs.setElectiveGroupId(validatedGroupId);
        cs.setAssignmentCode(assignmentCode);
        cs.setAssignmentName(assignmentName);
        cs.setSnapshotSubjectCode(savedSubject.getCode());
        cs.setSnapshotSubjectName(savedSubject.getName());
        cs.setUnitType(request.unitType());
        cs.setRequirementType(request.requirementType());
        cs.setCredits(request.credits());
        cs.setMaxMarks(request.maxMarks());
        cs.setPassingMarks(request.passingMarks());
        cs.setDisplayOrder(request.displayOrder());

        CurriculumSubject savedCs = curriculumSubjectRepository.saveAndFlush(cs);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        contributionService.suggestGlobalSubjectIfAbsent(savedSubject, httpRequest);

        Map<String, Object> subjectMeta = new LinkedHashMap<>();
        subjectMeta.put("subjectId", savedSubject.getId());
        subjectMeta.put("code", savedSubject.getCode());
        subjectMeta.put("defaultUnitType", savedSubject.getDefaultUnitType().name());
        subjectMeta.put("inlineCurriculumId", updatedCurriculum.getId());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_CREATED, college.getId(), httpRequest, subjectMeta);

        Map<String, Object> assignMeta = new LinkedHashMap<>();
        assignMeta.put("curriculumId", updatedCurriculum.getId());
        assignMeta.put("assignmentId", savedCs.getId());
        assignMeta.put("subjectId", savedSubject.getId());
        assignMeta.put("effectiveCode", savedCs.getEffectiveCode());
        assignMeta.put("action", "SUBJECT_INLINE_CREATED_AND_ASSIGNED");
        assignMeta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, assignMeta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toCurriculumSubjectResponse(savedCs),
                summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<CurriculumSubjectResponse> updateAssignment(
            Long semesterId,
            Long assignmentId,
            UpdateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        CurriculumSubject cs = curriculumSubjectRepository.findByIdAndCollegeId(assignmentId, college.getId())
                .filter(existing -> existing.getSemesterId().equals(semester.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum subject assignment not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                cs.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Subject assignment has been modified. Please refresh and retry.");

        if (request.replacementSubjectId() != null && !request.replacementSubjectId().equals(cs.getSubjectId())) {
            Subject replacement = subjectRepository.findByIdAndCollegeIdWithLock(request.replacementSubjectId(), college.getId())
                    .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Replacement catalog subject not found.", HttpStatus.NOT_FOUND));
            if (replacement.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException(
                        "SUBJECT_INACTIVE",
                        "Cannot replace with an inactive catalog subject.",
                        HttpStatus.CONFLICT);
            }
            if (curriculumSubjectRepository.existsBySemesterIdAndSubjectIdAndCollegeIdAndIdNot(
                    semester.getId(), replacement.getId(), college.getId(), cs.getId())) {
                throw new AppException(
                        "SUBJECT_ALREADY_ASSIGNED_TO_SEMESTER",
                        "Subject '" + replacement.getCode() + "' is already assigned to this semester.",
                        HttpStatus.CONFLICT);
            }
            applySubjectReplacement(cs, replacement);
        }

        String assignmentCode = tenantSupport.normalizeNullableCode(request.assignmentCode());
        String assignmentName = tenantSupport.normalizeNullableText(request.assignmentName());
        String candidateEffectiveCode = assignmentCode != null ? assignmentCode : cs.getSnapshotSubjectCode();
        if (curriculumSubjectRepository.existsBySemesterIdAndEffectiveCodeAndCollegeIdAndIdNot(
                semester.getId(), candidateEffectiveCode, college.getId(), cs.getId())) {
            throw new AppException(
                    "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                    "Effective subject code '" + candidateEffectiveCode + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        validateCreditsAndMarks(request.requirementType(), request.credits(), request.maxMarks(), request.passingMarks());
        Long validatedGroupId = validateAndResolveElectiveGroup(
                request.requirementType(), request.electiveGroupId(), semester.getId(), college.getId());

        cs.setAssignmentCode(assignmentCode);
        cs.setAssignmentName(assignmentName);
        cs.setUnitType(request.unitType());
        cs.setRequirementType(request.requirementType());
        cs.setElectiveGroupId(validatedGroupId);
        cs.setCredits(request.credits());
        cs.setMaxMarks(request.maxMarks());
        cs.setPassingMarks(request.passingMarks());
        cs.setDisplayOrder(request.displayOrder());

        CurriculumSubject savedCs = curriculumSubjectRepository.saveAndFlush(cs);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("assignmentId", savedCs.getId());
        meta.put("effectiveCode", savedCs.getEffectiveCode());
        meta.put("action", "SUBJECT_ASSIGNMENT_UPDATED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toCurriculumSubjectResponse(savedCs),
                summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<CurriculumSubjectResponse> replaceAssignmentWithNewSubject(
            Long semesterId,
            Long assignmentId,
            InlineReplaceCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), request.expectedCurriculumVersion());

        CurriculumSubject cs = curriculumSubjectRepository.findByIdAndCollegeId(assignmentId, college.getId())
                .filter(existing -> existing.getSemesterId().equals(semester.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum subject assignment not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                cs.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Subject assignment has been modified. Please refresh and retry.");

        String subjectCode = tenantSupport.normalizeRequiredCode(request.subjectCode());
        String subjectName = tenantSupport.normalizeRequiredText(request.subjectName());
        if (subjectRepository.existsByCollegeIdAndCode(college.getId(), subjectCode)) {
            throw new AppException(
                    "SUBJECT_CODE_ALREADY_EXISTS",
                    "A subject with code '" + subjectCode + "' already exists in your college.",
                    HttpStatus.CONFLICT);
        }

        Subject localSubject = new Subject();
        localSubject.setCollegeId(college.getId());
        localSubject.setCode(subjectCode);
        localSubject.setName(subjectName);
        localSubject.setDefaultUnitType(request.defaultUnitType());
        localSubject.setStatus(AcademicRecordStatus.ACTIVE);
        Subject savedSubject = subjectRepository.saveAndFlush(localSubject);

        applySubjectReplacement(cs, savedSubject);

        String assignmentCode = tenantSupport.normalizeNullableCode(request.assignmentCode());
        String assignmentName = tenantSupport.normalizeNullableText(request.assignmentName());
        String candidateEffectiveCode = assignmentCode != null ? assignmentCode : savedSubject.getCode();
        if (curriculumSubjectRepository.existsBySemesterIdAndEffectiveCodeAndCollegeIdAndIdNot(
                semester.getId(), candidateEffectiveCode, college.getId(), cs.getId())) {
            throw new AppException(
                    "EFFECTIVE_SUBJECT_CODE_CONFLICT",
                    "Effective subject code '" + candidateEffectiveCode + "' already exists in this semester.",
                    HttpStatus.CONFLICT);
        }

        validateCreditsAndMarks(request.requirementType(), request.credits(), request.maxMarks(), request.passingMarks());
        Long validatedGroupId = validateAndResolveElectiveGroup(
                request.requirementType(), request.electiveGroupId(), semester.getId(), college.getId());

        cs.setAssignmentCode(assignmentCode);
        cs.setAssignmentName(assignmentName);
        cs.setUnitType(request.unitType());
        cs.setRequirementType(request.requirementType());
        cs.setElectiveGroupId(validatedGroupId);
        cs.setCredits(request.credits());
        cs.setMaxMarks(request.maxMarks());
        cs.setPassingMarks(request.passingMarks());
        cs.setDisplayOrder(request.displayOrder());

        CurriculumSubject savedCs = curriculumSubjectRepository.saveAndFlush(cs);
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        contributionService.suggestGlobalSubjectIfAbsent(savedSubject, httpRequest);

        Map<String, Object> subjectMeta = new LinkedHashMap<>();
        subjectMeta.put("subjectId", savedSubject.getId());
        subjectMeta.put("code", savedSubject.getCode());
        subjectMeta.put("defaultUnitType", savedSubject.getDefaultUnitType().name());
        subjectMeta.put("inlineReplaceAssignmentId", savedCs.getId());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_SUBJECT_CREATED, college.getId(), httpRequest, subjectMeta);

        Map<String, Object> assignMeta = new LinkedHashMap<>();
        assignMeta.put("curriculumId", updatedCurriculum.getId());
        assignMeta.put("assignmentId", savedCs.getId());
        assignMeta.put("subjectId", savedSubject.getId());
        assignMeta.put("effectiveCode", savedCs.getEffectiveCode());
        assignMeta.put("action", "SUBJECT_ASSIGNMENT_REPLACED_INLINE");
        assignMeta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, assignMeta);

        return new CurriculumMutationResponse<>(
                updatedCurriculum.getId(),
                updatedCurriculum.getVersion(),
                mapper.toCurriculumSubjectResponse(savedCs),
                summary);
    }

    private static void applySubjectReplacement(CurriculumSubject cs, Subject replacement) {
        cs.setSubjectId(replacement.getId());
        cs.setSnapshotSubjectCode(replacement.getCode());
        cs.setSnapshotSubjectName(replacement.getName());
        if (cs.getSourceCentralCsId() != null && cs.getCustomizationOrigin() == CustomizationOrigin.OFFICIAL_ADOPTED) {
            cs.setCustomizationOrigin(CustomizationOrigin.DEVIATION_AUTHORIZED);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CurriculumMutationResponse<Void> removeAssignment(
            Long semesterId,
            Long assignmentId,
            Long expectedCurriculumVersion,
            Long expectedVersion,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Semester semester = semesterRepository.findByIdAndCollegeId(semesterId, college.getId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = lockEditableDraftCurriculum(
                semester.getCurriculumId(), college.getId(), expectedCurriculumVersion);

        CurriculumSubject cs = curriculumSubjectRepository.findByIdAndCollegeId(assignmentId, college.getId())
                .filter(existing -> existing.getSemesterId().equals(semester.getId()))
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Curriculum subject assignment not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                cs.getVersion(),
                expectedVersion,
                "STALE_ACADEMIC_VERSION",
                "Subject assignment has been modified. Please refresh and retry.");

        curriculumSubjectRepository.delete(cs);
        curriculumSubjectRepository.flush();
        Curriculum updatedCurriculum = tenantSupport.touchAndFlushCurriculum(curriculum);
        CurriculumCreditSummary summary = curriculumService.buildCreditSummary(updatedCurriculum.getId(), college.getId());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("curriculumId", updatedCurriculum.getId());
        meta.put("assignmentId", assignmentId);
        meta.put("action", "SUBJECT_ASSIGNMENT_REMOVED");
        meta.put("curriculumVersion", updatedCurriculum.getVersion());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_CURRICULUM_STRUCTURE_UPDATED, college.getId(), httpRequest, meta);

        return new CurriculumMutationResponse<>(updatedCurriculum.getId(), updatedCurriculum.getVersion(), null, summary);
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

    private static void validateElectiveGroupBounds(Integer minSelectCount, Integer maxSelectCount) {
        if (maxSelectCount < minSelectCount) {
            throw new AppException(
                    "VALIDATION_ERROR",
                    "Maximum selection count must be greater than or equal to minimum selection count.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static void validateCreditsAndMarks(
            CurriculumRequirementType requirementType,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passingMarks) {
        if (requirementType == CurriculumRequirementType.NON_CREDIT && credits.compareTo(BigDecimal.ZERO) != 0) {
            throw new AppException(
                    "INVALID_NON_CREDIT_VALUE",
                    "NON_CREDIT assignments must have 0.00 credits.",
                    HttpStatus.BAD_REQUEST);
        }
        if (passingMarks != null && maxMarks == null) {
            throw new AppException(
                    "MAX_MARKS_REQUIRED",
                    "Maximum marks are required when passing marks are specified.",
                    HttpStatus.BAD_REQUEST);
        }
        if (maxMarks != null) {
            if (maxMarks.compareTo(BigDecimal.ZERO) <= 0) {
                throw new AppException(
                        "INVALID_MARKS_RANGE",
                        "Maximum marks must be positive.",
                        HttpStatus.BAD_REQUEST);
            }
            if (passingMarks != null && (passingMarks.compareTo(BigDecimal.ZERO) < 0 || passingMarks.compareTo(maxMarks) > 0)) {
                throw new AppException(
                        "INVALID_MARKS_RANGE",
                        "Passing marks must be non-negative and must not exceed maximum marks.",
                        HttpStatus.BAD_REQUEST);
            }
        }
    }

    private Long validateAndResolveElectiveGroup(
            CurriculumRequirementType requirementType,
            Long electiveGroupId,
            Long semesterId,
            Long collegeId) {
        if (requirementType == CurriculumRequirementType.ELECTIVE) {
            if (electiveGroupId == null) {
                throw new AppException(
                        "ELECTIVE_GROUP_REQUIRED",
                        "An elective group is required for ELECTIVE assignments.",
                        HttpStatus.BAD_REQUEST);
            }
            // Tenant-scoped lookup BEFORE checking semester membership (non-disclosing 404 for cross-tenant)
            ElectiveGroup group = electiveGroupRepository.findByIdAndCollegeId(electiveGroupId, collegeId)
                    .orElseThrow(() -> new AppException(
                            "RESOURCE_NOT_FOUND",
                            "Elective group not found.",
                            HttpStatus.NOT_FOUND));
            if (!group.getSemesterId().equals(semesterId)) {
                throw new AppException(
                        "ELECTIVE_GROUP_SEMESTER_MISMATCH",
                        "Elective group does not belong to the target semester.",
                        HttpStatus.BAD_REQUEST);
            }
            return group.getId();
        }
        if (electiveGroupId != null) {
            throw new AppException(
                    "ELECTIVE_GROUP_NOT_ALLOWED",
                    "Elective group cannot be assigned to CORE or NON_CREDIT subjects.",
                    HttpStatus.BAD_REQUEST);
        }
        return null;
    }
}
