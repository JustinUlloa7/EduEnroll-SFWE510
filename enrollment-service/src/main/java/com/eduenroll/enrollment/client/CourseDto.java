package com.eduenroll.enrollment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Only the fields Enrollment Service needs from Course Service's Course entity are mapped here.
// Unknown properties are ignored so this DTO stays stable even if Course Service's response grows.
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseDto(
        Long id,
        String courseCode,
        String title,
        Integer capacity,
        String status
) {

    private static final String OPEN_STATUS = "OPEN";

    public boolean isOpen() {
        return OPEN_STATUS.equalsIgnoreCase(status);
    }
}
