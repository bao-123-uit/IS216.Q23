package com.goatweddings.modules.system.user.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.system.user.dto.UserRequest;
import com.goatweddings.modules.system.user.dto.UserResponse;
import com.goatweddings.modules.system.user.entity.UserRole;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service interface for User management operations.
 *
 * <p>Provides CRUD operations for user management:</p>
 * <ul>
 *   <li>Create new user within a tenant</li>
 *   <li>Read user by ID, username, or email</li>
 *   <li>Update user information and password</li>
 *   <li>Delete user (soft delete)</li>
 *   <li>List and search users</li>
 * </ul>
 *
 * <p>Important: All operations are tenant-scoped for multi-tenant isolation.</p>
 *
 * <p>Business rules:</p>
 * <ul>
 *   <li>Username must be unique within tenant</li>
 *   <li>Email must be unique within tenant</li>
 *   <li>Password is hashed with BCrypt (strength 12)</li>
 *   <li>Deletion is soft delete (sets deleted_at)</li>
 *   <li>Inactive users cannot login</li>
 * </ul>
 *
 * @see UserRequest
 * @see UserResponse
 * @see com.goatweddings.modules.system.user.entity.User
 */
public interface UserService {

    // ==================== Create Operations ====================

    /**
     * Creates a new user within a tenant.
     *
     * <p>Creation flow:</p>
     * <ol>
     *   <li>Validate request data</li>
     *   <li>Check username uniqueness within tenant</li>
     *   <li>Check email uniqueness within tenant</li>
     *   <li>Hash password with BCrypt</li>
     *   <li>Save user entity</li>
     * </ol>
     *
     * @param tenantId the tenant ID
     * @param request  the user creation request
     * @return UserResponse with created user data (no password)
     * @throws com.goatweddings.common.exception.BadRequestException if username or email already exists
     * @throws com.goatweddings.common.exception.BadRequestException if validation fails
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    UserResponse create(UUID tenantId, UserRequest request);

    // ==================== Read Operations ====================

    /**
     * Finds a user by ID within a tenant.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return UserResponse with user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse findById(UUID tenantId, UUID id);

    /**
     * Finds a user by username within a tenant.
     *
     * @param tenantId the tenant ID
     * @param username the username
     * @return UserResponse with user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse findByUsername(UUID tenantId, String username);

    /**
     * Finds a user by email within a tenant.
     *
     * @param tenantId the tenant ID
     * @param email    the email address
     * @return UserResponse with user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse findByEmail(UUID tenantId, String email);

    /**
     * Gets all users within a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of UserResponse DTOs
     */
    List<UserResponse> findAll(UUID tenantId);

    /**
     * Gets all users within a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return PagedResponse with user data
     */
    PagedResponse<UserResponse> findAll(UUID tenantId, Pageable pageable);

    /**
     * Gets all active users within a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of active UserResponse DTOs
     */
    List<UserResponse> findAllActive(UUID tenantId);

    /**
     * Gets all active users within a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return PagedResponse with active user data
     */
    PagedResponse<UserResponse> findAllActive(UUID tenantId, Pageable pageable);

    /**
     * Gets all users with a specific role within a tenant.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @return list of UserResponse DTOs with the specified role
     */
    List<UserResponse> findByRole(UUID tenantId, UserRole role);

    /**
     * Gets all users with a specific role within a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @param pageable pagination parameters
     * @return PagedResponse with user data
     */
    PagedResponse<UserResponse> findByRole(UUID tenantId, UserRole role, Pageable pageable);

    /**
     * Searches users by keyword (username, email, or full name).
     *
     * @param tenantId the tenant ID
     * @param keyword  search keyword
     * @param pageable pagination parameters
     * @return PagedResponse with matching users
     */
    PagedResponse<UserResponse> search(UUID tenantId, String keyword, Pageable pageable);

    // ==================== Update Operations ====================

