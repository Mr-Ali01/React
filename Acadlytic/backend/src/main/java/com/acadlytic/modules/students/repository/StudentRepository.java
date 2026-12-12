package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long>, JpaSpecificationExecutor<Student> {

    Optional<Student> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id = :id AND s.collegeId = :collegeId")
    Optional<Student> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    long countByCollegeId(Long collegeId);

    long countByCollegeIdAndStatus(Long collegeId, StudentStatus status);
}
