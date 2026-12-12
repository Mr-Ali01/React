package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentLifecycleEventRepository extends JpaRepository<StudentLifecycleEvent, Long> {

    List<StudentLifecycleEvent> findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(Long collegeId, Long studentId);
}
