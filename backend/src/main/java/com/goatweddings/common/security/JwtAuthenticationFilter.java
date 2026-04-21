package com.goatweddings.common.security;

import com.goatweddings.common.config.JwtConfig;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JWT Authentication Filter that processes JWT tokens from requests.
 *
 * <p>This filter:</p>
 * <ul>
 *   <li>Extracts JWT token from Authorization header</li>
 *   <li>Validates token signature and expiration</li>
 *   <li>Sets up Spring Security authentication context</li>
 *   <li>Configures tenant context for multi-tenancy</li>
 * </ul>
 *
 * <p>Security Features:</p>
 * <ul>
 *   <li>Token validation with HS512 signature verification</li>
 *   <li>Role extraction from token claims</li>
 *   <li>Multi-tenant isolation via TenantContext</li>
 *   <li>Automatic context cleanup after request processing</li>
 * </ul>
 *
 * @see JwtTokenProvider
 * @see TenantContext
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtConfig jwtConfig;
    private final UserDetailsService userDetailsService;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    /**
     * Paths that should skip JWT authentication.
     * These endpoints are publicly accessible.
     */
    private static final List<String> EXCLUDED_PATHS = Arrays.asList(
            "/api/v1/auth/login",
            "/api/v1/auth/login/**",
            "/api/v1/auth/refresh",
            "/api/v1/auth/refresh-token",
            "/api/v1/auth/logout/token",
            "/api/v1/auth/account/locked",
            "/api/v1/auth/validate",
            "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password",
            "/api/swagger-ui/**",
            "/api/api-docs/**",
            "/api/swagger-resources/**",
            "/api/webjars/**",
            "/api-docs/**",
            "/api-docs.yaml",
            "/v3/api-docs/**",
            "/v3/api-docs.yaml",
            "/swagger-ui/**",
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info",
            "/error",
            "/favicon.ico",
            "/api/v1/hooks/**"
    );

    /**
     * Processes each request to extract and validate JWT token.
     *
     * <p>Flow:</p>
     * <ol>
     *   <li>Extract token from Authorization header</li>
     *   <li>Validate token (signature, expiration)</li>
     *   <li>Load user details and set authentication</li>
     *   <li>Set tenant context for multi-tenancy</li>
     *   <li>Continue filter chain</li>
     *   <li>Clear tenant context after processing</li>
     * </ol>
     */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        try {
            // Extract token from request
            String token = extractTokenFromRequest(request);

            if (StringUtils.hasText(token) && jwtTokenProvider.validateToken(token)) {
                // Token is valid, set up authentication
                setUpAuthentication(token, request);
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage());
            // Clear any partial authentication
            SecurityContextHolder.clearContext();
            TenantContext.clear();
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Always clear tenant context after request processing
            TenantContext.clear();
        }
    }

    /**
     * Sets up Spring Security authentication from JWT token.
     *
     * @param token   the validated JWT token
     * @param request the HTTP request
     */
    private void setUpAuthentication(String token, HttpServletRequest request) {
        // Extract username from token
        String username = jwtTokenProvider.getUsernameFromToken(token);

        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            // Set tenant context first for user loading
            setTenantContext(token);

            // Load user details
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            // Validate token against user details
            if (jwtTokenProvider.validateToken(token, userDetails)) {
                // Create authentication token
                UsernamePasswordAuthenticationToken authentication = createAuthentication(
                        token, userDetails, request);

                // Set authentication in security context
                SecurityContextHolder.getContext().setAuthentication(authentication);

                log.debug("Authenticated user: {}, tenant: {}",
                        username, TenantContext.getCurrentTenant());
            }
        }
    }

    /**
     * Creates authentication token from JWT and user details.
     *
     * @param token       the JWT token
     * @param userDetails the loaded user details
     * @param request     the HTTP request
     * @return the authentication token
     */
    private UsernamePasswordAuthenticationToken createAuthentication(
            String token, UserDetails userDetails, HttpServletRequest request) {

        // Get authorities from token (or use userDetails authorities)
        List<String> roles = jwtTokenProvider.getRolesFromToken(token);

        var authorities = roles.isEmpty()
                ? userDetails.getAuthorities()
                : roles.stream()
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        authorities
                );

        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        return authentication;
    }

    /**
     * Sets tenant context from JWT token.
     * Extracts tenant ID from token claims and sets it in TenantContext.
     *
     * <p>Multi-tenant isolation: This method ensures the TenantContext is properly
     * set for all subsequent operations during the request lifecycle.</p>
     *
     * @param token the JWT token
     */
    private void setTenantContext(String token) {
        // Try to get UUID tenant ID first (primary)
        UUID tenantIdUUID = jwtTokenProvider.getTenantIdAsUUIDFromToken(token);
        if (tenantIdUUID != null) {
            // Set UUID-based tenant context (primary method)
            TenantContext.setCurrentTenantUUID(tenantIdUUID);
            // Also set for CustomUserDetailsService
            CustomUserDetailsService.setAuthenticationTenantId(tenantIdUUID);
            log.debug("Set tenant context from UUID: {}", tenantIdUUID);
            return;
        }

        // Fallback to Long tenant ID (legacy support)
        Long tenantId = jwtTokenProvider.getTenantIdFromToken(token);
        if (tenantId != null) {
            TenantContext.setCurrentTenant(tenantId);
            log.debug("Set tenant context from Long: {}", tenantId);
        }
    }

    /**
     * Extracts JWT token from the Authorization header.
     *
     * @param request the HTTP request
     * @return the token string or null if not present
     */
    private String extractTokenFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader(jwtConfig.getHeader());
        return jwtConfig.extractToken(bearerToken);
    }

    /**
     * Determines if the filter should be skipped for certain paths.
     * Public endpoints don't require JWT authentication.
     *
     * @param request the HTTP request
     * @return true if this filter should not be applied
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();

        // Check if path matches any excluded pattern
        return EXCLUDED_PATHS.stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }
}
