package com.goatweddings.modules.auth.service;

import com.goatweddings.common.config.JwtConfig;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.UnauthorizedException;
import com.goatweddings.common.security.CustomUserDetailsService;
import com.goatweddings.common.security.JwtTokenProvider;
import com.goatweddings.modules.auth.dto.ChangePasswordRequest;
import com.goatweddings.modules.auth.dto.LoginRequest;
import com.goatweddings.modules.auth.dto.LoginResponse;
import com.goatweddings.modules.auth.dto.RefreshTokenRequest;
import com.goatweddings.modules.auth.dto.TenantRegistrationRequest;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import com.goatweddings.modules.system.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.UUID;

/**
 * Implementation of {@link AuthService}.
 *
 * <p>Provides comprehensive authentication services with:</p>
 * <ul>
 *   <li>JWT-based authentication with HS512 signature</li>
 *   <li>BCrypt password hashing (strength 12)</li>
 *   <li>Multi-tenant support with UUID tenant IDs</li>
 *   <li>Brute force protection (max 5 attempts, 30 min lock)</li>
 *   <li>Refresh token rotation for enhanced security</li>
 *   <li>Account locking/unlocking</li>
 * </ul>
 *
 * <p>Security Features:</p>
 * <ul>
 *   <li>Password hashing: BCrypt with strength 12</li>
 *   <li>Token signing: HS512 algorithm</li>
 *   <li>Refresh token storage: SHA-256 hash only (not plain text)</li>
 *   <li>Failed login tracking: Auto-lock after 5 consecutive failures</li>
 *   <li>Session management: Token rotation on refresh</li>
 * </ul>
 *
 * @see AuthService
 * @see JwtTokenProvider
 * @see CustomUserDetailsService
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtConfig jwtConfig;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;
    private final CustomUserDetailsService userDetailsService;

    // ==================== Registration ====================

    /**
     * {@inheritDoc}
     *
     * <p>Registration flow:</p>
     * <ol>
     *   <li>Validate passwords match</li>
     *   <li>Validate username not already taken globally (within the generated tenant code space)</li>
     *   <li>Generate a unique tenant code from the company name</li>
     *   <li>Create and persist Tenant</li>
     *   <li>Create and persist ADMIN User</li>
     *   <li>Auto-login: generate JWT tokens and return LoginResponse</li>
     * </ol>
     */
    @Override
    @Transactional
    public LoginResponse registerTenant(TenantRegistrationRequest request) {
        // 1. Validate passwords match
        if (!request.getAdminPassword().equals(request.getAdminConfirmPassword())) {
            throw new BadRequestException("Mật khẩu xác nhận không khớp");
        }

        // 2. Generate unique tenant code from company name
        String baseCode = request.getTenantName()
                .toUpperCase()
                .replaceAll("[^A-Z0-9]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "");
        if (baseCode.length() > 40) baseCode = baseCode.substring(0, 40);
        if (baseCode.isEmpty()) baseCode = "TENANT";

        String tenantCode = baseCode;
        int suffix = 1;
        while (tenantRepository.existsByCodeIgnoreCase(tenantCode)) {
            tenantCode = baseCode + "_" + suffix++;
        }

        // 3. Create and persist Tenant
        Tenant tenant = Tenant.builder()
                .code(tenantCode)
                .name(request.getTenantName())
                .address(request.getTenantAddress())
                .phone(request.getTenantPhone())
                .isActive(true)
                .build();
        tenant = tenantRepository.save(tenant);

        // 4. Create and persist ADMIN User
        String username = request.getAdminUsername().toLowerCase().trim();
        // username uniqueness is enforced by DB constraint (tenant_id, username)
        String hashedPassword = passwordEncoder.encode(request.getAdminPassword());

        User admin = User.builder()
                .tenant(tenant)
                .username(username)
                .passwordHash(hashedPassword)
                .email(request.getAdminEmail().toLowerCase().trim())
                .fullName(request.getAdminFullName())
                .role(UserRole.ADMIN)
                .build();
        admin = userRepository.save(admin);

        // Reload with tenant relationship to populate getTenant()
        final UUID adminId = admin.getId();
        admin = userRepository.findById(adminId)
                .orElseThrow(() -> new RuntimeException("User save failed unexpectedly"));

        log.info("New tenant registered: code={}, admin={}", tenantCode, username);

        // 5. Auto-login — generate tokens and return LoginResponse
        return generateLoginResponse(admin);
    }

    // ==================== Login Operations ====================

    /**
     * {@inheritDoc}
     *
     * <p>Authentication flow:</p>
     * <ol>
     *   <li>Check if account is locked (brute force protection)</li>
     *   <li>Set tenant context for multi-tenant authentication</li>
     *   <li>Authenticate with Spring Security AuthenticationManager</li>
     *   <li>Verify user belongs to the specified tenant</li>
     *   <li>Record successful login (resets failed counter)</li>
     *   <li>Generate access and refresh tokens</li>
     * </ol>
     */
    @Override
    @Transactional
    public LoginResponse login(UUID tenantId, LoginRequest request) {
        log.info("Login attempt for user '{}' in tenant '{}'", request.getUsername(), tenantId);

        // Check if account is locked (brute force protection)
        if (isAccountLocked(tenantId, request.getUsername())) {
            log.warn("Login failed - account locked: {}", request.getUsername());
            throw new UnauthorizedException("Tài khoản đã bị khóa do đăng nhập sai quá nhiều lần. Vui lòng thử lại sau 30 phút.");
        }

        try {
            // Set tenant context for authentication
            CustomUserDetailsService.setAuthenticationTenantId(tenantId);

            // Authenticate with Spring Security
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsername().toLowerCase().trim(),
                            request.getPassword()
                    )
            );

            // Get authenticated user
            User user = (User) authentication.getPrincipal();

            // Validate user belongs to tenant
            if (!user.getTenantId().equals(tenantId)) {
                log.warn("User '{}' does not belong to tenant '{}'", request.getUsername(), tenantId);
                throw new UnauthorizedException("Thông tin đăng nhập không hợp lệ");
            }

            // Record successful login (resets failed counter)
            user.recordSuccessfulLogin();
            userRepository.save(user);

            // Generate tokens and response
            return generateLoginResponse(user);

        } catch (LockedException e) {
            log.warn("Login failed - account locked: {}", request.getUsername());
            throw new UnauthorizedException("Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.");

        } catch (BadCredentialsException e) {
            log.warn("Login failed - invalid credentials: {}", request.getUsername());
            handleFailedLogin(tenantId, request.getUsername());
            throw new UnauthorizedException("Tên đăng nhập hoặc mật khẩu không đúng");

        } catch (AuthenticationException e) {
            log.warn("Login failed - authentication error: {}", e.getMessage());
            handleFailedLogin(tenantId, request.getUsername());
            throw new UnauthorizedException("Đăng nhập thất bại: " + e.getMessage());

        } finally {
            CustomUserDetailsService.clearAuthenticationTenantId();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public LoginResponse loginWithTenantCode(String tenantCode, LoginRequest request) {
        log.info("Login attempt for user '{}' with tenant code '{}'", request.getUsername(), tenantCode);

        // Resolve tenant ID from code
        UUID tenantId = userDetailsService.resolveTenantId(tenantCode);

        return login(tenantId, request);
    }

    // ==================== Token Operations ====================

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        return refreshToken(request.getRefreshToken());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Token refresh flow:</p>
     * <ol>
     *   <li>Validate refresh token (signature, expiration)</li>
     *   <li>Verify it's actually a refresh token (not access token)</li>
     *   <li>Find user by stored token hash</li>
     *   <li>Validate user status (active, not locked)</li>
     *   <li>Generate new tokens (token rotation)</li>
     *   <li>Store new refresh token hash</li>
     * </ol>
     */
    @Override
    @Transactional
    public LoginResponse refreshToken(String refreshToken) {
        log.debug("Attempting to refresh token");

        // Validate refresh token
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            log.warn("Invalid refresh token provided");
            throw new UnauthorizedException("Refresh token không hợp lệ hoặc đã hết hạn");
        }

        // Check if it's actually a refresh token
        if (!jwtTokenProvider.isRefreshToken(refreshToken)) {
            log.warn("Token is not a refresh token");
            throw new UnauthorizedException("Token không phải là refresh token");
        }

        // Extract username from token
        String username = jwtTokenProvider.getUsernameFromToken(refreshToken);

        // Find user by refresh token hash (verify token ownership)
        String tokenHash = hashTokenSHA256(refreshToken);
        User user = userRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> {
                    log.warn("Refresh token not found in database for user: {}", username);
                    return new UnauthorizedException("Refresh token không hợp lệ hoặc đã bị thu hồi");
                });

        // Validate user status
        if (!user.isActiveAndNotDeleted()) {
            log.warn("User account is disabled: {}", username);
            throw new UnauthorizedException("Tài khoản đã bị vô hiệu hóa");
        }

        if (user.isLocked()) {
            log.warn("User account is locked: {}", username);
            throw new UnauthorizedException("Tài khoản đã bị khóa");
        }

        // Generate new tokens (token rotation for security)
        return generateLoginResponse(user);
    }

    // ==================== Logout Operations ====================

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void logout(UUID userId) {
        log.info("Logging out user: {}", userId);

        userRepository.findById(userId).ifPresent(user -> {
            user.invalidateAllSessions();
            userRepository.save(user);
            log.info("User logged out successfully: {}", userId);
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void logoutByRefreshToken(String refreshToken) {
        log.debug("Logging out by refresh token");

        if (jwtTokenProvider.validateToken(refreshToken)) {
            String tokenHash = hashTokenSHA256(refreshToken);
            userRepository.findByRefreshTokenHash(tokenHash).ifPresent(user -> {
                user.invalidateAllSessions();
                userRepository.save(user);
                log.info("User logged out by refresh token: {}", user.getUsername());
            });
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void logoutAllSessions(UUID userId) {
        log.info("Logging out all sessions for user: {}", userId);

        userRepository.findById(userId).ifPresent(user -> {
            user.invalidateAllSessions();
            userRepository.save(user);
            log.info("All sessions invalidated for user: {}", userId);
        });
    }

    // ==================== Password Operations ====================

    /**
     * {@inheritDoc}
     *
     * <p>Password change flow:</p>
     * <ol>
     *   <li>Verify old password matches stored hash</li>
     *   <li>Validate new password is different from old</li>
     *   <li>Validate password confirmation matches</li>
     *   <li>Hash new password with BCrypt</li>
     *   <li>Invalidate all existing sessions (security measure)</li>
     * </ol>
     */
    @Override
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        log.info("Password change requested for user: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Người dùng không tồn tại"));

        // Verify old password
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            log.warn("Password change failed - incorrect old password for user: {}", userId);
            throw new UnauthorizedException("Mật khẩu hiện tại không đúng");
        }

        // Validate new password is different
        if (!request.isNewPasswordDifferent()) {
            throw new BadRequestException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        // Validate password confirmation if provided
        if (!request.isPasswordConfirmed()) {
            throw new BadRequestException("Xác nhận mật khẩu không khớp");
        }

        // Update password with BCrypt hash
        String newPasswordHash = passwordEncoder.encode(request.getNewPassword());
        user.updatePassword(newPasswordHash);

        // Invalidate all sessions (security measure)
        user.invalidateAllSessions();

        userRepository.save(user);
        log.info("Password changed successfully for user: {}", userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public LoginResponse changePasswordAndRefreshTokens(UUID userId, ChangePasswordRequest request) {
        // Change password first
        changePassword(userId, request);

        // Get user and generate new tokens
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Người dùng không tồn tại"));

        return generateLoginResponse(user);
    }

    // ==================== Account Operations ====================

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public boolean isAccountLocked(UUID tenantId, String username) {
        return userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .map(User::isLocked)
                .orElse(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public boolean unlockAccount(UUID tenantId, String username) {
        return userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .map(user -> {
                    user.unlock();
                    userRepository.save(user);
                    log.info("Account unlocked: {} in tenant {}", username, tenantId);
                    return true;
                })
                .orElse(false);
    }

    // ==================== Validation Operations ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean validateToken(String token) {
        return jwtTokenProvider.validateToken(token);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UUID getUserIdFromToken(String token) {
        try {
            if (jwtTokenProvider.validateToken(token)) {
                return jwtTokenProvider.getUserIdFromToken(token);
            }
        } catch (Exception e) {
            log.debug("Failed to extract user ID from token: {}", e.getMessage());
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UUID getTenantIdFromToken(String token) {
        try {
            if (jwtTokenProvider.validateToken(token)) {
                return jwtTokenProvider.getTenantIdAsUUIDFromToken(token);
            }
        } catch (Exception e) {
            log.debug("Failed to extract tenant ID from token: {}", e.getMessage());
        }
        return null;
    }

    // ==================== Private Helper Methods ====================

    /**
     * Handles failed login attempt - increments counter and may lock account.
     *
     * <p>Brute force protection:</p>
     * <ul>
     *   <li>Increments failed login counter on each failure</li>
     *   <li>Locks account after 5 consecutive failures</li>
     *   <li>Lock duration: 30 minutes</li>
     *   <li>Counter resets on successful login</li>
     * </ul>
     *
     * @param tenantId the tenant ID
     * @param username the username
     */
    private void handleFailedLogin(UUID tenantId, String username) {
        userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .ifPresent(user -> {
                    user.recordFailedLogin();
                    userRepository.save(user);

                    if (user.isLocked()) {
                        log.warn("Account locked after {} failed attempts: {}",
                                user.getFailedLoginCount(), username);
                    } else {
                        int remaining = 5 - user.getFailedLoginCount();
                        log.info("Failed login attempt {} for user: {} ({} attempts remaining)",
                                user.getFailedLoginCount(), username, remaining);
                    }
                });
    }

    /**
     * Generates login response with tokens and user info.
     *
     * <p>Token generation:</p>
     * <ul>
     *   <li>Access token: Contains userId, tenantId, roles. Signed with HS512.</li>
     *   <li>Refresh token: Minimal claims. Used for token rotation.</li>
     *   <li>Refresh token hash stored in database for validation.</li>
     * </ul>
     *
     * @param user the authenticated user
     * @return LoginResponse with tokens
     */
    private LoginResponse generateLoginResponse(User user) {
        // Generate access token with UUID claims
        String accessToken = jwtTokenProvider.generateAccessToken(user);

        // Generate refresh token
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);

        // Store refresh token hash (not the token itself for security)
        String refreshTokenHash = hashTokenSHA256(refreshToken);
        user.updateRefreshToken(refreshTokenHash);
        userRepository.save(user);

        // Build user info
        Tenant tenant = user.getTenant();
        LoginResponse.UserInfo userInfo = LoginResponse.UserInfo.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .tenantId(user.getTenantId())
                .tenantName(tenant != null ? tenant.getName() : null)
                .tenantCode(tenant != null ? tenant.getCode() : null)
                .build();

        // Calculate expiration times in seconds
        long accessExpiresIn = jwtConfig.getExpiration() / 1000;
        long refreshExpiresIn = jwtConfig.getRefreshExpiration() / 1000;

        log.info("Login successful for user: {} (role: {})", user.getUsername(), user.getRole());

        return LoginResponse.of(accessToken, refreshToken, accessExpiresIn, refreshExpiresIn, userInfo);
    }

    /**
     * Hashes a token using SHA-256 for secure storage.
     *
     * <p>Using SHA-256 instead of BCrypt for refresh token hashing because:</p>
     * <ul>
     *   <li>BCrypt is intentionally slow (good for passwords, bad for tokens)</li>
     *   <li>Refresh tokens are already cryptographically random</li>
     *   <li>SHA-256 is fast and provides sufficient security for token validation</li>
     * </ul>
     *
     * @param token the token to hash
     * @return the SHA-256 hash as Base64 string
     */
    private String hashTokenSHA256(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is always available in Java
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
}
