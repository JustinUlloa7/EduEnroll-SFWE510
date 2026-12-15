package com.eduenroll.enrollment.client;

import com.eduenroll.enrollment.config.RestClientConfig;
import com.eduenroll.enrollment.exception.CourseServiceUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BearerPropagationTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void forwardsTheCurrentJwtUnchangedToCourseService() {
        Jwt token = Jwt.withTokenValue("original-user-jwt").header("alg", "RS256")
                .subject("student@example.com").claim("role", "USER").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
        RestClient.Builder builder = RestClient.builder().baseUrl("http://course-service")
                .requestInterceptor(RestClientConfig.forwardBearerToken());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://course-service/courses/42"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer original-user-jwt"))
                .andRespond(withSuccess("{\"id\":42,\"status\":\"OPEN\",\"capacity\":2}", MediaType.APPLICATION_JSON));

        assertThat(new CourseClient(builder.build()).getCourse(42L).id()).isEqualTo(42L);
        server.verify();
    }

    @Test
    void emptyServiceRegistryMapsToServiceUnavailable() {
        RestClient client = RestClient.builder().baseUrl("http://course-service")
                .requestInterceptor((request, body, execution) -> {
                    throw new IllegalStateException("No instances available for course-service");
                }).build();
        assertThatThrownBy(() -> new CourseClient(client).getCourse(42L))
                .isInstanceOf(CourseServiceUnavailableException.class);
    }
}
