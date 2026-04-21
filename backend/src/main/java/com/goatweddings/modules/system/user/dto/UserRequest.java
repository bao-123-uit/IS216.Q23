package com.goatweddings.modules.system.user.dto;

import com.goatweddings.modules.system.user.entity.StaffType;
import com.goatweddings.modules.system.user.entity.UserRole;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Request DTO for creating or updating a User.
 *
 * <p>Used for user registration and profile updates by ADMIN.</p>
 *
 * <p>Example JSON request for creating a user:</p>
 * <pre>
 * {
 *   "username": "nguyenvana",
 *   "email": "nguyenvana@goatweddings.vn",
 *   "fullName": "Nguyen Van A",
 *   "password": "SecurePass123!",
 *   "role": "STAFF"
 * }
 * </pre>
 *
 * @see com.goatweddings.modules.system.user.entity.User
 * @see UserRole
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRequest {

    /**
     * Tenant ID for multi-tenant context.
     * Required when creating users.
     * Usually set from the authenticated user's tenant context.
     */
    private UUID tenantId;

    /**
     * Unique username within the tenant.
     * Must be alphanumeric with underscores, 3-50 characters.
     *
     * <p>Example: "nguyenvana", "staff_01"</p>
     */
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3-50 ký tự")
    @Pattern(
            regexp = "^[a-zA-Z0-9_]{3,50}$",
            message = "Tên đăng nhập chỉ chứa chữ cái, số và dấu gạch dưới"
    )
    private String username;

    /**
     * User email address.
     * Must be unique within the tenant.
     *
     * <p>Example: "nguyenvana@goatweddings.vn"</p>
     */
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    private String email;

    /**
     * User's full name for display.
     * Vietnamese: Họ và tên
     *
     * <p>Example: "Nguyễn Văn A"</p>
     */
    @Size(max = 255, message = "Họ tên không được vượt quá 255 ký tự")
    private String fullName;

    /**
     * User password (plain text, will be hashed).
     * Required for create, optional for update.
     *
     * <p>Password requirements:</p>
     * <ul>
     *   <li>Minimum 8 characters</li>
     *   <li>At least one uppercase letter</li>
     *   <li>At least one lowercase letter</li>
     *   <li>At least one digit</li>
     *   <li>At least one special character (@$!%*?&)</li>
     * </ul>
     */
    @Size(min = 8, max = 100, message = "Mật khẩu phải từ 8-100 ký tự")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
            message = "Mật khẩu phải chứa ít nhất 1 chữ hoa, 1 chữ thường, 1 số và 1 ký tự đặc biệt (@$!%*?&)"
    )
    private String password;

    /**
     * User role determining permissions.
     *
     * <p>Available roles:</p>
     * <ul>
     *   <li>ADMIN - Full system access</li>
     *   <li>MANAGER - Operational management</li>
     *   <li>STAFF - Basic operations</li>
     * </ul>
     */
    @NotNull(message = "Vai trò không được để trống")
    private UserRole role;

    /**
     * Whether the user is active.
     * Defaults to true if not specified.
     *
     * <p>Inactive users cannot login.</p>
     */
    private Boolean isActive;

    // ==================== Staff-specific Fields ====================

    /** Staff subtype (WAITSTAFF, PHOTOGRAPHER, MC, …). Only for role=STAFF. */
    private StaffType staffType;

    /** Years of experience (0–50). */
    @Min(value = 0, message = "Số năm kinh nghiệm không được âm")
    @Max(value = 50, message = "Số năm kinh nghiệm không được vượt quá 50")
    private Short yearsOfExperience;

    /** Notes about the staff member's duties. */
    private String notes;

    /**
     * Off-schedule entries as a JSON string.
     * Example: '[{"date":"2024-01-01","shift":"MORNING"}]'
     */
    private String offSchedules;

    // ==================== Static Factory Methods ====================

    /**
     * Creates a request for creating a new STAFF user.
     *
     * @param username the username
     * @param email    the email address
     * @param fullName the full name
     * @param password the plain text password
     * @return UserRequest for creating a STAFF user
     */
    public static UserRequest createStaff(String username, String email,
                                          String fullName, String password) {
        return UserRequest.builder()
                .username(username)
                .email(email)
                .fullName(fullName)
                .password(password)
                .role(UserRole.STAFF)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request for creating a new MANAGER user.
     *
     * @param username the username
     * @param email    the email address
     * @param fullName the full name
     * @param password the plain text password
     * @return UserRequest for creating a MANAGER user
     */
    public static UserRequest createManager(String username, String email,
                                            String fullName, String password) {
        return UserRequest.builder()
                .username(username)
                .email(email)
                .fullName(fullName)
                .password(password)
                .role(UserRole.MANAGER)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request for creating a new ADMIN user.
     *
     * @param username the username
     * @param email    the email address
     * @param fullName the full name
     * @param password the plain text password
     * @return UserRequest for creating an ADMIN user
     */
    public static UserRequest createAdmin(String username, String email,
                                          String fullName, String password) {
        return UserRequest.builder()
                .username(username)
                .email(email)
                .fullName(fullName)
                .password(password)
                .role(UserRole.ADMIN)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request with tenant context.
     *
     * @param tenantId the tenant UUID
     * @param username the username
     * @param email    the email address
     * @param fullName the full name
     * @param password the plain text password
     * @param role     the user role
     * @return UserRequest with all fields
     */
    public static UserRequest create(UUID tenantId, String username, String email,
                                     String fullName, String password, UserRole role) {
        return UserRequest.builder()
                .tenantId(tenantId)
                .username(username)
                .email(email)
                .fullName(fullName)
                .password(password)
                .role(role)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request for updating user info (without password).
     *
     * @param email    the email address
     * @param fullName the full name
     * @param role     the user role
     * @return UserRequest for update
     */
    public static UserRequest update(String email, String fullName, UserRole role) {
        return UserRequest.builder()
                .email(email)
                .fullName(fullName)
                .role(role)
                .build();
    }

    // ==================== Utility Methods ====================

    /**
     * Normalizes username to lowercase.
     *
     * @return this instance for chaining
     */
    public UserRequest normalizeUsername() {
        if (username != null) {
            username = username.toLowerCase().trim();
        }
        return this;
    }

    /**
     * Normalizes email to lowercase.
     *
     * @return this instance for chaining
     */
    public UserRequest normalizeEmail() {
        if (email != null) {
            email = email.toLowerCase().trim();
        }
        return this;
    }

    /**
     * Trims all string fields.
     *
     * @return this instance for chaining
     */
    public UserRequest trimFields() {
        if (username != null) username = username.trim();
        if (email != null) email = email.trim().toLowerCase();
        if (fullName != null) fullName = fullName.trim();
        return this;
    }

    /**
     * Normalizes all fields (username, email).
     *
     * @return this instance for chaining
     */
    public UserRequest normalize() {
        normalizeUsername();
        normalizeEmail();
        return this;
    }

    /**
     * Checks if this is a valid create request.
     * Username, email, password, and role are required for create.
     *
     * @return true if valid for create
     */
    public boolean isValidForCreate() {
        return username != null && !username.isBlank()
                && email != null && !email.isBlank()
                && password != null && !password.isBlank()
                && role != null;
    }

    /**
     * Checks if this is a valid update request.
     * At least one field must be provided for update.
     *
     * @return true if valid for update
     */
    public boolean isValidForUpdate() {
        return (email != null && !email.isBlank())
                || (fullName != null)
                || (role != null)
                || (isActive != null)
                || (password != null && !password.isBlank());
    }

    /**
     * Checks if password is being changed.
     *
     * @return true if password is provided
     */
    public boolean hasPasswordChange() {
        return password != null && !password.isBlank();
    }

    /**
     * Checks if role is being changed to ADMIN.
     *
     * @return true if role is ADMIN
     */
    public boolean isAdminRole() {
        return UserRole.ADMIN.equals(role);
    }

    /**
     * Checks if role is MANAGER or higher.
     *
     * @return true if role is ADMIN or MANAGER
     */
    public boolean isManagerOrHigher() {
        return role != null && role.isManagerOrHigher();
    }

    // ==================== Nested Class for Password Change ====================

    /**
     * Request DTO specifically for password reset by admin.
     * Does not require old password.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PasswordReset {

        /**
         * New password for the user.
         */
        @NotBlank(message = "Mật khẩu mới không được để trống")
        @Size(min = 8, max = 100, message = "Mật khẩu phải từ 8-100 ký tự")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
                message = "Mật khẩu phải chứa ít nhất 1 chữ hoa, 1 chữ thường, 1 số và 1 ký tự đặc biệt"
        )
        private String newPassword;

        /**
         * Confirmation of the new password.
         */
        @NotBlank(message = "Xác nhận mật khẩu không được để trống")
        private String confirmPassword;

        /**
         * Validates that passwords match.
         *
         * @return true if passwords match
         */
        public boolean passwordsMatch() {
            return newPassword != null && newPassword.equals(confirmPassword);
        }
    }

    // ==================== Nested Class for Status Update ====================

    /**
     * Request DTO for updating user status only.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusUpdate {

        /**
         * Whether the user should be active.
         */
        @NotNull(message = "Trạng thái không được để trống")
        private Boolean isActive;

        /**
         * Creates an activate request.
         *
         * @return StatusUpdate to activate user
         */
        public static StatusUpdate activate() {
            return StatusUpdate.builder().isActive(true).build();
        }

        /**
         * Creates a deactivate request.
         *
         * @return StatusUpdate to deactivate user
         */
        public static StatusUpdate deactivate() {
            return StatusUpdate.builder().isActive(false).build();
        }
    }

    // ==================== Nested Class for Role Update ====================

    /**
     * Request DTO for updating user role only.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoleUpdate {

        /**
         * The new role for the user.
         */
        @NotNull(message = "Vai trò không được để trống")
        private UserRole role;

        /**
         * Creates a role update request.
         *
         * @param role the new role
         * @return RoleUpdate with the specified role
         */
        public static RoleUpdate of(UserRole role) {
            return RoleUpdate.builder().role(role).build();
        }
    }
}
