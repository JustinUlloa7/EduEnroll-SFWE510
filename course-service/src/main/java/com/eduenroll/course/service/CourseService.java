package com.eduenroll.course.service;

import com.eduenroll.course.dto.CourseRequest;
import com.eduenroll.course.dto.CourseResponse;
import com.eduenroll.course.exception.CourseNotFoundException;
import com.eduenroll.course.exception.DuplicateCourseCodeException;
import com.eduenroll.course.model.Course;
import com.eduenroll.course.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> getAllCourses() {
        return courseRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CourseResponse getCourseById(Long id) {
        return toResponse(findCourseOrThrow(id));
    }

    @Transactional
    public CourseResponse createCourse(CourseRequest request) {
        if (courseRepository.existsByCourseCode(request.courseCode())) {
            throw new DuplicateCourseCodeException(request.courseCode());
        }
        Course course = new Course();
        applyRequest(course, request);
        Course saved = courseRepository.save(course);
        return toResponse(saved);
    }

    @Transactional
    public CourseResponse updateCourse(Long id, CourseRequest request) {
        Course course = findCourseOrThrow(id);
        if (!course.getCourseCode().equals(request.courseCode())
                && courseRepository.existsByCourseCode(request.courseCode())) {
            throw new DuplicateCourseCodeException(request.courseCode());
        }
        applyRequest(course, request);
        Course saved = courseRepository.save(course);
        return toResponse(saved);
    }

    @Transactional
    public void deleteCourse(Long id) {
        Course course = findCourseOrThrow(id);
        courseRepository.delete(course);
    }

    private Course findCourseOrThrow(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
    }

    private void applyRequest(Course course, CourseRequest request) {
        course.setCourseCode(request.courseCode());
        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setInstructor(request.instructor());
        course.setCapacity(request.capacity());
        course.setStatus(request.status());
    }

    private CourseResponse toResponse(Course course) {
        return new CourseResponse(
                course.getId(),
                course.getCourseCode(),
                course.getTitle(),
                course.getDescription(),
                course.getInstructor(),
                course.getCapacity(),
                course.getStatus()
        );
    }
}
