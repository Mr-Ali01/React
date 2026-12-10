package com.acadlytic.modules.academic.repository;

import com.acadlytic.modules.academic.entity.CentralElectiveGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CentralElectiveGroupRepository extends JpaRepository<CentralElectiveGroup, Long> {

    List<CentralElectiveGroup> findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(Long centralCurriculumId);

    List<CentralElectiveGroup> findAllByCentralSemesterIdOrderByIdAsc(Long centralSemesterId);

    Optional<CentralElectiveGroup> findByIdAndCentralSemesterId(Long id, Long centralSemesterId);

    boolean existsByCentralSemesterIdAndCode(Long centralSemesterId, String code);

    boolean existsByCentralSemesterIdAndCodeAndIdNot(Long centralSemesterId, String code, Long id);

    void deleteAllByCentralCurriculumId(Long centralCurriculumId);
}
