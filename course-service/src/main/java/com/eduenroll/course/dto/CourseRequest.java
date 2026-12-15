package com.eduenroll.course.dto;

import com.eduenroll.course.model.CourseStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CourseRequest(
        @NotBlank(message = "courseCode is required")
        String courseCode,

        @NotBlank(message = "title is required")
        String title,

        String description,

        @NotBlank(message = "instructor is required")
        String instructor,

        @NotNull(message = "capacity is required")
        @Min(value = 1, message = "capacity must be at least 1")
        Integer capacity,

        @NotNull(message = "status is required")
        CourseStatus status
) {
}
