package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentGender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record StudentRegistrationRequest(
        @NotNull(message = "Registration mode is required.")
        RegistrationMode mode,

        Long existingStudentId,
        Long draftEnrollmentId,
        Long expectedStudentVersion,
        Long expectedEnrollmentVersion,

        @NotBlank(message = "Full name is required.")
        @Size(max = 200, message = "Full name must be at most 200 characters.")
        String fullName,

        LocalDate dateOfBirth,
        StudentGender gender,

        @Email(message = "Email must be valid.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @Size(max = 30, message = "Phone must be at most 30 characters.")
        String phone,

        @Size(max = 150, message = "Guardian name must be at most 150 characters.")
        String guardianName,

        @Size(max = 30, message = "Guardian phone must be at most 30 characters.")
        String guardianPhone,

        @Size(max = 500, message = "Address must be at most 500 characters.")
        String addressLine,

        @Size(max = 64, message = "University registration number must be at most 64 characters.")
        String universityRegistrationNumber,

        @NotNull(message = "Course is required.")
        Long courseId,

        @NotNull(message = "Batch is required.")
        Long batchId,

        Long sectionId,

        @Size(max = 64, message = "Hall ticket number must be at most 64 characters.")
        String hallTicketNumber,

        @Min(value = 1, message = "Section roll number must be at least 1.")
        Integer sectionRollNumber,

        LocalDate admissionDate,

        @Min(value = 1, message = "Starting semester number must be at least 1.")
        Integer startingSemesterNumber,

        List<Long> selectedElectiveCurriculumSubjectIds
) {
}
