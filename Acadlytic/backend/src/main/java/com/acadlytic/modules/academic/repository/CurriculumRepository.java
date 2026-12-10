package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CurriculumRepository extends JpaRepository<Curriculum, Long> {

    Optional<Curriculum> findByIdAndCollegeId(Long id, Long collegeId);

    @Query("SELECT c.courseId FROM Curriculum c WHERE c.id = :id AND c.collegeId = :collegeId")
    Optional<Long> findCourseIdByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})
    @Query("SELECT c FROM Curriculum c WHERE c.id = :id AND c.collegeId = :collegeId")
    Optional<Curriculum> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    List<Curriculum> findByCourseIdAndCollegeIdOrderByVersionNumberDesc(Long courseId, Long collegeId);

    List<Curriculum> findByCollegeIdAndStatusAndSourceCentralCurriculumIdIsNotNullOrderBySnapshotCourseCodeAscVersionNumberDesc(
            Long collegeId, CurriculumStatus status);

    @Query("SELECT COALESCE(MAX(c.versionNumber), 0) FROM Curriculum c WHERE c.courseId = :courseId AND c.collegeId = :collegeId")
    int findMaxVersionNumberByCourseIdAndCollegeId(@Param("courseId") Long courseId, @Param("collegeId") Long collegeId);

    boolean existsByCourseIdAndCollegeId(Long courseId, Long collegeId);

    boolean existsByClonedFromCurriculumIdAndCollegeId(Long sourceCurriculumId, Long collegeId);

    boolean existsByCourseIdAndCollegeIdAndStatus(Long courseId, Long collegeId, CurriculumStatus status);

    boolean existsByCourseIdAndSourceCentralCurriculumIdAndClonedFromCurriculumIdIsNull(
            Long courseId, Long sourceCentralCurriculumId);

    boolean existsBySourceCentralCurriculumId(Long sourceCentralCurriculumId);

    long countByCollegeIdAndStatus(Long collegeId, CurriculumStatus status);

    long countByCollegeId(Long collegeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Curriculum c WHERE c.id = :id AND c.collegeId = :collegeId")
    int deleteByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);
}
