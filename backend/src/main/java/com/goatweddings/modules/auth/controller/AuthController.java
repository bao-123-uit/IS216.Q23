package com.goatweddings.modules.auth.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.exception.UnauthorizedException;
import com.goatweddings.modules.auth.dto.ChangePasswordRequest;
import com.goatweddings.modules.auth.dto.LoginRequest;
import com.goatweddings.modules.auth.dto.LoginResponse;
import com.goatweddings.modules.auth.dto.RefreshTokenRequest;
import com.goatweddings.modules.auth.dto.TenantRegistrationRequest;
import com.goatweddings.modules.auth.service.AuthService;
import com.goatweddings.modules.system.user.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for authentication operations.
 *
 * <p>Provides endpoints for:</p>
 * <ul>
 *   <li>User login (with tenant ID or tenant code)</li>
 *   <li>Token refresh with rotation</li>
 *   <li>User logout (single session or all sessions)</li>
 *   <li>Password change</li>
 *   <li>Account status checks</li>
 * </ul>
 *
 * <p>Security Features:</p>
 * <ul>
 *   <li>JWT-based authentication with HS512 signature</li>
 *   <li>BCrypt password hashing (strength 12)</li>
 *   <li>Brute force protection (5 attempts, 30 min lock)</li>
 *   <li>Refresh token rotation</li>
 *   <li>Multi-tenant support</li>
 * </ul>
 *
 * <p>All endpoints except login and refresh are secured and require JWT token.</p>
 *
 * @see AuthService
 * @see LoginRequest
 * @see LoginResponse
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "APIs for user authentication and session management")
public class AuthController {

    private final AuthService authService;

    // ==================== Registration ====================

    /**
     * Registers a new tenant (wedding venue company) with its first ADMIN user.
     * On success, returns JWT tokens so the user is immediately logged in.
     *
     * @param request the registration request
     * @return LoginResponse with tokens and admin user info
     */
    @PostMapping("/register")
    @Operation(
            summary = "Register new tenant",
            description = "Creates a new tenant (wedding venue) and its first ADMIN account. " +
                    "Returns JWT tokens so the user is immediately logged in after registration."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "Registration successful",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or passwords don't match"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "Username or email already taken"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> registerTenant(
            @Valid @RequestBody TenantRegistrationRequest request) {

        log.info("Tenant registration request for company '{}'", request.getTenantName());

        LoginResponse response = authService.registerTenant(request);

        return ResponseEntity
                .status(org.springframework.http.HttpStatus.CREATED)
                .body(ApiResponse.success("Đăng ký thành công! Chào mừng bạn đến với GoatWeddings.", response));
    }

    // ==================== Login Endpoints ====================

    /**
     * Authenticates a user with tenant ID and credentials.
     *
     * <p>Security Features:</p>
     * <ul>
     *   <li>Brute force protection: Account locks after 5 failed attempts</li>
     *   <li>BCrypt password verification</li>
     *   <li>JWT token generation with HS512 signature</li>
     * </ul>
     *
     * @param tenantId the tenant ID (UUID) from header
     * @param request  the login credentials
     * @return LoginResponse with JWT tokens and user info
     */
    @PostMapping("/login")
    @Operation(
            summary = "User login",
            description = "Authenticates a user with username/email and password. " +
                    "Returns JWT access and refresh tokens on successful authentication. " +
                    "Account will be locked after 5 consecutive failed attempts for 30 minutes."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Login successful",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials or account locked"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Parameter(description = "Tenant ID for multi-tenant authentication", required = true)
            @RequestHeader("X-Tenant-ID") UUID tenantId,
            @Valid @RequestBody LoginRequest request) {

        log.info("Login request received for user '{}' in tenant '{}'",
                request.getUsername(), tenantId);

        LoginResponse response = authService.login(tenantId, request);

        return ResponseEntity.ok(
                ApiResponse.success("Đăng nhập thành công", response)
        );
    }

