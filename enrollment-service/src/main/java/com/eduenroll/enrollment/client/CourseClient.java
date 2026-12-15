package com.eduenroll.enrollment.client;

import com.eduenroll.enrollment.exception.CourseNotFoundException;
import com.eduenroll.enrollment.exception.CourseServiceUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class CourseClient {

    private final RestClient courseRestClient;

    public CourseClient(RestClient courseRestClient) {
        this.courseRestClient = courseRestClient;
    }

    public CourseDto getCourse(Long courseId) {
        try {
            return courseRestClient.get()
                    .uri("/courses/{id}", courseId)
                    .retrieve()
                    .body(CourseDto.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new CourseNotFoundException(courseId);
        } catch (HttpServerErrorException ex) {
            throw new CourseServiceUnavailableException(
                    "Course Service returned a server error while looking up course " + courseId, ex);
        } catch (ResourceAccessException ex) {
            throw new CourseServiceUnavailableException(
                    "Course Service is unreachable while looking up course " + courseId, ex);
        }
    }
}
