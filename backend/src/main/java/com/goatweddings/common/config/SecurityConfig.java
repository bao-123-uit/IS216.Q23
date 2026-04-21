package com.goatweddings.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.common.constant.AppConstants;
import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.server.CookieSameSiteSupplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.XXssProtectionHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Spring Security configuration for GoatWeddings application.
 *
 * <p>Configures:</p>
 * <ul>
 *   <li>JWT-based stateless authentication with HS512 signature</li>
 *   <li>BCrypt password hashing (strength 12)</li>
 *   <li>Role-based authorization (ADMIN, MANAGER, STAFF)</li>
 *   <li>Brute force protection via User entity</li>
 *   <li>Refresh token rotation for session management</li>
 *   <li>Account locking after 5 failed attempts (30 min)</li>
 *   <li>CORS support for frontend integration</li>
 *   <li>Security headers (XSS, CSP, HSTS, etc.)</li>
 *   <li>Custom error handling for authentication/authorization failures</li>
 * </ul>
 *
 * <h3>CSRF Protection Strategy (OWASP A05:2021)</h3>
 * <p>Three-layer CSRF defense:</p>
 * <ol>
 *   <li><b>CSRF Token</b> — {@link CookieCsrfTokenRepository} sets {@code XSRF-TOKEN} cookie
 *       with {@code SameSite=Lax}. Frontend reads cookie and sends token as
 *       {@code X-XSRF-TOKEN} header on state-changing requests.</li>
 *   <li><b>Origin/Referer Validation</b> — {@link OriginValidationFilter} verifies the
 *       Origin or Referer header matches trusted origins from {@link CorsConfig}.</li>
 *   <li><b>SameSite Cookies</b> — All cookies set with {@code SameSite=Lax} to prevent
 *       cross-site cookie attachment by the browser.</li>
 * </ol>
 *
 * <p>API endpoints using JWT Authorization header are exempt from CSRF token check
 * because browsers never auto-attach Authorization headers cross-origin.
 * CSRF tokens are required for any form-based or cookie-authenticated endpoints.</p>
 *
 * <p>Security features implemented (OWASP Top 10):</p>
 * <ul>
 *   <li>A01:2021 - Broken Access Control: Role-based authorization</li>
 *   <li>A02:2021 - Cryptographic Failures: BCrypt password hashing, HS512 JWT</li>
 *   <li>A03:2021 - Injection: CSP headers, parameterized queries</li>
 *   <li>A05:2021 - Security Misconfiguration: CSRF tokens, Origin validation, SameSite</li>
 *   <li>A07:2021 - XSS: XSS protection headers, Content-Security-Policy</li>
 * </ul>
 *
 * @see JwtAuthenticationFilter
 * @see OriginValidationFilter
 * @see EnableMethodSecurity
 */
