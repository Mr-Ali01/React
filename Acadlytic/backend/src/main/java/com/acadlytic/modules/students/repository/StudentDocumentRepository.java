package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentDocumentRepository extends JpaRepository<StudentDocument, Long> {

    List<StudentDocument> findByCollegeIdAndStudentIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(
            Long collegeId, Long studentId);

    Optional<StudentDocument> findByIdAndStudentIdAndCollegeIdAndDeletedAtIsNull(
            Long id, Long studentId, Long collegeId);
}
