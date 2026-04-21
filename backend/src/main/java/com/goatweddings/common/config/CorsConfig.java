package com.goatweddings.common.config;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * CORS (Cross-Origin Resource Sharing) configuration.
 * Allows the frontend application to communicate with the backend API.
 *
 * <p>Example configuration in application.yml:</p>
 * <pre>
 * cors:
 *   allowed-origins:
 *     - http://localhost:3000
 *     - https://goatweddings.com
 *   allowed-methods:
 *     - GET
 *     - POST
 *     - PUT
 *     - DELETE
 *     - PATCH
 *     - OPTIONS
 *   allowed-headers:
 *     - "*"
 *   allow-credentials: true
 *   max-age: 3600
 * </pre>
 */
@Slf4j
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "cors")
public class CorsConfig {

    /**
     * List of allowed origins (frontend URLs).
     * Default: localhost:3000 for development
     */
    private List<String> allowedOrigins = Arrays.asList(
            "http://localhost:3000",
            "http://127.0.0.1:3000"
    );

    /**
     * List of allowed HTTP methods.
     */
    private List<String> allowedMethods = Arrays.asList(
            "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD"
    );

    /**
     * List of allowed headers.
     * "*" means all headers are allowed.
     */
    private List<String> allowedHeaders = Arrays.asList(
            "Authorization",
            "Content-Type",
            "Accept",
            "Origin",
            "X-Requested-With",
            "Access-Control-Request-Method",
            "Access-Control-Request-Headers",
            "X-Tenant-ID",
            "X-CSRF-TOKEN",
            "X-XSRF-TOKEN"
    );

    /**
     * List of headers exposed to the client.
     */
    private List<String> exposedHeaders = Arrays.asList(
            "Authorization",
            "Content-Disposition",
            "X-Total-Count",
            "X-Page-Number",
            "X-Page-Size"
    );

    /**
     * Whether credentials (cookies, authorization headers) are allowed.
     */
    private boolean allowCredentials = true;

    /**
     * How long the preflight request can be cached (in seconds).
     * Default: 1 hour
     */
    private long maxAge = 3600;

    /**
     * URL pattern to apply CORS configuration.
     */
    private String pattern = "/api/**";

    /**
     * Creates CORS configuration source for Spring Security.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Set allowed origins
        configuration.setAllowedOrigins(allowedOrigins);

        // Set allowed methods
        configuration.setAllowedMethods(allowedMethods);

        // Set allowed headers
        configuration.setAllowedHeaders(allowedHeaders);

        // Set exposed headers
        configuration.setExposedHeaders(exposedHeaders);

        // Allow credentials
        configuration.setAllowCredentials(allowCredentials);

        // Set max age for preflight cache
        configuration.setMaxAge(maxAge);

        // Apply to all API endpoints
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(pattern, configuration);

        logCorsConfiguration();

        return source;
    }

    /**
     * WebMvc CORS configuration (alternative approach).
     * Used when not using Spring Security's CORS.
     */
    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping(pattern)
                        .allowedOrigins(allowedOrigins.toArray(new String[0]))
                        .allowedMethods(allowedMethods.toArray(new String[0]))
                        .allowedHeaders(allowedHeaders.toArray(new String[0]))
                        .exposedHeaders(exposedHeaders.toArray(new String[0]))
                        .allowCredentials(allowCredentials)
                        .maxAge(maxAge);
            }
        };
    }

    /**
     * Logs the CORS configuration for debugging.
     */
    private void logCorsConfiguration() {
        log.info("CORS Configuration:");
        log.info("  - Allowed Origins: {}", allowedOrigins);
        log.info("  - Allowed Methods: {}", allowedMethods);
        log.info("  - Allow Credentials: {}", allowCredentials);
        log.info("  - Max Age: {} seconds", maxAge);
        log.info("  - Pattern: {}", pattern);
    }

    // ==================== Helper Methods ====================

    /**
     * Checks if an origin is allowed.
     *
     * @param origin the origin to check
     * @return true if allowed
     */
    public boolean isOriginAllowed(String origin) {
        if (origin == null) {
            return false;
        }
        // Check for wildcard
        if (allowedOrigins.contains("*")) {
            return true;
        }
        return allowedOrigins.stream()
                .anyMatch(allowed -> allowed.equalsIgnoreCase(origin));
    }

    /**
     * Adds an origin to the allowed list dynamically.
     *
     * @param origin the origin to add
     */
    public void addAllowedOrigin(String origin) {
        if (!allowedOrigins.contains(origin)) {
            allowedOrigins.add(origin);
            log.info("Added allowed origin: {}", origin);
        }
    }

    /**
     * Creates a CorsConfiguration for a specific origin.
     * Useful for tenant-specific CORS settings.
     *
     * @param origin the specific origin
     * @return CorsConfiguration for that origin
     */
    public CorsConfiguration createConfigurationForOrigin(String origin) {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOrigin(origin);
        config.setAllowedMethods(allowedMethods);
        config.setAllowedHeaders(allowedHeaders);
        config.setExposedHeaders(exposedHeaders);
        config.setAllowCredentials(allowCredentials);
        config.setMaxAge(maxAge);
        return config;
    }
}
