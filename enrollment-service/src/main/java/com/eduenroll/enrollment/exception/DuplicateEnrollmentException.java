package com.eduenroll.enrollment.exception;

public class DuplicateEnrollmentException extends RuntimeException {

    public DuplicateEnrollmentException(Long courseId, String studentEmail) {
        super("An active enrollment already exists for course " + courseId + " and student " + studentEmail);
    }
}
