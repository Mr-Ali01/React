package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CentralCurriculumSubject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CentralCurriculumSubjectRepository extends JpaRepository<CentralCurriculumSubject, Long> {

    List<CentralCurriculumSubject> findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(Long centralCurriculumId);

    List<CentralCurriculumSubject> findAllByCentralSemesterIdOrderByDisplayOrderAscIdAsc(Long centralSemesterId);

    boolean existsByCentralSubjectId(Long centralSubjectId);

    boolean existsByCentralElectiveGroupId(Long centralElectiveGroupId);

    boolean existsByCentralSemesterIdAndCentralSubjectId(Long centralSemesterId, Long centralSubjectId);

    boolean existsByCentralSemesterIdAndEffectiveCode(Long centralSemesterId, String effectiveCode);

    long countByCentralSemesterId(Long centralSemesterId);
}
