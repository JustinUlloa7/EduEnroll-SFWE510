package com.eduenroll.course.config;

import com.eduenroll.course.controller.CourseController;
import com.eduenroll.course.dto.CourseResponse;
import com.eduenroll.course.model.CourseStatus;
import com.eduenroll.course.service.CourseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CourseController.class)
@Import(ApiSecurity.class)
class ApiSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean CourseService courses;
    @MockitoBean JwtDecoder decoder;

    @Test
    void missingAndInvalidTokensAreUnauthorized() throws Exception {
        when(decoder.decode("invalid")).thenThrow(new BadJwtException("Invalid signature"));
        mvc.perform(get("/courses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/courses").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userReadsButCannotCreate() throws Exception {
        when(decoder.decode("user")).thenReturn(jwt("user", "USER"));
        mvc.perform(get("/courses").header(HttpHeaders.AUTHORIZATION, "Bearer user")).andExpect(status().isOk());
        mvc.perform(create("user")).andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreate() throws Exception {
        when(decoder.decode("admin")).thenReturn(jwt("admin", "ADMIN"));
        when(courses.createCourse(any())).thenReturn(new CourseResponse(1L, "TEST", "Test", null, "Instructor", 2, CourseStatus.OPEN));
        mvc.perform(create("admin")).andExpect(status().isCreated());
    }

    private static Jwt jwt(String token, String role) {
        return Jwt.withTokenValue(token).header("alg", "RS256").subject("student@example.com")
                .claim("role", role).build();
    }

    private static MockHttpServletRequestBuilder create(String token) {
        return post("/courses").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"courseCode":"TEST","title":"Test","instructor":"Instructor","capacity":2,"status":"OPEN"}
                        """);
    }
}
