package com.goatweddings.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when authentication fails or user lacks authorization.
 * Maps to HTTP 401 Unauthorized status.
 */
@Getter
@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class UnauthorizedException extends RuntimeException {

    private final String errorCode;

    /**
     * Creates exception with a simple message.
     *
     * @param message the error message
     */
    public UnauthorizedException(String message) {
        super(message);
        this.errorCode = "UNAUTHORIZED";
    }

    /**
     * Creates exception with message and error code.
     *
     * @param message   the error message
     * @param errorCode the error code for client handling
     */
    public UnauthorizedException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    // ==================== Factory Methods ====================

    /**
     * Creates exception for invalid credentials.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(
                "Invalid username or password",
                "INVALID_CREDENTIALS"
        );
    }

    /**
     * Creates exception for expired token.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException tokenExpired() {
        return new UnauthorizedException(
                "Token has expired. Please login again",
                "TOKEN_EXPIRED"
        );
    }

    /**
     * Creates exception for invalid token.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException invalidToken() {
        return new UnauthorizedException(
                "Invalid or malformed token",
                "INVALID_TOKEN"
        );
    }

    /**
     * Creates exception for missing token.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException missingToken() {
        return new UnauthorizedException(
                "Authentication token is required",
                "MISSING_TOKEN"
        );
    }

    /**
     * Creates exception for account locked.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException accountLocked() {
        return new UnauthorizedException(
                "Account is locked due to too many failed login attempts",
                "ACCOUNT_LOCKED"
        );
    }

    /**
     * Creates exception for account locked with unlock time.
     *
     * @param minutesRemaining minutes until account is unlocked
     * @return UnauthorizedException
     */
    public static UnauthorizedException accountLocked(long minutesRemaining) {
        return new UnauthorizedException(
                String.format("Account is locked. Try again in %d minutes", minutesRemaining),
                "ACCOUNT_LOCKED"
        );
    }

    /**
     * Creates exception for account disabled.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException accountDisabled() {
        return new UnauthorizedException(
                "Account has been disabled. Please contact administrator",
                "ACCOUNT_DISABLED"
        );
    }

    /**
     * Creates exception for account not verified.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException accountNotVerified() {
        return new UnauthorizedException(
                "Account email has not been verified",
                "ACCOUNT_NOT_VERIFIED"
        );
    }

    /**
     * Creates exception for insufficient permissions (403 Forbidden scenario).
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException accessDenied() {
        return new UnauthorizedException(
                "You do not have permission to access this resource",
                "ACCESS_DENIED"
        );
    }

    /**
     * Creates exception for insufficient role.
     *
     * @param requiredRole the role required to access the resource
     * @return UnauthorizedException
     */
    public static UnauthorizedException insufficientRole(String requiredRole) {
        return new UnauthorizedException(
                String.format("This action requires '%s' role", requiredRole),
                "INSUFFICIENT_ROLE"
        );
    }

    /**
     * Creates exception for tenant access denied.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException tenantAccessDenied() {
        return new UnauthorizedException(
                "You do not have access to this tenant's resources",
                "TENANT_ACCESS_DENIED"
        );
    }

    /**
     * Creates exception for resource ownership violation.
     *
     * @param resourceName the resource being accessed
     * @return UnauthorizedException
     */
    public static UnauthorizedException notResourceOwner(String resourceName) {
        return new UnauthorizedException(
                String.format("You do not have permission to access this %s", resourceName),
                "NOT_RESOURCE_OWNER"
        );
    }

    /**
     * Creates exception for session expired.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException sessionExpired() {
        return new UnauthorizedException(
                "Your session has expired. Please login again",
                "SESSION_EXPIRED"
        );
    }

    /**
     * Creates exception for refresh token invalid.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException invalidRefreshToken() {
        return new UnauthorizedException(
                "Invalid or expired refresh token",
                "INVALID_REFRESH_TOKEN"
        );
    }

    /**
     * Creates exception for password change required.
     *
     * @return UnauthorizedException
     */
    public static UnauthorizedException passwordChangeRequired() {
        return new UnauthorizedException(
                "Password change is required before proceeding",
                "PASSWORD_CHANGE_REQUIRED"
        );
    }
}
