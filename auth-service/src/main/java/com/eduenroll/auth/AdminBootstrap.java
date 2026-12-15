package com.eduenroll.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AdminBootstrap {

    @Bean
    ApplicationRunner createConfiguredAdmin(AuthService auth,
                                          @Value("${auth.admin-email:}") String email,
                                          @Value("${auth.admin-password:}") String password) {
        return arguments -> auth.bootstrapAdmin(email, password);
    }
}
