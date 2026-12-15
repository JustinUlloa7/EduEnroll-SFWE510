package com.eduenroll.enrollment.service;

import com.eduenroll.enrollment.client.CourseClient;
import com.eduenroll.enrollment.client.CourseDto;
import com.eduenroll.enrollment.dto.EnrollmentRequest;
import com.eduenroll.enrollment.dto.EnrollmentResponse;
import com.eduenroll.enrollment.exception.CourseFullException;
import com.eduenroll.enrollment.exception.CourseNotFoundException;
import com.eduenroll.enrollment.exception.CourseNotOpenException;
import com.eduenroll.enrollment.exception.CourseServiceUnavailableException;
import com.eduenroll.enrollment.exception.DuplicateEnrollmentException;
import com.eduenroll.enrollment.exception.EnrollmentNotFoundException;
import com.eduenroll.enrollment.model.Enrollment;
import com.eduenroll.enrollment.model.EnrollmentStatus;
import com.eduenroll.enrollment.repository.EnrollmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private CourseClient courseClient;

    @InjectMocks
    private EnrollmentService enrollmentService;

    private EnrollmentRequest request;
    private CourseDto openCourse;

    @BeforeEach
    void setUp() {
        request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        openCourse = new CourseDto(1L, "SFWE-510", "Cloud Native", 30, "OPEN");
    }

    @Test
    void createEnrollment_success_savesActiveEnrollment() {
        when(courseClient.getCourse(1L)).thenReturn(openCourse);
        when(enrollmentRepository.existsByCourseIdAndStudentEmailIgnoreCaseAndStatus(
                eq(1L), eq("ada@example.com"), eq(EnrollmentStatus.ACTIVE))).thenReturn(false);
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(0L);
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> {
            Enrollment e = invocation.getArgument(0);
            e.setId(10L);
            return e;
        });

        EnrollmentResponse response = enrollmentService.createEnrollment(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(response.enrollmentDate()).isNotNull();
        verify(enrollmentRepository).save(any(Enrollment.class));
    }

    @Test
    void createEnrollment_courseNotFound_propagatesException() {
        when(courseClient.getCourse(1L)).thenThrow(new CourseNotFoundException(1L));

        assertThatThrownBy(() -> enrollmentService.createEnrollment(request))
                .isInstanceOf(CourseNotFoundException.class);
    }

    @Test
    void createEnrollment_courseServiceUnavailable_propagatesException() {
        when(courseClient.getCourse(1L))
                .thenThrow(new CourseServiceUnavailableException("Course Service is unreachable"));

        assertThatThrownBy(() -> enrollmentService.createEnrollment(request))
                .isInstanceOf(CourseServiceUnavailableException.class);
    }

    @Test
    void createEnrollment_courseClosed_throwsCourseNotOpen() {
        CourseDto closedCourse = new CourseDto(1L, "SFWE-510", "Cloud Native", 30, "CLOSED");
        when(courseClient.getCourse(1L)).thenReturn(closedCourse);

        assertThatThrownBy(() -> enrollmentService.createEnrollment(request))
                .isInstanceOf(CourseNotOpenException.class);
    }

    @Test
    void createEnrollment_duplicateActive_throwsDuplicateEnrollment() {
        when(courseClient.getCourse(1L)).thenReturn(openCourse);
        when(enrollmentRepository.existsByCourseIdAndStudentEmailIgnoreCaseAndStatus(
                eq(1L), eq("ada@example.com"), eq(EnrollmentStatus.ACTIVE))).thenReturn(true);

        assertThatThrownBy(() -> enrollmentService.createEnrollment(request))
                .isInstanceOf(DuplicateEnrollmentException.class);
    }

    @Test
    void createEnrollment_capacityReached_throwsCourseFull() {
        when(courseClient.getCourse(1L)).thenReturn(openCourse);
        when(enrollmentRepository.existsByCourseIdAndStudentEmailIgnoreCaseAndStatus(
                anyLong(), anyString(), eq(EnrollmentStatus.ACTIVE))).thenReturn(false);
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(30L);

        assertThatThrownBy(() -> enrollmentService.createEnrollment(request))
                .isInstanceOf(CourseFullException.class);
    }

    @Test
    void getEnrollmentById_notFound_throws() {
        when(enrollmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.getEnrollmentById(99L))
                .isInstanceOf(EnrollmentNotFoundException.class);
    }

    @Test
    void getAllEnrollments_returnsAll() {
        Enrollment enrollment = new Enrollment(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findAll()).thenReturn(List.of(enrollment));

        List<EnrollmentResponse> responses = enrollmentService.getAllEnrollments();

        assertThat(responses).hasSize(1);
    }

    @Test
    void updateEnrollment_toCancelled_updatesStatus() {
        Enrollment enrollment = new Enrollment(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EnrollmentRequest cancelRequest = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com",
                EnrollmentStatus.CANCELLED);

        EnrollmentResponse response = enrollmentService.updateEnrollment(1L, cancelRequest);

        assertThat(response.status()).isEqualTo(EnrollmentStatus.CANCELLED);
    }

    @Test
    void updateEnrollment_reactivation_duplicateActive_throws() {
        Enrollment cancelled = new Enrollment(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.CANCELLED);
        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(cancelled));
        when(enrollmentRepository.existsByIdNotAndCourseIdAndStudentEmailIgnoreCaseAndStatus(
                eq(1L), eq(1L), eq("ada@example.com"), eq(EnrollmentStatus.ACTIVE))).thenReturn(true);

        EnrollmentRequest reactivateRequest = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com",
                EnrollmentStatus.ACTIVE);

        assertThatThrownBy(() -> enrollmentService.updateEnrollment(1L, reactivateRequest))
                .isInstanceOf(DuplicateEnrollmentException.class);
    }

    @Test
    void updateEnrollment_notFound_throws() {
        when(enrollmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.updateEnrollment(99L, request))
                .isInstanceOf(EnrollmentNotFoundException.class);
    }

    @Test
    void deleteEnrollment_hardDeletesFromRepository() {
        Enrollment enrollment = new Enrollment(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));

        enrollmentService.deleteEnrollment(1L);

        verify(enrollmentRepository).delete(enrollment);
    }

    @Test
    void deleteEnrollment_notFound_throws() {
        when(enrollmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.deleteEnrollment(99L))
                .isInstanceOf(EnrollmentNotFoundException.class);
    }
}
