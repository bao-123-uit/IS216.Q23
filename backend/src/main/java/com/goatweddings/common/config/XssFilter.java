package com.goatweddings.common.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;

/**
 * Servlet filter that protects against Cross-Site Scripting (XSS) attacks.
 *
 * <p>This filter applies three layers of XSS defense:</p>
 * <ol>
 *   <li><b>Input sanitization</b> — Wraps every request with {@link XssRequestWrapper}
 *       to strip dangerous patterns (script tags, event handlers, dangerous protocols)
 *       from parameters, headers, and JSON body using OWASP Encoder.</li>
 *   <li><b>Security response headers</b> — Adds Content-Security-Policy, X-Content-Type-Options,
 *       and X-XSS-Protection headers to every response as a defense-in-depth measure.</li>
 *   <li><b>Selective bypass</b> — Skips sanitization for static resources and
 *       Swagger/OpenAPI documentation paths to avoid breaking development tools.</li>
 * </ol>
 *
 * <p>Registered with {@link Order}(Ordered.HIGHEST_PRECEDENCE) so it runs before
 * Spring Security filters, ensuring input is clean before any authentication or
 * authorization logic processes it.</p>
 *
 * @see XssRequestWrapper
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class XssFilter implements Filter {

    /**
     * Content-Security-Policy directives.
     * <ul>
     *   <li>default-src 'self' — Only allow resources from same origin</li>
     *   <li>script-src 'self' — Only allow scripts from same origin</li>
     *   <li>style-src 'self' 'unsafe-inline' — Allow inline styles (needed for some UI frameworks)</li>
     *   <li>img-src 'self' data: https: — Allow images from same origin, data URIs, and HTTPS</li>
     *   <li>font-src 'self' data: — Allow fonts from same origin and data URIs</li>
     *   <li>connect-src 'self' — Restrict fetch/XHR to same origin</li>
     *   <li>frame-ancestors 'none' — Prevent embedding in iframes (clickjacking protection)</li>
     *   <li>form-action 'self' — Restrict form submissions to same origin</li>
     *   <li>base-uri 'self' — Prevent base tag injection</li>
     *   <li>object-src 'none' — Block plugin content (Flash, Java applets)</li>
     * </ul>
     */
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; " +
            "script-src 'self'; " +
            "style-src 'self' 'unsafe-inline'; " +
            "img-src 'self' data: https:; " +
            "font-src 'self' data:; " +
            "connect-src 'self'; " +
            "frame-ancestors 'none'; " +
            "form-action 'self'; " +
            "base-uri 'self'; " +
            "object-src 'none';";

    /**
     * Paths that should bypass XSS sanitization.
     * These are static/documentation resources that don't carry user-generated content.
     */
    private static final Set<String> EXCLUDED_PATHS = Set.of(
            "/swagger-ui",
            "/api/swagger-ui",
            "/api/api-docs",
            "/v3/api-docs",
            "/actuator",
            "/favicon.ico"
    );

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        log.info("XSS Filter initialized — input sanitization and CSP headers active");
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // === 1. Add security response headers to ALL responses ===
        addSecurityHeaders(httpResponse);

        // === 2. Skip input sanitization for excluded paths ===
        if (isExcludedPath(httpRequest.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }

        // === 3. Wrap request with XSS-sanitized version ===
        XssRequestWrapper wrappedRequest = new XssRequestWrapper(httpRequest);

        if (log.isDebugEnabled()) {
            log.debug("XSS filter applied to {} {}", httpRequest.getMethod(), httpRequest.getRequestURI());
        }

        chain.doFilter(wrappedRequest, response);
    }

    @Override
    public void destroy() {
        log.info("XSS Filter destroyed");
    }

    /**
     * Adds XSS-related security headers to the HTTP response.
     *
     * <p>These headers provide defense-in-depth alongside input sanitization:</p>
     * <ul>
     *   <li><b>Content-Security-Policy</b> — Restricts resource loading to trusted sources</li>
     *   <li><b>X-Content-Type-Options: nosniff</b> — Prevents MIME-type sniffing</li>
     *   <li><b>X-XSS-Protection: 1; mode=block</b> — Enables browser XSS filter (legacy)</li>
     *   <li><b>X-Frame-Options: DENY</b> — Prevents clickjacking via iframe embedding</li>
     *   <li><b>Referrer-Policy</b> — Controls referrer information leakage</li>
     * </ul>
     *
     * @param response the HTTP response to add headers to
     */
    private void addSecurityHeaders(HttpServletResponse response) {
        // Content-Security-Policy — primary XSS mitigation at browser level
        response.setHeader("Content-Security-Policy", CONTENT_SECURITY_POLICY);

        // Prevent MIME type sniffing (blocks attacks using content-type confusion)
        response.setHeader("X-Content-Type-Options", "nosniff");

        // Legacy XSS protection for older browsers
        response.setHeader("X-XSS-Protection", "1; mode=block");

        // Prevent clickjacking
        response.setHeader("X-Frame-Options", "DENY");

        // Control referrer leakage
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

        // Restrict browser features
        response.setHeader("Permissions-Policy",
                "geolocation=(), microphone=(), camera=(), payment=()");
    }

    /**
     * Checks if the request path should bypass XSS sanitization.
     *
     * @param requestUri the request URI
     * @return true if the path is excluded from sanitization
     */
    private boolean isExcludedPath(String requestUri) {
        return EXCLUDED_PATHS.stream().anyMatch(requestUri::startsWith);
    }
}
