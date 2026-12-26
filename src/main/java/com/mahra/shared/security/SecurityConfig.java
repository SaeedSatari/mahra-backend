package com.mahra.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahra.shared.exception.GlobalExceptionHandler;
import com.mahra.shared.infrastructure.MahraProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Phase 1 baseline: stateless, deny-by-default. Real authentication (JWT, refresh rotation, RBAC) arrives in Phase 2.
 * CSRF is disabled because the API is token-based and uses no cookies; revisit if cookie auth is introduced.
 * The management port (8081) must never be exposed publicly; it is only reachable on the internal network.
 */
@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, MahraProperties props, ObjectMapper mapper) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.contentTypeOptions(Customizer.withDefaults())
                    .frameOptions(f -> f.deny()))
            .exceptionHandling(e -> e
                    .authenticationEntryPoint((req, res, ex) -> write(res, mapper, HttpStatus.UNAUTHORIZED,
                            "UNAUTHORIZED", "Authentication is required.", req.getRequestURI()))
                    .accessDeniedHandler((req, res, ex) -> write(res, mapper, HttpStatus.FORBIDDEN,
                            "FORBIDDEN", "You do not have permission to perform this action.", req.getRequestURI())))
            .authorizeHttpRequests(a -> {
                a.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll();
                if (props.apiDocsPublic()) {
                    a.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                }
                a.anyRequest().authenticated();
            });
        return http.build();
    }

    private static void write(jakarta.servlet.http.HttpServletResponse res, ObjectMapper mapper, HttpStatus status,
                              String code, String detail, String instance) throws java.io.IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), GlobalExceptionHandler.problem(status, code, detail, instance));
    }
}
