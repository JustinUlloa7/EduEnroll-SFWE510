package com.eduenroll.load;

import java.time.Duration;
import java.util.Map;

import io.gatling.javaapi.core.Simulation;
import tools.jackson.databind.ObjectMapper;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class AuthenticatedCoursesSimulation extends Simulation {

    {
        int users = Integer.getInteger("eduenroll.users", 30);
        int rampSeconds = Integer.getInteger("eduenroll.rampSeconds", 10);
        int holdSeconds = Integer.getInteger("eduenroll.holdSeconds", 20);
        double allowedFailures = Double.parseDouble(System.getProperty("eduenroll.maxFailurePercent", "1"));
        String credentials = new ObjectMapper().writeValueAsString(Map.of(
                "email", requiredEnv("GATLING_EMAIL"), "password", requiredEnv("GATLING_PASSWORD")));

        var gateway = http.baseUrl(System.getProperty("eduenroll.gateway", "http://localhost:8080"))
                .acceptHeader("application/json");

        var traffic = scenario("Authenticated Course traffic")
                .exec(http("Gateway login").post("/api/auth/login")
                        .body(StringBody(credentials)).asJson()
                        .check(status().is(200), jsonPath("$.accessToken").saveAs("token")))
                .exitHereIfFailed()
                .during(Duration.ofSeconds(holdSeconds)).on(
                        exec(http("List courses through Gateway").get("/api/courses")
                                .header("Authorization", "Bearer #{token}")
                                .check(status().is(200), header("X-Course-Instance").exists()))
                                .pause(Duration.ofMillis(500)));

        setUp(traffic.injectOpen(rampUsers(users).during(Duration.ofSeconds(rampSeconds))))
                .protocols(gateway)
                .assertions(
                        details("Gateway login").failedRequests().count().is(0L),
                        details("List courses through Gateway").successfulRequests().count().gte((long) users),
                        global().failedRequests().percent().lte(allowedFailures),
                        details("List courses through Gateway").responseTime().percentile(95).lte(1500));
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set " + name + " before running Gatling");
        }
        return value;
    }
}
