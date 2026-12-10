package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CentralSemester;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CentralSemesterRepository extends JpaRepository<CentralSemester, Long> {

    List<CentralSemester> findAllByCentralCurriculumIdOrderBySemesterNumberAsc(Long centralCurriculumId);

    Optional<CentralSemester> findByIdAndCentralCurriculumId(Long id, Long centralCurriculumId);

    boolean existsByCentralCurriculumIdAndSemesterNumber(Long centralCurriculumId, Integer semesterNumber);

    boolean existsByCentralCurriculumIdAndSemesterNumberAndIdNot(Long centralCurriculumId, Integer semesterNumber, Long id);

    long countByCentralCurriculumId(Long centralCurriculumId);

    void deleteAllByCentralCurriculumId(Long centralCurriculumId);
}
