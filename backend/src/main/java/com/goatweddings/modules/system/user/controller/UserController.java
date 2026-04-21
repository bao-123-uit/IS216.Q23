package com.goatweddings.modules.system.user.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.UnauthorizedException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.system.user.dto.UserRequest;
import com.goatweddings.modules.system.user.dto.UserResponse;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import com.goatweddings.modules.system.user.service.UserService;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller for User management.
 *
 * <p>Provides CRUD operations for user management within a tenant:</p>
 * <ul>
 *   <li>GET - List and retrieve users</li>
 *   <li>POST - Create new user</li>
 *   <li>PUT - Update user information</li>
 *   <li>DELETE - Soft delete user</li>
 * </ul>
 *
 * <p>All endpoints require ADMIN role.</p>
 * <p>All operations are scoped to the current tenant.</p>
 *
 * @see UserService
 * @see UserRequest
 * @see UserResponse
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "User Management", description = "APIs for managing users within a tenant - ADMIN only")
public class UserController {

    private final UserService userService;

    // ==================== GET Endpoints ====================

    /**
     * Gets all users in the current tenant with pagination.
     *
     * @param page    page number (0-indexed)
     * @param size    page size
     * @param sortBy  field to sort by
     * @param sortDir sort direction (asc/desc)
     * @return paginated list of users
     */
    @GetMapping
    @Operation(
            summary = "Get all users",
            description = "Retrieves all users in the current tenant with pagination support."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Users retrieved successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<PagedResponse<UserResponse>>> getAllUsers(
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Field to sort by")
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Sort direction (asc/desc)")
            @RequestParam(defaultValue = "desc") String sortDir) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Getting all users in tenant: {} - page: {}, size: {}", tenantId, page, size);

        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        PagedResponse<UserResponse> response = userService.findAll(tenantId, pageable);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách người dùng thành công", response)
        );
    }

    /**
     * Gets all active users in the current tenant.
     *
     * @return list of active users
     */
    @GetMapping("/active")
    @Operation(
            summary = "Get all active users",
            description = "Retrieves only active users. Useful for dropdowns and selections."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Active users retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<UserResponse>>> getActiveUsers() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting all active users in tenant: {}", tenantId);

        List<UserResponse> users = userService.findAllActive(tenantId);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách người dùng đang hoạt động thành công", users)
        );
    }

    /**
     * Gets a user by ID.
     *
     * @param id the user UUID
     * @return the user details
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get user by ID",
            description = "Retrieves a specific user by their UUID."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User retrieved successfully",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Getting user by ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.findById(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin người dùng thành công", user)
        );
    }

    /**
     * Gets a user by username.
     *
     * @param username the username
     * @return the user details
     */
    @GetMapping("/username/{username}")
    @Operation(
            summary = "Get user by username",
            description = "Retrieves a specific user by their username."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User retrieved successfully",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> getUserByUsername(
            @Parameter(description = "Username", required = true)
            @PathVariable String username) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Getting user by username: {} in tenant: {}", username, tenantId);

        UserResponse user = userService.findByUsername(tenantId, username);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin người dùng thành công", user)
        );
    }

    /**
     * Gets users by role.
     *
     * @param role the user role
     * @return list of users with the specified role
     */
    @GetMapping("/role/{role}")
    @Operation(
            summary = "Get users by role",
            description = "Retrieves all users with a specific role."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Users retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUsersByRole(
            @Parameter(description = "User role (ADMIN, MANAGER, STAFF)", required = true)
            @PathVariable UserRole role) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Getting users by role: {} in tenant: {}", role, tenantId);

        List<UserResponse> users = userService.findByRole(tenantId, role);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách người dùng theo vai trò thành công", users)
        );
    }

    /**
     * Searches users by keyword.
     *
     * @param keyword search keyword (matches username, email, or full name)
     * @param page    page number
     * @param size    page size
     * @return paginated search results
     */
    @GetMapping("/search")
    @Operation(
            summary = "Search users",
            description = "Searches users by username, email, or full name."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Search completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<PagedResponse<UserResponse>>> searchUsers(
            @Parameter(description = "Search keyword", required = true)
            @RequestParam String keyword,
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Searching users with keyword: {} in tenant: {}", keyword, tenantId);

        Pageable pageable = PageRequest.of(page, size, Sort.by("fullName").ascending());
        PagedResponse<UserResponse> response = userService.search(tenantId, keyword, pageable);

        return ResponseEntity.ok(
                ApiResponse.success("Tìm kiếm người dùng thành công", response)
        );
    }

    /**
     * Checks if a username exists.
     *
     * @param username the username to check
     * @return true if username exists
     */
    @GetMapping("/exists/username/{username}")
    @Operation(
            summary = "Check if username exists",
            description = "Checks if a username is already taken in the current tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Check completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> checkUsernameExists(
            @Parameter(description = "Username to check", required = true)
            @PathVariable String username) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Checking if username exists: {} in tenant: {}", username, tenantId);

        boolean exists = userService.existsByUsername(tenantId, username);

        String message = exists
                ? "Tên đăng nhập đã tồn tại"
                : "Tên đăng nhập khả dụng";

        return ResponseEntity.ok(ApiResponse.success(message, exists));
    }

    /**
     * Checks if an email exists.
     *
     * @param email the email to check
     * @return true if email exists
     */
    @GetMapping("/exists/email/{email}")
    @Operation(
            summary = "Check if email exists",
            description = "Checks if an email is already taken in the current tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Check completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> checkEmailExists(
            @Parameter(description = "Email to check", required = true)
            @PathVariable String email) {

        UUID tenantId = getCurrentTenantId();
        log.debug("Checking if email exists: {} in tenant: {}", email, tenantId);

        boolean exists = userService.existsByEmail(tenantId, email);

        String message = exists
                ? "Email đã tồn tại"
                : "Email khả dụng";

        return ResponseEntity.ok(ApiResponse.success(message, exists));
    }

    /**
     * Gets user statistics for the current tenant.
     *
     * @return user count statistics
     */
    @GetMapping("/stats")
    @Operation(
            summary = "Get user statistics",
            description = "Retrieves user count statistics for the current tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Statistics retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<UserStats>> getUserStats() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting user statistics for tenant: {}", tenantId);

        UserStats stats = UserStats.builder()
                .totalUsers(userService.countAll(tenantId))
                .activeUsers(userService.countActive(tenantId))
                .adminCount(userService.countByRole(tenantId, UserRole.ADMIN))
                .managerCount(userService.countByRole(tenantId, UserRole.MANAGER))
                .staffCount(userService.countByRole(tenantId, UserRole.STAFF))
                .build();

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thống kê người dùng thành công", stats)
        );
    }

    // ==================== POST Endpoints ====================

    /**
     * Creates a new user.
     *
     * @param request the user creation request
     * @return the created user
     */
    @PostMapping
    @Operation(
            summary = "Create new user",
            description = "Creates a new user in the current tenant. " +
                    "Password will be hashed with BCrypt."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "User created successfully",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or duplicate username/email"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @Valid @RequestBody UserRequest request) {

        UUID tenantId = getCurrentTenantId();
        log.info("Creating new user with username: {} in tenant: {}", request.getUsername(), tenantId);

        UserResponse user = userService.create(tenantId, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.created("Tạo người dùng thành công", user)
        );
    }

    /**
     * Batch-checks which emails/usernames from the input list already exist in the tenant.
     * Call this before bulk import to surface conflicts upfront.
     *
     * @param request map with "emails" and "usernames" string lists
     * @return map with "duplicateEmails" and "duplicateUsernames"
     */
    @PostMapping("/check-duplicates")
    @Operation(
            summary = "Batch check duplicate emails and usernames",
            description = "Returns which emails and usernames from the input lists already exist in the tenant. " +
                    "Use before bulk import to pre-validate without creating any records."
    )
    public ResponseEntity<ApiResponse<Map<String, List<String>>>> checkDuplicates(
            @RequestBody Map<String, List<String>> request) {

        UUID tenantId = getCurrentTenantId();
        List<String> emails    = request.getOrDefault("emails",    List.of());
        List<String> usernames = request.getOrDefault("usernames", List.of());

        Map<String, List<String>> result = userService.checkDuplicates(tenantId, emails, usernames);
        return ResponseEntity.ok(ApiResponse.success("OK", result));
    }

    // ==================== PUT Endpoints ====================

    /**
     * Updates an existing user.
     *
     * @param id      the user UUID
     * @param request the update request
     * @return the updated user
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Update user",
            description = "Updates an existing user's information. " +
                    "Password is optional - only updated if provided."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User updated successfully",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or duplicate username/email"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UserRequest request) {

        UUID tenantId = getCurrentTenantId();
        log.info("Updating user with ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.update(tenantId, id, request);

        return ResponseEntity.ok(
                ApiResponse.updated(user)
        );
    }

    /**
     * Resets a user's password.
     *
     * @param id      the user UUID
     * @param request the password reset request
     * @return the updated user
     */
    @PutMapping("/{id}/password")
    @Operation(
            summary = "Reset user password",
            description = "Resets a user's password. The user will be logged out of all sessions."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Password reset successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid password format"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> resetPassword(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UserRequest.PasswordReset request) {

        UUID tenantId = getCurrentTenantId();
        log.info("Resetting password for user ID: {} in tenant: {}", id, tenantId);

        if (!request.passwordsMatch()) {
            return ResponseEntity.badRequest().body(
                    ApiResponse.error("Mật khẩu xác nhận không khớp", "PASSWORD_MISMATCH")
            );
        }

        UserResponse user = userService.updatePassword(tenantId, id, request.getNewPassword());

        return ResponseEntity.ok(
                ApiResponse.success("Đặt lại mật khẩu thành công", user)
        );
    }

    /**
     * Updates a user's role.
     *
     * @param id      the user UUID
     * @param request the role update request
     * @return the updated user
     */
    @PutMapping("/{id}/role")
    @Operation(
            summary = "Update user role",
            description = "Changes a user's role."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Role updated successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> updateRole(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UserRequest.RoleUpdate request) {

        UUID tenantId = getCurrentTenantId();
        log.info("Updating role for user ID: {} to {} in tenant: {}", id, request.getRole(), tenantId);

        UserResponse user = userService.updateRole(tenantId, id, request.getRole());

        return ResponseEntity.ok(
                ApiResponse.success("Cập nhật vai trò thành công", user)
        );
    }

    /**
     * Activates a user.
     *
     * @param id the user UUID
     * @return the activated user
     */
    @PutMapping("/{id}/activate")
    @Operation(
            summary = "Activate user",
            description = "Activates a user, allowing them to login."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User activated successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> activateUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.info("Activating user with ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.activate(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.success("Kích hoạt người dùng thành công", user)
        );
    }

    /**
     * Deactivates a user.
     *
     * @param id the user UUID
     * @return the deactivated user
     */
    @PutMapping("/{id}/deactivate")
    @Operation(
            summary = "Deactivate user",
            description = "Deactivates a user. They will not be able to login."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User deactivated successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> deactivateUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.info("Deactivating user with ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.deactivate(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.success("Vô hiệu hóa người dùng thành công", user)
        );
    }

    /**
     * Unlocks a locked user account.
     *
     * @param id the user UUID
     * @return the unlocked user
     */
    @PutMapping("/{id}/unlock")
    @Operation(
            summary = "Unlock user account",
            description = "Unlocks a user account that was locked due to failed login attempts."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User unlocked successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> unlockUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.info("Unlocking user with ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.unlock(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.success("Mở khóa tài khoản thành công", user)
        );
    }

    /**
     * Restores a soft-deleted user.
     *
     * @param id the user UUID
     * @return the restored user
     */
    @PutMapping("/{id}/restore")
    @Operation(
            summary = "Restore deleted user",
            description = "Restores a previously soft-deleted user."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User restored successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "User is not deleted"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<UserResponse>> restoreUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.info("Restoring user with ID: {} in tenant: {}", id, tenantId);

        UserResponse user = userService.restore(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.success("Khôi phục người dùng thành công", user)
        );
    }

    // ==================== DELETE Endpoints ====================

    /**
     * Soft deletes a user.
     *
     * @param id the user UUID
     * @return success response
     */
    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete user",
            description = "Soft deletes a user. The user data is preserved " +
                    "but marked as deleted. Use restore endpoint to recover."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User deleted successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @Parameter(description = "User UUID", required = true)
            @PathVariable UUID id) {

        UUID tenantId = getCurrentTenantId();
        log.info("Deleting user with ID: {} in tenant: {}", id, tenantId);

        userService.delete(tenantId, id);

        return ResponseEntity.ok(
                ApiResponse.deleted()
        );
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets the current tenant ID from security context.
     *
     * @return the current tenant ID
     * @throws UnauthorizedException if not authenticated or tenant not set
     */
    private UUID getCurrentTenantId() {
        // Try to get from TenantContext first
        UUID tenantId = TenantContext.getCurrentTenantUUID();
        if (tenantId != null) {
            return tenantId;
        }

        // Fallback to getting from authenticated user
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Vui lòng đăng nhập để thực hiện thao tác này");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user.getTenantId();
        }

        throw new UnauthorizedException("Không thể xác định tenant hiện tại");
    }

    // ==================== Inner Classes ====================

    /**
     * DTO for user statistics response.
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class UserStats {
        private long totalUsers;
        private long activeUsers;
        private long adminCount;
        private long managerCount;
        private long staffCount;
    }
}
