package com.goatweddings.common.security;

import com.goatweddings.common.exception.UnauthorizedException;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Custom implementation of Spring Security's {@link UserDetailsService}.
 * Loads user details from the database for authentication.
 *
 * <p>This service supports multi-tenant authentication by requiring
 * tenant context to be set before loading users. The tenant can be
 * identified by:</p>
 * <ul>
 *   <li>Tenant ID (UUID) - set via {@link TenantContext}</li>
 *   <li>Tenant Code - for login requests with tenant code in header/parameter</li>
 * </ul>
 *
 * <p>Security features:</p>
 * <ul>
 *   <li>Tenant isolation - users can only authenticate within their tenant</li>
 *   <li>Account status checks - active, not deleted, not locked</li>
 *   <li>Tenant status checks - ensures tenant is active</li>
 * </ul>
 *
 * @see User
 * @see UserRepository
 * @see TenantContext
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;

    /**
     * Thread-local storage for tenant ID during authentication.
     * Used when tenant context needs to be set temporarily for loading user.
     */
    private static final ThreadLocal<UUID> AUTHENTICATION_TENANT_ID = new ThreadLocal<>();

    // ==================== UserDetailsService Implementation ====================

    /**
     * Loads a user by username within the current tenant context.
     *
     * <p>This method requires tenant context to be set via one of:</p>
     * <ul>
     *   <li>{@link #setAuthenticationTenantId(UUID)} - for authentication flow</li>
     *   <li>{@link TenantContext#setCurrentTenant(Long)} - for general context</li>
     * </ul>
     *
     * @param username the username to search for
     * @return the UserDetails (User entity implements UserDetails)
     * @throws UsernameNotFoundException if user not found or tenant not set
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UUID tenantId = getEffectiveTenantId();

        if (tenantId == null) {
            log.error("Tenant context not set when loading user: {}", username);
            throw new UsernameNotFoundException("Tenant context is required for authentication");
        }

        log.debug("Loading user '{}' for tenant '{}'", username, tenantId);

        User user = userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .orElseThrow(() -> {
                    log.warn("User '{}' not found in tenant '{}'", username, tenantId);
                    return new UsernameNotFoundException("User not found: " + username);
                });

        // Validate user can authenticate
        validateUserCanAuthenticate(user);

        return user;
    }

    // ==================== Extended Loading Methods ====================

    /**
     * Loads a user by username or email within a tenant.
     * Allows flexible login with either username or email.
     *
     * @param tenantId        the tenant ID
     * @param usernameOrEmail the username or email
     * @return the User entity
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    public User loadUserByUsernameOrEmail(UUID tenantId, String usernameOrEmail) {
        log.debug("Loading user by username/email '{}' for tenant '{}'", usernameOrEmail, tenantId);

        User user = userRepository.findByTenantIdAndUsernameOrEmail(tenantId, usernameOrEmail)
                .orElseThrow(() -> {
                    log.warn("User '{}' not found in tenant '{}'", usernameOrEmail, tenantId);
                    return new UsernameNotFoundException("User not found: " + usernameOrEmail);
                });

        validateUserCanAuthenticate(user);
        return user;
    }

    /**
     * Loads a user by username within a specific tenant.
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return the User entity
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    public User loadUserByTenantAndUsername(UUID tenantId, String username) {
        log.debug("Loading user '{}' for tenant '{}'", username, tenantId);

        User user = userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .orElseThrow(() -> {
                    log.warn("User '{}' not found in tenant '{}'", username, tenantId);
                    return new UsernameNotFoundException("User not found: " + username);
                });

        validateUserCanAuthenticate(user);
        return user;
    }

    /**
     * Loads a user by email within a specific tenant.
     *
     * @param tenantId the tenant ID
     * @param email    the email address
     * @return the User entity
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    public User loadUserByTenantAndEmail(UUID tenantId, String email) {
        log.debug("Loading user by email '{}' for tenant '{}'", email, tenantId);

        User user = userRepository.findByTenantIdAndEmail(tenantId, email)
                .orElseThrow(() -> {
                    log.warn("User with email '{}' not found in tenant '{}'", email, tenantId);
                    return new UsernameNotFoundException("User not found with email: " + email);
                });

        validateUserCanAuthenticate(user);
        return user;
    }

    /**
     * Loads a user by ID within a specific tenant.
     *
     * @param tenantId the tenant ID
     * @param userId   the user ID
     * @return the User entity
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    public User loadUserById(UUID tenantId, UUID userId) {
        log.debug("Loading user by ID '{}' for tenant '{}'", userId, tenantId);

        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> {
                    log.warn("User '{}' not found in tenant '{}'", userId, tenantId);
                    return new UsernameNotFoundException("User not found: " + userId);
                });

        validateUserCanAuthenticate(user);
        return user;
    }

    /**
     * Loads a user by ID without tenant context (for system operations).
     * Use with caution - bypasses tenant isolation.
     *
     * @param userId the user ID
     * @return the User entity
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    public User loadUserById(UUID userId) {
        log.debug("Loading user by ID '{}' (system operation)", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("User '{}' not found", userId);
                    return new UsernameNotFoundException("User not found: " + userId);
                });

        validateUserCanAuthenticate(user);
        return user;
    }

    // ==================== Tenant Resolution ====================

    /**
     * Resolves tenant ID from tenant code.
     *
     * @param tenantCode the tenant code
     * @return the tenant ID
     * @throws UnauthorizedException if tenant not found or inactive
     */
    @Transactional(readOnly = true)
    public UUID resolveTenantId(String tenantCode) {
        log.debug("Resolving tenant ID for code: {}", tenantCode);

        Tenant tenant = tenantRepository.findByCodeIgnoreCase(tenantCode)
                .orElseThrow(() -> {
                    log.warn("Tenant not found with code: {}", tenantCode);
                    return new UnauthorizedException("Invalid tenant");
                });

        if (!tenant.isActiveAndNotDeleted()) {
            log.warn("Tenant '{}' is inactive or deleted", tenantCode);
            throw new UnauthorizedException("Tenant is not available");
        }

        return tenant.getId();
    }

    /**
     * Loads and validates a tenant by ID.
     *
     * @param tenantId the tenant ID
     * @return the Tenant entity
     * @throws UnauthorizedException if tenant not found or inactive
     */
    @Transactional(readOnly = true)
    public Tenant loadTenant(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> {
                    log.warn("Tenant not found: {}", tenantId);
                    return new UnauthorizedException("Invalid tenant");
                });

        if (!tenant.isActiveAndNotDeleted()) {
            log.warn("Tenant '{}' is inactive or deleted", tenantId);
            throw new UnauthorizedException("Tenant is not available");
        }

        return tenant;
    }

    // ==================== Authentication Context Management ====================

    /**
     * Sets the tenant ID for the current authentication attempt.
     * Should be called before {@link #loadUserByUsername(String)}.
     *
     * @param tenantId the tenant ID
     */
    public static void setAuthenticationTenantId(UUID tenantId) {
        AUTHENTICATION_TENANT_ID.set(tenantId);
    }

    /**
     * Clears the authentication tenant ID.
     * Should be called after authentication completes.
     */
    public static void clearAuthenticationTenantId() {
        AUTHENTICATION_TENANT_ID.remove();
    }

    /**
     * Gets the effective tenant ID for authentication.
     * Checks authentication context first, then general tenant context.
     *
     * @return the tenant ID or null if not set
     */
    private UUID getEffectiveTenantId() {
        // First check authentication-specific context
        UUID authTenantId = AUTHENTICATION_TENANT_ID.get();
        if (authTenantId != null) {
            return authTenantId;
        }

        // Fall back to general tenant context (convert Long to UUID if needed)
        // Note: TenantContext currently uses Long, but schema uses UUID
        // This is a compatibility bridge - TenantContext should be updated to use UUID
        Long tenantIdLong = TenantContext.getCurrentTenant();
        if (tenantIdLong != null) {
            // This conversion assumes the Long is actually a numeric representation
            // In production, TenantContext should be updated to use UUID directly
            log.warn("TenantContext using Long instead of UUID - consider updating TenantContext");
            return null; // Cannot safely convert Long to UUID
        }

        return null;
    }

    // ==================== Validation Methods ====================

    /**
     * Validates that a user can authenticate.
     * Checks account status and tenant status.
     *
     * @param user the user to validate
     * @throws UnauthorizedException if user cannot authenticate
     */
    private void validateUserCanAuthenticate(User user) {
        // Check if user is active and not deleted
        if (!user.isActiveAndNotDeleted()) {
            log.warn("User '{}' is inactive or deleted", user.getUsername());
            throw new UnauthorizedException("Account is disabled");
        }

        // Check if account is locked
        if (user.isLocked()) {
            log.warn("User '{}' account is locked until {}", user.getUsername(), user.getLockedUntil());
            throw new UnauthorizedException("Account is locked due to too many failed login attempts");
        }

        // Check if tenant is active
        Tenant tenant = user.getTenant();
        if (tenant != null && !tenant.isActiveAndNotDeleted()) {
            log.warn("Tenant '{}' for user '{}' is inactive", tenant.getCode(), user.getUsername());
            throw new UnauthorizedException("Tenant is not available");
        }
    }

    /**
     * Checks if a user exists in a tenant (without full validation).
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return true if user exists
     */
    @Transactional(readOnly = true)
    public boolean userExists(UUID tenantId, String username) {
        return userRepository.existsByTenantIdAndUsername(tenantId, username);
    }

    /**
     * Checks if an email exists in a tenant.
     *
     * @param tenantId the tenant ID
     * @param email    the email
     * @return true if email exists
     */
    @Transactional(readOnly = true)
    public boolean emailExists(UUID tenantId, String email) {
        return userRepository.existsByTenantIdAndEmail(tenantId, email);
    }

    // ==================== Login Attempt Recording ====================

    /**
     * Records a failed login attempt for a user.
     * Increments failed count and may lock the account.
     *
     * @param tenantId the tenant ID
     * @param username the username
     */
    @Transactional
    public void recordFailedLoginAttempt(UUID tenantId, String username) {
        userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .ifPresent(user -> {
                    user.recordFailedLogin();
                    userRepository.save(user);
                    log.info("Recorded failed login for user '{}', attempt #{}",
                            username, user.getFailedLoginCount());
                });
    }

    /**
     * Records a successful login for a user.
     * Resets failed count and updates last login time.
     *
     * @param user the user who logged in
     */
    @Transactional
    public void recordSuccessfulLogin(User user) {
        user.recordSuccessfulLogin();
        userRepository.save(user);
        log.info("Recorded successful login for user '{}'", user.getUsername());
    }

    /**
     * Unlocks a user account.
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return true if user was found and unlocked
     */
    @Transactional
    public boolean unlockUserAccount(UUID tenantId, String username) {
        return userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username)
                .map(user -> {
                    user.unlock();
                    userRepository.save(user);
                    log.info("Unlocked account for user '{}'", username);
                    return true;
                })
                .orElse(false);
    }
}
