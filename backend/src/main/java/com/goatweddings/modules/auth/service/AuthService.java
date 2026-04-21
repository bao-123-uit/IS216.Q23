package com.goatweddings.modules.auth.service;

import com.goatweddings.modules.auth.dto.ChangePasswordRequest;
import com.goatweddings.modules.auth.dto.LoginRequest;
import com.goatweddings.modules.auth.dto.LoginResponse;
import com.goatweddings.modules.auth.dto.RefreshTokenRequest;
import com.goatweddings.modules.auth.dto.TenantRegistrationRequest;

import java.util.UUID;

/**
 * Authentication service interface.
 *
 * <p>Provides core authentication operations:</p>
 * <ul>
 *   <li>User login with credentials</li>
 *   <li>Token refresh for session extension</li>
 *   <li>User logout (token invalidation)</li>
 *   <li>Password change</li>
 * </ul>
 *
 * <p>Security features:</p>
 * <ul>
 *   <li>Multi-tenant authentication</li>
 *   <li>Brute force protection (account locking)</li>
 *   <li>JWT token management</li>
 *   <li>Refresh token rotation</li>
 * </ul>
 *
 * @see LoginRequest
 * @see LoginResponse
 * @see RefreshTokenRequest
 * @see ChangePasswordRequest
 */
public interface AuthService {

    // ==================== Registration ====================

    /**
     * Registers a new tenant with an initial ADMIN user in a single transaction.
     * On success, returns a LoginResponse so the user is immediately logged in.
     *
     * @param request the registration request with company and admin account info
     * @return LoginResponse with JWT tokens and user info for the new admin
     * @throws com.goatweddings.common.exception.BadRequestException if passwords don't match,
     *         username/email is already taken, etc.
     */
    LoginResponse registerTenant(TenantRegistrationRequest request);

    // ==================== Login Operations ====================

    /**
     * Authenticates a user and returns JWT tokens.
     *
     * <p>Authentication flow:</p>
     * <ol>
     *   <li>Validate credentials (username/email + password)</li>
     *   <li>Check account status (active, not locked)</li>
     *   <li>Generate access and refresh tokens</li>
     *   <li>Record successful login</li>
     * </ol>
     *
     * <p>On failure:</p>
     * <ul>
     *   <li>Increment failed login count</li>
     *   <li>Lock account after max attempts (5)</li>
     * </ul>
     *
     * @param tenantId the tenant ID for multi-tenant isolation
     * @param request  the login credentials
     * @return LoginResponse with tokens and user info
     * @throws com.goatweddings.common.exception.UnauthorizedException if credentials are invalid
     * @throws com.goatweddings.common.exception.UnauthorizedException if account is locked or inactive
     */
    LoginResponse login(UUID tenantId, LoginRequest request);

    /**
     * Authenticates a user using tenant code instead of tenant ID.
     *
     * @param tenantCode the tenant code (e.g., "GOATWEDDING01")
     * @param request    the login credentials
     * @return LoginResponse with tokens and user info
     * @throws com.goatweddings.common.exception.UnauthorizedException if tenant not found or credentials invalid
     */
    LoginResponse loginWithTenantCode(String tenantCode, LoginRequest request);

    // ==================== Token Operations ====================

    /**
     * Refreshes the access token using a valid refresh token.
     *
     * <p>Token refresh flow:</p>
     * <ol>
     *   <li>Validate refresh token (signature, expiration)</li>
     *   <li>Verify token belongs to user (hash match)</li>
     *   <li>Generate new access token</li>
     *   <li>Optionally rotate refresh token</li>
     * </ol>
     *
     * @param request the refresh token request
     * @return LoginResponse with new tokens
     * @throws com.goatweddings.common.exception.UnauthorizedException if refresh token is invalid or expired
     */
    LoginResponse refreshToken(RefreshTokenRequest request);

    /**
     * Refreshes the access token using the raw refresh token string.
     *
     * @param refreshToken the refresh token string
     * @return LoginResponse with new tokens
     * @throws com.goatweddings.common.exception.UnauthorizedException if refresh token is invalid
     */
    LoginResponse refreshToken(String refreshToken);

    // ==================== Logout Operations ====================

    /**
     * Logs out the current user by invalidating their refresh token.
     *
     * <p>Logout actions:</p>
     * <ul>
     *   <li>Invalidate refresh token in database</li>
     *   <li>Clear tenant context</li>
     * </ul>
     *
     * <p>Note: Access tokens cannot be invalidated before expiration
     * (stateless JWT). Use short expiration times for access tokens.</p>
     *
     * @param userId the ID of the user to logout
     */
    void logout(UUID userId);

    /**
     * Logs out a user using their refresh token.
     * Useful when user ID is not readily available.
     *
     * @param refreshToken the refresh token to invalidate
     */
    void logoutByRefreshToken(String refreshToken);

    /**
     * Logs out all sessions for a user by invalidating all their tokens.
     * Useful for security purposes (e.g., password change, compromised account).
     *
     * @param userId the ID of the user
     */
    void logoutAllSessions(UUID userId);

    // ==================== Password Operations ====================

    /**
     * Changes the password for the current user.
     *
     * <p>Password change flow:</p>
     * <ol>
     *   <li>Verify old password</li>
     *   <li>Validate new password strength</li>
     *   <li>Hash and save new password</li>
     *   <li>Invalidate all existing sessions</li>
     * </ol>
     *
     * @param userId  the ID of the user changing password
     * @param request the password change request
     * @throws com.goatweddings.common.exception.UnauthorizedException if old password is incorrect
     * @throws com.goatweddings.common.exception.BadRequestException   if new password doesn't meet requirements
     */
    void changePassword(UUID userId, ChangePasswordRequest request);

    /**
     * Changes password and returns new tokens.
     * User remains logged in with fresh tokens after password change.
     *
     * @param userId  the ID of the user changing password
     * @param request the password change request
     * @return LoginResponse with new tokens
     * @throws com.goatweddings.common.exception.UnauthorizedException if old password is incorrect
     */
    LoginResponse changePasswordAndRefreshTokens(UUID userId, ChangePasswordRequest request);

    // ==================== Account Operations ====================

    /**
     * Checks if a user account is locked.
     *
     * @param tenantId the tenant ID
     * @param username the username or email
     * @return true if account is locked
     */
    boolean isAccountLocked(UUID tenantId, String username);

    /**
     * Unlocks a user account (admin operation).
     *
     * @param tenantId the tenant ID
     * @param username the username or email
     * @return true if account was unlocked
     */
    boolean unlockAccount(UUID tenantId, String username);

    // ==================== Validation Operations ====================

    /**
     * Validates if a token is valid and not expired.
     *
     * @param token the JWT token to validate
     * @return true if token is valid
     */
    boolean validateToken(String token);

    /**
     * Extracts user ID from a valid token.
     *
     * @param token the JWT token
     * @return the user ID or null if token is invalid
     */
    UUID getUserIdFromToken(String token);

    /**
     * Extracts tenant ID from a valid token.
     *
     * @param token the JWT token
     * @return the tenant ID or null if token is invalid
     */
    UUID getTenantIdFromToken(String token);
}
