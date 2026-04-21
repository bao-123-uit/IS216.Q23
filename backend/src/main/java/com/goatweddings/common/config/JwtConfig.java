package com.goatweddings.common.config;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import javax.crypto.SecretKey;
import java.util.concurrent.TimeUnit;

/**
 * Configuration properties for JWT authentication.
 * Reads properties from application.yml under the "jwt" prefix.
 *
 * <p>Example configuration:</p>
 * <pre>
 * jwt:
 *   secret: your-base64-encoded-secret-key-at-least-32-bytes
 *   expiration: 86400000        # 24 hours in milliseconds
 *   refresh-expiration: 604800000  # 7 days in milliseconds
 *   issuer: goatweddings
 * </pre>
 */
@Slf4j
@Getter
@Setter
@Validated
@Configuration
@ConfigurationProperties(prefix = "jwt")
public class JwtConfig {

    /**
     * Secret key for signing JWT tokens (Base64 encoded).
     * Must be at least 256 bits (32 bytes) for HS256/HS512.
     */
    private String secret;

    /**
     * Access token expiration time in milliseconds.
     * Default: 24 hours (86400000 ms)
     */
    private long expiration = TimeUnit.HOURS.toMillis(24);

    /**
     * Refresh token expiration time in milliseconds.
     * Default: 7 days (604800000 ms)
     */
    private long refreshExpiration = TimeUnit.DAYS.toMillis(7);

    /**
     * Token issuer (iss claim).
     * Default: "goatweddings"
     */
    private String issuer = "goatweddings";

    /**
     * Token audience (aud claim).
     * Default: "goatweddings-api"
     */
    private String audience = "goatweddings-api";

    /**
     * Header name for JWT token.
     * Default: "Authorization"
     */
    private String header = "Authorization";

    /**
     * Token prefix in header.
     * Default: "Bearer "
     */
    private String prefix = "Bearer ";

    /**
     * Cached SecretKey instance for signing/verification.
     */
    private SecretKey signingKey;

    /**
     * Initializes the signing key after properties are loaded.
     */
    @PostConstruct
    public void init() {
        validateSecret();
        this.signingKey = createSigningKey();
        logConfiguration();
    }

    /**
     * Validates the secret key configuration.
     */
    private void validateSecret() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT secret is not configured. " +
                    "Set 'jwt.secret' in application.yml or JWT_SECRET environment variable.");
        }

        // Decode and check minimum length (256 bits = 32 bytes for HS256)
        try {
            byte[] keyBytes = Decoders.BASE64.decode(secret);
            if (keyBytes.length < 32) {
                throw new IllegalStateException("JWT secret must be at least 256 bits (32 bytes). " +
                        "Current length: " + keyBytes.length + " bytes.");
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT secret must be a valid Base64-encoded string.", e);
        }
    }

    /**
     * Creates the signing key from the secret.
     *
     * @return SecretKey for JWT signing
     */
    private SecretKey createSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Logs the JWT configuration (without exposing the secret).
     */
    private void logConfiguration() {
        log.info("JWT Configuration initialized:");
        log.info("  - Issuer: {}", issuer);
        log.info("  - Audience: {}", audience);
        log.info("  - Access token expiration: {} hours", TimeUnit.MILLISECONDS.toHours(expiration));
        log.info("  - Refresh token expiration: {} days", TimeUnit.MILLISECONDS.toDays(refreshExpiration));
        log.info("  - Header: {}", header);
        log.info("  - Secret key length: {} bits", getSecretKeyLength() * 8);
    }

    // ==================== Getter Methods ====================

    /**
     * Gets the signing key for JWT operations.
     *
     * @return the SecretKey
     */
    public SecretKey getSigningKey() {
        return signingKey;
    }

    /**
     * Gets the secret key length in bytes.
     *
     * @return key length
     */
    public int getSecretKeyLength() {
        return Decoders.BASE64.decode(secret).length;
    }

    /**
     * Gets access token expiration in seconds.
     *
     * @return expiration in seconds
     */
    public long getExpirationInSeconds() {
        return TimeUnit.MILLISECONDS.toSeconds(expiration);
    }

    /**
     * Gets refresh token expiration in seconds.
     *
     * @return expiration in seconds
     */
    public long getRefreshExpirationInSeconds() {
        return TimeUnit.MILLISECONDS.toSeconds(refreshExpiration);
    }

    /**
     * Gets access token expiration in minutes.
     *
     * @return expiration in minutes
     */
    public long getExpirationInMinutes() {
        return TimeUnit.MILLISECONDS.toMinutes(expiration);
    }

    /**
     * Gets access token expiration in hours.
     *
     * @return expiration in hours
     */
    public long getExpirationInHours() {
        return TimeUnit.MILLISECONDS.toHours(expiration);
    }

    /**
     * Gets refresh token expiration in days.
     *
     * @return expiration in days
     */
    public long getRefreshExpirationInDays() {
        return TimeUnit.MILLISECONDS.toDays(refreshExpiration);
    }

    // ==================== Utility Methods ====================

    /**
     * Extracts token from Authorization header value.
     *
     * @param headerValue the full header value (e.g., "Bearer xxx")
     * @return the token without prefix, or null if invalid
     */
    public String extractToken(String headerValue) {
        if (headerValue != null && headerValue.startsWith(prefix)) {
            return headerValue.substring(prefix.length());
        }
        return null;
    }

    /**
     * Formats token with prefix for header.
     *
     * @param token the raw token
     * @return formatted header value (e.g., "Bearer xxx")
     */
    public String formatTokenForHeader(String token) {
        return prefix + token;
    }

    /**
     * Checks if the header value contains a bearer token.
     *
     * @param headerValue the header value to check
     * @return true if it starts with the prefix
     */
    public boolean hasBearerToken(String headerValue) {
        return headerValue != null && headerValue.startsWith(prefix);
    }
}
