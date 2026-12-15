package com.eduenroll.enrollment.exception;

public class CourseFullException extends RuntimeException {

    public CourseFullException(Long courseId) {
        super("Course with id " + courseId + " has reached its capacity");
    }
}
