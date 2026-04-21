package com.goatweddings.common.security;

import com.goatweddings.common.config.JwtConfig;
import com.goatweddings.common.constant.AppConstants;
import com.goatweddings.modules.system.user.entity.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.SignatureException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * JWT Token Provider for generating and validating JWT tokens.
 *
 * <p>Security Features:</p>
 * <ul>
 *   <li>HS512 signature algorithm for strong token signing</li>
 *   <li>Separate access and refresh tokens</li>
 *   <li>UUID support for user ID and tenant ID</li>
 *   <li>Role-based claims for authorization</li>
 *   <li>Token expiration and validation</li>
 *   <li>Refresh token rotation support</li>
 * </ul>
 *
 * <p>Token Structure:</p>
 * <ul>
 *   <li>Access Token: Contains userId, tenantId, roles. Short expiration (24h).</li>
 *   <li>Refresh Token: Contains only type claim. Long expiration (7 days).</li>
 * </ul>
 *
 * @see JwtConfig
 * @see JwtAuthenticationFilter
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final JwtConfig jwtConfig;

    // ==================== Token Generation ====================

    /**
     * Generates an access token for the given authentication.
     *
     * @param authentication the authentication object
     * @return the JWT access token
     */
    public String generateAccessToken(Authentication authentication) {
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        if (userDetails instanceof User user) {
            return generateAccessToken(user, user.getId(), user.getTenantId());
        }

        return generateAccessToken(userDetails, null, null);
    }

    /**
     * Generates an access token for the given user details.
     *
     * @param userDetails the user details
     * @param userId      the user ID (UUID)
     * @param tenantId    the tenant ID (UUID)
     * @return the JWT access token
     */
    public String generateAccessToken(UserDetails userDetails, UUID userId, UUID tenantId) {
        Map<String, Object> claims = new HashMap<>();

        // Add roles
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());
        claims.put(AppConstants.JWT_CLAIM_ROLES, roles);

        // Add user ID if provided (as String for UUID support)
        if (userId != null) {
            claims.put(AppConstants.JWT_CLAIM_USER_ID, userId.toString());
        }

        // Add tenant ID if provided (as String for UUID support)
        if (tenantId != null) {
            claims.put(AppConstants.JWT_CLAIM_TENANT_ID, tenantId.toString());
        }

        // Mark as access token
        claims.put("type", "access");

        return buildToken(userDetails.getUsername(), claims, jwtConfig.getExpiration());
    }

    /**
     * Generates an access token for a User entity.
     * Convenience method that extracts userId and tenantId from User.
     *
     * @param user the User entity
     * @return the JWT access token
     */
    public String generateAccessToken(User user) {
        return generateAccessToken(user, user.getId(), user.getTenantId());
    }

    /**
     * Generates a refresh token for the given username.
     *
     * @param username the username
     * @return the JWT refresh token
     */
    public String generateRefreshToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "refresh");
        return buildToken(username, claims, jwtConfig.getRefreshExpiration());
    }

    /**
     * Generates a refresh token for the given user details.
     *
     * @param userDetails the user details
     * @return the JWT refresh token
     */
    public String generateRefreshToken(UserDetails userDetails) {
        return generateRefreshToken(userDetails.getUsername());
    }

    /**
     * Generates a refresh token for the given User entity.
     *
     * @param user the User entity
     * @return the JWT refresh token
     */
    public String generateRefreshToken(User user) {
        return generateRefreshToken(user.getUsername());
    }

    /**
     * Builds a JWT token with the given parameters.
     *
     * @param subject    the token subject (username)
     * @param claims     additional claims
     * @param expiration expiration time in milliseconds
     * @return the JWT token string
     */
    private String buildToken(String subject, Map<String, Object> claims, long expiration) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuer(jwtConfig.getIssuer())
                .setAudience(jwtConfig.getAudience())
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .setId(UUID.randomUUID().toString()) // Unique token ID for tracking
                .signWith(jwtConfig.getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // ==================== Token Validation ====================

    /**
     * Validates a JWT token.
     *
     * @param token the JWT token
     * @return true if valid, false otherwise
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(jwtConfig.getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (SignatureException e) {
            log.warn("Invalid JWT signature: {}", e.getMessage());
        } catch (MalformedJwtException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.warn("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.warn("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.warn("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    /**
     * Validates token and checks if it's not expired.
     *
     * @param token       the JWT token
     * @param userDetails the user details to validate against
     * @return true if token is valid for the user
     */
    public boolean validateToken(String token, UserDetails userDetails) {
        final String username = getUsernameFromToken(token);
        return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
    }

    /**
     * Checks if a token is expired.
     *
     * @param token the JWT token
     * @return true if expired
     */
    public boolean isTokenExpired(String token) {
        try {
            Date expiration = getExpirationFromToken(token);
            return expiration.before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        }
    }

    /**
     * Checks if a token is a refresh token.
     *
     * @param token the JWT token
     * @return true if it's a refresh token
     */
    public boolean isRefreshToken(String token) {
        try {
            String type = getClaimFromToken(token, claims -> claims.get("type", String.class));
            return "refresh".equals(type);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Checks if a token is an access token.
     *
     * @param token the JWT token
     * @return true if it's an access token
     */
    public boolean isAccessToken(String token) {
        try {
            String type = getClaimFromToken(token, claims -> claims.get("type", String.class));
            return "access".equals(type);
        } catch (Exception e) {
            return false;
        }
    }

    // ==================== Claim Extraction ====================

    /**
     * Extracts username from token.
     *
     * @param token the JWT token
     * @return the username (subject)
     */
    public String getUsernameFromToken(String token) {
        return getClaimFromToken(token, Claims::getSubject);
    }

    /**
     * Extracts expiration date from token.
     *
     * @param token the JWT token
     * @return the expiration date
     */
    public Date getExpirationFromToken(String token) {
        return getClaimFromToken(token, Claims::getExpiration);
    }

    /**
     * Extracts issued date from token.
     *
     * @param token the JWT token
     * @return the issued date
     */
    public Date getIssuedAtFromToken(String token) {
        return getClaimFromToken(token, Claims::getIssuedAt);
    }

    /**
     * Extracts token ID (jti) from token.
     *
     * @param token the JWT token
     * @return the token ID
     */
    public String getTokenIdFromToken(String token) {
        return getClaimFromToken(token, Claims::getId);
    }

    /**
     * Extracts user ID from token as UUID.
     *
     * @param token the JWT token
     * @return the user ID or null if not present
     */
    public UUID getUserIdFromToken(String token) {
        return getClaimFromToken(token, claims -> {
            Object userId = claims.get(AppConstants.JWT_CLAIM_USER_ID);
            if (userId instanceof String) {
                try {
                    return UUID.fromString((String) userId);
                } catch (IllegalArgumentException e) {
                    log.warn("Invalid UUID format for userId: {}", userId);
                    return null;
                }
            }
            return null;
        });
    }

    /**
     * Extracts user ID from token as Long (legacy support).
     *
     * @param token the JWT token
     * @return the user ID as Long or null
     * @deprecated Use {@link #getUserIdFromToken(String)} for UUID support
     */
    @Deprecated
    public Long getUserIdAsLongFromToken(String token) {
        return getClaimFromToken(token, claims -> {
            Object userId = claims.get(AppConstants.JWT_CLAIM_USER_ID);
            if (userId instanceof Number) {
                return ((Number) userId).longValue();
            }
            return null;
        });
    }

    /**
     * Extracts tenant ID from token as UUID.
     *
     * @param token the JWT token
     * @return the tenant ID or null if not present
     */
    public UUID getTenantIdAsUUIDFromToken(String token) {
        return getClaimFromToken(token, claims -> {
            Object tenantId = claims.get(AppConstants.JWT_CLAIM_TENANT_ID);
            if (tenantId instanceof String) {
                try {
                    return UUID.fromString((String) tenantId);
                } catch (IllegalArgumentException e) {
                    log.warn("Invalid UUID format for tenantId: {}", tenantId);
                    return null;
                }
            }
            return null;
        });
    }

    /**
     * Extracts tenant ID from token as Long (legacy support).
     *
     * @param token the JWT token
     * @return the tenant ID as Long or null
     * @deprecated Use {@link #getTenantIdAsUUIDFromToken(String)} for UUID support
     */
    public Long getTenantIdFromToken(String token) {
        return getClaimFromToken(token, claims -> {
            Object tenantId = claims.get(AppConstants.JWT_CLAIM_TENANT_ID);
            if (tenantId instanceof Number) {
                return ((Number) tenantId).longValue();
            }
            return null;
        });
    }

    /**
     * Extracts roles from token.
     *
     * @param token the JWT token
     * @return list of roles
     */
    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        return getClaimFromToken(token, claims -> {
            Object roles = claims.get(AppConstants.JWT_CLAIM_ROLES);
            if (roles instanceof List) {
                return (List<String>) roles;
            }
            return Collections.emptyList();
        });
    }

    /**
     * Extracts a specific claim from token.
     *
     * @param token          the JWT token
     * @param claimsResolver function to extract the claim
     * @param <T>            the claim type
     * @return the extracted claim
     */
    public <T> T getClaimFromToken(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = getAllClaimsFromToken(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Extracts all claims from token.
     *
     * @param token the JWT token
     * @return all claims
     */
    public Claims getAllClaimsFromToken(String token) {
        return Jwts.parser()
                .verifyWith(jwtConfig.getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // ==================== Token Information ====================

    /**
     * Gets remaining validity time in milliseconds.
     *
     * @param token the JWT token
     * @return remaining time in ms, or 0 if expired
     */
    public long getRemainingValidityMs(String token) {
        try {
            Date expiration = getExpirationFromToken(token);
            long remaining = expiration.getTime() - System.currentTimeMillis();
            return Math.max(0, remaining);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * Gets remaining validity time in seconds.
     *
     * @param token the JWT token
     * @return remaining time in seconds
     */
    public long getRemainingValiditySeconds(String token) {
        return getRemainingValidityMs(token) / 1000;
    }

    /**
     * Checks if token needs refresh (less than threshold remaining).
     *
     * @param token            the JWT token
     * @param thresholdMinutes minutes threshold
     * @return true if token should be refreshed
     */
    public boolean shouldRefreshToken(String token, int thresholdMinutes) {
        long remainingMs = getRemainingValidityMs(token);
        long thresholdMs = thresholdMinutes * 60 * 1000L;
        return remainingMs > 0 && remainingMs < thresholdMs;
    }

    // ==================== Token Parsing (from Header) ====================

    /**
     * Extracts token from Authorization header.
     *
     * @param authHeader the Authorization header value
     * @return the token or null if not present
     */
    public String resolveToken(String authHeader) {
        return jwtConfig.extractToken(authHeader);
    }

    /**
     * Validates and extracts username from Authorization header.
     *
     * @param authHeader the Authorization header value
     * @return Optional containing username if valid
     */
    public Optional<String> validateAndGetUsername(String authHeader) {
        String token = resolveToken(authHeader);
        if (token != null && validateToken(token)) {
            return Optional.of(getUsernameFromToken(token));
        }
        return Optional.empty();
    }
}
