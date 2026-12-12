package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
class SectionRollAllocator {
    private final StudentEnrollmentRepository enrollmentRepository;

    SectionRollAllocator(StudentEnrollmentRepository enrollmentRepository) {
        this.enrollmentRepository = enrollmentRepository;
    }

    // Write callers hold the College and destination Section locks through enrollment flush.
    Set<Integer> occupiedRolls(BatchSection section, Long excludeId) {
        return new HashSet<>(enrollmentRepository.findOccupiedSectionRolls(
                section.getCollegeId(), section.getId(), excludeId));
    }

    Integer allocate(BatchSection section, Integer explicitRoll, Long excludeId) {
        if (section == null) {
            if (explicitRoll != null) {
                throw new AppException("SECTION_REQUIRED_FOR_ROLL_NUMBER",
                        "Select a Section before specifying a Roll Number.", HttpStatus.BAD_REQUEST);
            }
            return null;
        }
        return allocateFromOccupied(section, explicitRoll, occupiedRolls(section, excludeId));
    }

    int allocateFromOccupied(BatchSection section, Integer explicitRoll, Set<Integer> occupied) {
        if (section.getStatus() != BatchSectionStatus.ACTIVE) {
            throw new AppException("SECTION_NOT_ACTIVE", "Section is not active.", HttpStatus.CONFLICT);
        }
        int capacity = section.getCapacity();
        if (explicitRoll != null) {
            if (explicitRoll < 1 || explicitRoll > capacity) {
                throw new AppException("INVALID_SECTION_ROLL_NUMBER",
                        "Section Roll Number must be between 1 and " + capacity + ".", HttpStatus.BAD_REQUEST);
            }
            if (occupied.contains(explicitRoll)) {
                throw new AppException("SECTION_ROLL_NUMBER_TAKEN",
                        "Roll number " + explicitRoll + " is already assigned in Section " + section.getCode() + ".",
                        HttpStatus.CONFLICT);
            }
            return explicitRoll;
        }
        int roll = 1;
        while (roll < capacity && occupied.contains(roll)) roll++;
        if (roll > capacity || occupied.contains(roll)) {
            throw new AppException("SECTION_ROLL_NUMBER_EXHAUSTED",
                    "No available Section Roll Number remains within the configured Section capacity.",
                    HttpStatus.CONFLICT);
        }
        return roll;
    }

    StudentEnrollment savePlacement(StudentEnrollment enrollment) {
        try {
            return enrollmentRepository.saveAndFlush(enrollment);
        } catch (DataIntegrityViolationException error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && violation.getConstraintName() != null
                        && (violation.getConstraintName().equalsIgnoreCase("uq_se_section_roll")
                            || violation.getConstraintName().endsWith(".uq_se_section_roll"))) {
                    throw new AppException("SECTION_ROLL_NUMBER_TAKEN",
                            "The Section Roll Number is already owned. Refresh the placement and try again.",
                            HttpStatus.CONFLICT);
                }
            }
            throw error;
        }
    }
}
