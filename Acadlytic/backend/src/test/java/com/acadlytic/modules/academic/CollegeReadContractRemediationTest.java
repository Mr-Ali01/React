package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.controller.AcademicCentralAdoptionController;
import com.acadlytic.modules.academic.dto.AcademicSummaryResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.DeviationAuthorizationResponse;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.entity.AcademicDeviationAuthorization;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralCourse;
import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CentralCurriculum;
import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;
import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.DeviationTargetField;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.entity.University;
import com.acadlytic.modules.academic.entity.UniversityType;
import com.acadlytic.modules.academic.repository.AcademicDeviationAuthorizationRepository;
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
import com.acadlytic.modules.academic.repository.UniversityCentralCourseRepository;
import com.acadlytic.modules.academic.repository.UniversityRepository;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.AcademicMapper;
import com.acadlytic.modules.academic.service.AcademicSummaryService;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
import com.acadlytic.modules.academic.service.CourseAdoptionService;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.SecurityContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CollegeReadContractRemediationTest {

    @Mock private AcademicTenantSupport tenantSupport;
    @Mock private CentralAcademicCatalogService centralCatalogService;
    @Mock private UniversityRepository universityRepository;
    @Mock private UniversityCentralCourseRepository universityCentralCourseRepository;
    @Mock private CentralCourseRepository centralCourseRepository;
    @Mock private CentralSubjectRepository centralSubjectRepository;
    @Mock private CentralCurriculumRepository centralCurriculumRepository;
    @Mock private CentralSemesterRepository centralSemesterRepository;
    @Mock private CentralElectiveGroupRepository centralElectiveGroupRepository;
    @Mock private CentralCurriculumSubjectRepository centralCurriculumSubjectRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private CurriculumRepository curriculumRepository;
    @Mock private SemesterRepository semesterRepository;
    @Mock private ElectiveGroupRepository electiveGroupRepository;
    @Mock private SubjectRepository subjectRepository;
    @Mock private CurriculumSubjectRepository curriculumSubjectRepository;
    @Mock private AcademicDeviationAuthorizationRepository deviationRepository;
    @Mock private CollegeRepository collegeRepository;
    @Mock private AuditEventService auditEventService;
    @Mock private SecurityContextService securityContextService;
    @Mock private ClientIpResolver clientIpResolver;

    private AcademicMapper academicMapper;
    private CourseAdoptionService adoptionService;
    private AcademicDeviationService deviationService;
    private AcademicSummaryService summaryService;

    @BeforeEach
    void setUp() {
        academicMapper = new AcademicMapper();
        adoptionService = new CourseAdoptionService(
                tenantSupport,
                centralCatalogService,
                academicMapper,
                universityRepository,
                centralCourseRepository,
                centralSubjectRepository,
                centralCurriculumRepository,
                centralSemesterRepository,
                centralElectiveGroupRepository,
                centralCurriculumSubjectRepository,
                courseRepository,
                curriculumRepository,
                semesterRepository,
                electiveGroupRepository,
                subjectRepository,
                curriculumSubjectRepository,
                universityCentralCourseRepository);
        deviationService = new AcademicDeviationService(
                deviationRepository,
                collegeRepository,
                curriculumRepository,
                curriculumSubjectRepository,
                semesterRepository,
                tenantSupport,
                auditEventService,
                securityContextService,
                clientIpResolver);
        summaryService = new AcademicSummaryService(
                tenantSupport,
                courseRepository,
                curriculumRepository,
                subjectRepository);
    }

    @Test
    @DisplayName("BV-B01: AcademicCentralAdoptionController enforces COLLEGE_OWNER/COLLEGE_ADMIN and previewCentralCurriculum validates eligibility")
    void previewCentralCurriculum_EligibilityAndSecurity() {
        PreAuthorize preAuth = AcademicCentralAdoptionController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).isEqualTo("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')");

        College unreconciled = new College();
        unreconciled.setId(10L);
        unreconciled.setUniversityId(null);
        when(tenantSupport.requireEligibleCollegeForRead()).thenReturn(unreconciled);

        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo("CENTRAL_CURRICULUM_NOT_FOUND"));

        College college = new College();
        college.setId(10L);
        college.setUniversityId(1L);
        when(tenantSupport.requireEligibleCollegeForRead()).thenReturn(college);

        University ou = new University();
        ou.setId(1L);
        ou.setStatus(AcademicRecordStatus.ACTIVE);
        when(universityRepository.findById(1L)).thenReturn(Optional.of(ou));

        CentralCurriculum template = new CentralCurriculum();
        template.setId(31L);
        template.setCentralCourseId(11L);
        template.setStatus(CurriculumStatus.PUBLISHED);
        template.setVerificationStatus(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);
        when(centralCurriculumRepository.findById(31L)).thenReturn(Optional.of(template));

        CentralCourse cc = new CentralCourse();
        cc.setId(11L);
        cc.setUniversityId(1L);
        cc.setStatus(AcademicRecordStatus.ACTIVE);
        cc.setOfferingScope(CentralCourseOfferingScope.AFFILIATED_COLLEGE);
        when(centralCourseRepository.findById(11L)).thenReturn(Optional.of(cc));

        // Cross-university rejected
        template.setUniversityId(2L);
        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        template.setUniversityId(1L);

        // Ineligible offering scope rejected
        cc.setOfferingScope(CentralCourseOfferingScope.CAMPUS_ONLY);
        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo("CENTRAL_COURSE_SCOPE_NOT_ADOPTABLE"));
        cc.setOfferingScope(CentralCourseOfferingScope.AFFILIATED_COLLEGE);

        // DRAFT / UNVERIFIED / ARCHIVED rejected
        template.setStatus(CurriculumStatus.DRAFT);
        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo("CENTRAL_TEMPLATE_NOT_ELIGIBLE"));
        template.setStatus(CurriculumStatus.PUBLISHED);
        template.setVerificationStatus(CentralTemplateVerificationStatus.UNVERIFIED);
        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo("CENTRAL_TEMPLATE_NOT_ELIGIBLE"));
        template.setVerificationStatus(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);

        // Incomplete structure rejected
        doThrow(new AppException("CENTRAL_CURRICULUM_INCOMPLETE", "Incomplete", HttpStatus.CONFLICT))
                .when(centralCatalogService).validateCentralStructureComplete(template);
        assertThatThrownBy(() -> adoptionService.previewCentralCurriculum(31L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo("CENTRAL_CURRICULUM_INCOMPLETE"));

        // Eligible preview succeeds read-only
        doNothing().when(centralCatalogService).validateCentralStructureComplete(template);
        CentralCurriculumDetailResponse expectedPreview = new CentralCurriculumDetailResponse(
                31L, 1L, 11L, 1, "CBCS 2026", "CBCS", "2026-27", 6,
                null, null, CentralTemplateVerificationStatus.VERIFIED_OFFICIAL,
                CurriculumStatus.PUBLISHED, 0L, List.of());
        when(centralCatalogService.getCentralCurriculumDetail(31L)).thenReturn(expectedPreview);

        CentralCurriculumDetailResponse actual = adoptionService.previewCentralCurriculum(31L);
        assertThat(actual.id()).isEqualTo(31L);
        verifyNoInteractions(courseRepository);
    }

    @Test
    @DisplayName("BV-B02: AcademicMapper exposes persisted Course & Curriculum origin while preserving nullable legacy fields")
    void courseAndCurriculumOriginReadback() {
        University ou = new University();
        ou.setId(1L);
        ou.setCode("OU");
        ou.setName("Osmania University");
        ou.setUniversityType(UniversityType.STATE);
        ou.setStatus(AcademicRecordStatus.INACTIVE); // Inactive central source still preserves origin

        Course adopted = new Course();
        adopted.setId(50L);
        adopted.setCode("BCA");
        adopted.setName("Bachelor of Computer Applications");
        adopted.setDegreeType(CourseDegreeType.UG);
        adopted.setDurationSemesters(6);
        adopted.setCentralCourseId(101L);
        adopted.setSourceUniversityId(1L);
        adopted.setAdoptedAt(Instant.parse("2026-12-06T00:00:00Z"));

        Curriculum cur = new Curriculum();
        cur.setId(71L);
        cur.setCourseId(50L);
        cur.setVersionNumber(1);
        cur.setVersionLabel("CBCS 2026");
        cur.setSnapshotCourseCode("BCA");
        cur.setSnapshotCourseName("Bachelor of Computer Applications");
        cur.setSnapshotDegreeType(CourseDegreeType.UG);
        cur.setDurationSemesters(6);
        cur.setStatus(CurriculumStatus.DRAFT);
        cur.setSourceCentralCurriculumId(301L);
        cur.setSourceSchemeLabel("CBCS");

        CourseDetailResponse adoptedDetail = academicMapper.toCourseDetail(adopted, ou, List.of(cur));
        assertThat(adoptedDetail.centralCourseId()).isEqualTo(101L);
        assertThat(adoptedDetail.sourceUniversityCode()).isEqualTo("OU");
        assertThat(adoptedDetail.sourceUniversityName()).isEqualTo("Osmania University");
        assertThat(adoptedDetail.curricula().get(0).sourceCentralCurriculumId()).isEqualTo(301L);
        assertThat(adoptedDetail.curricula().get(0).sourceSchemeLabel()).isEqualTo("CBCS");

        Course legacy = new Course();
        legacy.setId(51L);
        legacy.setCode("LEG-1");
        legacy.setName("Legacy Course");
        legacy.setDegreeType(CourseDegreeType.UG);
        legacy.setDurationSemesters(6);
        CourseDetailResponse legacyDetail = academicMapper.toCourseDetail(legacy, null, List.of());
        assertThat(legacyDetail.centralCourseId()).isNull();
        assertThat(legacyDetail.sourceUniversityId()).isNull();
        assertThat(legacyDetail.sourceUniversityName()).isNull();
    }

    @Test
    @DisplayName("BV-B03: Official assignment values & active-only college deviation readback")
    void officialAssignmentAndActiveDeviationReadback() {
        CurriculumSubject cs = new CurriculumSubject();
        cs.setId(300L);
        cs.setSemesterId(100L);
        cs.setSubjectId(200L);
        cs.setSnapshotSubjectCode("CS101");
        cs.setSnapshotSubjectName("Programming in C");
        cs.setUnitType(AcademicUnitType.THEORY);
        cs.setRequirementType(CurriculumRequirementType.CORE);
        cs.setCredits(new BigDecimal("4.50"));
        cs.setMaxMarks(null);
        cs.setPassingMarks(null);
        cs.setDisplayOrder(1);
        cs.setSourceCentralCsId(500L);
        cs.setOfficialSubjectCode("OU-CS101");
        cs.setOfficialSubjectName("Programming in C");
        cs.setOfficialCredits(new BigDecimal("4.00"));
        cs.setOfficialMaxMarks(null);
        cs.setOfficialPassingMarks(null);
        cs.setIsMandatoryOfficial(true);
        cs.setCustomizationOrigin(CustomizationOrigin.DEVIATION_AUTHORIZED);

        CurriculumSubjectResponse dto = academicMapper.toCurriculumSubjectResponse(cs, 900L);
        assertThat(dto.sourceCentralCsId()).isEqualTo(500L);
        assertThat(dto.centralSubjectId()).isEqualTo(900L);
        assertThat(dto.officialCredits()).isEqualByComparingTo("4.00");
        assertThat(dto.credits()).isEqualByComparingTo("4.50");
        assertThat(dto.officialMaxMarks()).isNull();
        assertThat(dto.isMandatoryOfficial()).isTrue();
        assertThat(dto.customizationOrigin()).isEqualTo(CustomizationOrigin.DEVIATION_AUTHORIZED);

        // Active deviations readback enforces college ownership and ACTIVE status filter
        College college = new College();
        college.setId(10L);
        when(tenantSupport.requireEligibleCollegeForRead()).thenReturn(college);
        when(curriculumRepository.findByIdAndCollegeId(999L, 10L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> deviationService.listActiveForCollegeCurriculum(999L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        Curriculum cur = new Curriculum();
        cur.setId(71L);
        cur.setCollegeId(10L);
        when(curriculumRepository.findByIdAndCollegeId(71L, 10L)).thenReturn(Optional.of(cur));

        AcademicDeviationAuthorization active = new AcademicDeviationAuthorization();
        active.setId(1L);
        active.setCollegeId(10L);
        active.setCurriculumId(71L);
        active.setCurriculumSubjectId(300L);
        active.setTargetField(DeviationTargetField.CREDITS);
        active.setAuthorizedValue("4.50");
        active.setReason("BOS");
        active.setProvenanceRef("OU-BOS-1");
        active.setStatus(DeviationAuthorizationStatus.ACTIVE);
        when(deviationRepository.findAllByCollegeIdAndCurriculumIdAndStatusOrderByIdDesc(
                10L, 71L, DeviationAuthorizationStatus.ACTIVE))
                .thenReturn(List.of(active));

        List<DeviationAuthorizationResponse> activeList = deviationService.listActiveForCollegeCurriculum(71L);
        assertThat(activeList).hasSize(1);
        assertThat(activeList.get(0).status()).isEqualTo(DeviationAuthorizationStatus.ACTIVE);
    }

    @Test
    @DisplayName("BV-B04: Subject origin & authoritative Course-first eligibility in AcademicSummaryService")
    void subjectOriginAndSummaryEligibility() {
        Subject official = new Subject();
        official.setId(200L);
        official.setCode("CS101");
        official.setName("Programming in C");
        official.setDefaultUnitType(AcademicUnitType.THEORY);
        official.setStatus(AcademicRecordStatus.ACTIVE);
        official.setCentralSubjectId(900L);
        official.setOfficialSubjectCode("OU-CS101");

        SubjectResponse dto = academicMapper.toSubjectResponse(official);
        assertThat(dto.centralSubjectId()).isEqualTo(900L);
        assertThat(dto.officialSubjectCode()).isEqualTo("OU-CS101");

        College unreconciled = new College();
        unreconciled.setId(10L);
        unreconciled.setUniversityId(null);
        when(tenantSupport.requireEligibleCollegeForRead()).thenReturn(unreconciled);
        when(courseRepository.existsByCollegeIdAndCentralCourseIdIsNotNull(10L)).thenReturn(false);

        AcademicSummaryResponse blockedUnrec = summaryService.getSummary();
        assertThat(blockedUnrec.universityReconciled()).isFalse();
        assertThat(blockedUnrec.manualSubjectCreationAllowed()).isFalse();
        assertThat(blockedUnrec.manualSubjectCreationBlockedReason())
                .isEqualTo("COLLEGE_COURSE_ADOPTION_REQUIRED");

        unreconciled.setUniversityId(1L);
        AcademicSummaryResponse blockedNoAdopt = summaryService.getSummary();
        assertThat(blockedNoAdopt.universityReconciled()).isTrue();
        assertThat(blockedNoAdopt.manualSubjectCreationAllowed()).isFalse();
        assertThat(blockedNoAdopt.manualSubjectCreationBlockedReason())
                .isEqualTo("COLLEGE_COURSE_ADOPTION_REQUIRED");

        when(courseRepository.existsByCollegeIdAndCentralCourseIdIsNotNull(10L)).thenReturn(true);
        AcademicSummaryResponse allowed = summaryService.getSummary();
        assertThat(allowed.manualSubjectCreationAllowed()).isTrue();
        assertThat(allowed.manualSubjectCreationBlockedReason()).isNull();
    }
}
