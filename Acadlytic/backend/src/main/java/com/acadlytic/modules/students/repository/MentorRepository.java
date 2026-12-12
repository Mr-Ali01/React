package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.Mentor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MentorRepository extends JpaRepository<Mentor, Long>, JpaSpecificationExecutor<Mentor> {

    Optional<Mentor> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Mentor m WHERE m.id = :id AND m.collegeId = :collegeId")
    Optional<Mentor> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    boolean existsByCollegeIdAndStaffCodeIgnoreCase(Long collegeId, String staffCode);

    boolean existsByCollegeIdAndStaffCodeIgnoreCaseAndIdNot(Long collegeId, String staffCode, Long id);
}
