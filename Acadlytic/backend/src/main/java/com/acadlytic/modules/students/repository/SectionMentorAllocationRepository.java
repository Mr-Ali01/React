package com.acadlytic.modules.students.repository;

import com.acadlytic.modules.students.entity.MentorAllocationStatus;
import com.acadlytic.modules.students.entity.SectionMentorAllocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SectionMentorAllocationRepository extends JpaRepository<SectionMentorAllocation, Long> {

    Optional<SectionMentorAllocation> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sma FROM SectionMentorAllocation sma WHERE sma.id = :id AND sma.collegeId = :collegeId")
    Optional<SectionMentorAllocation> findByIdAndCollegeIdWithLock(@Param("id") Long id, @Param("collegeId") Long collegeId);

    List<SectionMentorAllocation> findBySectionIdAndCollegeIdOrderByStatusAscRollStartAscEffectiveFromDesc(
            Long sectionId, Long collegeId);

    List<SectionMentorAllocation> findBySectionIdAndCollegeIdAndStatusOrderByRollStartAsc(
            Long sectionId, Long collegeId, MentorAllocationStatus status);

    @Query("SELECT COALESCE(MAX(sma.rollEnd), 0) FROM SectionMentorAllocation sma WHERE sma.sectionId = :sectionId AND sma.collegeId = :collegeId AND sma.status = 'ACTIVE'")
    int findMaxActiveRollEnd(@Param("collegeId") Long collegeId, @Param("sectionId") Long sectionId);
}