    /**
     * Updates an existing user.
     *
     * <p>Update rules:</p>
     * <ul>
     *   <li>Username can be changed if unique within tenant</li>
     *   <li>Email can be changed if unique within tenant</li>
     *   <li>Password is optional - only updated if provided</li>
     *   <li>Role can be changed (ADMIN only)</li>
     * </ul>
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @param request  the update request
     * @return UserResponse with updated user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     * @throws com.goatweddings.common.exception.BadRequestException if validation fails
     */
    UserResponse update(UUID tenantId, UUID id, UserRequest request);

    /**
     * Updates user's password (admin operation).
     *
     * @param tenantId    the tenant ID
     * @param id          the user UUID
     * @param newPassword the new password (plain text, will be hashed)
     * @return UserResponse with updated user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     * @throws com.goatweddings.common.exception.BadRequestException if password doesn't meet requirements
     */
    UserResponse updatePassword(UUID tenantId, UUID id, String newPassword);

    /**
     * Updates user's role.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @param role     the new role
     * @return UserResponse with updated user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse updateRole(UUID tenantId, UUID id, UserRole role);

    /**
     * Activates a user.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return UserResponse with updated status
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse activate(UUID tenantId, UUID id);

    /**
     * Deactivates a user.
     *
     * <p>Deactivated users cannot login but data is preserved.</p>
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return UserResponse with updated status
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse deactivate(UUID tenantId, UUID id);

    /**
     * Unlocks a locked user account.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return UserResponse with updated status
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    UserResponse unlock(UUID tenantId, UUID id);

    // ==================== Delete Operations ====================

    /**
     * Soft deletes a user.
     *
     * <p>Soft delete:</p>
     * <ul>
     *   <li>Sets deleted_at timestamp</li>
     *   <li>Deactivates the user</li>
     *   <li>Invalidates refresh token</li>
     *   <li>Data is preserved for audit</li>
     * </ul>
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     */
    void delete(UUID tenantId, UUID id);

    /**
     * Restores a soft-deleted user.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return UserResponse with restored user data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if user not found
     * @throws com.goatweddings.common.exception.BadRequestException if user is not deleted
     */
    UserResponse restore(UUID tenantId, UUID id);

    // ==================== Validation Operations ====================

    /**
     * Batch-checks which emails and usernames from the given lists already exist in the tenant.
     * Used for pre-validation before bulk import to surface conflicts before any row is created.
     *
     * @param tenantId  the tenant ID
     * @param emails    list of emails to check
     * @param usernames list of usernames to check
     * @return map with keys "duplicateEmails" and "duplicateUsernames" (lowercase values)
     */
    Map<String, List<String>> checkDuplicates(UUID tenantId, List<String> emails, List<String> usernames);

    /**
     * Checks if a username exists within a tenant.
     *
     * @param tenantId the tenant ID
     * @param username the username to check
     * @return true if username exists
     */
    boolean existsByUsername(UUID tenantId, String username);

    /**
     * Checks if an email exists within a tenant.
     *
     * @param tenantId the tenant ID
     * @param email    the email to check
     * @return true if email exists
     */
    boolean existsByEmail(UUID tenantId, String email);

    /**
     * Checks if a user exists by ID within a tenant.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return true if user exists
     */
    boolean existsById(UUID tenantId, UUID id);

    /**
     * Checks if a user is active.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return true if user exists and is active
     */
    boolean isActive(UUID tenantId, UUID id);

    /**
     * Checks if a user account is locked.
     *
     * @param tenantId the tenant ID
     * @param id       the user UUID
     * @return true if user account is locked
     */
    boolean isLocked(UUID tenantId, UUID id);

    // ==================== Statistics Operations ====================

    /**
     * Counts total users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return total user count
     */
    long countAll(UUID tenantId);

    /**
     * Counts active users in a tenant.
     *
     * @param tenantId the tenant ID
     * @return active user count
     */
    long countActive(UUID tenantId);

    /**
     * Counts users by role in a tenant.
     *
     * @param tenantId the tenant ID
     * @param role     the user role
     * @return user count for the role
     */
    long countByRole(UUID tenantId, UserRole role);
}
