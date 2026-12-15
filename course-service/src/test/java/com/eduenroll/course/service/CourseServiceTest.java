package com.eduenroll.course.service;

import com.eduenroll.course.dto.CourseRequest;
import com.eduenroll.course.dto.CourseResponse;
import com.eduenroll.course.exception.CourseNotFoundException;
import com.eduenroll.course.exception.DuplicateCourseCodeException;
import com.eduenroll.course.model.Course;
import com.eduenroll.course.model.CourseStatus;
import com.eduenroll.course.repository.CourseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private CourseService courseService;

    private CourseRequest request;
    private Course course;

    @BeforeEach
    void setUp() {
        request = new CourseRequest("SFWE-510", "Cloud Native Software Development",
                "Cloud-native systems and microservices", "Tomas Cerny", 30, CourseStatus.OPEN);
        course = new Course(1L, "SFWE-510", "Cloud Native Software Development",
                "Cloud-native systems and microservices", "Tomas Cerny", 30, CourseStatus.OPEN);
    }

    @Test
    void createCourse_savesAndReturnsResponse() {
        when(courseRepository.existsByCourseCode("SFWE-510")).thenReturn(false);
        when(courseRepository.save(any(Course.class))).thenReturn(course);

        CourseResponse response = courseService.createCourse(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.courseCode()).isEqualTo("SFWE-510");
        verify(courseRepository).save(any(Course.class));
    }

    @Test
    void createCourse_duplicateCourseCode_throws() {
        when(courseRepository.existsByCourseCode(anyString())).thenReturn(true);

        assertThatThrownBy(() -> courseService.createCourse(request))
                .isInstanceOf(DuplicateCourseCodeException.class);
    }

    @Test
    void getCourseById_notFound_throws() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.getCourseById(99L))
                .isInstanceOf(CourseNotFoundException.class);
    }

    @Test
    void getCourseById_found_returnsResponse() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));

        CourseResponse response = courseService.getCourseById(1L);

        assertThat(response.title()).isEqualTo("Cloud Native Software Development");
    }

    @Test
    void getAllCourses_returnsAll() {
        when(courseRepository.findAll()).thenReturn(List.of(course));

        List<CourseResponse> responses = courseService.getAllCourses();

        assertThat(responses).hasSize(1);
    }

    @Test
    void deleteCourse_notFound_throws() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.deleteCourse(99L))
                .isInstanceOf(CourseNotFoundException.class);
    }
}
