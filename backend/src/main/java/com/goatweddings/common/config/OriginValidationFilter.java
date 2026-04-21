package com.goatweddings.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.common.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Set;

/**
 * Filter that validates the Origin and Referer headers on state-changing requests
 * to prevent CSRF (Cross-Site Request Forgery) attacks.
 *
 * <h3>CSRF PREVENTION — Origin/Referer Validation (OWASP A05:2021)</h3>
 * <p>This filter provides a <b>defense-in-depth layer</b> on top of Spring Security's
 * CSRF token mechanism. Even if an attacker obtains a valid CSRF token, the request
 * will still be rejected if the Origin/Referer header doesn't match a trusted source.</p>
 *
 * <h3>Validation Flow</h3>
 * <ol>
 *   <li><b>Safe methods pass</b> — GET, HEAD, OPTIONS are never state-changing</li>
 *   <li><b>Check Origin header</b> — If present, validate against allowed origins</li>
 *   <li><b>Fallback to Referer</b> — If Origin is absent, check Referer header</li>
 *   <li><b>Allow missing both</b> — For non-browser clients (Postman, curl, mobile apps)
 *       that don't send Origin/Referer. The JWT token + CSRF token still protect these.</li>
 *   <li><b>Reject mismatches</b> — If header IS present but doesn't match → 403</li>
 * </ol>
 *
 * <h3>Why Both Origin AND Referer?</h3>
 * <ul>
 *   <li><b>Origin</b> is the preferred header — sent on cross-origin requests,
 *       but may be absent for same-origin requests in some browsers</li>
 *   <li><b>Referer</b> is the fallback — almost always present but can be stripped
 *       by Referrer-Policy (our policy is strict-origin-when-cross-origin)</li>
 *   <li>Checking both covers the widest range of browser behaviors</li>
 * </ul>
 *
 * @see CorsConfig
 * @see SecurityConfig
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OriginValidationFilter extends OncePerRequestFilter {

    private final CorsConfig corsConfig;
    private final ObjectMapper objectMapper;

    /**
     * HTTP methods that are considered "safe" (non-state-changing).
     * These never need Origin/Referer validation.
     */
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    /**
     * Paths that should bypass origin validation.
     * These are either public endpoints or handled by other security mechanisms.
     *
     * Webhook paths (/api/v1/hooks/) are excluded because external services
     * (e.g., PayOS) call them server-to-server with their own Origin header,
     * which would not be in our CORS allowed-origins list. The webhook
     * controller verifies authenticity via HMAC-SHA256 signature instead.
     */
    private static final Set<String> EXCLUDED_PATHS = Set.of(
            "/actuator",
            "/swagger-ui",
            "/api/swagger-ui",
            "/api/api-docs",
            "/v3/api-docs",
            "/favicon.ico",
            "/error",
            "/api/v1/hooks/",
            "/api/v1/auth/login",
            "/api/v1/auth/register"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // ===== 1. Safe methods always pass =====
        String method = request.getMethod().toUpperCase();
        if (SAFE_METHODS.contains(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        // ===== 2. Excluded paths bypass validation =====
        String requestUri = request.getRequestURI();
        if (isExcludedPath(requestUri)) {
            filterChain.doFilter(request, response);
            return;
        }

        // ===== 3. Validate Origin header (preferred) =====
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            if (!isOriginAllowed(origin)) {
                log.warn("CSRF: Rejected request — invalid Origin header. " +
                                "method={}, uri={}, origin={}, remoteAddr={}",
                        method, requestUri, origin, request.getRemoteAddr());
                sendForbidden(response, "Request rejected: invalid origin");
                return;
            }
            // Origin is valid → allow request
            filterChain.doFilter(request, response);
            return;
        }

        // ===== 4. Fallback to Referer header =====
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            String refererOrigin = extractOrigin(referer);
            if (refererOrigin != null && !isOriginAllowed(refererOrigin)) {
                log.warn("CSRF: Rejected request — invalid Referer header. " +
                                "method={}, uri={}, referer={}, remoteAddr={}",
                        method, requestUri, referer, request.getRemoteAddr());
                sendForbidden(response, "Request rejected: invalid referer");
                return;
            }
            // Referer is valid (or couldn't be parsed) → allow request
            filterChain.doFilter(request, response);
            return;
        }

        // ===== 5. Neither Origin nor Referer present =====
        // Allow the request — this covers:
        // - Non-browser clients (Postman, curl, mobile apps, server-to-server)
        // - These are still protected by JWT + CSRF token
        // For stricter environments, uncomment the rejection below:
        //
        // log.warn("CSRF: No Origin or Referer header on state-changing request. " +
        //         "method={}, uri={}, remoteAddr={}", method, requestUri, request.getRemoteAddr());
        // sendForbidden(response, "Request rejected: missing origin information");
        // return;

        if (log.isDebugEnabled()) {
            log.debug("CSRF: Allowing request without Origin/Referer — " +
                            "likely non-browser client. method={}, uri={}",
                    method, requestUri);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Checks if the Origin is in the allowed origins list from CorsConfig.
     *
     * @param origin the Origin header value (e.g., "https://goatweddings.com")
     * @return true if origin is trusted
     */
    private boolean isOriginAllowed(String origin) {
        if (origin == null || origin.isBlank()) {
            return false;
        }

        String normalizedOrigin = origin.trim().toLowerCase();

        // Check against CorsConfig allowed origins
        return corsConfig.isOriginAllowed(normalizedOrigin);
    }

    /**
     * Extracts the origin (scheme + host + port) from a full URL.
     *
     * <p>Examples:</p>
     * <ul>
     *   <li>{@code https://goatweddings.com/api/v1/bookings} → {@code https://goatweddings.com}</li>
     *   <li>{@code http://localhost:3000/dashboard} → {@code http://localhost:3000}</li>
     * </ul>
     *
     * @param url the full URL
     * @return the origin part, or null if URL is malformed
     */
    private String extractOrigin(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            int port = uri.getPort();

            if (scheme == null || host == null) {
                return null;
            }

            StringBuilder originBuilder = new StringBuilder();
            originBuilder.append(scheme).append("://").append(host);

            // Only include port if non-standard
            if (port != -1 && !isStandardPort(scheme, port)) {
                originBuilder.append(":").append(port);
            }

            return originBuilder.toString().toLowerCase();

        } catch (Exception e) {
            log.debug("Could not parse URL to extract origin: {}", url);
            return null;
        }
    }

    /**
     * Checks if a port is the standard port for the given scheme.
     */
    private boolean isStandardPort(String scheme, int port) {
        return ("http".equals(scheme) && port == 80) ||
               ("https".equals(scheme) && port == 443);
    }

    /**
     * Checks if the request path should bypass origin validation.
     */
    private boolean isExcludedPath(String requestUri) {
        return EXCLUDED_PATHS.stream().anyMatch(requestUri::startsWith);
    }

    /**
     * Sends a 403 Forbidden response with JSON body.
     */
    private void sendForbidden(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        ApiResponse<?> apiResponse = ApiResponse.error(message, "CSRF_VALIDATION_FAILED");
        objectMapper.writeValue(response.getOutputStream(), apiResponse);
    }
}
