package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.students.dto.AllocateSemesterSubjectsRequest;
import com.acadlytic.modules.students.dto.SemesterAllocationPreviewResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.dto.StudentSubjectAllocationResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.ElectiveSelectionStatus;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentSemesterEnrollment;
import com.acadlytic.modules.students.entity.StudentSubjectAllocation;
import com.acadlytic.modules.students.entity.SubjectAllocationSource;
import com.acadlytic.modules.students.entity.SubjectAllocationStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentSubjectAllocationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class StudentSubjectAllocationService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseBatchRepository batchRepository;
    private final CurriculumRepository curriculumRepository;
    private final SemesterRepository semesterRepository;
    private final ElectiveGroupRepository electiveGroupRepository;
    private final CurriculumSubjectRepository curriculumSubjectRepository;
    private final AcademicYearRepository academicYearRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    private final StudentSubjectAllocationRepository subjectAllocationRepository;

    public StudentSubjectAllocationService(
            AcademicTenantSupport tenantSupport,
            CourseBatchRepository batchRepository,
            CurriculumRepository curriculumRepository,
            SemesterRepository semesterRepository,
            ElectiveGroupRepository electiveGroupRepository,
            CurriculumSubjectRepository curriculumSubjectRepository,
            AcademicYearRepository academicYearRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentSemesterEnrollmentRepository semesterEnrollmentRepository,
            StudentSubjectAllocationRepository subjectAllocationRepository) {
        this.tenantSupport = tenantSupport;
        this.batchRepository = batchRepository;
        this.curriculumRepository = curriculumRepository;
        this.semesterRepository = semesterRepository;
        this.electiveGroupRepository = electiveGroupRepository;
        this.curriculumSubjectRepository = curriculumSubjectRepository;
        this.academicYearRepository = academicYearRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.semesterEnrollmentRepository = semesterEnrollmentRepository;
        this.subjectAllocationRepository = subjectAllocationRepository;
    }

    @Transactional(readOnly = true)
    public SemesterAllocationPreviewResponse previewSemesterAllocation(Long batchId, int semesterNumber) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        CourseBatch batch = batchRepository.findByIdAndCollegeId(batchId, collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(batch.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum for batch not found.", HttpStatus.NOT_FOUND));
        Semester semester = findSemesterByNumber(curriculum.getId(), collegeId, semesterNumber);

        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(semester.getId(), collegeId);
        List<ElectiveGroup> groups = electiveGroupRepository
                .findBySemesterIdAndCollegeIdOrderByCodeAsc(semester.getId(), collegeId);

        List<SemesterAllocationPreviewResponse.PreviewSubjectItem> mandatory = new ArrayList<>();
        Map<Long, List<SemesterAllocationPreviewResponse.PreviewSubjectItem>> groupOptions = new LinkedHashMap<>();
        for (ElectiveGroup group : groups) {
            groupOptions.put(group.getId(), new ArrayList<>());
        }
        for (CurriculumSubject subject : subjects) {
            SemesterAllocationPreviewResponse.PreviewSubjectItem item = toPreviewItem(subject);
            if (subject.getElectiveGroupId() == null) {
                mandatory.add(item);
            } else {
                groupOptions.computeIfAbsent(subject.getElectiveGroupId(), k -> new ArrayList<>()).add(item);
            }
        }

        List<SemesterAllocationPreviewResponse.PreviewElectiveGroup> previewGroups = groups.stream()
                .map(group -> new SemesterAllocationPreviewResponse.PreviewElectiveGroup(
                        group.getId(),
                        group.getCode(),
                        group.getName(),
                        group.getMinSelectCount(),
                        group.getMaxSelectCount(),
                        group.getRequiredCredits(),
                        groupOptions.getOrDefault(group.getId(), List.of())))
                .toList();

        return new SemesterAllocationPreviewResponse(
                batch.getId(),
                batch.getCode(),
                curriculum.getId(),
                curriculum.getVersionNumber(),
                curriculum.getVersionLabel(),
                semester.getId(),
                semester.getSemesterNumber(),
                semester.getName(),
                mandatory,
                previewGroups);
    }

    @Transactional(readOnly = true)
    public List<StudentSemesterEnrollmentResponse> listEnrollmentSemesters(Long enrollmentId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        enrollmentRepository.findByIdAndCollegeId(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        List<StudentSemesterEnrollment> semesters = semesterEnrollmentRepository
                .findByCollegeIdAndEnrollmentIdOrderBySemesterNumberAsc(collegeId, enrollmentId);

        return semesters.stream()
                .map(se -> toSemesterResponse(se,
                        subjectAllocationRepository.findByCollegeIdAndSemesterEnrollmentIdOrderByIdAsc(
                                collegeId, se.getId())))
                .toList();
    }

    @Transactional
    public StudentSemesterEnrollmentResponse allocateInitialSemesterSubjects(
            Long collegeId,
            StudentEnrollment enrollment,
            Curriculum curriculum,
            Semester semester,
            AcademicYear academicYear,
            BatchSection section,
            List<Long> selectedElectiveIds) {
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(semester.getId(), collegeId);
        List<ElectiveGroup> groups = electiveGroupRepository
                .findBySemesterIdAndCollegeIdOrderByCodeAsc(semester.getId(), collegeId);

        Set<Long> normalizedElectives = normalizeSelectedIds(selectedElectiveIds);
        ElectiveSelectionStatus electiveStatus;
        List<CurriculumSubject> chosenElectives;
        if (groups.isEmpty()) {
            if (!normalizedElectives.isEmpty()) {
                throw new AppException("NO_ELECTIVES_IN_SEMESTER",
                        "Selected elective subjects are invalid because this semester has no elective groups.",
                        HttpStatus.BAD_REQUEST);
            }
            electiveStatus = ElectiveSelectionStatus.NOT_REQUIRED;
            chosenElectives = List.of();
        } else if (normalizedElectives.isEmpty()) {
            electiveStatus = ElectiveSelectionStatus.PENDING_SELECTION;
            chosenElectives = List.of();
        } else {
            chosenElectives = validateAndResolveElectives(semester, groups, subjects, normalizedElectives);
            electiveStatus = ElectiveSelectionStatus.COMPLETED;
        }

        StudentSemesterEnrollment sse = new StudentSemesterEnrollment();
        sse.setCollegeId(collegeId);
        sse.setEnrollmentId(enrollment.getId());
        sse.setCurriculumId(curriculum.getId());
        sse.setSemesterId(semester.getId());
        sse.setAcademicYearId(academicYear.getId());
        sse.setSemesterNumber(semester.getSemesterNumber());
        if (section != null) {
            sse.setSectionId(section.getId());
            sse.setSectionCodeSnapshot(section.getCode());
            sse.setSectionNameSnapshot(section.getName());
            sse.setSectionRollNumber(enrollment.getSectionRollNumber());
        }
        sse.setStatus(SemesterEnrollmentStatus.ACTIVE);
        sse.setElectiveSelectionStatus(electiveStatus);
        StudentSemesterEnrollment savedSemester = semesterEnrollmentRepository.save(sse);

        List<StudentSubjectAllocation> savedAllocations = new ArrayList<>();
        for (CurriculumSubject subject : subjects) {
            if (subject.getElectiveGroupId() == null) {
                savedAllocations.add(subjectAllocationRepository.save(
                        buildAllocationSnapshot(collegeId, savedSemester.getId(), subject,
                                SubjectAllocationSource.AUTO_MANDATORY)));
            }
        }
        for (CurriculumSubject elective : chosenElectives) {
            savedAllocations.add(subjectAllocationRepository.save(
                    buildAllocationSnapshot(collegeId, savedSemester.getId(), elective,
                            SubjectAllocationSource.ELECTIVE_SELECTION)));
        }

        return toSemesterResponse(savedSemester, academicYear.getCode(), savedAllocations);
    }

    @Transactional
    public StudentSemesterEnrollmentResponse updateSemesterElectives(
            Long enrollmentId,
            int semesterNumber,
            AllocateSemesterSubjectsRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentEnrollment enrollment = enrollmentRepository.findByIdAndCollegeIdWithLock(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));
        if (enrollment.getLifecycleStatus() == StudentLifecycleStatus.DRAFT
                || enrollment.getLifecycleStatus() == StudentLifecycleStatus.COMPLETED
                || enrollment.getLifecycleStatus() == StudentLifecycleStatus.DISCONTINUED
                || enrollment.getLifecycleStatus() == StudentLifecycleStatus.TRANSFERRED) {
            throw new AppException("ENROLLMENT_NOT_ELIGIBLE_FOR_SUBJECTS",
                    "Elective subject allocation is only allowed for admitted or active enrollments.",
                    HttpStatus.CONFLICT);
        }

        StudentSemesterEnrollment sse = semesterEnrollmentRepository
                .findByCollegeIdAndEnrollmentIdAndSemesterNumberWithLock(collegeId, enrollmentId, semesterNumber)
                .orElseThrow(() -> new AppException("SEMESTER_ENROLLMENT_NOT_FOUND",
                        "Semester enrollment not found.", HttpStatus.NOT_FOUND));
        if (sse.getStatus() != SemesterEnrollmentStatus.ACTIVE) {
            throw new AppException("SEMESTER_ENROLLMENT_NOT_ACTIVE",
                    "Only active semester enrollments can update elective selections.",
                    HttpStatus.CONFLICT);
        }
        if (request.expectedSemesterEnrollmentVersion() != null) {
            tenantSupport.verifyExpectedVersion(
                    sse.getVersion(),
                    request.expectedSemesterEnrollmentVersion(),
                    "SEMESTER_ENROLLMENT_VERSION_MISMATCH",
                    "Semester enrollment was modified concurrently. Refresh and retry.");
        }

        Semester semester = semesterRepository.findByIdAndCollegeId(sse.getSemesterId(), collegeId)
                .orElseThrow(() -> new AppException("SEMESTER_NOT_FOUND", "Semester not found.", HttpStatus.NOT_FOUND));
        List<CurriculumSubject> subjects = curriculumSubjectRepository
                .findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(semester.getId(), collegeId);
        List<ElectiveGroup> groups = electiveGroupRepository
                .findBySemesterIdAndCollegeIdOrderByCodeAsc(semester.getId(), collegeId);

        if (groups.isEmpty()) {
            throw new AppException("NO_ELECTIVES_IN_SEMESTER",
                    "This semester has no elective groups to configure.", HttpStatus.BAD_REQUEST);
        }

        Set<Long> normalizedElectives = normalizeSelectedIds(request.selectedElectiveCurriculumSubjectIds());
        List<CurriculumSubject> chosenElectives = validateAndResolveElectives(
                semester, groups, subjects, normalizedElectives);

        List<StudentSubjectAllocation> existing = subjectAllocationRepository
                .findByCollegeIdAndSemesterEnrollmentIdOrderByIdAsc(collegeId, sse.getId());
        List<StudentSubjectAllocation> toRemove = existing.stream()
                .filter(a -> a.getAllocationSource() == SubjectAllocationSource.ELECTIVE_SELECTION)
                .toList();
        if (!toRemove.isEmpty()) {
            subjectAllocationRepository.deleteAll(toRemove);
            subjectAllocationRepository.flush();
        }

        for (CurriculumSubject elective : chosenElectives) {
            subjectAllocationRepository.save(buildAllocationSnapshot(
                    collegeId, sse.getId(), elective, SubjectAllocationSource.ELECTIVE_SELECTION));
        }

        sse.setElectiveSelectionStatus(ElectiveSelectionStatus.COMPLETED);
        StudentSemesterEnrollment updated = semesterEnrollmentRepository.save(sse);
        List<StudentSubjectAllocation> allAllocations = subjectAllocationRepository
                .findByCollegeIdAndSemesterEnrollmentIdOrderByIdAsc(collegeId, updated.getId());

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("enrollmentId", enrollmentId);
        metadata.put("semesterEnrollmentId", updated.getId());
        metadata.put("semesterNumber", semesterNumber);
        metadata.put("selectedElectiveCount", chosenElectives.size());
        tenantSupport.recordAudit(AuditEventType.STUDENT_SUBJECTS_ALLOCATED, collegeId, httpRequest, metadata);

        return toSemesterResponse(updated, allAllocations);
    }

    public Semester findSemesterByNumber(Long curriculumId, Long collegeId, int semesterNumber) {
        return semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(curriculumId, collegeId)
                .stream()
                .filter(s -> s.getSemesterNumber() == semesterNumber)
                .findFirst()
                .orElseThrow(() -> new AppException("INVALID_SEMESTER_NUMBER",
                        "Semester " + semesterNumber + " does not exist in the pinned curriculum.",
                        HttpStatus.BAD_REQUEST));
    }

    private List<CurriculumSubject> validateAndResolveElectives(
            Semester semester,
            List<ElectiveGroup> groups,
            List<CurriculumSubject> subjects,
            Set<Long> selectedIds) {
        Map<Long, CurriculumSubject> subjectById = new LinkedHashMap<>();
        for (CurriculumSubject subject : subjects) {
            subjectById.put(subject.getId(), subject);
        }

        Map<Long, List<CurriculumSubject>> selectedByGroup = new LinkedHashMap<>();
        for (ElectiveGroup group : groups) {
            selectedByGroup.put(group.getId(), new ArrayList<>());
        }

        List<CurriculumSubject> resolved = new ArrayList<>();
        for (Long subjectId : selectedIds) {
            CurriculumSubject subject = subjectById.get(subjectId);
            if (subject == null) {
                throw new AppException("INVALID_ELECTIVE_SUBJECT",
                        "Selected elective subject " + subjectId + " does not belong to semester "
                                + semester.getSemesterNumber() + ".", HttpStatus.BAD_REQUEST);
            }
            if (subject.getElectiveGroupId() == null) {
                throw new AppException("MANDATORY_SUBJECT_NOT_ELECTIVE",
                        "Mandatory subject " + subject.getEffectiveCode() + " cannot be submitted as an elective.",
                        HttpStatus.BAD_REQUEST);
            }
            List<CurriculumSubject> bucket = selectedByGroup.get(subject.getElectiveGroupId());
            if (bucket == null) {
                throw new AppException("INVALID_ELECTIVE_GROUP",
                        "Selected elective subject does not belong to an active elective group in this semester.",
                        HttpStatus.BAD_REQUEST);
            }
            bucket.add(subject);
            resolved.add(subject);
        }

        for (ElectiveGroup group : groups) {
            List<CurriculumSubject> chosen = selectedByGroup.getOrDefault(group.getId(), List.of());
            int count = chosen.size();
            if (count < group.getMinSelectCount() || count > group.getMaxSelectCount()) {
                throw new AppException("ELECTIVE_GROUP_COUNT_INVALID",
                        "Elective group " + group.getCode() + " requires between " + group.getMinSelectCount()
                                + " and " + group.getMaxSelectCount() + " selections, but received " + count + ".",
                        HttpStatus.BAD_REQUEST);
            }
            if (group.getRequiredCredits() != null && group.getRequiredCredits().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal totalCredits = chosen.stream()
                        .map(CurriculumSubject::getCredits)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (totalCredits.compareTo(group.getRequiredCredits()) < 0) {
                    throw new AppException("ELECTIVE_GROUP_CREDITS_INSUFFICIENT",
                            "Elective group " + group.getCode() + " requires at least " + group.getRequiredCredits()
                                    + " credits, but selected options total " + totalCredits + ".",
                            HttpStatus.BAD_REQUEST);
                }
            }
        }
        return resolved;
    }

    private Set<Long> normalizeSelectedIds(List<Long> selectedIds) {
        if (selectedIds == null || selectedIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : selectedIds) {
            if (id == null || !unique.add(id)) {
                throw new AppException("DUPLICATE_ELECTIVE_SELECTION",
                        "Duplicate or null elective subject selection is not allowed.", HttpStatus.BAD_REQUEST);
            }
        }
        return unique;
    }

    private StudentSubjectAllocation buildAllocationSnapshot(
            Long collegeId,
            Long semesterEnrollmentId,
            CurriculumSubject subject,
            SubjectAllocationSource source) {
        StudentSubjectAllocation allocation = new StudentSubjectAllocation();
        allocation.setCollegeId(collegeId);
        allocation.setSemesterEnrollmentId(semesterEnrollmentId);
        allocation.setCurriculumSubjectId(subject.getId());
        allocation.setSnapshotSubjectCode(subject.getEffectiveCode());
        allocation.setSnapshotSubjectName(subject.getEffectiveName());
        allocation.setSnapshotUnitType(subject.getUnitType());
        allocation.setSnapshotRequirementType(subject.getRequirementType());
        allocation.setSnapshotCredits(subject.getCredits());
        allocation.setSnapshotMaxMarks(subject.getMaxMarks());
        allocation.setSnapshotPassingMarks(subject.getPassingMarks());
        allocation.setAllocationSource(source);
        allocation.setStatus(SubjectAllocationStatus.ALLOCATED);
        return allocation;
    }

    private SemesterAllocationPreviewResponse.PreviewSubjectItem toPreviewItem(CurriculumSubject subject) {
        return new SemesterAllocationPreviewResponse.PreviewSubjectItem(
                subject.getId(),
                subject.getEffectiveCode(),
                subject.getEffectiveName(),
                subject.getUnitType(),
                subject.getRequirementType(),
                subject.getCredits(),
                subject.getMaxMarks(),
                subject.getPassingMarks(),
                subject.getElectiveGroupId());
    }

    public StudentSemesterEnrollmentResponse toSemesterResponse(
            StudentSemesterEnrollment sse,
            List<StudentSubjectAllocation> allocations) {
        String yearCode = academicYearRepository.findByIdAndCollegeId(sse.getAcademicYearId(), sse.getCollegeId())
                .map(AcademicYear::getCode)
                .orElse(null);
        return toSemesterResponse(sse, yearCode, allocations);
    }

    private StudentSemesterEnrollmentResponse toSemesterResponse(
            StudentSemesterEnrollment sse,
            String academicYearCode,
            List<StudentSubjectAllocation> allocations) {
        List<StudentSubjectAllocationResponse> items = allocations.stream()
                .map(a -> new StudentSubjectAllocationResponse(
                        a.getId(),
                        a.getCurriculumSubjectId(),
                        a.getSnapshotSubjectCode(),
                        a.getSnapshotSubjectName(),
                        a.getSnapshotUnitType(),
                        a.getSnapshotRequirementType(),
                        a.getSnapshotCredits(),
                        a.getSnapshotMaxMarks(),
                        a.getSnapshotPassingMarks(),
                        a.getAllocationSource(),
                        a.getStatus(),
                        a.getCreatedAt()))
                .toList();
        return new StudentSemesterEnrollmentResponse(
                sse.getId(),
                sse.getEnrollmentId(),
                sse.getCurriculumId(),
                sse.getSemesterId(),
                sse.getAcademicYearId(),
                academicYearCode,
                sse.getSemesterNumber(),
                sse.getSectionId(),
                sse.getSectionCodeSnapshot(),
                sse.getSectionNameSnapshot(),
                sse.getSectionRollNumber(),
                sse.getStatus(),
                sse.getElectiveSelectionStatus(),
                sse.getPromotedAt(),
                sse.getVersion(),
                sse.getCreatedAt(),
                items);
    }
}
