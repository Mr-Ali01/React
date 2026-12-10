package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CentralCourse;
import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CentralCourseRepository extends JpaRepository<CentralCourse, Long> {

    List<CentralCourse> findAllByUniversityId(Long universityId);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CentralCourse c WHERE c.id = :id")
    Optional<CentralCourse> findByIdWithLock(@Param("id") Long id);

    Optional<CentralCourse> findByIdAndUniversityId(Long id, Long universityId);

    Optional<CentralCourse> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    boolean existsByUniversityId(Long universityId);

    boolean existsByUniversityIdAndCode(Long universityId, String code);

    @Query("""
        SELECT c FROM CentralCourse c
        WHERE (:universityId IS NULL OR EXISTS (
                SELECT 1 FROM UniversityCentralCourse ucc
                WHERE ucc.centralCourseId = c.id AND ucc.universityId = :universityId
              ))
          AND (:status IS NULL OR c.status = :status)
          AND (:degreeType IS NULL OR c.degreeType = :degreeType)
          AND (:courseFamily IS NULL OR LOWER(c.courseFamily) = LOWER(:courseFamily))
          AND (:scopes IS NULL OR c.offeringScope IN :scopes)
          AND (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.code) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.courseFamily) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(c.variantName, '')) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<CentralCourse> search(
            @Param("universityId") Long universityId,
            @Param("status") AcademicRecordStatus status,
            @Param("degreeType") CourseDegreeType degreeType,
            @Param("courseFamily") String courseFamily,
            @Param("scopes") List<CentralCourseOfferingScope> scopes,
            @Param("search") String search,
            Pageable pageable);
}
