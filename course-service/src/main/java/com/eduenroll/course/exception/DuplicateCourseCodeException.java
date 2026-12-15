package com.eduenroll.course.exception;

public class DuplicateCourseCodeException extends RuntimeException {

    public DuplicateCourseCodeException(String courseCode) {
        super("Course already exists with courseCode: " + courseCode);
    }
}
