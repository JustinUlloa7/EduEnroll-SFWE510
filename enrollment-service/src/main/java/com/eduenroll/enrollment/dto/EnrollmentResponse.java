package com.eduenroll.enrollment.dto;

import com.eduenroll.enrollment.model.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        Long id,
        Long courseId,
        String studentName,
        String studentEmail,
        LocalDateTime enrollmentDate,
        EnrollmentStatus status
) {
}
