package com.eduenroll.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestClient;

/**
 * Verifies that the Config Server resolves properties from a native filesystem backend without
 * relying on any external service (Git, database, etc.). This mirrors how the real config-repo/
 * is served, but points at a small, self-contained directory under test resources.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("native")
@TestPropertySource(properties = "spring.cloud.config.server.native.search-locations=classpath:/config")
class ConfigServerApplicationTests {

    @LocalServerPort
    private int port;

    @Test
    void contextLoads() {
        // No assertions needed - a failure here means the application context (including
        // @EnableConfigServer wiring) did not start correctly.
    }

    @Test
    void resolvesPropertiesForTestApplication() {
        RestClient restClient = RestClient.create();
        String body = restClient.get()
                .uri("http://localhost:" + port + "/test-app/default")
                .retrieve()
                .body(String.class);

        assertThat(body).contains("app.environment").contains("TEST");
    }
}
