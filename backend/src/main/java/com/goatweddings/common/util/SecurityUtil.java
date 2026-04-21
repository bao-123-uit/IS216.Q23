package com.goatweddings.common.util;

import com.goatweddings.common.constant.AppConstants;
import com.goatweddings.common.exception.UnauthorizedException;
import com.goatweddings.common.security.TenantContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collection;
import java.util.Optional;

/**
 * Utility class for security-related operations.
 * Provides methods for accessing authentication context and security checks.
 */
public final class SecurityUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private SecurityUtil() {
        throw new IllegalStateException("Utility class - cannot be instantiated");
    }

    // ==================== Authentication Context ====================

    /**
     * Gets the current Authentication object.
     *
     * @return Optional containing Authentication or empty if not authenticated
     */
    public static Optional<Authentication> getCurrentAuthentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        // "anonymousUser" is the default principal for unauthenticated requests
        if ("anonymousUser".equals(authentication.getPrincipal())) {
            return Optional.empty();
        }
        return Optional.of(authentication);
    }

    /**
     * Gets the current authenticated username.
     *
     * @return Optional containing username or empty if not authenticated
     */
    public static Optional<String> getCurrentUsername() {
        return getCurrentAuthentication()
                .map(auth -> {
                    Object principal = auth.getPrincipal();
                    if (principal instanceof UserDetails) {
                        return ((UserDetails) principal).getUsername();
                    }
                    return principal.toString();
                });
    }

    /**
     * Gets the current authenticated username or throws exception.
     *
     * @return the username
     * @throws UnauthorizedException if not authenticated
     */
    public static String requireCurrentUsername() {
        return getCurrentUsername()
                .orElseThrow(() -> UnauthorizedException.missingToken());
    }

    /**
     * Gets the current UserDetails.
     *
     * @return Optional containing UserDetails or empty
     */
    public static Optional<UserDetails> getCurrentUserDetails() {
        return getCurrentAuthentication()
                .map(Authentication::getPrincipal)
                .filter(principal -> principal instanceof UserDetails)
                .map(principal -> (UserDetails) principal);
    }

    /**
     * Gets the current user's authorities/roles.
     *
     * @return collection of authorities or empty collection
     */
    public static Collection<? extends GrantedAuthority> getCurrentAuthorities() {
        return getCurrentAuthentication()
                .map(Authentication::getAuthorities)
                .orElse(java.util.Collections.emptyList());
    }

    /**
     * Checks if user is currently authenticated.
     *
     * @return true if authenticated
     */
    public static boolean isAuthenticated() {
        return getCurrentAuthentication().isPresent();
    }

    // ==================== Tenant Context ====================

    /**
     * Gets the current tenant ID.
     *
     * @return Optional containing tenant ID or empty
     */
    public static Optional<Long> getCurrentTenantId() {
        return Optional.ofNullable(TenantContext.getCurrentTenant());
    }

    /**
     * Gets the current tenant ID or throws exception.
     *
     * @return the tenant ID
     * @throws UnauthorizedException if tenant context is not set
     */
    public static Long requireCurrentTenantId() {
        return getCurrentTenantId()
                .orElseThrow(() -> UnauthorizedException.tenantAccessDenied());
    }

    /**
     * Checks if tenant ID matches current tenant context.
     *
     * @param tenantId the tenant ID to check
     * @return true if matches
     */
    public static boolean isCurrentTenant(Long tenantId) {
        return getCurrentTenantId()
                .map(currentTenant -> currentTenant.equals(tenantId))
                .orElse(false);
    }

    /**
     * Validates that the given tenant ID matches current tenant.
     *
     * @param tenantId the tenant ID to validate
     * @throws UnauthorizedException if tenant doesn't match
     */
    public static void validateTenantAccess(Long tenantId) {
        if (!isCurrentTenant(tenantId)) {
            throw UnauthorizedException.tenantAccessDenied();
        }
    }

    // ==================== Role Checking ====================

    /**
     * Checks if current user has a specific role.
     *
     * @param role the role to check (without ROLE_ prefix)
     * @return true if user has the role
     */
    public static boolean hasRole(String role) {
        String roleWithPrefix = role.startsWith(AppConstants.ROLE_PREFIX)
                ? role
                : AppConstants.ROLE_PREFIX + role;

        return getCurrentAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(auth -> auth.equals(roleWithPrefix));
    }

    /**
     * Checks if current user has any of the specified roles.
     *
     * @param roles the roles to check
     * @return true if user has any of the roles
     */
    public static boolean hasAnyRole(String... roles) {
        for (String role : roles) {
            if (hasRole(role)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if current user has all of the specified roles.
     *
     * @param roles the roles to check
     * @return true if user has all roles
     */
    public static boolean hasAllRoles(String... roles) {
        for (String role : roles) {
            if (!hasRole(role)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if current user is an admin.
     *
     * @return true if user has ADMIN role
     */
    public static boolean isAdmin() {
        return hasRole(AppConstants.ROLE_ADMIN);
    }

    /**
     * Checks if current user is a manager.
     *
     * @return true if user has MANAGER role
     */
    public static boolean isManager() {
        return hasRole(AppConstants.ROLE_MANAGER);
    }

    /**
     * Checks if current user is staff.
     *
     * @return true if user has STAFF role
     */
    public static boolean isStaff() {
        return hasRole(AppConstants.ROLE_STAFF);
    }

    /**
     * Checks if current user is admin or manager.
     *
     * @return true if user has ADMIN or MANAGER role
     */
    public static boolean isAdminOrManager() {
        return hasAnyRole(AppConstants.ROLE_ADMIN, AppConstants.ROLE_MANAGER);
    }

    /**
     * Requires a specific role, throws exception if not present.
     *
     * @param role the required role
     * @throws UnauthorizedException if role not present
     */
    public static void requireRole(String role) {
        if (!hasRole(role)) {
            throw UnauthorizedException.insufficientRole(role);
        }
    }

    /**
     * Requires any of the specified roles.
     *
     * @param roles the required roles (any)
     * @throws UnauthorizedException if none of the roles present
     */
    public static void requireAnyRole(String... roles) {
        if (!hasAnyRole(roles)) {
            throw UnauthorizedException.accessDenied();
        }
    }

    // ==================== Resource Ownership ====================

    /**
     * Checks if current user owns a resource or is admin.
     * Admins can access any resource.
     *
     * @param ownerId the resource owner's user ID
     * @param currentUserId the current user's ID
     * @return true if owner or admin
     */
    public static boolean isOwnerOrAdmin(Long ownerId, Long currentUserId) {
        if (isAdmin()) {
            return true;
        }
        return ownerId != null && ownerId.equals(currentUserId);
    }

    /**
     * Validates resource ownership, throws if not owner or admin.
     *
     * @param ownerId the resource owner's user ID
     * @param currentUserId the current user's ID
     * @param resourceName the resource name for error message
     * @throws UnauthorizedException if not owner and not admin
     */
    public static void validateOwnership(Long ownerId, Long currentUserId, String resourceName) {
        if (!isOwnerOrAdmin(ownerId, currentUserId)) {
            throw UnauthorizedException.notResourceOwner(resourceName);
        }
    }

    // ==================== Token/Secret Generation ====================

    /**
     * Generates a secure random token.
     *
     * @param length the length in bytes (output will be Base64 encoded)
     * @return Base64 encoded random token
     */
    public static String generateSecureToken(int length) {
        byte[] bytes = new byte[length];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Generates a secure random token with default length (32 bytes).
     *
     * @return Base64 encoded random token
     */
    public static String generateSecureToken() {
        return generateSecureToken(32);
    }

    /**
     * Generates a numeric verification code.
     *
     * @param digits number of digits
     * @return numeric code as string
     */
    public static String generateVerificationCode(int digits) {
        int max = (int) Math.pow(10, digits);
        int code = SECURE_RANDOM.nextInt(max);
        return String.format("%0" + digits + "d", code);
    }

    /**
     * Generates a 6-digit verification code.
     *
     * @return 6-digit code
     */
    public static String generateVerificationCode() {
        return generateVerificationCode(6);
    }

    // ==================== Input Sanitization ====================

    /**
     * Sanitizes input to prevent XSS by escaping HTML entities.
     *
     * @param input the input string
     * @return sanitized string
     */
    public static String sanitizeHtml(String input) {
        if (input == null) {
            return null;
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;")
                .replace("/", "&#x2F;");
    }

    /**
     * Removes potentially dangerous characters from input.
     *
     * @param input the input string
     * @return cleaned string
     */
    public static String cleanInput(String input) {
        if (input == null) {
            return null;
        }
        // Remove null bytes and control characters
        return input.replaceAll("[\\x00-\\x1F\\x7F]", "").trim();
    }

    /**
     * Masks sensitive data for logging (shows first and last chars).
     *
     * @param sensitive the sensitive data
     * @param visibleChars number of visible chars at start and end
     * @return masked string
     */
    public static String maskSensitive(String sensitive, int visibleChars) {
        if (sensitive == null || sensitive.length() <= visibleChars * 2) {
            return "****";
        }
        String start = sensitive.substring(0, visibleChars);
        String end = sensitive.substring(sensitive.length() - visibleChars);
        int maskLength = sensitive.length() - (visibleChars * 2);
        return start + "*".repeat(Math.min(maskLength, 8)) + end;
    }

    /**
     * Masks email address for display.
     *
     * @param email the email address
     * @return masked email (e.g., "j***n@example.com")
     */
    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "****";
        }
        String[] parts = email.split("@");
        String local = parts[0];
        String domain = parts[1];

        String maskedLocal;
        if (local.length() <= 2) {
            maskedLocal = local.charAt(0) + "***";
        } else {
            maskedLocal = local.charAt(0) + "***" + local.charAt(local.length() - 1);
        }
        return maskedLocal + "@" + domain;
    }

    /**
     * Masks phone number for display.
     *
     * @param phone the phone number
     * @return masked phone (e.g., "090****567")
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 3);
    }
}
