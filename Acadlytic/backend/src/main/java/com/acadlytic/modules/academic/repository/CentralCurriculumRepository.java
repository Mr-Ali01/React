package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CentralCurriculum;
import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CentralCurriculumRepository extends JpaRepository<CentralCurriculum, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CentralCurriculum c WHERE c.id = :id")
    Optional<CentralCurriculum> findByIdWithLock(@Param("id") Long id);

    List<CentralCurriculum> findAllByCentralCourseIdOrderByVersionNumberDesc(Long centralCourseId);

    List<CentralCurriculum> findAllByCentralCourseIdAndUniversityIdOrderByVersionNumberDesc(
            Long centralCourseId,
            Long universityId);

    List<CentralCurriculum> findAllByCentralCourseIdAndStatusAndVerificationStatusOrderByVersionNumberDesc(
            Long centralCourseId,
            CurriculumStatus status,
            CentralTemplateVerificationStatus verificationStatus);

    List<CentralCurriculum> findAllByCentralCourseIdAndStatusAndVerificationStatusInOrderByVersionNumberDesc(
            Long centralCourseId,
            CurriculumStatus status,
            Collection<CentralTemplateVerificationStatus> verificationStatuses);

    boolean existsByCentralCourseId(Long centralCourseId);

    @Query("SELECT COALESCE(MAX(c.versionNumber), 0) FROM CentralCurriculum c WHERE c.centralCourseId = :courseId")
    int findMaxVersionNumber(@Param("courseId") Long courseId);
}
