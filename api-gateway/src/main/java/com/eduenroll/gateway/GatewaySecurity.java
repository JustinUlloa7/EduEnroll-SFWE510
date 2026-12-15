package com.eduenroll.gateway;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
class GatewaySecurity {

    @Bean
    SecurityWebFilterChain securityFilterChain(ServerHttpSecurity http) {
        Converter<Jwt, Mono<JwtAuthenticationToken>> roles = jwt -> {
            String role = jwt.getClaimAsString("role");
            return Mono.just(new JwtAuthenticationToken(jwt,
                    "USER".equals(role) || "ADMIN".equals(role)
                            ? List.of(new SimpleGrantedAuthority("ROLE_" + role)) : List.of()));
        };
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login",
                                "/api/auth/forgot-password", "/api/auth/reset-password").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/courses", "/api/courses/**",
                                "/api/enrollments", "/api/enrollments/**").hasAnyRole("USER", "ADMIN")
                        .pathMatchers(HttpMethod.POST, "/api/enrollments").hasAnyRole("USER", "ADMIN")
                        .pathMatchers("/api/courses", "/api/courses/**",
                                "/api/enrollments", "/api/enrollments/**").hasRole("ADMIN")
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(roles)))
                .build();
    }
}
