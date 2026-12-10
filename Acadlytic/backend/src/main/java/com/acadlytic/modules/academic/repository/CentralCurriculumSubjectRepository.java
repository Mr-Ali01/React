package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CentralCurriculumSubject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CentralCurriculumSubjectRepository extends JpaRepository<CentralCurriculumSubject, Long> {

    List<CentralCurriculumSubject> findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(Long centralCurriculumId);

    List<CentralCurriculumSubject> findAllByCentralSemesterIdOrderByDisplayOrderAscIdAsc(Long centralSemesterId);

    boolean existsByCentralSubjectId(Long centralSubjectId);

    boolean existsByCentralElectiveGroupId(Long centralElectiveGroupId);

    boolean existsByCentralSemesterIdAndCentralSubjectId(Long centralSemesterId, Long centralSubjectId);

    boolean existsByCentralSemesterIdAndEffectiveCode(Long centralSemesterId, String effectiveCode);

    Optional<CentralCurriculumSubject> findByIdAndCentralCurriculumId(Long id, Long centralCurriculumId);

    boolean existsByCentralSemesterIdAndEffectiveCodeAndIdNot(Long centralSemesterId, String effectiveCode, Long id);

    long countByCentralSemesterId(Long centralSemesterId);

    void deleteAllByCentralCurriculumId(Long centralCurriculumId);
}
