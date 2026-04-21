package com.goatweddings.modules.system.user.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.hibernate.type.SqlTypes;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * User entity representing system users for authentication and authorization.
 * Maps to table: sys_users
 *
 * <p>Implements Spring Security's {@link UserDetails} interface for seamless
 * integration with authentication mechanisms.</p>
 *
 * <p>Security features implemented:</p>
 * <ul>
 *   <li>BCrypt password hashing (strength 12)</li>
 *   <li>Brute force protection (failed_login_count, locked_until)</li>
 *   <li>Refresh token management for JWT authentication</li>
 *   <li>Multi-tenant isolation via tenant_id foreign key</li>
 *   <li>Soft delete support</li>
 * </ul>
 *
 * @see Tenant
 * @see UserRole
 * @see <a href="goatweddings_schema.sql">Database Schema - sys_users</a>
 */
@Entity
@Table(name = "sys_users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_users_tenant_username", columnNames = {"tenant_id", "username"}),
                @UniqueConstraint(name = "uq_users_tenant_email", columnNames = {"tenant_id", "email"})
        },
        indexes = {
                @Index(name = "idx_users_tenant_active", columnList = "tenant_id, is_active"),
                @Index(name = "idx_users_username", columnList = "tenant_id, username")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User implements UserDetails {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_DURATION_MINUTES = 30;

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     * Generated automatically by PostgreSQL gen_random_uuid().
     */
    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ==================== Tenant Relationship ====================

    /**
     * The tenant this user belongs to.
     * Required - every user must belong to exactly one tenant.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_users_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     * Useful for queries and tenant context.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Authentication Fields ====================

    /**
     * Unique username within the tenant.
     * Must be alphanumeric with underscores, 3-50 characters.
     * Validated by database constraint: chk_users_username
     */
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3-50 ký tự")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,50}$",
            message = "Tên đăng nhập chỉ chứa chữ cái, số và dấu gạch dưới")
    @Column(name = "username", nullable = false, length = 100)
    private String username;

    /**
     * BCrypt-hashed password.
     * Never stored in plain text.
     * Hash format: $2a$12$... (BCrypt with strength 12)
     */
    @NotBlank(message = "Mật khẩu không được để trống")
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    /**
     * User email address.
     * Unique within the tenant.
     * Validated by database constraint: chk_users_email
     */
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    @Column(name = "email", nullable = false, length = 255)
    private String email;

    /**
     * User's full name for display.
     * Vietnamese: Ho va ten
     */
    @Size(max = 255, message = "Ho ten không được vượt quá 255 ký tự")
    @Column(name = "full_name", length = 255)
    private String fullName;

    // ==================== Authorization ====================

    /**
     * User role determining permissions.
     * Maps to PostgreSQL ENUM: user_role_enum
     */
    @NotNull(message = "Vai trò không được để trống")
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "role", nullable = false, length = 20)
    @Builder.Default
    private UserRole role = UserRole.STAFF;

    // ==================== Staff Classification ====================

    /**
     * Staff subtype (only applicable when role = STAFF).
     * Maps to PostgreSQL ENUM: staff_type_enum
     * Example: WAITSTAFF, PHOTOGRAPHER, MC, KITCHEN_STAFF, ...
     */
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "staff_type")
    private StaffType staffType;

    /**
     * Notes describing the staff member's duties and responsibilities.
     * Vietnamese: Ghi chú công việc
     */
    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /**
     * Off-schedule entries stored as JSONB.
     * Format: [{"date": "2024-01-01", "shift": "MORNING"}, ...]
     * Vietnamese: Lịch nghỉ của nhân viên
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "off_schedules", columnDefinition = "jsonb")
    private String offSchedules;

    /**
     * Number of years of professional experience.
     * Range: 0–50 years. Database constraint: chk_users_years_exp
     * Vietnamese: Số năm kinh nghiệm
     */
    @Min(value = 0, message = "Số năm kinh nghiệm không được âm")
    @Max(value = 50, message = "Số năm kinh nghiệm không được vượt quá 50")
    @Column(name = "years_of_experience")
    private Short yearsOfExperience;

    /**
     * Performance rating of the staff member (0.00–5.00).
     * Database constraint: chk_users_rating
     * Vietnamese: Đánh giá hiệu suất nhân viên
     */
    @DecimalMin(value = "0.0", message = "Đánh giá phải >= 0")
    @DecimalMax(value = "5.0", message = "Đánh giá phải <= 5")
    @Column(name = "rating", precision = 3, scale = 2)
    private BigDecimal rating;

    // ==================== Account Status ====================

    /**
     * Whether the user account is active.
     * Inactive users cannot authenticate.
     */
    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    /**
     * Timestamp of the last successful login.
     * Used for audit and security monitoring.
     */
    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    // ==================== Brute Force Protection ====================

    /**
     * Number of consecutive failed login attempts.
     * Resets on successful login.
     * Account locks after MAX_FAILED_ATTEMPTS (5).
     * Database constraint: chk_users_failed_login (0-10)
     */
    @Builder.Default
    @Min(value = 0, message = "Số lần đăng nhập thất bại không được âm")
    @Max(value = 10, message = "Số lần đăng nhập thất bại không được vượt quá 10")
    @Column(name = "failed_login_count", nullable = false)
    private Integer failedLoginCount = 0;

    /**
     * Timestamp when the account lock expires.
     * If not null and in the future, account is locked.
     * Set after MAX_FAILED_ATTEMPTS consecutive failures.
     */
    @Column(name = "locked_until")
    private OffsetDateTime lockedUntil;

    // ==================== Password Management ====================

    /**
     * Timestamp when password was last changed.
     * Used for password expiration policies.
     */
    @Builder.Default
    @Column(name = "password_changed_at")
    private OffsetDateTime passwordChangedAt = OffsetDateTime.now();

    // ==================== Token Management ====================

    /**
     * Hash of the current refresh token.
     * Used to validate refresh token requests.
     * Null if no active refresh token.
     */
    @Column(name = "refresh_token_hash", length = 255)
    private String refreshTokenHash;

    // ==================== Audit Fields ====================

    /**
     * Record creation timestamp.
     * Automatically set by Hibernate on insert.
     */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     * Automatically updated by Hibernate and database trigger.
     */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /**
     * Soft delete timestamp.
     * If not null, the record is considered deleted.
     * Filtered by @SQLRestriction annotation.
     */
    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    // ==================== UserDetails Implementation ====================

    /**
     * Returns the authorities (roles) granted to the user.
     * Prefixed with "ROLE_" for Spring Security compatibility.
     *
     * @return collection containing the user's role as a GrantedAuthority
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.toSpringSecurityRole()));
    }

    /**
     * Returns the password used to authenticate the user.
     *
     * @return the BCrypt-hashed password
     */
    @Override
    public String getPassword() {
        return passwordHash;
    }

    /**
     * Returns the username used to authenticate the user.
     *
     * @return the username
     */
    @Override
    public String getUsername() {
        return username;
    }

    /**
     * Indicates whether the user's account has not expired.
     * Account expiration is not implemented - always returns true.
     *
     * @return true (accounts don't expire)
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * Indicates whether the user is locked or unlocked.
     * Account is locked if lockedUntil is set and in the future.
     *
     * @return true if the account is not locked
     */
    @Override
    public boolean isAccountNonLocked() {
        if (lockedUntil == null) {
            return true;
        }
        return OffsetDateTime.now().isAfter(lockedUntil);
    }

    /**
     * Indicates whether the user's credentials (password) has not expired.
     * Credential expiration is not implemented - always returns true.
     *
     * @return true (credentials don't expire)
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * Indicates whether the user is enabled or disabled.
     * A disabled user cannot be authenticated.
     *
     * @return true if the user is active and not deleted
     */
    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    // ==================== Business Methods ====================

    /**
     * Checks if the user account is currently locked due to failed attempts.
     *
     * @return true if account is locked
     */
    public boolean isLocked() {
        return !isAccountNonLocked();
    }

    /**
     * Records a failed login attempt.
     * Increments failedLoginCount and locks account if threshold exceeded.
     */
    public void recordFailedLogin() {
        this.failedLoginCount = (this.failedLoginCount == null ? 0 : this.failedLoginCount) + 1;

        if (this.failedLoginCount >= MAX_FAILED_ATTEMPTS) {
            this.lockedUntil = OffsetDateTime.now().plusMinutes(LOCK_DURATION_MINUTES);
        }
    }

    /**
     * Records a successful login.
     * Resets failed attempt counter and updates last login time.
     */
    public void recordSuccessfulLogin() {
        this.failedLoginCount = 0;
        this.lockedUntil = null;
        this.lastLoginAt = OffsetDateTime.now();
    }

    /**
     * Unlocks the user account.
     * Clears failed login count and lock timestamp.
     */
    public void unlock() {
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    /**
     * Checks if user is active and not deleted.
     *
     * @return true if user can be used
     */
    public boolean isActiveAndNotDeleted() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if user is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this user.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted user.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates the user account.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates the user account without soft delete.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Updates the password and records the change time.
     *
     * @param newPasswordHash the new BCrypt-hashed password
     */
    public void updatePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = OffsetDateTime.now();
    }

    /**
     * Updates the refresh token hash.
     *
     * @param tokenHash the new refresh token hash, or null to invalidate
     */
    public void updateRefreshToken(String tokenHash) {
        this.refreshTokenHash = tokenHash;
    }

    /**
     * Invalidates all sessions by clearing the refresh token.
     */
    public void invalidateAllSessions() {
        this.refreshTokenHash = null;
    }

    /**
     * Checks if user has admin role.
     *
     * @return true if user is ADMIN
     */
    public boolean isAdmin() {
        return role != null && role.isAdmin();
    }

    /**
     * Checks if user has manager-level access or higher.
     *
     * @return true if user is ADMIN or MANAGER
     */
    public boolean isManagerOrHigher() {
        return role != null && role.isManagerOrHigher();
    }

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

    // ==================== Lifecycle Callbacks ====================

    /**
     * Initializes default values before persist.
     */
    @PrePersist
    protected void onCreate() {
        normalizeUsername();
        normalizeEmail();
        initializeDefaults();
    }

    /**
     * Normalizes fields before update.
     */
    @PreUpdate
    protected void onUpdate() {
        normalizeUsername();
        normalizeEmail();
    }

    /**
     * Normalizes username to lowercase.
     */
    private void normalizeUsername() {
        if (username != null) {
            username = username.toLowerCase().trim();
        }
    }

    /**
     * Normalizes email to lowercase.
     */
    private void normalizeEmail() {
        if (email != null) {
            email = email.toLowerCase().trim();
        }
    }

    /**
     * Sets default values for new entities.
     */
    private void initializeDefaults() {
        if (isActive == null) {
            isActive = true;
        }
        if (failedLoginCount == null) {
            failedLoginCount = 0;
        }
        if (role == null) {
            role = UserRole.STAFF;
        }
        if (passwordChangedAt == null) {
            passwordChangedAt = OffsetDateTime.now();
        }
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User user)) return false;
        return id != null && id.equals(user.id);
    }

    /**
     * HashCode based on class (consistent with JPA proxy).
     */
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", username='" + username + '\'' +
                ", email='" + email + '\'' +
                ", role=" + role +
                ", isActive=" + isActive +
                '}';
    }
}
