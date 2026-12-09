package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.academic.service.AcademicCourseService;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import com.acadlytic.modules.academic.service.AcademicSummaryService;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.dto.UpdateCollegeStatusRequest;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.colleges.service.CollegeManagementService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AcademicSecurityAndConcurrencyIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private CollegeManagementService collegeManagementService;
    @Autowired private AcademicCourseService courseService;
    @Autowired private AcademicSubjectService subjectService;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private AcademicSemesterService semesterService;
    @Autowired private AcademicCurriculumConfigService configService;
    @Autowired private AcademicSummaryService summaryService;

    @Test
    void enforcesRoleAccessCrossTenantIsolationAndWrongParentRejection() throws Exception {
        College collegeA = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        College collegeB = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        College suspended = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.SUSPENDED);

        User ownerA = seedUser(collegeA.getId(), Role.COLLEGE_OWNER, "ownA@test.com");
        User adminA = seedUser(collegeA.getId(), Role.COLLEGE_ADMIN, "admA@test.com");
        User superAdmin = seedUser(null, Role.SUPER_ADMIN, "sa@test.com");
        User ownerSuspended = seedUser(suspended.getId(), Role.COLLEGE_OWNER, "susp@test.com");

        // SUPER_ADMIN excluded (403); COLLEGE_OWNER & COLLEGE_ADMIN permitted; suspended college rejected (403)
        authenticate(superAdmin);
        assertThatThrownBy(() -> summaryService.getSummary())
                .isInstanceOfAny(AppException.class, org.springframework.security.access.AccessDeniedException.class);

        authenticate(ownerA);
        assertThat(summaryService.getSummary()).isNotNull();

        authenticate(adminA);
        assertThat(summaryService.getSummary()).isNotNull();

        authenticate(ownerSuspended);
        assertThatThrownBy(() -> summaryService.getSummary())
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("COLLEGE_SUSPENDED");

        // Cross-tenant & same-tenant wrong-parent rejection
        authenticate(ownerA);
        MockHttpServletRequest req = new MockHttpServletRequest();
        CourseDetailResponse courseA = seedLegacyCourse(collegeA.getId(), "C1", "Course 1", 2);
        CurriculumDetailResponse currA1 = curriculumService.createCurriculum(courseA.id(), new CreateCurriculumRequest("v1"), req);
        CurriculumDetailResponse currA2 = curriculumService.createCurriculum(courseA.id(), new CreateCurriculumRequest("v2"), req);
        CurriculumMutationResponse<SemesterDetailResponse> semInA1 = semesterService.createSemester(
                currA1.id(), new CreateSemesterRequest(1, "Sem 1", currA1.version()), req);

        // Same-tenant wrong-parent semester deletion rejected with 404
        assertThatThrownBy(() -> semesterService.deleteSemester(
                currA2.id(), semInA1.data().id(), currA2.version(), semInA1.data().version(), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("RESOURCE_NOT_FOUND");

        // Cross-tenant access as College B rejected with 404
        User ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "ownB@test.com");
        authenticate(ownerB);
        assertThatThrownBy(() -> curriculumService.getCurriculumDetail(currA1.id()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    void verifiesAggregateVersionConsistencyStalePublishAndConcurrentVersionAllocation() throws Exception {
        College college = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "conc@test.com");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        CourseDetailResponse course = seedLegacyCourse(college.getId(), "CONC", "Concurrency Course", 1);
        SubjectResponse subj = seedSubject(college.getId(), "SUB1", "Subject 1", AcademicUnitType.THEORY);
        CurriculumDetailResponse draft = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("v1"), req);

        // Rapid consecutive child mutations advance aggregate version exactly once per mutation and match fresh-TX DB version
        TransactionTemplate freshReadTx = new TransactionTemplate(transactionManager);
        freshReadTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        freshReadTx.setReadOnly(true);

        CurriculumMutationResponse<SemesterDetailResponse> sem = semesterService.createSemester(
                draft.id(), new CreateSemesterRequest(1, "Sem 1", draft.version()), req);
        assertThat(sem.curriculumVersion()).isEqualTo(draft.version() + 1);
        Long dbAfterSem = freshReadTx.execute(s -> curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow().getVersion());
        assertThat(sem.curriculumVersion()).isEqualTo(dbAfterSem);

        // Snapshot refresh changing only Subject snapshot advances aggregate version exactly once and matches fresh-TX DB version
        CurriculumMutationResponse<CurriculumSubjectResponse> assigned = configService.assignSubject(
                sem.data().id(),
                new CreateCurriculumSubjectRequest(
                        subj.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, new BigDecimal("4.00"), null, null, 1, sem.curriculumVersion()),
                req);
        assertThat(assigned.curriculumVersion()).isEqualTo(sem.curriculumVersion() + 1);

        CurriculumMutationResponse<CurriculumSubjectResponse> rapidUpdate = configService.updateAssignment(
                sem.data().id(),
                assigned.data().id(),
                new UpdateCurriculumSubjectRequest(
                        "SUB1-R", AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, new BigDecimal("4.00"), null, null, 1,
                        assigned.curriculumVersion(), assigned.data().version()),
                req);
        assertThat(rapidUpdate.curriculumVersion()).isEqualTo(assigned.curriculumVersion() + 1);
        Long dbAfterRapid = freshReadTx.execute(s -> curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow().getVersion());
        assertThat(rapidUpdate.curriculumVersion()).isEqualTo(dbAfterRapid);

        subjectService.updateSubject(
                subj.id(), new UpdateSubjectRequest("SUB1", "Renamed Subject", AcademicUnitType.THEORY, subj.version()), req);
        CurriculumDetailResponse refreshed = curriculumService.refreshSnapshots(
                draft.id(), new CurriculumVersionRequest(rapidUpdate.curriculumVersion()), req);
        assertThat(refreshed.version()).isEqualTo(rapidUpdate.curriculumVersion() + 1);
        Long dbAfterRefresh = freshReadTx.execute(s -> curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow().getVersion());
        assertThat(refreshed.version()).isEqualTo(dbAfterRefresh);

        // Immutable subjectId check on updateAssignment
        assertThat(curriculumSubjectRepository.findByIdAndCollegeId(assigned.data().id(), college.getId())
                .orElseThrow().getSubjectId()).isEqualTo(subj.id());

        // Stale publication after intervening child mutation rejected with 409
        assertThatThrownBy(() -> curriculumService.publishCurriculum(
                draft.id(), new CurriculumVersionRequest(sem.curriculumVersion()), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STALE_CURRICULUM_VERSION");

        // Concurrent curriculum version allocation in two threads allocates distinct version numbers 2 and 3
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Integer> createTask = () -> {
            authenticate(owner);
            ready.countDown();
            go.await();
            try {
                return curriculumService.createCurriculum(
                        course.id(), new CreateCurriculumRequest("Concurrent-" + Thread.currentThread().getId()),
                        new MockHttpServletRequest()).versionNumber();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
        Future<Integer> f1 = pool.submit(createTask);
        Future<Integer> f2 = pool.submit(createTask);
        ready.await();
        go.countDown();
        List<Integer> versions = List.of(f1.get(), f2.get());
        pool.shutdown();
        assertThat(versions).containsExactlyInAnyOrder(2, 3);
    }

    @Test
    void serializesCollegeSuspensionCourseDeactivationAndPublicationVersusStructuralMutation() throws Exception {
        College college = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "race@test.com");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        CourseDetailResponse course = seedLegacyCourse(college.getId(), "RACE1", "Race Course", 1);
        SubjectResponse subj = seedSubject(college.getId(), "RS1", "Race Subject", AcademicUnitType.THEORY);
        CurriculumDetailResponse draft = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("v1"), req);
        CurriculumMutationResponse<SemesterDetailResponse> sem = semesterService.createSemester(
                draft.id(), new CreateSemesterRequest(1, "Sem 1", draft.version()), req);
        CurriculumMutationResponse<CurriculumSubjectResponse> assigned = configService.assignSubject(
                sem.data().id(),
                new CreateCurriculumSubjectRequest(
                        subj.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, new BigDecimal("4.00"), null, null, 1, sem.curriculumVersion()),
                req);

        ExecutorService pool = Executors.newFixedThreadPool(2);

        // 1. Concurrent Publication vs Structural Mutation (Canonical lock order: College -> Course -> Curriculum)
        CountDownLatch editLocked = new CountDownLatch(1);
        CountDownLatch releaseEdit = new CountDownLatch(1);
        TransactionTemplate writeTx = new TransactionTemplate(transactionManager);
        Future<?> editTask = pool.submit(() -> {
            authenticate(owner);
            try {
                writeTx.executeWithoutResult(status -> {
                    collegeRepository.findByIdWithLock(college.getId()).orElseThrow();
                    editLocked.countDown();
                    try {
                        releaseEdit.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    configService.updateAssignment(
                            sem.data().id(), assigned.data().id(),
                            new UpdateCurriculumSubjectRequest(
                                    "RS1-MOD", AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                                    null, new BigDecimal("4.00"), null, null, 1,
                                    assigned.curriculumVersion(), assigned.data().version()),
                            new MockHttpServletRequest());
                });
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
        editLocked.await();
        Future<Throwable> publishRace = pool.submit(() -> {
            authenticate(owner);
            try {
                curriculumService.publishCurriculum(
                        draft.id(), new CurriculumVersionRequest(assigned.curriculumVersion()), new MockHttpServletRequest());
                return null;
            } catch (Throwable t) {
                return t;
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
        Thread.sleep(150);
        releaseEdit.countDown();
        editTask.get();
        Throwable publishErr = publishRace.get();
        assertThat(publishErr).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STALE_CURRICULUM_VERSION");
        assertThat(curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow().getStatus())
                .isEqualTo(CurriculumStatus.DRAFT);

        // 2. Concurrent Course Deactivation vs Curriculum Publication (Course lock)
        CountDownLatch courseLocked = new CountDownLatch(1);
        CountDownLatch releaseCourse = new CountDownLatch(1);
        Long latestCurrVer = curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow().getVersion();
        Future<?> deactivateTask = pool.submit(() -> {
            authenticate(owner);
            try {
                writeTx.executeWithoutResult(status -> {
                    var c = courseService.updateCourseStatus(
                            course.id(), new UpdateAcademicStatusRequest(AcademicRecordStatus.INACTIVE, course.version()),
                            new MockHttpServletRequest());
                    courseLocked.countDown();
                    try {
                        releaseCourse.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    assertThat(c.status()).isEqualTo(AcademicRecordStatus.INACTIVE);
                });
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
        courseLocked.await();
        Future<Throwable> publishUnderInactiveCourse = pool.submit(() -> {
            authenticate(owner);
            try {
                curriculumService.publishCurriculum(
                        draft.id(), new CurriculumVersionRequest(latestCurrVer), new MockHttpServletRequest());
                return null;
            } catch (Throwable t) {
                return t;
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
        Thread.sleep(150);
        releaseCourse.countDown();
        deactivateTask.get();
        assertThat(publishUnderInactiveCourse.get()).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("COURSE_INACTIVE");

        // 3. Concurrent College Suspension vs Academic Mutation (College lock)
        CourseDetailResponse race2Course = seedLegacyCourse(college.getId(), "RACE2", "Should Fail", 1);
        CountDownLatch collegeLocked = new CountDownLatch(1);
        CountDownLatch releaseCollege = new CountDownLatch(1);
        Future<?> suspendTask = pool.submit(() -> {
            writeTx.executeWithoutResult(status -> {
                College lockedCollege = collegeRepository.findByIdWithLock(college.getId()).orElseThrow();
                lockedCollege.setStatus(CollegeStatus.SUSPENDED);
                collegeRepository.saveAndFlush(lockedCollege);
                collegeLocked.countDown();
                try {
                    releaseCollege.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        });
        collegeLocked.await();
        Future<Throwable> createUnderSuspendedCollege = pool.submit(() -> {
            authenticate(owner);
            try {
                curriculumService.createCurriculum(
                        race2Course.id(),
                        new CreateCurriculumRequest("v-fail"),
                        new MockHttpServletRequest());
                return null;
            } catch (Throwable t) {
                return t;
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
        Thread.sleep(150);
        releaseCollege.countDown();
        suspendTask.get();
        assertThat(createUnderSuspendedCollege.get()).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("COLLEGE_SUSPENDED");

        pool.shutdown();
    }

    @Test
    void verifiesRealCollegeManagementServiceSuspensionRaceInBothOrderings() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        TransactionTemplate writeTx = new TransactionTemplate(transactionManager);
        TransactionTemplate readNewTx = new TransactionTemplate(transactionManager);
        readNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        readNewTx.setReadOnly(true);

        try {
            // Scenario A: Real CollegeManagementService suspension wins; academic mutation waits, rechecks status, and rejects
            College collegeA = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
            User ownerA = seedUser(collegeA.getId(), Role.COLLEGE_OWNER, "bv01-owner-a@test.com");
            User superAdmin = seedUser(null, Role.SUPER_ADMIN, "bv01-sa@test.com");
            CourseDetailResponse courseA = seedLegacyCourse(collegeA.getId(), "BV01A", "Blocked Course", 6);

            CountDownLatch suspendLocked = new CountDownLatch(1);
            CountDownLatch releaseSuspend = new CountDownLatch(1);
            Future<?> suspendTask = pool.submit(() -> {
                authenticate(superAdmin);
                try {
                    writeTx.executeWithoutResult(status -> {
                        collegeManagementService.updateCollegeStatus(
                                collegeA.getId(),
                                new UpdateCollegeStatusRequest(CollegeStatus.SUSPENDED, "BV-01 suspension wins", collegeA.getVersion()),
                                new MockHttpServletRequest());
                        suspendLocked.countDown();
                        try {
                            releaseSuspend.await(10, TimeUnit.SECONDS);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    });
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            assertThat(suspendLocked.await(10, TimeUnit.SECONDS)).isTrue();

            Future<Throwable> createAfterSuspend = pool.submit(() -> {
                authenticate(ownerA);
                try {
                    curriculumService.createCurriculum(
                            courseA.id(),
                            new CreateCurriculumRequest("v-blocked"),
                            new MockHttpServletRequest());
                    return null;
                } catch (Throwable t) {
                    return t;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            Thread.sleep(150);
            releaseSuspend.countDown();
            suspendTask.get(15, TimeUnit.SECONDS);

            Throwable errA = createAfterSuspend.get(15, TimeUnit.SECONDS);
            assertThat(errA).isInstanceOf(AppException.class)
                    .extracting(e -> ((AppException) e).getErrorCode())
                    .isEqualTo("COLLEGE_SUSPENDED");

            readNewTx.executeWithoutResult(status -> {
                assertThat(collegeRepository.findById(collegeA.getId()).orElseThrow().getStatus())
                        .isEqualTo(CollegeStatus.SUSPENDED);
                assertThat(courseRepository.countByCollegeId(collegeA.getId())).isEqualTo(1L);
                assertThat(auditEventRepository.findByCollegeId(collegeA.getId()))
                        .anyMatch(e -> e.getEventType() == AuditEventType.COLLEGE_SUSPENDED)
                        .noneMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_CREATED);
            });

            // Scenario B: Academic mutation acquires College lock first and commits; suspension waits, commits, and subsequent mutations reject
            College collegeB = seedCollege(CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
            User ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "bv01-owner-b@test.com");
            CourseDetailResponse courseB = seedLegacyCourse(collegeB.getId(), "BV01B", "Committed Before Suspension", 6);

            CountDownLatch courseLocked = new CountDownLatch(1);
            CountDownLatch releaseCourse = new CountDownLatch(1);
            Future<CurriculumDetailResponse> courseWinTask = pool.submit(() -> {
                authenticate(ownerB);
                try {
                    return writeTx.execute(status -> {
                        CurriculumDetailResponse created = curriculumService.createCurriculum(
                                courseB.id(),
                                new CreateCurriculumRequest("v1"),
                                new MockHttpServletRequest());
                        courseLocked.countDown();
                        try {
                            releaseCourse.await(10, TimeUnit.SECONDS);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return created;
                    });
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            assertThat(courseLocked.await(10, TimeUnit.SECONDS)).isTrue();

            Future<?> suspendAfterCourse = pool.submit(() -> {
                authenticate(superAdmin);
                try {
                    collegeManagementService.updateCollegeStatus(
                            collegeB.getId(),
                            new UpdateCollegeStatusRequest(CollegeStatus.SUSPENDED, "BV-01 suspension after commit", collegeB.getVersion()),
                            new MockHttpServletRequest());
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            Thread.sleep(150);
            releaseCourse.countDown();
            CurriculumDetailResponse committedCurriculum = courseWinTask.get(15, TimeUnit.SECONDS);
            suspendAfterCourse.get(15, TimeUnit.SECONDS);

            assertThat(committedCurriculum.versionLabel()).isEqualTo("v1");
            readNewTx.executeWithoutResult(status -> {
                assertThat(collegeRepository.findById(collegeB.getId()).orElseThrow().getStatus())
                        .isEqualTo(CollegeStatus.SUSPENDED);
                assertThat(curriculumRepository.findAll().stream()
                        .filter(cur -> courseB.id().equals(cur.getCourseId()) && collegeB.getId().equals(cur.getCollegeId()))
                        .count()).isEqualTo(1L);
                assertThat(auditEventRepository.findByCollegeId(collegeB.getId()))
                        .anyMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_CREATED)
                        .anyMatch(e -> e.getEventType() == AuditEventType.COLLEGE_SUSPENDED);
            });

            authenticate(ownerB);
            try {
                assertThatThrownBy(() -> curriculumService.createCurriculum(
                        courseB.id(),
                        new CreateCurriculumRequest("v2"),
                        new MockHttpServletRequest()))
                        .isInstanceOf(AppException.class)
                        .extracting(e -> ((AppException) e).getErrorCode())
                        .isEqualTo("COLLEGE_SUSPENDED");
            } finally {
                SecurityContextHolder.clearContext();
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private SubjectResponse seedSubject(Long collegeId, String code, String name, AcademicUnitType unitType) {
        com.acadlytic.modules.academic.entity.Subject s = new com.acadlytic.modules.academic.entity.Subject();
        s.setCollegeId(collegeId);
        s.setCode(code);
        s.setName(name);
        s.setDefaultUnitType(unitType);
        s.setStatus(AcademicRecordStatus.ACTIVE);
        com.acadlytic.modules.academic.entity.Subject saved = subjectRepository.saveAndFlush(s);
        return new SubjectResponse(saved.getId(), saved.getCode(), saved.getName(), saved.getDefaultUnitType(),
                saved.getStatus(), null, null, saved.getVersion(), saved.getCreatedAt(), saved.getUpdatedAt());
    }

    private CourseDetailResponse seedLegacyCourse(Long collegeId, String code, String name, int durationSemesters) {
        com.acadlytic.modules.academic.entity.Course c = new com.acadlytic.modules.academic.entity.Course();
        c.setCollegeId(collegeId);
        c.setCode(code);
        c.setName(name);
        c.setDegreeType(com.acadlytic.modules.academic.entity.CourseDegreeType.UG);
        c.setDurationSemesters(durationSemesters);
        c.setStatus(AcademicRecordStatus.ACTIVE);
        com.acadlytic.modules.academic.entity.Course saved = courseRepository.saveAndFlush(c);
        return new CourseDetailResponse(saved.getId(), saved.getCode(), saved.getName(), saved.getDegreeType(),
                saved.getDurationSemesters(), saved.getStatus(),
                null, null, null, null, null,
                saved.getVersion(), saved.getCreatedAt(), saved.getUpdatedAt(), List.of());
    }

    private College seedCollege(CollegeApprovalStatus approvalStatus, CollegeStatus status) {
        College c = new College();
        c.setName("College " + System.nanoTime());
        c.setCode("COL-" + System.nanoTime());
        c.setApprovalStatus(approvalStatus);
        c.setStatus(status);
        return collegeRepository.saveAndFlush(c);
    }

    private User seedUser(Long collegeId, Role role, String email) {
        User u = new User();
        u.setCollegeId(collegeId);
        u.setEmail(System.nanoTime() + "-" + email);
        u.setPasswordHash("hashed");
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.saveAndFlush(u);
    }

    private static AcadlyticUserPrincipal principal(User u) {
        return new AcadlyticUserPrincipal(
                u.getId(), u.getEmail(), u.getRole(), u.getCollegeId());
    }

    private static void authenticate(User u) {
        AcadlyticUserPrincipal p = principal(u);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }
}
