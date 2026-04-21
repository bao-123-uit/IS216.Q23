package com.goatweddings.modules.system.user.repository;

import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for {@link User} entity.
 * Provides CRUD operations and custom queries for user management.
 *
 * <p>Important: Most queries are tenant-scoped for multi-tenant isolation.
 * Always use tenant-filtered methods in application code.</p>
 *
 * <p>The @SQLRestriction annotation on User entity automatically
 * filters out soft-deleted records (deleted_at IS NULL).</p>
 *
 * <p>Utilizes database indexes:</p>
 * <ul>
 *   <li>idx_users_tenant_active - (tenant_id, is_active)</li>
 *   <li>idx_users_username - (tenant_id, username)</li>
 * </ul>
 *
 * @see User
 * @see UserRole
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    // ==================== Authentication Queries ====================

    /**
     * Finds a user by username within a specific tenant.
     * Primary method for authentication.
     * Uses index: idx_users_username
     *
     * @param tenantId the tenant ID
     * @param username the username (case-sensitive as stored)
     * @return Optional containing the user if found
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.username = :username")
    Optional<User> findByTenantIdAndUsername(
            @Param("tenantId") UUID tenantId,
            @Param("username") String username);

    /**
     * Finds a user by username (case-insensitive) within a tenant.
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return Optional containing the user if found
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND LOWER(u.username) = LOWER(:username)")
    Optional<User> findByTenantIdAndUsernameIgnoreCase(
            @Param("tenantId") UUID tenantId,
            @Param("username") String username);

    /**
     * Finds a user by email within a specific tenant.
     * Alternative authentication method.
     *
     * @param tenantId the tenant ID
     * @param email    the email address
     * @return Optional containing the user if found
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND LOWER(u.email) = LOWER(:email)")
    Optional<User> findByTenantIdAndEmail(
            @Param("tenantId") UUID tenantId,
            @Param("email") String email);

    /**
     * Finds a user by username or email within a tenant.
     * Useful for flexible login (accept either).
     *
     * @param tenantId        the tenant ID
     * @param usernameOrEmail the username or email
     * @return Optional containing the user if found
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND " +
            "(LOWER(u.username) = LOWER(:usernameOrEmail) OR LOWER(u.email) = LOWER(:usernameOrEmail))")
    Optional<User> findByTenantIdAndUsernameOrEmail(
            @Param("tenantId") UUID tenantId,
            @Param("usernameOrEmail") String usernameOrEmail);

    // ==================== Tenant-Scoped Queries ====================

    /**
     * Finds all users for a specific tenant.
     *
     * @param tenantId the tenant ID
     * @return list of users in the tenant
     */
    List<User> findByTenantId(UUID tenantId);

    /**
     * Finds all users for a specific tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return page of users in the tenant
     */
    Page<User> findByTenantId(UUID tenantId, Pageable pageable);

    /**
     * Finds a user by ID within a specific tenant.
     * Ensures user belongs to the correct tenant.
     *
     * @param id       the user ID
     * @param tenantId the tenant ID
     * @return Optional containing the user if found in that tenant
     */
    @Query("SELECT u FROM User u WHERE u.id = :id AND u.tenantId = :tenantId")
    Optional<User> findByIdAndTenantId(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    // ==================== Find by Status ====================

    /**
     * Finds all active users for a tenant.
     * Uses index: idx_users_tenant_active
     *
     * @param tenantId the tenant ID
     * @return list of active users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isActive = true")
    List<User> findActiveByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds all active users for a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return page of active users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isActive = true")
    Page<User> findActiveByTenantId(@Param("tenantId") UUID tenantId, Pageable pageable);

    /**
     * Finds all inactive users for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of inactive users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isActive = false")
    List<User> findInactiveByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Find by Role ====================

    /**
     * Finds all users with a specific role in a tenant.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @return list of users with the role
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.role = :role")
    List<User> findByTenantIdAndRole(
            @Param("tenantId") UUID tenantId,
            @Param("role") UserRole role);

    /**
     * Finds all users with a specific role in a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @param pageable pagination parameters
     * @return page of users with the role
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.role = :role")
    Page<User> findByTenantIdAndRole(
            @Param("tenantId") UUID tenantId,
            @Param("role") UserRole role,
            Pageable pageable);

    /**
     * Finds all active users with a specific role in a tenant.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @return list of active users with the role
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.role = :role AND u.isActive = true")
    List<User> findActiveByTenantIdAndRole(
            @Param("tenantId") UUID tenantId,
            @Param("role") UserRole role);

    /**
     * Finds all admin users for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of admin users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.role = 'ADMIN'")
    List<User> findAdminsByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds all managers for a tenant (ADMIN or MANAGER role).
     *
     * @param tenantId the tenant ID
     * @return list of managers
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.role IN ('ADMIN', 'MANAGER')")
    List<User> findManagersOrHigherByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Search Queries ====================

    /**
     * Searches users by full name within a tenant.
     *
     * @param tenantId the tenant ID
     * @param name     the search term
     * @return list of matching users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND " +
            "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<User> searchByFullName(
            @Param("tenantId") UUID tenantId,
            @Param("name") String name);

    /**
     * Searches users by username, email, or full name within a tenant.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @param pageable   pagination parameters
     * @return page of matching users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND (" +
            "LOWER(u.username) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(u.email) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :searchTerm, '%')))")
    Page<User> searchByKeyword(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm,
            Pageable pageable);

    /**
     * Searches active users by keyword within a tenant.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @param pageable   pagination parameters
     * @return page of matching active users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isActive = true AND (" +
            "LOWER(u.username) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(u.email) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :searchTerm, '%')))")
    Page<User> searchActiveByKeyword(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm,
            Pageable pageable);

    // ==================== Existence Checks ====================

    /**
     * Checks if a username exists within a tenant.
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return true if username exists
     */
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u " +
            "WHERE u.tenantId = :tenantId AND LOWER(u.username) = LOWER(:username)")
    boolean existsByTenantIdAndUsername(
            @Param("tenantId") UUID tenantId,
            @Param("username") String username);

    /**
     * Checks if an email exists within a tenant.
     *
     * @param tenantId the tenant ID
     * @param email    the email
     * @return true if email exists
     */
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u " +
            "WHERE u.tenantId = :tenantId AND LOWER(u.email) = LOWER(:email)")
    boolean existsByTenantIdAndEmail(
            @Param("tenantId") UUID tenantId,
            @Param("email") String email);

    /**
     * Checks if username is available (not used by another user in the tenant).
     *
     * @param tenantId  the tenant ID
     * @param username  the username
     * @param excludeId the user ID to exclude
     * @return true if username is available
     */
    @Query("SELECT CASE WHEN COUNT(u) = 0 THEN true ELSE false END FROM User u " +
            "WHERE u.tenantId = :tenantId AND LOWER(u.username) = LOWER(:username) AND u.id != :excludeId")
    boolean isUsernameAvailable(
            @Param("tenantId") UUID tenantId,
            @Param("username") String username,
            @Param("excludeId") UUID excludeId);

    /**
     * Checks if email is available (not used by another user in the tenant).
     *
     * @param tenantId  the tenant ID
     * @param email     the email
     * @param excludeId the user ID to exclude
     * @return true if email is available
     */
    @Query("SELECT CASE WHEN COUNT(u) = 0 THEN true ELSE false END FROM User u " +
            "WHERE u.tenantId = :tenantId AND LOWER(u.email) = LOWER(:email) AND u.id != :excludeId")
    boolean isEmailAvailable(
            @Param("tenantId") UUID tenantId,
            @Param("email") String email,
            @Param("excludeId") UUID excludeId);

    // ==================== Count Queries ====================

    /**
     * Counts all users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of users
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts active users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active users
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.isActive = true")
    long countActiveByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Counts users by role in a tenant.
     *
     * @param tenantId the tenant ID
     * @param role     the role
     * @return count of users with the role
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.role = :role")
    long countByTenantIdAndRole(@Param("tenantId") UUID tenantId, @Param("role") UserRole role);

    /**
     * Counts admin users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of admin users
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.role = 'ADMIN'")
    long countAdminsByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Brute Force Protection ====================

    /**
     * Increments failed login count for a user.
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.failedLoginCount = u.failedLoginCount + 1 WHERE u.id = :id")
    int incrementFailedLoginCount(@Param("id") UUID id);

    /**
     * Resets failed login count and unlocks the user.
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.failedLoginCount = 0, u.lockedUntil = null WHERE u.id = :id")
    int resetFailedLoginCount(@Param("id") UUID id);

    /**
     * Locks a user account until a specified time.
     *
     * @param id          the user ID
     * @param lockedUntil the lock expiration time
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.lockedUntil = :lockedUntil WHERE u.id = :id")
    int lockUser(@Param("id") UUID id, @Param("lockedUntil") OffsetDateTime lockedUntil);

    /**
     * Unlocks a user account.
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.lockedUntil = null, u.failedLoginCount = 0 WHERE u.id = :id")
    int unlockUser(@Param("id") UUID id);

    /**
     * Finds all locked users in a tenant.
     *
     * @param tenantId the tenant ID
     * @param now      current time for comparison
     * @return list of locked users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.lockedUntil > :now")
    List<User> findLockedUsers(@Param("tenantId") UUID tenantId, @Param("now") OffsetDateTime now);

    // ==================== Login Tracking ====================

    /**
     * Updates the last login timestamp.
     *
     * @param id          the user ID
     * @param lastLoginAt the login timestamp
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.lastLoginAt = :lastLoginAt, u.failedLoginCount = 0, u.lockedUntil = null WHERE u.id = :id")
    int recordSuccessfulLogin(@Param("id") UUID id, @Param("lastLoginAt") OffsetDateTime lastLoginAt);

    /**
     * Finds users who have never logged in.
     *
     * @param tenantId the tenant ID
     * @return list of users with no login history
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.lastLoginAt IS NULL")
    List<User> findNeverLoggedIn(@Param("tenantId") UUID tenantId);

    /**
     * Finds users who haven't logged in since a specific date.
     *
     * @param tenantId  the tenant ID
     * @param sinceDate the cutoff date
     * @return list of inactive users
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND " +
            "(u.lastLoginAt IS NULL OR u.lastLoginAt < :sinceDate)")
    List<User> findInactiveSince(
            @Param("tenantId") UUID tenantId,
            @Param("sinceDate") OffsetDateTime sinceDate);

    // ==================== Password Management ====================

    /**
     * Updates the password hash and records the change time.
     *
     * @param id           the user ID
     * @param passwordHash the new password hash
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.passwordHash = :passwordHash, u.passwordChangedAt = CURRENT_TIMESTAMP WHERE u.id = :id")
    int updatePassword(@Param("id") UUID id, @Param("passwordHash") String passwordHash);

    /**
     * Finds users whose passwords haven't been changed in a while.
     *
     * @param tenantId  the tenant ID
     * @param sinceDate the cutoff date
     * @return list of users with old passwords
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.passwordChangedAt < :sinceDate")
    List<User> findWithOldPasswords(
            @Param("tenantId") UUID tenantId,
            @Param("sinceDate") OffsetDateTime sinceDate);

    // ==================== Token Management ====================

    /**
     * Updates the refresh token hash.
     *
     * @param id               the user ID
     * @param refreshTokenHash the new refresh token hash
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.refreshTokenHash = :refreshTokenHash WHERE u.id = :id")
    int updateRefreshToken(@Param("id") UUID id, @Param("refreshTokenHash") String refreshTokenHash);

    /**
     * Invalidates a user's refresh token (logout).
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.refreshTokenHash = null WHERE u.id = :id")
    int invalidateRefreshToken(@Param("id") UUID id);

    /**
     * Invalidates all refresh tokens for a tenant (logout all users).
     *
     * @param tenantId the tenant ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.refreshTokenHash = null WHERE u.tenantId = :tenantId")
    int invalidateAllRefreshTokensByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds a user by their refresh token hash.
     *
     * @param refreshTokenHash the refresh token hash
     * @return Optional containing the user if found
     */
    Optional<User> findByRefreshTokenHash(String refreshTokenHash);

    // ==================== Soft Delete Operations ====================

    /**
     * Soft deletes a user.
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.deletedAt = CURRENT_TIMESTAMP, u.isActive = false, u.refreshTokenHash = null WHERE u.id = :id")
    int softDeleteById(@Param("id") UUID id);

    /**
     * Soft deletes a user within a specific tenant (security check).
     *
     * @param id       the user ID
     * @param tenantId the tenant ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.deletedAt = CURRENT_TIMESTAMP, u.isActive = false, u.refreshTokenHash = null " +
            "WHERE u.id = :id AND u.tenantId = :tenantId")
    int softDeleteByIdAndTenantId(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    /**
     * Restores a soft-deleted user.
     *
     * @param id the user ID
     * @return number of affected rows
     */
    @Modifying
    @Query(value = "UPDATE sys_users SET deleted_at = NULL, is_active = true WHERE id = :id", nativeQuery = true)
    int restore(@Param("id") UUID id);

    /**
     * Finds all soft-deleted users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of deleted users
     */
    @Query(value = "SELECT * FROM sys_users WHERE tenant_id = :tenantId AND deleted_at IS NOT NULL", nativeQuery = true)
    List<User> findDeletedByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Batch Existence Checks ====================

    /**
     * Returns which emails from the given list already exist in the tenant (lowercase).
     * Used for bulk pre-validation before import.
     *
     * @param tenantId the tenant ID
     * @param emails   list of lowercase email addresses to check
     * @return list of emails (lowercase) that already exist
     */
    @Query("SELECT LOWER(u.email) FROM User u WHERE u.tenantId = :tenantId AND LOWER(u.email) IN :emails")
    List<String> findExistingEmailsInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("emails") List<String> emails);

    /**
     * Returns which usernames from the given list already exist in the tenant (lowercase).
     * Used for bulk pre-validation before import.
     *
     * @param tenantId  the tenant ID
     * @param usernames list of lowercase usernames to check
     * @return list of usernames (lowercase) that already exist
     */
    @Query("SELECT LOWER(u.username) FROM User u WHERE u.tenantId = :tenantId AND LOWER(u.username) IN :usernames")
    List<String> findExistingUsernamesInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("usernames") List<String> usernames);

    // ==================== Bulk Operations ====================

    /**
     * Activates multiple users.
     *
     * @param ids      the list of user IDs
     * @param tenantId the tenant ID (security check)
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.isActive = true WHERE u.id IN :ids AND u.tenantId = :tenantId")
    int activateByIds(@Param("ids") List<UUID> ids, @Param("tenantId") UUID tenantId);

    /**
     * Deactivates multiple users.
     *
     * @param ids      the list of user IDs
     * @param tenantId the tenant ID (security check)
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.isActive = false WHERE u.id IN :ids AND u.tenantId = :tenantId")
    int deactivateByIds(@Param("ids") List<UUID> ids, @Param("tenantId") UUID tenantId);

    /**
     * Updates role for multiple users.
     *
     * @param ids      the list of user IDs
     * @param tenantId the tenant ID (security check)
     * @param role     the new role
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE User u SET u.role = :role WHERE u.id IN :ids AND u.tenantId = :tenantId")
    int updateRoleByIds(
            @Param("ids") List<UUID> ids,
            @Param("tenantId") UUID tenantId,
            @Param("role") UserRole role);
}
