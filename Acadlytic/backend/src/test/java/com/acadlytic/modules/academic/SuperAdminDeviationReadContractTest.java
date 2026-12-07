package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.controller.SuperAdminCentralCatalogController;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationCurriculumResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationSubjectResponse;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.AcademicDeviationAuthorizationRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.service.AuditEventService;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperAdminDeviationReadContractTest {

    @Mock
    private AcademicDeviationAuthorizationRepository deviationRepository;
    @Mock
    private CollegeRepository collegeRepository;
    @Mock
    private CurriculumRepository curriculumRepository;
    @Mock
    private CurriculumSubjectRepository curriculumSubjectRepository;
    @Mock
    private SemesterRepository semesterRepository;
    @Mock
    private AcademicTenantSupport tenantSupport;
    @Mock
    private AuditEventService auditEventService;
    @Mock
    private SecurityContextService securityContextService;
    @Mock
    private ClientIpResolver clientIpResolver;

    private AcademicDeviationService service;

    @BeforeEach
    void setUp() {
        service = new AcademicDeviationService(
                deviationRepository,
                collegeRepository,
                curriculumRepository,
                curriculumSubjectRepository,
                semesterRepository,
                tenantSupport,
                auditEventService,
                securityContextService,
                clientIpResolver
        );
    }

    @Test
    @DisplayName("CF-A02: SuperAdminCentralCatalogController enforces SUPER_ADMIN role")
    void controllerEnforcesSuperAdminRole() {
        PreAuthorize preAuth = SuperAdminCentralCatalogController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).isEqualTo("hasRole('SUPER_ADMIN')");
    }

    @Test
    @DisplayName("CF-A02: listEligibleDraftCurriculaForCollege filters adopted DRAFT curricula and validates college")
    void listEligibleDraftCurricula() {
        when(collegeRepository.existsById(999L)).thenReturn(false);
        assertThatThrownBy(() -> service.listEligibleDraftCurriculaForCollege(999L, CurriculumStatus.DRAFT))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        Curriculum c = new Curriculum();
        c.setId(12L);
        c.setCollegeId(10L);
        c.setCourseId(5L);
        c.setSnapshotCourseCode("BCA");
        c.setSnapshotCourseName("Bachelor of Computer Applications");
        c.setVersionNumber(1);
        c.setVersionLabel("CBCS 2026");
        c.setStatus(CurriculumStatus.DRAFT);
        c.setVersion(2L);
        c.setSourceCentralCurriculumId(31L);
        c.setSourceSchemeLabel("CBCS");

        when(collegeRepository.existsById(10L)).thenReturn(true);
        when(curriculumRepository
                .findByCollegeIdAndStatusAndSourceCentralCurriculumIdIsNotNullOrderBySnapshotCourseCodeAscVersionNumberDesc(
                        10L, CurriculumStatus.DRAFT))
                .thenReturn(List.of(c));

        List<SuperAdminDeviationCurriculumResponse> result =
                service.listEligibleDraftCurriculaForCollege(10L, CurriculumStatus.DRAFT);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).curriculumId()).isEqualTo(12L);
        assertThat(result.get(0).courseCode()).isEqualTo("BCA");
        assertThat(result.get(0).sourceCentralCurriculumId()).isEqualTo(31L);

        // Non-DRAFT status filter never exposes published/archived curricula
        assertThat(service.listEligibleDraftCurriculaForCollege(10L, CurriculumStatus.PUBLISHED)).isEmpty();
    }

    @Test
    @DisplayName("CF-A02: listOfficialAssignmentsForCurriculum validates ownership, DRAFT lifecycle, and precision")
    void listOfficialAssignments() {
        when(collegeRepository.existsById(10L)).thenReturn(true);
        when(curriculumRepository.findByIdAndCollegeId(99L, 10L)).thenReturn(Optional.empty());

        // Mismatched college/curriculum rejected with 404
        assertThatThrownBy(() -> service.listOfficialAssignmentsForCurriculum(10L, 99L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        // Published curriculum rejected with 409 CURRICULUM_IMMUTABLE
        Curriculum published = new Curriculum();
        published.setId(13L);
        published.setCollegeId(10L);
        published.setStatus(CurriculumStatus.PUBLISHED);
        when(curriculumRepository.findByIdAndCollegeId(13L, 10L)).thenReturn(Optional.of(published));

        assertThatThrownBy(() -> service.listOfficialAssignmentsForCurriculum(10L, 13L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(appEx.getErrorCode()).isEqualTo("CURRICULUM_IMMUTABLE");
                });

        // DRAFT curriculum returns only official assignments (sourceCentralCsId != null) with decimal precision
        Curriculum draft = new Curriculum();
        draft.setId(12L);
        draft.setCollegeId(10L);
        draft.setStatus(CurriculumStatus.DRAFT);
        when(curriculumRepository.findByIdAndCollegeId(12L, 10L)).thenReturn(Optional.of(draft));

        Semester sem1 = new Semester();
        sem1.setId(100L);
        sem1.setSemesterNumber(1);
        sem1.setName("Semester 1");
        when(semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(12L, 10L))
                .thenReturn(List.of(sem1));

        CurriculumSubject official = new CurriculumSubject();
        official.setId(300L);
        official.setCollegeId(10L);
        official.setCurriculumId(12L);
        official.setSemesterId(100L);
        official.setSourceCentralCsId(500L);
        official.setAssignmentCode("CS101");
        official.setOfficialSubjectCode("CS101");
        official.setOfficialSubjectName("Programming in C");
        official.setSnapshotSubjectName("Programming in C (Local)");
        official.setUnitType(AcademicUnitType.THEORY);
        official.setRequirementType(CurriculumRequirementType.CORE);
        official.setOfficialCredits(new BigDecimal("4.00"));
        official.setCredits(new BigDecimal("4.00"));
        official.setOfficialMaxMarks(null);
        official.setMaxMarks(null);
        official.setOfficialPassingMarks(null);
        official.setPassingMarks(null);
        official.setIsMandatoryOfficial(true);

        CurriculumSubject localCustom = new CurriculumSubject();
        localCustom.setId(301L);
        localCustom.setCollegeId(10L);
        localCustom.setCurriculumId(12L);
        localCustom.setSemesterId(100L);
        localCustom.setSourceCentralCsId(null);

        when(curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(12L, 10L))
                .thenReturn(List.of(official, localCustom));

        List<SuperAdminDeviationSubjectResponse> subjects =
                service.listOfficialAssignmentsForCurriculum(10L, 12L);
        assertThat(subjects).hasSize(1);
        assertThat(subjects.get(0).curriculumSubjectId()).isEqualTo(300L);
        assertThat(subjects.get(0).semesterName()).isEqualTo("Semester 1");
        assertThat(subjects.get(0).officialCredits()).isEqualByComparingTo("4.00");
        assertThat(subjects.get(0).officialMaxMarks()).isNull();
        assertThat(subjects.get(0).isMandatoryOfficial()).isTrue();
    }
}
