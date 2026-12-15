package com.eduenroll.enrollment.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    // Keep this builder out of Eureka's unqualified HTTP client lookup.
    @Bean(defaultCandidate = false)
    @LoadBalanced
    RestClient.Builder discoveryRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    RestClient courseRestClient(
            @Qualifier("discoveryRestClientBuilder") RestClient.Builder builder,
            @Value("${course-service.url:http://course-service}") String courseServiceUrl,
            @Value("${course-service.connect-timeout:2000}") long connectTimeoutMillis,
            @Value("${course-service.read-timeout:3000}") long readTimeoutMillis) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMillis))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMillis));

        return builder
                .baseUrl(courseServiceUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(forwardBearerToken())
                .build();
    }

    public static ClientHttpRequestInterceptor forwardBearerToken() {
        return (request, body, execution) -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth) {
                request.getHeaders().setBearerAuth(auth.getToken().getTokenValue());
            }
            return execution.execute(request, body);
        };
    }
}
