package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, Long>, JpaSpecificationExecutor<StudentEnrollment> {

    Optional<StudentEnrollment> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT se FROM StudentEnrollment se WHERE se.id = :id AND se.collegeId = :collegeId")
    Optional<StudentEnrollment> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    List<StudentEnrollment> findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(Long collegeId, Long studentId);

    boolean existsByCollegeIdAndHallTicketNumberIgnoreCase(Long collegeId, String hallTicketNumber);

    boolean existsByCollegeIdAndHallTicketNumberIgnoreCaseAndIdNot(Long collegeId, String hallTicketNumber, Long id);

    boolean existsBySectionIdAndSectionRollNumber(Long sectionId, Integer sectionRollNumber);

    @Query("""
            select e.sectionRollNumber from StudentEnrollment e
            where e.collegeId = :collegeId and e.sectionId = :sectionId
              and e.sectionRollNumber is not null and (:excludeId is null or e.id <> :excludeId)
            """)
    List<Integer> findOccupiedSectionRolls(@Param("collegeId") Long collegeId,
            @Param("sectionId") Long sectionId, @Param("excludeId") Long excludeId);

    boolean existsByCollegeIdAndStudentIdAndBatchIdAndLifecycleStatusNot(
            Long collegeId, Long studentId, Long batchId, StudentLifecycleStatus excludedStatus);

    long countByCollegeIdAndLifecycleStatusIn(Long collegeId, Collection<StudentLifecycleStatus> statuses);

    List<StudentEnrollment> findByCollegeIdAndBatchIdAndCurrentSemesterNumberOrderByIdAsc(
            Long collegeId, Long batchId, int currentSemesterNumber);
}
