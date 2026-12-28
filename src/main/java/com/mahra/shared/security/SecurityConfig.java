package com.mahra.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahra.shared.exception.GlobalExceptionHandler;
import com.mahra.shared.infrastructure.MahraProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Stateless bearer-token security, deny-by-default. CSRF is disabled because the API uses Authorization headers
 * and no cookies; revisit if cookie-based auth is ever introduced.
 * The management port (8081) must never be exposed publicly.
 */
@Configuration
@EnableMethodSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, MahraProperties props, ObjectMapper mapper, JwtDecoder decoder)
            throws Exception {
        AuthenticationEntryPoint entryPoint = (req, res, ex) -> write(res, mapper, HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED", "Authentication is required.", req.getRequestURI());
        AccessDeniedHandler denied = (req, res, ex) -> write(res, mapper, HttpStatus.FORBIDDEN,
                "FORBIDDEN", "You do not have permission to perform this action.", req.getRequestURI());

        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);

        http.csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.contentTypeOptions(Customizer.withDefaults()).frameOptions(f -> f.deny()))
            .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied))
            .oauth2ResourceServer(o -> o
                    .jwt(j -> j.decoder(decoder).jwtAuthenticationConverter(converter))
                    .authenticationEntryPoint(entryPoint).accessDeniedHandler(denied))
            .authorizeHttpRequests(a -> {
                a.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll();
                if (props.apiDocsPublic()) {
                    a.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                }
                a.requestMatchers(HttpMethod.POST, "/api/v1/auth/**").permitAll();
                a.requestMatchers(HttpMethod.GET, "/api/v1/stores/**", "/api/v1/carpet-listings/**",
                        "/api/v1/reference/**", "/api/v1/marketplace/search", "/api/v1/marketplace/featured",
                        "/api/v1/marketplace/listings/**").permitAll();
                a.requestMatchers("/api/v1/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN");
                a.anyRequest().authenticated();
            });
        return http.build();
    }

    private static void write(HttpServletResponse res, ObjectMapper mapper, HttpStatus status, String code,
                              String detail, String instance) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), GlobalExceptionHandler.problem(status, code, detail, instance));
    }
}
