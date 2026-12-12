package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.UniversityCentralCourse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UniversityCentralCourseRepository extends JpaRepository<UniversityCentralCourse, Long> {

    List<UniversityCentralCourse> findAllByUniversityIdOrderByIdAsc(Long universityId);

    List<UniversityCentralCourse> findAllByUniversityIdAndStatusOrderByIdAsc(Long universityId, AcademicRecordStatus status);

    List<UniversityCentralCourse> findAllByCentralCourseIdOrderByIdAsc(Long centralCourseId);

    List<UniversityCentralCourse> findAllByCentralCourseIdInOrderByIdAsc(Collection<Long> centralCourseIds);

    Optional<UniversityCentralCourse> findByUniversityIdAndCentralCourseId(Long universityId, Long centralCourseId);

    Optional<UniversityCentralCourse> findByUniversityIdAndSourceCourseCode(Long universityId, String sourceCourseCode);

    boolean existsByUniversityIdAndCentralCourseId(Long universityId, Long centralCourseId);

    boolean existsByUniversityIdAndSourceCourseCodeAndCentralCourseIdNot(Long universityId, String sourceCourseCode, Long centralCourseId);
}
