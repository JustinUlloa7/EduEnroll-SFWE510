package com.eduenroll.enrollment.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Logs, once at startup, which environment this instance is configured with. This makes it easy
 * to tell dev vs. prod apart during the demo without changing any business logic. Never logs the
 * datasource password.
 */
@Component
public class StartupInfoLogger {

    private static final Logger log = LoggerFactory.getLogger(StartupInfoLogger.class);

    private final Environment environment;

    @Value("${app.environment:UNKNOWN}")
    private String appEnvironment;

    @Value("${spring.datasource.url:unknown}")
    private String datasourceUrl;

    public StartupInfoLogger(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logStartupInfo() {
        log.info(
                "Enrollment Service started. app.environment={}, active profiles={}, datasource={}",
                appEnvironment,
                String.join(",", environment.getActiveProfiles()),
                datasourceUrl);
    }
}
