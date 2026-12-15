package com.eduenroll.course.dto;

import com.eduenroll.course.model.CourseStatus;

public record CourseResponse(
        Long id,
        String courseCode,
        String title,
        String description,
        String instructor,
        Integer capacity,
        CourseStatus status
) {
}
