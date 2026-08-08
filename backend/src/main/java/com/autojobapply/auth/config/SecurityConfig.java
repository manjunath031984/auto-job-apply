package com.autojobapply.auth.config;

import com.autojobapply.auth.model.AuthenticatedUser;
import com.autojobapply.auth.model.Role;
import com.autojobapply.auth.service.UserProvisioningService;
import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.dto.ApiError;
import com.autojobapply.common.logging.CorrelationIdFilter;
import com.autojobapply.common.security.RateLimitingFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final AppProperties appProperties;
    private final UserProvisioningService userProvisioningService;
    private final RateLimitingFilter rateLimitingFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(
            AppProperties appProperties,
            UserProvisioningService userProvisioningService,
            RateLimitingFilter rateLimitingFilter,
            ObjectMapper objectMapper
    ) {
        this.appProperties = appProperties;
        this.userProvisioningService = userProvisioningService;
        this.rateLimitingFilter = rateLimitingFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness"
                        ).permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/docs/**", "/api/v1/swagger-ui/**", "/api/v1/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(supabaseJwtAuthenticationConverter()))
                        .authenticationEntryPoint((request, response, ex) -> writeError(
                                response, request.getRequestURI(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"
                        ))
                        .accessDeniedHandler((request, response, ex) -> writeError(
                                response, request.getRequestURI(), HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied"
                        ))
                )
                .addFilterBefore(rateLimitingFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder() {
        String secret = appProperties.getSupabase().getJwtSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("SUPABASE_JWT_SECRET / app.supabase.jwt-secret must be configured");
        }
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(appProperties.getCors().getAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of(CorrelationIdFilter.HEADER));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private Converter<Jwt, ? extends AbstractAuthenticationToken> supabaseJwtAuthenticationConverter() {
        return jwt -> {
            AuthenticatedUser user = userProvisioningService.provisionFromJwt(jwt);
            return new JwtAuthenticationToken(jwt, user.getAuthorities(), user.email()) {
                @Override
                public Object getPrincipal() {
                    return user;
                }
            };
        };
    }

    private void writeError(
            jakarta.servlet.http.HttpServletResponse response,
            String path,
            HttpStatus status,
            String code,
            String message
    ) throws java.io.IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiError body = new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path,
                MDC.get(CorrelationIdFilter.MDC_KEY),
                null
        );
        objectMapper.writeValue(response.getOutputStream(), body);
    }

    public static Role resolveRole(Jwt jwt, List<String> adminEmails, String email) {
        Object appMetadata = jwt.getClaim("app_metadata");
        if (appMetadata instanceof Map<?, ?> map) {
            Object role = map.get("role");
            if (role != null && "ADMIN".equalsIgnoreCase(String.valueOf(role))) {
                return Role.ADMIN;
            }
        }
        String claimRole = jwt.getClaimAsString("role");
        if ("ADMIN".equalsIgnoreCase(claimRole)) {
            return Role.ADMIN;
        }
        if (email != null && adminEmails.stream().anyMatch(e -> e.equalsIgnoreCase(email))) {
            return Role.ADMIN;
        }
        return Role.USER;
    }

    public static UUID requireSubject(Jwt jwt) {
        String sub = jwt.getSubject();
        if (sub == null || sub.isBlank()) {
            throw new IllegalArgumentException("JWT subject is required");
        }
        return UUID.fromString(sub);
    }
}
