package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.University;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UniversityRepository extends JpaRepository<University, Long> {

    Optional<University> findByCode(String code);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM University u WHERE u.id = :id")
    Optional<University> findByIdWithLock(@Param("id") Long id);

    boolean existsByCode(String code);

    List<University> findAllByStatusOrderByNameAsc(AcademicRecordStatus status);

    @Query("""
        SELECT u FROM University u
        WHERE (:status IS NULL OR u.status = :status)
          AND (:search IS NULL OR LOWER(u.name) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(u.code) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(u.shortName, '')) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<University> search(
            @Param("search") String search,
            @Param("status") AcademicRecordStatus status,
            Pageable pageable);
}
