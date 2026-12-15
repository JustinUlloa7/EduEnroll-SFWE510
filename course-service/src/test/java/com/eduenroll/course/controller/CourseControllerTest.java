package com.eduenroll.course.controller;

import com.eduenroll.course.dto.CourseRequest;
import com.eduenroll.course.dto.CourseResponse;
import com.eduenroll.course.exception.CourseNotFoundException;
import com.eduenroll.course.exception.DuplicateCourseCodeException;
import com.eduenroll.course.model.CourseStatus;
import com.eduenroll.course.service.CourseService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(CourseController.class)
class CourseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CourseService courseService;

    @Test
    void getCourseById_found_returns200() throws Exception {
        CourseResponse response = new CourseResponse(1L, "SFWE-510", "Cloud Native Software Development",
                "desc", "Tomas Cerny", 30, CourseStatus.OPEN);
        when(courseService.getCourseById(1L)).thenReturn(response);

        mockMvc.perform(get("/courses/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseCode").value("SFWE-510"));
    }

    @Test
    void getCourseById_notFound_returns404() throws Exception {
        when(courseService.getCourseById(99L)).thenThrow(new CourseNotFoundException(99L));

        mockMvc.perform(get("/courses/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void createCourse_valid_returns201WithLocation() throws Exception {
        CourseRequest request = new CourseRequest("SFWE-510", "Cloud Native Software Development",
                "desc", "Tomas Cerny", 30, CourseStatus.OPEN);
        CourseResponse response = new CourseResponse(1L, "SFWE-510", "Cloud Native Software Development",
                "desc", "Tomas Cerny", 30, CourseStatus.OPEN);
        when(courseService.createCourse(any(CourseRequest.class))).thenReturn(response);

        mockMvc.perform(post("/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/courses/1"));
    }

    @Test
    void createCourse_invalidBody_returns400() throws Exception {
        CourseRequest invalid = new CourseRequest("", "", "desc", "", 0, null);

        mockMvc.perform(post("/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCourse_duplicateCourseCode_returns409() throws Exception {
        CourseRequest request = new CourseRequest("SFWE-510", "Cloud Native Software Development",
                "desc", "Tomas Cerny", 30, CourseStatus.OPEN);
        when(courseService.createCourse(any(CourseRequest.class)))
                .thenThrow(new DuplicateCourseCodeException("SFWE-510"));

        mockMvc.perform(post("/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteCourse_notFound_returns404() throws Exception {
        org.mockito.Mockito.doThrow(new CourseNotFoundException(99L))
                .when(courseService).deleteCourse(eq(99L));

        mockMvc.perform(delete("/courses/{id}", 99L))
                .andExpect(status().isNotFound());
    }
}
