package com.goatweddings.modules.system.user.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import com.goatweddings.modules.system.user.dto.UserRequest;
import com.goatweddings.modules.system.user.dto.UserResponse;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import com.goatweddings.modules.system.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of {@link UserService}.
 *
 * <p>Provides CRUD operations for user management with:</p>
 * <ul>
 *   <li>Multi-tenant isolation via TenantContext</li>
 *   <li>BCrypt password hashing (strength 12)</li>
 *   <li>Username/email uniqueness validation within tenant</li>
 *   <li>Soft delete support</li>
 *   <li>Account locking/unlocking</li>
 * </ul>
 *
 * <p>ACCESS CONTROL:</p>
 * <ul>
 *   <li>Create/Update/Delete users: ADMIN only</li>
 *   <li>Read users: ADMIN, MANAGER</li>
 *   <li>Unlock accounts: ADMIN only</li>
 * </ul>
 *
 * @see UserService
 * @see UserRepository
 * @see TenantContext
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;

    /**
     * BCrypt password encoder with strength 12.
     * Higher strength = more secure but slower.
     */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    // ==================== Create Operations ====================

    /**
     * Creates a new user within the tenant.
     * ACCESS: ADMIN only.
     * MULTI-TENANT: Uses provided tenantId for isolation.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse create(UUID tenantId, UserRequest request) {
        log.debug("Creating user with username: {} in tenant: {}", request.getUsername(), tenantId);

        // Validate tenant context
        validateTenantAccess(tenantId);

        // Validate request
        validateCreateRequest(request);

        // Normalize fields
        request.normalize().trimFields();

        // Verify tenant exists
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Check username uniqueness within tenant
        if (userRepository.existsByTenantIdAndUsername(tenantId, request.getUsername())) {
            throw BadRequestException.duplicate("User", "username", request.getUsername());
        }

        // Check email uniqueness within tenant
        if (userRepository.existsByTenantIdAndEmail(tenantId, request.getEmail())) {
            throw BadRequestException.duplicate("User", "email", request.getEmail());
        }

        // Hash password with BCrypt
        String passwordHash = passwordEncoder.encode(request.getPassword());

        // Build entity
        User user = User.builder()
                .tenant(tenant)
                .username(request.getUsername().toLowerCase())
                .email(request.getEmail().toLowerCase())
                .fullName(request.getFullName())
                .passwordHash(passwordHash)
                .role(request.getRole() != null ? request.getRole() : UserRole.STAFF)
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .staffType(request.getStaffType())
                .yearsOfExperience(request.getYearsOfExperience())
                .notes(request.getNotes())
                .offSchedules(request.getOffSchedules())
                .build();

        // Save and return
        User savedUser = userRepository.save(user);
        log.info("Created user with ID: {} and username: {} in tenant: {}",
                savedUser.getId(), savedUser.getUsername(), tenantId);

        return UserResponse.from(savedUser);
    }

    // ==================== Read Operations ====================

    /**
     * Finds a user by ID within the tenant.
     * ACCESS: ADMIN, MANAGER.
     * MULTI-TENANT: Filters by tenantId.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public UserResponse findById(UUID tenantId, UUID id) {
        log.debug("Finding user by ID: {} in tenant: {}", id, tenantId);

        // Validate tenant context
        validateTenantAccess(tenantId);

        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        return UserResponse.from(user);
    }

    /**
     * Finds a user by username within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public UserResponse findByUsername(UUID tenantId, String username) {
        log.debug("Finding user by username: {} in tenant: {}", username, tenantId);

        validateTenantAccess(tenantId);

        if (username == null || username.isBlank()) {
            throw new BadRequestException("Username cannot be empty");
        }

        User user = userRepository.findByTenantIdAndUsernameIgnoreCase(tenantId, username.trim())
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));

        return UserResponse.from(user);
    }

    /**
     * Finds a user by email within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public UserResponse findByEmail(UUID tenantId, String email) {
        log.debug("Finding user by email: {} in tenant: {}", email, tenantId);

        validateTenantAccess(tenantId);

        if (email == null || email.isBlank()) {
            throw new BadRequestException("Email cannot be empty");
        }

        User user = userRepository.findByTenantIdAndEmail(tenantId, email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        return UserResponse.from(user);
    }

    /**
     * Finds all users within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<UserResponse> findAll(UUID tenantId) {
        log.debug("Finding all users in tenant: {}", tenantId);

        validateTenantAccess(tenantId);

        List<User> users = userRepository.findByTenantId(tenantId);
        return UserResponse.from(users);
    }

    /**
     * Finds all users within the tenant with pagination.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PagedResponse<UserResponse> findAll(UUID tenantId, Pageable pageable) {
        log.debug("Finding all users in tenant: {} with pagination: {}", tenantId, pageable);

        validateTenantAccess(tenantId);

        Page<User> page = userRepository.findByTenantId(tenantId, pageable);
        return PagedResponse.of(page, UserResponse::from);
    }

    /**
     * Finds all active users within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<UserResponse> findAllActive(UUID tenantId) {
        log.debug("Finding all active users in tenant: {}", tenantId);

        validateTenantAccess(tenantId);

        List<User> users = userRepository.findActiveByTenantId(tenantId);
        return UserResponse.from(users);
    }

    /**
     * Finds all active users within the tenant with pagination.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PagedResponse<UserResponse> findAllActive(UUID tenantId, Pageable pageable) {
        log.debug("Finding all active users in tenant: {} with pagination: {}", tenantId, pageable);

        validateTenantAccess(tenantId);

        Page<User> page = userRepository.findActiveByTenantId(tenantId, pageable);
        return PagedResponse.of(page, UserResponse::from);
    }

    /**
     * Finds users by role within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<UserResponse> findByRole(UUID tenantId, UserRole role) {
        log.debug("Finding users by role: {} in tenant: {}", role, tenantId);

        validateTenantAccess(tenantId);

        List<User> users = userRepository.findByTenantIdAndRole(tenantId, role);
        return UserResponse.from(users);
    }

    /**
     * Finds users by role within the tenant with pagination.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PagedResponse<UserResponse> findByRole(UUID tenantId, UserRole role, Pageable pageable) {
        log.debug("Finding users by role: {} in tenant: {} with pagination: {}", role, tenantId, pageable);

        validateTenantAccess(tenantId);

        Page<User> page = userRepository.findByTenantIdAndRole(tenantId, role, pageable);
        return PagedResponse.of(page, UserResponse::from);
    }

    /**
     * Searches users by keyword within the tenant.
     * ACCESS: ADMIN, MANAGER.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PagedResponse<UserResponse> search(UUID tenantId, String keyword, Pageable pageable) {
        log.debug("Searching users with keyword: {} in tenant: {}", keyword, tenantId);

        validateTenantAccess(tenantId);

        if (keyword == null || keyword.isBlank()) {
            return findAll(tenantId, pageable);
        }

        Page<User> page = userRepository.searchByKeyword(tenantId, keyword.trim(), pageable);
        return PagedResponse.of(page, UserResponse::from);
    }

    // ==================== Update Operations ====================

    /**
     * Updates an existing user.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse update(UUID tenantId, UUID id, UserRequest request) {
        log.debug("Updating user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        // Find existing user
        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        // Validate request
        validateUpdateRequest(request);

        // Normalize fields
        request.trimFields();

        // Check username uniqueness if changed
        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            String newUsername = request.getUsername().toLowerCase().trim();
            if (!newUsername.equals(user.getUsername())) {
                if (!userRepository.isUsernameAvailable(tenantId, newUsername, id)) {
                    throw BadRequestException.duplicate("User", "username", newUsername);
                }
                user.setUsername(newUsername);
            }
        }

        // Check email uniqueness if changed
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String newEmail = request.getEmail().toLowerCase().trim();
            if (!newEmail.equals(user.getEmail())) {
                if (!userRepository.isEmailAvailable(tenantId, newEmail, id)) {
                    throw BadRequestException.duplicate("User", "email", newEmail);
                }
                user.setEmail(newEmail);
            }
        }

        // Update fullName
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName().trim());
        }

        // Update password if provided
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            validatePassword(request.getPassword());
            String passwordHash = passwordEncoder.encode(request.getPassword());
            user.updatePassword(passwordHash);
            log.info("Password updated for user: {}", id);
        }

        // Update role
        if (request.getRole() != null) {
            user.setRole(request.getRole());
        }

        // Update isActive
        if (request.getIsActive() != null) {
            user.setIsActive(request.getIsActive());
        }

        // Update staff-specific fields
        if (request.getStaffType() != null) {
            user.setStaffType(request.getStaffType());
        }
        if (request.getYearsOfExperience() != null) {
            user.setYearsOfExperience(request.getYearsOfExperience());
        }
        if (request.getNotes() != null) {
            user.setNotes(request.getNotes());
        }
        if (request.getOffSchedules() != null) {
            user.setOffSchedules(request.getOffSchedules());
        }

        // Save and return
        User updatedUser = userRepository.save(user);
        log.info("Updated user with ID: {}", updatedUser.getId());

        return UserResponse.from(updatedUser);
    }

    /**
     * Updates a user's password.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updatePassword(UUID tenantId, UUID id, String newPassword) {
        log.debug("Updating password for user ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        // Find existing user
        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        // Validate password
        validatePassword(newPassword);

        // Hash and update password
        String passwordHash = passwordEncoder.encode(newPassword);
        user.updatePassword(passwordHash);

        // Invalidate all sessions (logout user)
        user.invalidateAllSessions();

        // Save and return
        User updatedUser = userRepository.save(user);
        log.info("Password updated for user: {} by admin", id);

        return UserResponse.from(updatedUser);
    }

    /**
     * Updates a user's role.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateRole(UUID tenantId, UUID id, UserRole role) {
        log.debug("Updating role for user ID: {} to {} in tenant: {}", id, role, tenantId);

        validateTenantAccess(tenantId);

        // Find existing user
        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (role == null) {
            throw new BadRequestException("Role cannot be null");
        }

        user.setRole(role);

        // Save and return
        User updatedUser = userRepository.save(user);
        log.info("Role updated for user: {} to {}", id, role);

        return UserResponse.from(updatedUser);
    }

    /**
     * Activates a user account.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse activate(UUID tenantId, UUID id) {
        log.debug("Activating user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (Boolean.TRUE.equals(user.getIsActive())) {
            log.debug("User {} is already active", id);
            return UserResponse.from(user);
        }

        user.activate();
        User updatedUser = userRepository.save(user);
        log.info("Activated user with ID: {}", id);

        return UserResponse.from(updatedUser);
    }

    /**
     * Deactivates a user account.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse deactivate(UUID tenantId, UUID id) {
        log.debug("Deactivating user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (Boolean.FALSE.equals(user.getIsActive())) {
            log.debug("User {} is already inactive", id);
            return UserResponse.from(user);
        }

        user.deactivate();
        // Invalidate sessions on deactivation
        user.invalidateAllSessions();

        User updatedUser = userRepository.save(user);
        log.info("Deactivated user with ID: {}", id);

        return UserResponse.from(updatedUser);
    }

    /**
     * Unlocks a locked user account.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse unlock(UUID tenantId, UUID id) {
        log.debug("Unlocking user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (!user.isLocked()) {
            log.debug("User {} is not locked", id);
            return UserResponse.from(user);
        }

        user.unlock();
        User updatedUser = userRepository.save(user);
        log.info("Unlocked user with ID: {}", id);

        return UserResponse.from(updatedUser);
    }

    // ==================== Delete Operations ====================

    /**
     * Soft deletes a user.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(UUID tenantId, UUID id) {
        log.debug("Soft deleting user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        User user = userRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (user.isDeleted()) {
            log.debug("User {} is already deleted", id);
            return;
        }

        // Soft delete (sets deletedAt, deactivates, clears refresh token)
        user.softDelete();
        user.invalidateAllSessions();

        userRepository.save(user);
        log.info("Soft deleted user with ID: {} in tenant: {}", id, tenantId);
    }

    /**
     * Restores a soft-deleted user.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse restore(UUID tenantId, UUID id) {
        log.debug("Restoring user with ID: {} in tenant: {}", id, tenantId);

        validateTenantAccess(tenantId);

        // Use native query to find deleted user (bypasses @SQLRestriction)
        List<User> deletedUsers = userRepository.findDeletedByTenantId(tenantId);
        User user = deletedUsers.stream()
                .filter(u -> u.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (!user.isDeleted()) {
            throw new BadRequestException("User is not deleted and cannot be restored");
        }

        // Restore using native query
        int updated = userRepository.restore(id);
        if (updated == 0) {
            throw new BadRequestException("Failed to restore user");
        }

        log.info("Restored user with ID: {} in tenant: {}", id, tenantId);

        // Fetch and return restored user
        return findById(tenantId, id);
    }

    // ==================== Validation Operations ====================

    /**
     * Checks if a username exists within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public boolean existsByUsername(UUID tenantId, String username) {
        validateTenantAccess(tenantId);

        if (username == null || username.isBlank()) {
            return false;
        }
        return userRepository.existsByTenantIdAndUsername(tenantId, username.toLowerCase().trim());
    }

    /**
     * Checks if an email exists within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public boolean existsByEmail(UUID tenantId, String email) {
        validateTenantAccess(tenantId);

        if (email == null || email.isBlank()) {
            return false;
        }
        return userRepository.existsByTenantIdAndEmail(tenantId, email.toLowerCase().trim());
    }

    /**
     * Checks if a user exists by ID within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public boolean existsById(UUID tenantId, UUID id) {
        validateTenantAccess(tenantId);

        if (id == null) {
            return false;
        }
        return userRepository.findByIdAndTenantId(id, tenantId).isPresent();
    }

    /**
     * Checks if a user is active within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public boolean isActive(UUID tenantId, UUID id) {
        validateTenantAccess(tenantId);

        if (id == null) {
            return false;
        }

        return userRepository.findByIdAndTenantId(id, tenantId)
                .map(User::getIsActive)
                .orElse(false);
    }

    /**
     * Checks if a user is locked within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public boolean isLocked(UUID tenantId, UUID id) {
        validateTenantAccess(tenantId);

        if (id == null) {
            return false;
        }

        return userRepository.findByIdAndTenantId(id, tenantId)
                .map(User::isLocked)
                .orElse(false);
    }

    // ==================== Statistics Operations ====================

    /**
     * Counts all users within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public long countAll(UUID tenantId) {
        validateTenantAccess(tenantId);
        return userRepository.countByTenantId(tenantId);
    }

    /**
     * Counts active users within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public long countActive(UUID tenantId) {
        validateTenantAccess(tenantId);
        return userRepository.countActiveByTenantId(tenantId);
    }

    /**
     * Counts users by role within the tenant.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public long countByRole(UUID tenantId, UserRole role) {
        validateTenantAccess(tenantId);
        return userRepository.countByTenantIdAndRole(tenantId, role);
    }

    /**
     * Batch-checks which emails and usernames already exist in the tenant.
     * Runs two IN-queries instead of N individual existence checks.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, List<String>> checkDuplicates(UUID tenantId, List<String> emails, List<String> usernames) {
        validateTenantAccess(tenantId);

        List<String> existingEmails = emails.isEmpty() ? List.of()
                : userRepository.findExistingEmailsInTenant(
                        tenantId,
                        emails.stream().map(String::toLowerCase).collect(Collectors.toList()));

        List<String> existingUsernames = usernames.isEmpty() ? List.of()
                : userRepository.findExistingUsernamesInTenant(
                        tenantId,
                        usernames.stream().map(String::toLowerCase).collect(Collectors.toList()));

        return Map.of("duplicateEmails", existingEmails, "duplicateUsernames", existingUsernames);
    }

    // ==================== Private Validation Methods ====================

    /**
     * Validates tenant access - ensures the requested tenant matches the current context.
     *
     * @param tenantId the tenant ID to validate
     * @throws BadRequestException if tenant context mismatch
     */
    private void validateTenantAccess(UUID tenantId) {
        UUID currentTenantId = TenantContext.getCurrentTenantUUID();
        if (currentTenantId != null && !currentTenantId.equals(tenantId)) {
            log.warn("Tenant access denied: requested {} but context is {}",
                    tenantId, currentTenantId);
            throw new BadRequestException("Access denied to the requested tenant");
        }
    }

    /**
     * Validates a create request.
     *
     * @param request the create request
     * @throws BadRequestException if validation fails
     */
    private void validateCreateRequest(UserRequest request) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw BadRequestException.missingField("username");
        }

        if (request.getEmail() == null || request.getEmail().isBlank()) {
            throw BadRequestException.missingField("email");
        }

        if (request.getPassword() == null || request.getPassword().isBlank()) {
            throw BadRequestException.missingField("password");
        }

        // Validate username format
        String username = request.getUsername().trim();
        if (!username.matches("^[a-zA-Z0-9_]{3,50}$")) {
            throw BadRequestException.invalidField("username",
                    "must be 3-50 characters, containing only letters, numbers, and underscores");
        }

        // Validate password
        validatePassword(request.getPassword());
    }

    /**
     * Validates an update request.
     *
     * @param request the update request
     * @throws BadRequestException if validation fails
     */
    private void validateUpdateRequest(UserRequest request) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        // Validate username format if provided
        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            String username = request.getUsername().trim();
            if (!username.matches("^[a-zA-Z0-9_]{3,50}$")) {
                throw BadRequestException.invalidField("username",
                        "must be 3-50 characters, containing only letters, numbers, and underscores");
            }
        }

        // Validate password if provided
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            validatePassword(request.getPassword());
        }
    }

    /**
     * Validates password against security requirements.
     *
     * <p>Password must contain:</p>
     * <ul>
     *   <li>At least 8 characters</li>
     *   <li>At least one uppercase letter</li>
     *   <li>At least one lowercase letter</li>
     *   <li>At least one digit</li>
     *   <li>At least one special character (@$!%*?&)</li>
     * </ul>
     *
     * @param password the password to validate
     * @throws BadRequestException if password doesn't meet requirements
     */
    private void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw BadRequestException.invalidField("password",
                    "must be at least 8 characters");
        }

        if (password.length() > 100) {
            throw BadRequestException.invalidField("password",
                    "must not exceed 100 characters");
        }

        // Check for required character types
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;
        String specialChars = "@$!%*?&";

        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c)) hasDigit = true;
            else if (specialChars.indexOf(c) >= 0) hasSpecial = true;
        }

        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw BadRequestException.invalidField("password",
                    "must contain at least one uppercase letter, one lowercase letter, one digit, and one special character (@$!%*?&)");
        }
    }
}
