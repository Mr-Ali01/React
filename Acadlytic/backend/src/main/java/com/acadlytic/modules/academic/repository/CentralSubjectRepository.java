package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubject;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CentralSubjectRepository extends JpaRepository<CentralSubject, Long> {

    List<CentralSubject> findAllByUniversityId(Long universityId);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM CentralSubject s WHERE s.id = :id")
    Optional<CentralSubject> findByIdWithLock(@Param("id") Long id);

    Optional<CentralSubject> findByIdAndUniversityId(Long id, Long universityId);

    List<CentralSubject> findAllByIdInAndUniversityId(Collection<Long> ids, Long universityId);

    Optional<CentralSubject> findByOfficialCodeAndContextKey(String officialCode, String contextKey);

    boolean existsByOfficialCodeAndContextKey(String officialCode, String contextKey);

    boolean existsByOfficialCodeAndContextKeyAndIdNot(String officialCode, String contextKey, Long id);

    boolean existsByUniversityIdAndOfficialCodeAndContextKey(Long universityId, String officialCode, String contextKey);

    @Query("""
        SELECT COUNT(s) > 0 FROM CentralSubject s
        WHERE LOWER(TRIM(s.officialName)) = LOWER(TRIM(:name))
          AND s.defaultUnitType = :unitType
          AND s.contextKey = 'COMMON'
          AND UPPER(s.officialCode) = UPPER(:code)
    """)
    boolean existsEquivalentGlobalSubject(
            @Param("code") String code,
            @Param("name") String name,
            @Param("unitType") com.acadlytic.modules.academic.entity.AcademicUnitType unitType);

    @Query("""
        SELECT s FROM CentralSubject s
        WHERE (:universityId IS NULL OR s.universityId = :universityId)
          AND (:status IS NULL OR s.status = :status)
          AND (:unitType IS NULL OR s.defaultUnitType = :unitType)
          AND (:search IS NULL OR LOWER(s.officialName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(s.officialCode) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(s.contextKey) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<CentralSubject> search(
            @Param("universityId") Long universityId,
            @Param("status") AcademicRecordStatus status,
            @Param("unitType") AcademicUnitType unitType,
            @Param("search") String search,
            Pageable pageable);
}
