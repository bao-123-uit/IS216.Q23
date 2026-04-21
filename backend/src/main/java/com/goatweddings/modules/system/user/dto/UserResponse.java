package com.goatweddings.modules.system.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonRawValue;
import com.goatweddings.modules.system.tenant.dto.TenantResponse;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Response DTO for User entity.
 *
 * <p>Used for returning user information in API responses.
 * IMPORTANT: This DTO does NOT include passwordHash or sensitive security fields.</p>
 *
 * <p>Excluded sensitive fields:</p>
 * <ul>
 *   <li>passwordHash - Never expose password hash</li>
 *   <li>refreshTokenHash - Security token</li>
 *   <li>failedLoginCount - Internal security metric</li>
 *   <li>lockedUntil - Internal security state</li>
 * </ul>
 *
 * <p>Example JSON response:</p>
 * <pre>
 * {
 *   "id": "550e8400-e29b-41d4-a716-446655440000",
 *   "username": "nguyenvana",
 *   "email": "nguyenvana@goatweddings.vn",
 *   "fullName": "Nguyen Van A",
 *   "role": "STAFF",
 *   "isActive": true,
 *   "tenantId": "660e8400-e29b-41d4-a716-446655440001",
 *   "tenantCode": "GOATWEDDING01",
 *   "tenantName": "GoatWeddings Restaurant",
 *   "lastLoginAt": "2024-01-20T14:45:00+07:00",
 *   "createdAt": "2024-01-15T10:30:00+07:00",
 *   "updatedAt": "2024-01-20T14:45:00+07:00"
 * }
 * </pre>
 *
 * @see User
 * @see UserRequest
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserResponse {

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    /**
     * Unique username within the tenant.
     */
    private String username;

    /**
     * User email address.
     */
    private String email;

    /**
     * User's full name for display.
     * Vietnamese: Họ và tên
     */
    private String fullName;

    /**
     * User role determining permissions.
     */
    private UserRole role;

    /**
     * Role display name in Vietnamese.
     */
    private String roleDisplayName;

    /**
     * Whether the user is active.
     */
    private Boolean isActive;

    /**
     * Whether the user account is locked.
     */
    private Boolean isLocked;

    /**
     * Timestamp of the last successful login.
     */
    private OffsetDateTime lastLoginAt;

    /**
     * Timestamp when password was last changed.
     */
    private OffsetDateTime passwordChangedAt;

    // ==================== Tenant Information ====================

    /**
     * The tenant ID this user belongs to.
     */
    private UUID tenantId;

    /**
     * The tenant code for display.
     */
    private String tenantCode;

    /**
     * The tenant name for display.
     */
    private String tenantName;

    // ==================== Staff-specific Fields ====================

    /** Staff subtype (e.g. "WAITSTAFF", "PHOTOGRAPHER"). Null for ADMIN/MANAGER. */
    private String staffType;

    /** Years of professional experience (0–50). */
    private Short yearsOfExperience;

    /** Performance rating (0.00–5.00). */
    private java.math.BigDecimal rating;

    /** Notes about the staff member's duties and responsibilities. */
    private String notes;

    /**
     * Off-schedule entries as embedded JSON.
     * Format: [{"date":"2024-01-01","shift":"MORNING"}, ...]
     */
    @JsonRawValue
    private String offSchedules;

    // ==================== Audit Fields ====================

    /**
     * Record creation timestamp.
     */
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     */
    private OffsetDateTime updatedAt;

    // ==================== Static Factory Methods (CRUD Support) ====================

    /**
     * Creates a UserResponse from a User entity.
     * Used for single entity responses (findById, create, update).
     *
     * <p>IMPORTANT: This method excludes sensitive fields like passwordHash.</p>
     *
     * @param user the User entity
     * @return UserResponse DTO (without sensitive data)
     */
    public static UserResponse from(User user) {
        if (user == null) {
            return null;
        }

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole())
                .roleDisplayName(getRoleDisplayName(user.getRole()))
                .isActive(user.getIsActive())
                .isLocked(user.isLocked())
                .lastLoginAt(user.getLastLoginAt())
                .passwordChangedAt(user.getPasswordChangedAt())
                .tenantId(user.getTenantId())
                .tenantCode(user.getTenant() != null ? user.getTenant().getCode() : null)
                .tenantName(user.getTenant() != null ? user.getTenant().getName() : null)
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                // Staff fields
                .staffType(user.getStaffType() != null ? user.getStaffType().name() : null)
                .yearsOfExperience(user.getYearsOfExperience())
                .rating(user.getRating())
                .notes(user.getNotes())
                .offSchedules(user.getOffSchedules())
                .build();
    }

    /**
     * Creates a list of UserResponse from a list of User entities.
     * Used for findAll and search operations.
     *
     * @param users the list of User entities
     * @return list of UserResponse DTOs
     */
    public static List<UserResponse> from(List<User> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }

        return users.stream()
                .map(UserResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Creates a minimal UserResponse with only essential fields.
     * Used for dropdown lists, autocomplete, and references.
     *
     * @param user the User entity
     * @return UserResponse with minimal fields
     */
    public static UserResponse minimal(User user) {
        if (user == null) {
            return null;
        }

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .role(user.getRole())
                .isActive(user.getIsActive())
                .build();
    }

    /**
     * Creates a list of minimal UserResponses.
     *
     * @param users the list of User entities
     * @return list of minimal UserResponse DTOs
     */
    public static List<UserResponse> minimalList(List<User> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }

        return users.stream()
                .map(UserResponse::minimal)
                .collect(Collectors.toList());
    }

    /**
     * Creates a UserResponse with tenant info only.
     * Used for authentication responses.
     *
     * @param user the User entity
     * @return UserResponse with user and tenant info
     */
    public static UserResponse withTenantInfo(User user) {
        if (user == null) {
            return null;
        }

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole())
                .roleDisplayName(getRoleDisplayName(user.getRole()))
                .isActive(user.getIsActive())
                .tenantId(user.getTenantId())
                .tenantCode(user.getTenant() != null ? user.getTenant().getCode() : null)
                .tenantName(user.getTenant() != null ? user.getTenant().getName() : null)
                .build();
    }

    // ==================== Nested Summary Class ====================

    /**
     * Lightweight summary DTO for user references.
     * Used when embedding user info in other responses.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Summary {

        private UUID id;
        private String username;
        private String fullName;
        private UserRole role;
        private Boolean isActive;

        /**
         * Creates a Summary from a User entity.
         *
         * @param user the User entity
         * @return Summary DTO
         */
        public static Summary from(User user) {
            if (user == null) {
                return null;
            }

            return Summary.builder()
                    .id(user.getId())
                    .username(user.getUsername())
                    .fullName(user.getFullName())
                    .role(user.getRole())
                    .isActive(user.getIsActive())
                    .build();
        }

        /**
         * Creates a list of Summaries from User entities.
         *
         * @param users the list of User entities
         * @return list of Summary DTOs
         */
        public static List<Summary> from(List<User> users) {
            if (users == null || users.isEmpty()) {
                return List.of();
            }

            return users.stream()
                    .map(Summary::from)
                    .collect(Collectors.toList());
        }

        /**
         * Gets formatted display name.
         *
         * @return fullName if available, otherwise username
         */
        public String getDisplayName() {
            if (fullName != null && !fullName.isBlank()) {
                return fullName;
            }
            return username;
        }
    }

    // ==================== Nested Class for Auth Response ====================

    /**
     * User info DTO for authentication responses.
     * Contains only fields needed after login.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AuthInfo {

        private UUID id;
        private String username;
        private String email;
        private String fullName;
        private UserRole role;
        private String roleDisplayName;
        private UUID tenantId;
        private String tenantCode;
        private String tenantName;

        /**
         * Creates AuthInfo from a User entity.
         *
         * @param user the User entity
         * @return AuthInfo DTO
         */
        public static AuthInfo from(User user) {
            if (user == null) {
                return null;
            }

            return AuthInfo.builder()
                    .id(user.getId())
                    .username(user.getUsername())
                    .email(user.getEmail())
                    .fullName(user.getFullName())
                    .role(user.getRole())
                    .roleDisplayName(UserResponse.getRoleDisplayName(user.getRole()))
                    .tenantId(user.getTenantId())
                    .tenantCode(user.getTenant() != null ? user.getTenant().getCode() : null)
                    .tenantName(user.getTenant() != null ? user.getTenant().getName() : null)
                    .build();
        }

        /**
         * Gets formatted display name.
         *
         * @return fullName if available, otherwise username
         */
        public String getDisplayName() {
            if (fullName != null && !fullName.isBlank()) {
                return fullName;
            }
            return username;
        }
    }

    // ==================== Utility Methods ====================

    /**
     * Gets formatted display name.
     * Returns fullName if available, otherwise username.
     *
     * @return display name for the user
     */
    public String getDisplayName() {
        if (fullName != null && !fullName.isBlank()) {
            return fullName;
        }
        return username;
    }

    /**
     * Checks if user is active.
     *
     * @return true if active
     */
    public boolean isActive() {
        return Boolean.TRUE.equals(isActive);
    }

    /**
     * Checks if user is locked.
     *
     * @return true if locked
     */
    public boolean isLocked() {
        return Boolean.TRUE.equals(isLocked);
    }

    /**
     * Checks if user has admin role.
     *
     * @return true if ADMIN
     */
    public boolean isAdmin() {
        return UserRole.ADMIN.equals(role);
    }

    /**
     * Checks if user has manager-level access or higher.
     *
     * @return true if ADMIN or MANAGER
     */
    public boolean isManagerOrHigher() {
        return role != null && role.isManagerOrHigher();
    }

    /**
     * Converts this response to a Summary.
     *
     * @return Summary DTO
     */
    public Summary toSummary() {
        return Summary.builder()
                .id(id)
                .username(username)
                .fullName(fullName)
                .role(role)
                .isActive(isActive)
                .build();
    }

    /**
     * Converts this response to AuthInfo.
     *
     * @return AuthInfo DTO
     */
    public AuthInfo toAuthInfo() {
        return AuthInfo.builder()
                .id(id)
                .username(username)
                .email(email)
                .fullName(fullName)
                .role(role)
                .roleDisplayName(roleDisplayName)
                .tenantId(tenantId)
                .tenantCode(tenantCode)
                .tenantName(tenantName)
                .build();
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets Vietnamese display name for a role.
     *
     * @param role the user role
     * @return Vietnamese role name
     */
    private static String getRoleDisplayName(UserRole role) {
        if (role == null) {
            return null;
        }

        return switch (role) {
            case ADMIN -> "Quản trị viên";
            case MANAGER -> "Quản lý";
            case STAFF -> "Nhân viên";
        };
    }
}
