package com.eduenroll.course.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class InstanceHeader extends OncePerRequestFilter {

    private final String instance;

    InstanceHeader(@Value("${HOSTNAME:local}") String instance) {
        this.instance = instance;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (request.getServletPath().equals("/courses") || request.getServletPath().startsWith("/courses/")) {
            response.setHeader("X-Course-Instance", instance);
        }
        chain.doFilter(request, response);
    }
}
