package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentSemesterEnrollment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentSemesterEnrollmentRepository extends JpaRepository<StudentSemesterEnrollment, Long> {

    List<StudentSemesterEnrollment> findByCollegeIdAndEnrollmentIdOrderBySemesterNumberAsc(
            Long collegeId, Long enrollmentId);

    Optional<StudentSemesterEnrollment> findByCollegeIdAndEnrollmentIdAndSemesterNumber(
            Long collegeId, Long enrollmentId, int semesterNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sse FROM StudentSemesterEnrollment sse WHERE sse.collegeId = :collegeId AND sse.enrollmentId = :enrollmentId AND sse.semesterNumber = :semesterNumber")
    Optional<StudentSemesterEnrollment> findByCollegeIdAndEnrollmentIdAndSemesterNumberWithLock(
            @Param("collegeId") Long collegeId,
            @Param("enrollmentId") Long enrollmentId,
            @Param("semesterNumber") int semesterNumber);
}
