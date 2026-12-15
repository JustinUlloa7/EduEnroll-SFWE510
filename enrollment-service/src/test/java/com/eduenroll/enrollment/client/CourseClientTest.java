package com.eduenroll.enrollment.client;

import com.eduenroll.enrollment.exception.CourseNotFoundException;
import com.eduenroll.enrollment.exception.CourseServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CourseClientTest {

    private MockRestServiceServer mockServer;
    private CourseClient courseClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://course-service");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        courseClient = new CourseClient(builder.build());
    }

    @Test
    void getCourse_success_mapsResponse() {
        mockServer.expect(requestTo("http://course-service/courses/1"))
                .andExpect(method(GET))
                .andRespond(withSuccess(
                        "{\"id\":1,\"courseCode\":\"SFWE-510\",\"title\":\"Cloud Native\",\"capacity\":30,\"status\":\"OPEN\"}",
                        MediaType.APPLICATION_JSON));

        CourseDto course = courseClient.getCourse(1L);

        assertThat(course.id()).isEqualTo(1L);
        assertThat(course.courseCode()).isEqualTo("SFWE-510");
        assertThat(course.isOpen()).isTrue();
    }

    @Test
    void getCourse_notFound_throwsCourseNotFoundException() {
        mockServer.expect(requestTo("http://course-service/courses/99"))
                .andExpect(method(GET))
                .andRespond(withStatus(NOT_FOUND));

        assertThatThrownBy(() -> courseClient.getCourse(99L))
                .isInstanceOf(CourseNotFoundException.class);
    }

    @Test
    void getCourse_serverError_throwsCourseServiceUnavailableException() {
        mockServer.expect(requestTo("http://course-service/courses/1"))
                .andExpect(method(GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> courseClient.getCourse(1L))
                .isInstanceOf(CourseServiceUnavailableException.class);
    }

    @Test
    void getCourse_connectionError_throwsCourseServiceUnavailableException() {
        mockServer.expect(requestTo("http://course-service/courses/1"))
                .andExpect(method(GET))
                .andRespond(request -> {
                    throw new IOException("connection refused");
                });

        assertThatThrownBy(() -> courseClient.getCourse(1L))
                .isInstanceOf(CourseServiceUnavailableException.class);
    }
}