@Slf4j
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true, jsr250Enabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OriginValidationFilter originValidationFilter;
    private final UserDetailsService userDetailsService;
    private final CorsConfigurationSource corsConfigurationSource;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Value("${app.security.cookie-secure:false}")
    private boolean cookieSecure;

    // ==================== Public Endpoints (No Authentication Required) ====================

    /**
     * Authentication endpoints that don't require JWT.
     */
    private static final String[] AUTH_WHITELIST = {
            "/api/v1/auth/login",
            "/api/v1/auth/login/**",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/auth/refresh-token",
            "/api/v1/auth/logout/token",
            "/api/v1/auth/account/locked",
            "/api/v1/auth/validate"
    };

    /**
     * Swagger/OpenAPI documentation endpoints.
     */
    private static final String[] SWAGGER_WHITELIST = {
            "/api/swagger-ui/**",
            "/api/swagger-ui.html",
            "/api/api-docs/**",
            "/api/api-docs.yaml",
            "/api/swagger-resources/**",
            "/api/webjars/**",
            "/v3/api-docs/**",
            "/api-docs/**",
            "/api-docs.yaml",
            "/swagger-ui/**",
            "/swagger-ui.html"
    };

    /**
     * Actuator health/info endpoints for monitoring.
     */
    private static final String[] ACTUATOR_WHITELIST = {
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info"
    };

    /**
     * Payment gateway webhook endpoints — called by external services (no JWT).
     */
    private static final String[] WEBHOOK_WHITELIST = {
            "/api/v1/hooks/**"
    };

    /**
     * Static resources and error pages.
     */
    private static final String[] STATIC_WHITELIST = {
            "/error",
            "/favicon.ico",
            "/",
            "/index.html"
    };

    /**
     * Endpoints exempt from CSRF token validation.
     * These endpoints use JWT Authorization header (not cookies) for authentication,
     * so CSRF is not a vector. Stateless API calls from SPA and mobile apps
     * need this exemption to avoid double-authentication friction.
     */
    private static final String[] CSRF_EXEMPT_PATHS = {
            "/api/v1/**"
    };

    /**
     * CSRF token endpoint — frontend GETs this to obtain a fresh CSRF token cookie.
     */
    private static final String CSRF_TOKEN_ENDPOINT = "/api/csrf/token";

    // ==================== Security Filter Chain ====================

    /**
     * Configures the main security filter chain.
     *
     * <p>Features:</p>
     * <ul>
     *   <li>Stateless session management (JWT-based)</li>
     *   <li>CSRF token via cookie with SameSite=Lax</li>
     *   <li>Origin/Referer validation filter</li>
     *   <li>Role-based endpoint authorization</li>
     *   <li>Security headers for XSS, CSP, HSTS</li>
     *   <li>JWT filter before UsernamePasswordAuthenticationFilter</li>
     * </ul>
     *
     * @param http the HttpSecurity builder
     * @return the configured SecurityFilterChain
     * @throws Exception if configuration fails
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // ==================== CSRF Configuration ====================
                // Three-layer CSRF defense:
                //   Layer 1: CSRF token via XSRF-TOKEN cookie + X-XSRF-TOKEN header
                //   Layer 2: Origin/Referer validation (OriginValidationFilter)
                //   Layer 3: SameSite=Lax on all cookies (CookieSameSiteSupplier bean)
                //
                // JWT API endpoints (/api/v1/**) are exempt from CSRF token check because:
                //   1. They use Authorization header (not auto-attached by browser)
                //   2. Origin/Referer filter still protects these endpoints
                //   3. SameSite cookies prevent cross-site cookie attachment
                //
                // Non-API endpoints (forms, CSRF token endpoint) DO require CSRF token.
                .csrf(csrf -> csrf
                        // Store CSRF token in a cookie readable by JavaScript (HttpOnly=false)
                        // so the Next.js frontend can read it and send as X-XSRF-TOKEN header.
                        // The cookie is set with SameSite=Lax via CookieSameSiteSupplier.
                        .csrfTokenRepository(csrfTokenRepository())

                        // Use non-deferred CsrfTokenRequestAttributeHandler for
                        // compatibility with SPA (Angular/React/Next.js) clients.
                        // Spring Security 6 defaults to XorCsrfTokenRequestAttributeHandler
                        // which requires a session — not suitable for stateless JWT API.
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())

                        // Exempt JWT-authenticated API endpoints from CSRF token check.
                        // These are protected by: JWT auth + Origin filter + SameSite cookies.
                        .ignoringRequestMatchers(CSRF_EXEMPT_PATHS)

                        // Also exempt public endpoints that don't need CSRF
                        .ignoringRequestMatchers(AUTH_WHITELIST)
                        .ignoringRequestMatchers(SWAGGER_WHITELIST)
                        .ignoringRequestMatchers(ACTUATOR_WHITELIST)
                        .ignoringRequestMatchers(STATIC_WHITELIST)
                        .ignoringRequestMatchers(WEBHOOK_WHITELIST)
                )

                // ==================== CORS Configuration ====================
                // Enable CORS with custom configuration from CorsConfig
                .cors(cors -> cors.configurationSource(corsConfigurationSource))

                // ==================== Session Management ====================
                // Use stateless sessions (no server-side session, JWT only)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // ==================== Authorization Rules ====================
                .authorizeHttpRequests(auth -> auth
                        // --- Public Endpoints (No Auth Required) ---
                        .requestMatchers(AUTH_WHITELIST).permitAll()
                        .requestMatchers(SWAGGER_WHITELIST).permitAll()
                        .requestMatchers(ACTUATOR_WHITELIST).permitAll()
                        .requestMatchers(STATIC_WHITELIST).permitAll()
                        .requestMatchers(WEBHOOK_WHITELIST).permitAll()

                        // --- CSRF Token Endpoint (authenticated but no role restriction) ---
                        .requestMatchers(CSRF_TOKEN_ENDPOINT).authenticated()

                        // --- CORS Preflight Requests ---
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // --- System Admin Endpoints (ADMIN only) ---
                        .requestMatchers("/api/v1/admin/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers("/api/v1/tenants/**").hasRole(AppConstants.ROLE_ADMIN)

                        // --- User Management (ADMIN only) ---
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/users/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/users/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)

                        // --- Settings Management (ADMIN only for write) ---
                        .requestMatchers(HttpMethod.POST, "/api/v1/settings/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/settings/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/settings/**").hasRole(AppConstants.ROLE_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/v1/settings/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)

                        // --- Reports (ADMIN and MANAGER) - BM5 ---
                        .requestMatchers("/api/v1/reports/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)

                        // --- Hall Management - BM1 ---
                        .requestMatchers(HttpMethod.POST, "/api/v1/halls/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/halls/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/halls/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/halls/**").authenticated()

                        // --- Hall Types Management ---
                        .requestMatchers(HttpMethod.POST, "/api/v1/hall-types/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/hall-types/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/hall-types/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/hall-types/**").authenticated()

                        // --- Food/Service Catalog Management ---
                        .requestMatchers(HttpMethod.POST, "/api/v1/foods/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/foods/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/foods/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/foods/**").authenticated()

                        .requestMatchers(HttpMethod.POST, "/api/v1/services/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/services/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/services/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/services/**").authenticated()

                        // --- Booking Management - BM2, BM3 ---
                        // Delete booking requires ADMIN or MANAGER
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/bookings/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        // Create, update, read bookings - all authenticated users (ADMIN, MANAGER, STAFF)
                        .requestMatchers("/api/v1/bookings/**").authenticated()

                        // --- Invoice Management - BM4 ---
                        // Delete invoice requires ADMIN or MANAGER
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/invoices/**")
                                .hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER)
                        // Create, update, read invoices - all authenticated users
                        .requestMatchers("/api/v1/invoices/**").authenticated()

                        // --- Payment Management ---
                        .requestMatchers("/api/v1/payments/**").authenticated()

                        // --- User Profile (own profile) ---
                        .requestMatchers("/api/v1/profile/**").authenticated()

                        // --- All other API endpoints require authentication ---
                        .requestMatchers("/api/**").authenticated()

                        // --- Deny all other requests by default ---
                        .anyRequest().denyAll()
                )

                // ==================== Security Headers ====================
                .headers(headers -> headers
                        // XSS Protection
                        .xssProtection(xss -> xss
                                .headerValue(XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))

                        // Content Type Options (prevent MIME sniffing)
                        .contentTypeOptions(Customizer.withDefaults())

                        // Frame Options (prevent clickjacking)
                        .frameOptions(frame -> frame.deny())

                        // HTTP Strict Transport Security (HSTS)
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000) // 1 year
                                .preload(true))

                        // Content Security Policy
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives(
                                        "default-src 'self'; " +
                                        "script-src 'self' 'unsafe-inline' 'unsafe-eval'; " +
                                        "style-src 'self' 'unsafe-inline'; " +
                                        "img-src 'self' data: https:; " +
                                        "font-src 'self' data:; " +
                                        "connect-src 'self'; " +
                                        "frame-ancestors 'none'; " +
                                        "form-action 'self'; " +
                                        "base-uri 'self';"
                                ))

                        // Referrer Policy
                        .referrerPolicy(referrer -> referrer
                                .policy(org.springframework.security.web.header.writers
                                        .ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))

                        // Cache Control for sensitive data
                        .cacheControl(Customizer.withDefaults())

                        // Permissions Policy (Feature Policy replacement)
                        .permissionsPolicy(permissions -> permissions
                                .policy("geolocation=(), microphone=(), camera=(), " +
                                        "payment=(), usb=(), magnetometer=(), gyroscope=(), accelerometer=()"))
                )

                // ==================== Exception Handling ====================
                .exceptionHandling(exceptions -> exceptions
                        // Handle authentication errors (401 Unauthorized)
                        .authenticationEntryPoint(authenticationEntryPoint())
                        // Handle authorization errors (403 Forbidden)
                        .accessDeniedHandler(accessDeniedHandler())
                )

                // ==================== Authentication Provider ====================
                .authenticationProvider(authenticationProvider())

                // ==================== Filter Chain Order ====================
                // 1. OriginValidationFilter (CSRF Layer 2) — checks Origin/Referer
                // 2. JwtAuthenticationFilter — validates JWT and sets SecurityContext
                // 3. UsernamePasswordAuthenticationFilter — Spring default (not used)
                .addFilterBefore(originValidationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // ==================== CSRF Token Repository ====================

    /**
     * Configures CSRF token storage as a cookie.
     *
     * <p><b>How it works with SPA (Next.js frontend):</b></p>
     * <ol>
     *   <li>Server sets {@code XSRF-TOKEN} cookie on any response</li>
     *   <li>JavaScript reads the cookie value (HttpOnly=false allows this)</li>
     *   <li>On state-changing requests (POST/PUT/DELETE), frontend sends the token
     *       as {@code X-XSRF-TOKEN} header</li>
     *   <li>Spring Security compares cookie value vs header value</li>
     * </ol>
     *
     * <p><b>SameSite=Lax</b> on the cookie ensures:</p>
     * <ul>
     *   <li>Cookie is sent on same-site requests (normal navigation)</li>
     *   <li>Cookie is sent on top-level cross-site GET (links from external sites)</li>
     *   <li>Cookie is NOT sent on cross-site POST/PUT/DELETE (CSRF attack scenario)</li>
     * </ul>
     *
     * @return configured CookieCsrfTokenRepository
     */
    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();

        // Cookie name that frontend JavaScript reads
        repository.setCookieName("XSRF-TOKEN");

        // Header name that frontend sends the token in
        repository.setHeaderName("X-XSRF-TOKEN");

        // Cookie available for all API paths
        repository.setCookiePath("/");

        // Customize cookie with SameSite=Lax and Secure flag
        repository.setCookieCustomizer(cookie -> {
            cookie.sameSite("Lax");   // CSRF Layer 3: SameSite cookie policy
            cookie.secure(cookieSecure);
            cookie.path("/");
        });

        log.info("CSRF: CookieCsrfTokenRepository configured — " +
                "cookie=XSRF-TOKEN, header=X-XSRF-TOKEN, SameSite=Lax");

        return repository;
    }

    // ==================== SameSite Cookie Configuration ====================

    /**
     * Applies SameSite=Lax to ALL cookies set by the application.
     *
     * <p>This is a global setting that ensures every cookie (session, CSRF, custom)
     * includes the {@code SameSite=Lax} attribute, preventing cross-site cookie
     * attachment in CSRF attack scenarios.</p>
     *
     * <p><b>SameSite values:</b></p>
     * <ul>
     *   <li>{@code Strict} — Cookie never sent cross-site (breaks legitimate links)</li>
     *   <li>{@code Lax} — Cookie sent on same-site + top-level GET cross-site (recommended)</li>
     *   <li>{@code None} — Cookie always sent cross-site (requires Secure flag, not recommended)</li>
     * </ul>
     *
     * @return CookieSameSiteSupplier that applies Lax to all cookies
     */
    @Bean
    public CookieSameSiteSupplier cookieSameSiteSupplier() {
        log.info("CSRF: Global SameSite=Lax applied to all cookies");
        return CookieSameSiteSupplier.ofLax();
    }

    // ==================== Authentication Entry Point ====================

    /**
     * Handles authentication errors (401 Unauthorized).
     * Returns a JSON response when authentication fails.
     *
     * @return the AuthenticationEntryPoint bean
     */
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, authException) -> {
            log.warn("Authentication failed for request to {}: {}",
                    request.getRequestURI(), authException.getMessage());

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");

            ApiResponse<?> apiResponse = ApiResponse.error(
                    "Authentication required. Please provide a valid JWT token.",
                    AppConstants.ERROR_CODE_UNAUTHORIZED
            );

            objectMapper.writeValue(response.getOutputStream(), apiResponse);
        };
    }

    // ==================== Access Denied Handler ====================

    /**
     * Handles authorization errors (403 Forbidden).
     * Returns a JSON response when access is denied.
     *
     * @return the AccessDeniedHandler bean
     */
    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> {
            log.warn("Access denied for request to {}: {}",
                    request.getRequestURI(), accessDeniedException.getMessage());

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");

            ApiResponse<?> apiResponse = ApiResponse.error(
                    "Access denied. You don't have permission to access this resource.",
                    AppConstants.ERROR_CODE_FORBIDDEN
            );

            objectMapper.writeValue(response.getOutputStream(), apiResponse);
        };
    }

    // ==================== Password Encoder ====================

    /**
     * BCrypt password encoder with configurable strength.
     *
     * <p>Uses strength 12 (as defined in AppConstants) for secure password hashing.</p>
     * <p>BCrypt features:</p>
     * <ul>
     *   <li>Adaptive hash function - becomes slower as hardware gets faster</li>
     *   <li>Built-in salt generation</li>
     *   <li>Protection against rainbow table attacks</li>
     * </ul>
     *
     * @return the PasswordEncoder bean
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(AppConstants.BCRYPT_STRENGTH);
    }

    // ==================== Authentication Provider ====================

    /**
     * DAO Authentication Provider using UserDetailsService.
     *
     * <p>Features:</p>
     * <ul>
     *   <li>Loads user from database via CustomUserDetailsService</li>
     *   <li>Uses BCrypt for password verification</li>
     *   <li>Hides user not found exceptions for security</li>
     * </ul>
     *
     * @return the AuthenticationProvider bean
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        // Hide user not found exception (security best practice)
        // Returns generic "bad credentials" instead of "user not found"
        authProvider.setHideUserNotFoundExceptions(true);
        return authProvider;
    }

    // ==================== Authentication Manager ====================

    /**
     * Authentication Manager for programmatic authentication.
     *
     * <p>Used by AuthService for login operations.</p>
     *
     * @param config the AuthenticationConfiguration
     * @return the AuthenticationManager bean
     * @throws Exception if configuration fails
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