    /**
     * Authenticates a user with tenant code and credentials.
     *
     * @param tenantCode the tenant code (e.g., "GOATWEDDING01")
     * @param request    the login credentials
     * @return LoginResponse with JWT tokens and user info
     */
    @PostMapping("/login/{tenantCode}")
    @Operation(
            summary = "User login with tenant code",
            description = "Authenticates a user using tenant code instead of tenant ID. " +
                    "Useful for public-facing login pages."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Login successful",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials, account locked, or tenant not found"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> loginWithTenantCode(
            @Parameter(description = "Tenant code (e.g., GOATWEDDING01)", required = true)
            @PathVariable String tenantCode,
            @Valid @RequestBody LoginRequest request) {

        log.info("Login request received for user '{}' with tenant code '{}'",
                request.getUsername(), tenantCode);

        LoginResponse response = authService.loginWithTenantCode(tenantCode, request);

        return ResponseEntity.ok(
                ApiResponse.success("Đăng nhập thành công", response)
        );
    }

    // ==================== Token Endpoints ====================

    /**
     * Refreshes the access token using a valid refresh token.
     *
     * <p>Token Rotation:</p>
     * <ul>
     *   <li>Old refresh token is invalidated</li>
     *   <li>New access and refresh tokens are issued</li>
     *   <li>Provides protection against token theft</li>
     * </ul>
     *
     * @param request the refresh token request
     * @return LoginResponse with new JWT tokens
     */
    @PostMapping("/refresh")
    @Operation(
            summary = "Refresh access token",
            description = "Generates a new access token using a valid refresh token. " +
                    "Also rotates the refresh token for security (old token becomes invalid)."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Token refreshed successfully",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid or expired refresh token"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {

        log.debug("Token refresh request received");

        LoginResponse response = authService.refreshToken(request);

        return ResponseEntity.ok(
                ApiResponse.success("Token đã được làm mới", response)
        );
    }

    /**
     * Refreshes the access token using refresh token from header.
     *
     * @param refreshToken the refresh token from header
     * @return LoginResponse with new JWT tokens
     */
    @PostMapping("/refresh-token")
    @Operation(
            summary = "Refresh access token (alternative)",
            description = "Alternative endpoint that accepts refresh token from header."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Token refreshed successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid or expired refresh token"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> refreshTokenFromHeader(
            @Parameter(description = "Refresh token", required = true)
            @RequestHeader("X-Refresh-Token") String refreshToken) {

        log.debug("Token refresh request received via header");

        LoginResponse response = authService.refreshToken(refreshToken);

        return ResponseEntity.ok(
                ApiResponse.success("Token đã được làm mới", response)
        );
    }

    // ==================== Logout Endpoints ====================

    /**
     * Logs out the current user by invalidating their tokens.
     *
     * @return success response
     */
    @PostMapping("/logout")
    @Operation(
            summary = "User logout",
            description = "Logs out the current user by invalidating their refresh token. " +
                    "The access token will remain valid until expiration (stateless JWT)."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Logout successful"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            )
    })
    public ResponseEntity<ApiResponse<Void>> logout() {
        UUID userId = getCurrentUserId();

        log.info("Logout request received for user: {}", userId);

        authService.logout(userId);

        return ResponseEntity.ok(
                ApiResponse.success("Đăng xuất thành công")
        );
    }

    /**
     * Logs out the user using refresh token.
     * Useful when access token has expired but refresh token is still valid.
     *
     * @param request the refresh token request
     * @return success response
     */
    @PostMapping("/logout/token")
    @Operation(
            summary = "Logout by refresh token",
            description = "Logs out a user using their refresh token. " +
                    "Useful when the access token has expired."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Logout successful"
            )
    })
    public ResponseEntity<ApiResponse<Void>> logoutByToken(
            @Valid @RequestBody RefreshTokenRequest request) {

        log.debug("Logout request received via refresh token");

        authService.logoutByRefreshToken(request.getRefreshToken());

        return ResponseEntity.ok(
                ApiResponse.success("Đăng xuất thành công")
        );
    }

    /**
     * Logs out all sessions for the current user.
     * Invalidates all refresh tokens associated with the user.
     *
     * @return success response
     */
    @PostMapping("/logout/all")
    @Operation(
            summary = "Logout all sessions",
            description = "Invalidates all sessions for the current user. " +
                    "Use when security is compromised or for remote logout."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "All sessions logged out"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            )
    })
    public ResponseEntity<ApiResponse<Void>> logoutAllSessions() {
        UUID userId = getCurrentUserId();

        log.info("Logout all sessions request received for user: {}", userId);

        authService.logoutAllSessions(userId);

        return ResponseEntity.ok(
                ApiResponse.success("Đã đăng xuất khỏi tất cả các phiên")
        );
    }

    // ==================== Password Endpoints ====================

    /**
     * Changes the password for the current user.
     *
     * <p>Password Requirements:</p>
     * <ul>
     *   <li>Minimum 8 characters</li>
     *   <li>At least 1 uppercase letter</li>
     *   <li>At least 1 lowercase letter</li>
     *   <li>At least 1 digit</li>
     *   <li>At least 1 special character (@$!%*?&)</li>
     * </ul>
     *
     * @param request the password change request
     * @return success response
     */
    @PutMapping("/change-password")
    @Operation(
            summary = "Change password",
            description = "Changes the password for the current user. " +
                    "Requires the old password for verification. " +
                    "All existing sessions will be invalidated for security."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Password changed successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid old password or not authenticated"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid password format or passwords don't match"
            )
    })
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request) {

        UUID userId = getCurrentUserId();

        log.info("Password change request received for user: {}", userId);

        authService.changePassword(userId, request);

        return ResponseEntity.ok(
                ApiResponse.success("Đổi mật khẩu thành công. Vui lòng đăng nhập lại.")
        );
    }

    /**
     * Changes the password and returns new tokens.
     * User remains logged in after password change.
     *
     * @param request the password change request
     * @return LoginResponse with new tokens
     */
    @PutMapping("/change-password/with-tokens")
    @Operation(
            summary = "Change password and get new tokens",
            description = "Changes the password and returns new JWT tokens. " +
                    "User remains logged in after password change."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Password changed successfully",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Invalid old password or not authenticated"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid password format"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse>> changePasswordAndRefreshTokens(
            @Valid @RequestBody ChangePasswordRequest request) {

        UUID userId = getCurrentUserId();

        log.info("Password change (with tokens) request received for user: {}", userId);

        LoginResponse response = authService.changePasswordAndRefreshTokens(userId, request);

        return ResponseEntity.ok(
                ApiResponse.success("Đổi mật khẩu thành công", response)
        );
    }

    // ==================== Account Status Endpoints ====================

    /**
     * Checks if an account is locked.
     *
     * @param tenantId the tenant ID
     * @param username the username to check
     * @return true if account is locked
     */
    @GetMapping("/account/locked")
    @Operation(
            summary = "Check if account is locked",
            description = "Checks if a user account is currently locked due to failed login attempts. " +
                    "Accounts are locked for 30 minutes after 5 consecutive failures."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Account status retrieved"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> isAccountLocked(
            @Parameter(description = "Tenant ID", required = true)
            @RequestHeader("X-Tenant-ID") UUID tenantId,
            @Parameter(description = "Username to check", required = true)
            @RequestParam String username) {

        boolean locked = authService.isAccountLocked(tenantId, username);

        String message = locked
                ? "Tài khoản đang bị khóa (còn tối đa 30 phút)"
                : "Tài khoản hoạt động bình thường";

        return ResponseEntity.ok(ApiResponse.success(message, locked));
    }

    /**
     * Unlocks a user account (admin operation).
     *
     * @param tenantId the tenant ID
     * @param username the username to unlock
     * @return true if account was unlocked
     */
    @PostMapping("/account/unlock")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Unlock user account",
            description = "Unlocks a locked user account. Requires ADMIN role."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Account unlocked successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Not authorized (requires ADMIN role)"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> unlockAccount(
            @Parameter(description = "Tenant ID", required = true)
            @RequestHeader("X-Tenant-ID") UUID tenantId,
            @Parameter(description = "Username to unlock", required = true)
            @RequestParam String username) {

        log.info("Account unlock request for user '{}' in tenant '{}'", username, tenantId);

        boolean unlocked = authService.unlockAccount(tenantId, username);

        String message = unlocked
                ? "Đã mở khóa tài khoản thành công"
                : "Không tìm thấy tài khoản để mở khóa";

        return ResponseEntity.ok(ApiResponse.success(message, unlocked));
    }

    /**
     * Validates a JWT token.
     *
     * @param token the token to validate
     * @return true if token is valid
     */
    @GetMapping("/validate")
    @Operation(
            summary = "Validate JWT token",
            description = "Validates if a JWT token is still valid and not expired."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Token validation result"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> validateToken(
            @Parameter(description = "JWT token to validate", required = true)
            @RequestParam String token) {

        boolean valid = authService.validateToken(token);

        String message = valid ? "Token hợp lệ" : "Token không hợp lệ hoặc đã hết hạn";

        return ResponseEntity.ok(ApiResponse.success(message, valid));
    }

    /**
     * Gets current user info from token.
     *
     * @return user info
     */
    @GetMapping("/me")
    @Operation(
            summary = "Get current user info",
            description = "Returns the current authenticated user's information."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User info retrieved"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            )
    })
    public ResponseEntity<ApiResponse<LoginResponse.UserInfo>> getCurrentUser() {
        User user = getCurrentAuthenticatedUser();

        LoginResponse.UserInfo userInfo = LoginResponse.UserInfo.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .tenantId(user.getTenantId())
                .tenantName(user.getTenant() != null ? user.getTenant().getName() : null)
                .tenantCode(user.getTenant() != null ? user.getTenant().getCode() : null)
                .build();

        return ResponseEntity.ok(ApiResponse.success(userInfo));
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets the current authenticated user ID.
     *
     * @return the user ID
     * @throws UnauthorizedException if not authenticated
     */
    private UUID getCurrentUserId() {
        return getCurrentAuthenticatedUser().getId();
    }

    /**
     * Gets the current authenticated User entity.
     *
     * @return the User entity
     * @throws UnauthorizedException if not authenticated
     */
    private User getCurrentAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Vui lòng đăng nhập để thực hiện thao tác này");
        }

        Object principal = authentication.getPrincipal();

        if (principal instanceof User) {
            return (User) principal;
        }

        throw new UnauthorizedException("Phiên đăng nhập không hợp lệ");
    }
}
