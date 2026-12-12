package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    Optional<Course> findByIdAndCollegeId(Long id, Long collegeId);

    Optional<Course> findByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})
    @Query("SELECT c FROM Course c WHERE c.id = :id AND c.collegeId = :collegeId")
    Optional<Course> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    boolean existsByCollegeIdAndCode(Long collegeId, String code);

    boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id);

    long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status);

    long countByCollegeId(Long collegeId);

    boolean existsByCollegeIdAndCentralCourseId(Long collegeId, Long centralCourseId);

    boolean existsByCollegeIdAndCentralCourseIdIsNotNull(Long collegeId);

    boolean existsByCentralCourseId(Long centralCourseId);

    java.util.List<Course> findAllByCollegeIdAndCentralCourseIdIsNotNull(Long collegeId);

    java.util.Optional<Course> findByCollegeIdAndCentralCourseId(Long collegeId, Long centralCourseId);
}
