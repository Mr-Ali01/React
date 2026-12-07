package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Subject;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long>, JpaSpecificationExecutor<Subject> {

    Optional<Subject> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})
    @Query("SELECT s FROM Subject s WHERE s.id = :id AND s.collegeId = :collegeId")
    Optional<Subject> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    boolean existsByCollegeIdAndCode(Long collegeId, String code);

    boolean existsByCollegeIdAndCodeAndIdNot(Long collegeId, String code, Long id);

    long countByCollegeIdAndStatus(Long collegeId, AcademicRecordStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})
    @Query("SELECT s FROM Subject s WHERE s.id IN :ids AND s.collegeId = :collegeId ORDER BY s.id ASC")
    List<Subject> findAllByIdInAndCollegeIdWithLock(@Param("ids") Collection<Long> ids, @Param("collegeId") Long collegeId);

    Optional<Subject> findByCollegeIdAndCentralSubjectId(Long collegeId, Long centralSubjectId);

    boolean existsByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);
}
