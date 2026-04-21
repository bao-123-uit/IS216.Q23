package com.goatweddings.modules.system.tenant.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Tenant entity representing a wedding venue/restaurant organization.
 * Maps to table: sys_tenants
 *
 * <p>This is the core entity for multi-tenancy. Each tenant represents
 * a separate wedding restaurant with isolated data.</p>
 *
 * <p>Related tables (all filtered by tenant_id):</p>
 * <ul>
 *   <li>sys_users - Staff and user accounts</li>
 *   <li>sys_settings - Tenant-specific settings (QĐ6)</li>
 *   <li>cat_hall_types - Hall types with min prices (QĐ1)</li>
 *   <li>cat_halls - Wedding halls (BM1)</li>
 *   <li>cat_foods - Food menu items (QĐ2)</li>
 *   <li>cat_services - Service offerings (QĐ2)</li>
 *   <li>bkg_bookings - Wedding bookings (BM2)</li>
 *   <li>inv_invoices - Payment invoices (BM4)</li>
 * </ul>
 *
 * @see <a href="goatweddings_schema.sql">Database Schema</a>
 */
@Entity
@Table(name = "sys_tenants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_tenants_code", columnNames = "code")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tenant {

    /**
     * Unique identifier (UUID).
     * Generated automatically by PostgreSQL gen_random_uuid().
     */
    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /**
     * Unique tenant code (e.g., "GOATWEDDING01").
     * Used for identification and URL subdomain.
     * Must be alphanumeric with underscores, max 50 chars.
     */
    @NotBlank(message = "Mã tenant không được để trống")
    @Size(max = 50, message = "Mã tenant không được vượt quá 50 ký tự")
    @Pattern(regexp = "^[A-Z0-9_]+$", message = "Mã tenant chỉ chứa chữ in hoa, số và dấu gạch dưới")
    @Column(name = "code", nullable = false, length = 50)
    private String code;

    /**
     * Display name of the tenant/organization.
     * Vietnamese: Tên nhà hàng tiệc cưới
     */
    @NotBlank(message = "Tên tenant không được để trống")
    @Size(max = 255, message = "Tên tenant không được vượt quá 255 ký tự")
    @Column(name = "name", nullable = false, length = 255)
    private String name;

    /**
     * Business address.
     * Vietnamese: Địa chỉ
     */
    @Column(name = "address", columnDefinition = "TEXT")
    private String address;

    /**
     * Contact phone number.
     * Vietnamese: Số điện thoại
     * Format: 9-15 digits, optional + prefix
     */
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    @Pattern(regexp = "^\\+?[0-9]{9,15}$", message = "Số điện thoại không hợp lệ")
    @Column(name = "phone", length = 20)
    private String phone;

    /**
     * Contact email address.
     * Validated by both Jakarta Validation and database constraint (chk_tenants_email).
     */
    @Email(message = "Email không hợp lệ")
    @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    @Column(name = "email", length = 255)
    private String email;

    /**
     * Logo file path (validated, stored securely).
     * Vietnamese: Đường dẫn file logo
     * Path traversal prevention applied at service layer.
     */
    @Size(max = 500, message = "Đường dẫn logo không được vượt quá 500 ký tự")
    @Column(name = "logo_path", length = 500)
    private String logoPath;

    /**
     * Whether the tenant is active.
     * Inactive tenants cannot login or access the system.
     */
    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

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

    // ==================== Business Methods ====================

    /**
     * Checks if tenant is active and not deleted.
     *
     * @return true if tenant can be used
     */
    public boolean isActiveAndNotDeleted() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if tenant is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this tenant.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted tenant.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates the tenant.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates the tenant without soft delete.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Gets formatted display name with code.
     *
     * @return "name (code)" format
     */
    public String getDisplayName() {
        return name + " (" + code + ")";
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Normalizes code to uppercase before persist.
     */
    @PrePersist
    protected void onCreate() {
        normalizeCode();
        if (isActive == null) {
            isActive = true;
        }
    }

    /**
     * Normalizes code to uppercase before update.
     */
    @PreUpdate
    protected void onUpdate() {
        normalizeCode();
    }

    /**
     * Normalizes tenant code to uppercase with only valid characters.
     */
    private void normalizeCode() {
        if (code != null) {
            code = code.toUpperCase().replaceAll("[^A-Z0-9_]", "_");
        }
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Tenant tenant)) return false;
        return id != null && id.equals(tenant.id);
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
        return "Tenant{" +
                "id=" + id +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                ", isActive=" + isActive +
                '}';
    }
}
