package com.eduenroll.enrollment.service;

import com.eduenroll.enrollment.client.CourseClient;
import com.eduenroll.enrollment.client.CourseDto;
import com.eduenroll.enrollment.dto.EnrollmentRequest;
import com.eduenroll.enrollment.dto.EnrollmentResponse;
import com.eduenroll.enrollment.exception.CourseFullException;
import com.eduenroll.enrollment.exception.CourseNotOpenException;
import com.eduenroll.enrollment.exception.DuplicateEnrollmentException;
import com.eduenroll.enrollment.exception.EnrollmentNotFoundException;
import com.eduenroll.enrollment.model.Enrollment;
import com.eduenroll.enrollment.model.EnrollmentStatus;
import com.eduenroll.enrollment.repository.EnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final CourseClient courseClient;

    public EnrollmentService(EnrollmentRepository enrollmentRepository, CourseClient courseClient) {
        this.enrollmentRepository = enrollmentRepository;
        this.courseClient = courseClient;
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> getAllEnrollments() {
        return enrollmentRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse getEnrollmentById(Long id) {
        return toResponse(findEnrollmentOrThrow(id));
    }

    // Count-then-save is not atomic: two concurrent requests could both pass the duplicate/
    // capacity checks and both insert before either commits. This is an accepted Phase 1
    // limitation (single-person project, low concurrency); it would need a DB-level constraint
    // or pessimistic locking to close completely.
    @Transactional
    public EnrollmentResponse createEnrollment(EnrollmentRequest request) {
        Long courseId = request.courseId();
        CourseDto course = courseClient.getCourse(courseId);

        if (!course.isOpen()) {
            throw new CourseNotOpenException(courseId);
        }
        if (enrollmentRepository.existsByCourseIdAndStudentEmailIgnoreCaseAndStatus(
                courseId, request.studentEmail(), EnrollmentStatus.ACTIVE)) {
            throw new DuplicateEnrollmentException(courseId, request.studentEmail());
        }
        long activeCount = enrollmentRepository.countByCourseIdAndStatus(courseId, EnrollmentStatus.ACTIVE);
        if (course.capacity() != null && activeCount >= course.capacity()) {
            throw new CourseFullException(courseId);
        }

        Enrollment enrollment = new Enrollment();
        enrollment.setCourseId(courseId);
        enrollment.setStudentName(request.studentName());
        enrollment.setStudentEmail(request.studentEmail());
        enrollment.setEnrollmentDate(LocalDateTime.now());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    // courseId is immutable on PUT: any value supplied in the request is ignored, and the
    // enrollment's original courseId is kept. studentName, studentEmail and status may change.
    // If status is omitted, the current status is kept. Reactivating (CANCELLED -> ACTIVE)
    // re-runs the duplicate-ACTIVE check (excluding this enrollment itself).
    @Transactional
    public EnrollmentResponse updateEnrollment(Long id, EnrollmentRequest request) {
        Enrollment enrollment = findEnrollmentOrThrow(id);

        EnrollmentStatus newStatus = request.status() != null ? request.status() : enrollment.getStatus();
        if (newStatus == EnrollmentStatus.ACTIVE && enrollment.getStatus() != EnrollmentStatus.ACTIVE
                && enrollmentRepository.existsByIdNotAndCourseIdAndStudentEmailIgnoreCaseAndStatus(
                        id, enrollment.getCourseId(), request.studentEmail(), EnrollmentStatus.ACTIVE)) {
            throw new DuplicateEnrollmentException(enrollment.getCourseId(), request.studentEmail());
        }

        enrollment.setStudentName(request.studentName());
        enrollment.setStudentEmail(request.studentEmail());
        enrollment.setStatus(newStatus);

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Transactional
    public void deleteEnrollment(Long id) {
        Enrollment enrollment = findEnrollmentOrThrow(id);
        enrollmentRepository.delete(enrollment);
    }

    private Enrollment findEnrollmentOrThrow(Long id) {
        return enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException(id));
    }

    private EnrollmentResponse toResponse(Enrollment enrollment) {
        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getCourseId(),
                enrollment.getStudentName(),
                enrollment.getStudentEmail(),
                enrollment.getEnrollmentDate(),
                enrollment.getStatus()
        );
    }
}
