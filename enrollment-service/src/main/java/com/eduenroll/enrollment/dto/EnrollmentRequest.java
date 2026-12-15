package com.eduenroll.enrollment.dto;

import com.eduenroll.enrollment.model.EnrollmentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(
        @NotNull(message = "courseId is required")
        Long courseId,

        @NotBlank(message = "studentName is required")
        String studentName,

        @NotBlank(message = "studentEmail is required")
        @Email(message = "studentEmail must be a valid email address")
        String studentEmail,

        // Only meaningful on PUT (e.g. to cancel/reactivate an enrollment). Ignored on POST,
        // where the service always creates enrollments with status ACTIVE.
        EnrollmentStatus status
) {
}
