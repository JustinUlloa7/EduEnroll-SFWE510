package com.eduenroll.enrollment.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient courseRestClient(
            @Value("${course-service.url}") String courseServiceUrl,
            @Value("${course-service.connect-timeout:2000}") long connectTimeoutMillis,
            @Value("${course-service.read-timeout:3000}") long readTimeoutMillis) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMillis))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMillis));

        return RestClient.builder()
                .baseUrl(courseServiceUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
