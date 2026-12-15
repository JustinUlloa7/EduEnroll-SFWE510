package com.eduenroll.enrollment.repository;

import com.eduenroll.enrollment.model.Enrollment;
import com.eduenroll.enrollment.model.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    boolean existsByCourseIdAndStudentEmailIgnoreCaseAndStatus(Long courseId, String studentEmail,
                                                                EnrollmentStatus status);

    boolean existsByIdNotAndCourseIdAndStudentEmailIgnoreCaseAndStatus(Long id, Long courseId,
                                                                        String studentEmail,
                                                                        EnrollmentStatus status);

    long countByCourseIdAndStatus(Long courseId, EnrollmentStatus status);
}
