package com.eduenroll.enrollment.controller;

import com.eduenroll.enrollment.dto.EnrollmentRequest;
import com.eduenroll.enrollment.dto.EnrollmentResponse;
import com.eduenroll.enrollment.service.EnrollmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @GetMapping
    public ResponseEntity<List<EnrollmentResponse>> getAllEnrollments(Authentication user) {
        return ResponseEntity.ok(enrollmentService.getAllEnrollments().stream()
                .filter(enrollment -> canAccess(user, enrollment.studentEmail()))
                .toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnrollmentResponse> getEnrollmentById(@PathVariable Long id, Authentication user) {
        EnrollmentResponse enrollment = enrollmentService.getEnrollmentById(id);
        requireAccess(user, enrollment.studentEmail());
        return ResponseEntity.ok(enrollment);
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> createEnrollment(@Valid @RequestBody EnrollmentRequest request,
                                                                Authentication user) {
        requireAccess(user, request.studentEmail());
        EnrollmentResponse created = enrollmentService.createEnrollment(request);
        return ResponseEntity.created(URI.create("/enrollments/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<EnrollmentResponse> updateEnrollment(@PathVariable Long id,
                                                                @Valid @RequestBody EnrollmentRequest request) {
        return ResponseEntity.ok(enrollmentService.updateEnrollment(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEnrollment(@PathVariable Long id) {
        enrollmentService.deleteEnrollment(id);
        return ResponseEntity.noContent().build();
    }

    private static void requireAccess(Authentication user, String email) {
        if (!canAccess(user, email)) {
            throw new AccessDeniedException("Enrollment belongs to another user");
        }
    }

    private static boolean canAccess(Authentication user, String email) {
        if (user == null) {
            return false;
        }
        return user.getAuthorities().stream().anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))
                || (user instanceof JwtAuthenticationToken token
                    && email.equalsIgnoreCase(token.getToken().getSubject()));
    }
}
