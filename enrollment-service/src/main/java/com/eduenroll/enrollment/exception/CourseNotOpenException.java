package com.eduenroll.enrollment.exception;

public class CourseNotOpenException extends RuntimeException {

    public CourseNotOpenException(Long courseId) {
        super("Course with id " + courseId + " is not open for enrollment");
    }
}
