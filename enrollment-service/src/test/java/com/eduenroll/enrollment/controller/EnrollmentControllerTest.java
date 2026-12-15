package com.eduenroll.enrollment.controller;

import com.eduenroll.enrollment.config.ApiSecurity;
import com.eduenroll.enrollment.dto.EnrollmentRequest;
import com.eduenroll.enrollment.dto.EnrollmentResponse;
import com.eduenroll.enrollment.exception.CourseFullException;
import com.eduenroll.enrollment.exception.CourseNotFoundException;
import com.eduenroll.enrollment.exception.CourseNotOpenException;
import com.eduenroll.enrollment.exception.CourseServiceUnavailableException;
import com.eduenroll.enrollment.exception.DuplicateEnrollmentException;
import com.eduenroll.enrollment.exception.EnrollmentNotFoundException;
import com.eduenroll.enrollment.model.EnrollmentStatus;
import com.eduenroll.enrollment.service.EnrollmentService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(ApiSecurity.class)
@WebMvcTest(EnrollmentController.class)
class EnrollmentControllerTest {

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private MockMvc mockMvc;

    @BeforeEach
    void authenticatedAdmin(WebApplicationContext context) {
        when(jwtDecoder.decode("test-admin")).thenReturn(Jwt.withTokenValue("test-admin")
                .header("alg", "RS256").subject("admin@example.com").claim("role", "ADMIN").build());
        mockMvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").header(HttpHeaders.AUTHORIZATION, "Bearer test-admin"))
                .build();
    }

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private EnrollmentService enrollmentService;

    @Test
    void getAllEnrollments_returns200() throws Exception {
        when(enrollmentService.getAllEnrollments()).thenReturn(java.util.List.of());

        mockMvc.perform(get("/enrollments"))
                .andExpect(status().isOk());
    }

    @Test
    void getEnrollmentById_found_returns200() throws Exception {
        EnrollmentResponse response = new EnrollmentResponse(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        when(enrollmentService.getEnrollmentById(1L)).thenReturn(response);

        mockMvc.perform(get("/enrollments/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentEmail").value("ada@example.com"));
    }

    @Test
    void getEnrollmentById_notFound_returns404() throws Exception {
        when(enrollmentService.getEnrollmentById(99L)).thenThrow(new EnrollmentNotFoundException(99L));

        mockMvc.perform(get("/enrollments/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void createEnrollment_valid_returns201WithLocation() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        EnrollmentResponse response = new EnrollmentResponse(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class))).thenReturn(response);

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/enrollments/1"));
    }

    @Test
    void createEnrollment_invalidBody_returns400() throws Exception {
        EnrollmentRequest invalid = new EnrollmentRequest(null, "", "not-an-email", null);

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createEnrollment_courseNotFound_returns404() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class)))
                .thenThrow(new CourseNotFoundException(1L));

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createEnrollment_courseServiceUnavailable_returns503() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class)))
                .thenThrow(new CourseServiceUnavailableException("Course Service is unreachable"));

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void createEnrollment_courseNotOpen_returns409() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class)))
                .thenThrow(new CourseNotOpenException(1L));

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void createEnrollment_duplicateEnrollment_returns409() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class)))
                .thenThrow(new DuplicateEnrollmentException(1L, "ada@example.com"));

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void createEnrollment_courseFull_returns409() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.createEnrollment(any(EnrollmentRequest.class)))
                .thenThrow(new CourseFullException(1L));

        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateEnrollment_valid_returns200() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com",
                EnrollmentStatus.CANCELLED);
        EnrollmentResponse response = new EnrollmentResponse(1L, 1L, "Ada Lovelace", "ada@example.com",
                LocalDateTime.now(), EnrollmentStatus.CANCELLED);
        when(enrollmentService.updateEnrollment(eq(1L), any(EnrollmentRequest.class))).thenReturn(response);

        mockMvc.perform(put("/enrollments/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void updateEnrollment_notFound_returns404() throws Exception {
        EnrollmentRequest request = new EnrollmentRequest(1L, "Ada Lovelace", "ada@example.com", null);
        when(enrollmentService.updateEnrollment(eq(99L), any(EnrollmentRequest.class)))
                .thenThrow(new EnrollmentNotFoundException(99L));

        mockMvc.perform(put("/enrollments/{id}", 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateEnrollment_invalidBody_returns400() throws Exception {
        EnrollmentRequest invalid = new EnrollmentRequest(null, "", "not-an-email", null);

        mockMvc.perform(put("/enrollments/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteEnrollment_returns204() throws Exception {
        mockMvc.perform(delete("/enrollments/{id}", 1L))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteEnrollment_notFound_returns404() throws Exception {
        org.mockito.Mockito.doThrow(new EnrollmentNotFoundException(99L))
                .when(enrollmentService).deleteEnrollment(eq(99L));

        mockMvc.perform(delete("/enrollments/{id}", 99L))
                .andExpect(status().isNotFound());
    }
}
