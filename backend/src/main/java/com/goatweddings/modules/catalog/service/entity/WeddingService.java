package com.goatweddings.modules.catalog.service.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * WeddingService entity representing additional services for weddings.
 * Maps to table: cat_services
 *
 * <p>Implements QD2 (Quy Dinh 2): Maximum 20 services per tenant.</p>
 *
 * <p>Services are add-on offerings beyond the basic wedding package, such as:</p>
 * <ul>
 *   <li>Photography services</li>
 *   <li>Music/entertainment</li>
 *   <li>Decoration services</li>
 *   <li>MC services</li>
 *   <li>Car rental</li>
 * </ul>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Multi-tenant isolation via tenant_id</li>
 *   <li>Unique service code per tenant</li>
 *   <li>Unit pricing with customizable unit (hour, person, set, etc.)</li>
 *   <li>Soft delete support (deleted_at)</li>
 *   <li>Optimistic locking (version)</li>
 *   <li>Automatic price history logging via database trigger</li>
 * </ul>
 *
 * @see Tenant
 * @see <a href="goatweddings_schema.sql">Database Schema - cat_services</a>
 */
@Entity
@Table(name = "cat_services",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_services_tenant_code", columnNames = {"tenant_id", "code"})
        },
        indexes = {
                @Index(name = "idx_services_tenant_active", columnList = "tenant_id, is_active")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeddingService {

    // ==================== Constants ====================

    /**
     * Maximum number of services per tenant (QD2).
     */
    public static final int MAX_SERVICES_PER_TENANT = 20;

    /**
     * Maximum length for service code.
     */
    public static final int CODE_MAX_LENGTH = 50;

    /**
     * Maximum length for service name.
     */
    public static final int NAME_MAX_LENGTH = 255;

    /**
     * Maximum length for unit.
     */
    public static final int UNIT_MAX_LENGTH = 50;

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
     * The tenant this service belongs to.
     * Required - each service is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_services_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     * Useful for queries and tenant context.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Service Data (QD2) ====================

    /**
     * Service code (QD2).
     * Must be unique within the tenant.
     * Example: "SVC001", "PHOTO01", "MC001"
     * Vietnamese: Ma dich vu
     */
    @NotBlank(message = "Ma dich vu khong duoc de trong")
    @Size(max = CODE_MAX_LENGTH, message = "Ma dich vu khong duoc vuot qua 50 ky tu")
    @Column(name = "code", nullable = false, length = CODE_MAX_LENGTH)
    private String code;

    /**
     * Service name (QD2).
     * Descriptive name of the service.
     * Example: "Chup anh cuoi", "Ban nhac song", "Trang tri hoa"
     * Vietnamese: Ten dich vu
     */
    @NotBlank(message = "Ten dich vu khong duoc de trong")
    @Size(max = NAME_MAX_LENGTH, message = "Ten dich vu khong duoc vuot qua 255 ky tu")
    @Column(name = "name", nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    /**
     * List of UUIDs of staff members qualified to perform this service.
     * Used to suggest eligible staff when creating a booking assignment.
     * See bkg_booking_services.assigned_staff_ids for actual assignment.
     * Vietnamese: Danh sach nhan vien co chuyen mon phu hop
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "qualified_staff_ids", columnDefinition = "uuid[]")
    private UUID[] qualifiedStaffIds;

    /**
     * Unit price of the service (QD2).
     * Price per unit (hour, person, set, etc.).
     * Must be >= 0 (database constraint).
     * Vietnamese: Don gia
     */
    @NotNull(message = "Don gia khong duoc de trong")
    @DecimalMin(value = "0", message = "Don gia phai lon hon hoac bang 0")
    @Digits(integer = 13, fraction = 2, message = "Don gia khong hop le")
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Unit of measurement for the service (QD2).
     * Examples: "gio" (hour), "nguoi" (person), "bo" (set), "lan" (time)
     * Vietnamese: Don vi tinh
     */
    @Size(max = UNIT_MAX_LENGTH, message = "Don vi tinh khong duoc vuot qua 50 ky tu")
    @Column(name = "unit", length = UNIT_MAX_LENGTH)
    private String unit;

    /**
     * Description of the service.
     * Vietnamese: Mo ta dich vu
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * Path or URL to the service image.
     * Vietnamese: Duong dan hinh anh
     */
    @Size(max = 500, message = "Duong dan hinh anh khong duoc vuot qua 500 ky tu")
    @Column(name = "image_path", length = 500)
    private String imagePath;

    /**
     * Rating of the service (0.00–5.00).
     * Database constraint: chk_services_rating
     * Vietnamese: Danh gia dich vu
     */
    @DecimalMin(value = "0.0", message = "Danh gia phai >= 0")
    @DecimalMax(value = "5.0", message = "Danh gia phai <= 5")
    @Column(name = "rating", precision = 3, scale = 2)
    private java.math.BigDecimal rating;

    /**
     * CSS color value for the image border frame.
     * Vietnamese: Mau vien khung anh
     */
    @Size(max = 50, message = "Mau vien khong duoc vuot qua 50 ky tu")
    @Column(name = "border_color", length = 50)
    private String borderColor;

    // ==================== Status ====================

    /**
     * Whether this service is active.
     * Inactive services cannot be added to new bookings.
     */
    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    // ==================== Optimistic Locking ====================

    /**
     * Version number for optimistic locking.
     * Automatically incremented on each update.
     */
    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Integer version = 1;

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

    // ==================== Business Methods ====================

    /**
     * Checks if service is active and not deleted.
     *
     * @return true if service can be added to bookings
     */
    public boolean isAvailable() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if service is active and not deleted.
     * Alias for isAvailable() for consistency with other entities.
     *
     * @return true if service is active and not soft-deleted
     */
    public boolean isActiveAndNotDeleted() {
        return isAvailable();
    }

    /**
     * Checks if service is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this service.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted service.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates this service.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates this service without soft delete.
     * Service will still exist but cannot be added to new bookings.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Updates the unit price.
     * Price history is automatically logged via database trigger.
     *
     * @param newPrice the new unit price (must be >= 0)
     * @throws IllegalArgumentException if newPrice is null or negative
     */
    public void updateUnitPrice(BigDecimal newPrice) {
        if (newPrice == null) {
            throw new IllegalArgumentException("Don gia khong duoc de trong");
        }
        if (newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Don gia phai lon hon hoac bang 0");
        }
        this.unitPrice = newPrice;
    }

    /**
     * Calculates total price for a given quantity.
     *
     * @param quantity the quantity (must be > 0)
     * @return unitPrice * quantity
     * @throws IllegalArgumentException if quantity is <= 0
     */
    public BigDecimal calculateTotalPrice(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("So luong phai lon hon 0");
        }
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    /**
     * Gets formatted price with unit.
     *
     * @return formatted string like "500,000 VND/gio"
     */
    public String getFormattedPrice() {
        String priceStr = String.format("%,.0f VND", unitPrice);
        if (unit != null && !unit.isBlank()) {
            return priceStr + "/" + unit;
        }
        return priceStr;
    }

    /**
     * Gets display string.
     *
     * @return "code - name (unit)" format
     */
    public String getDisplayString() {
        StringBuilder sb = new StringBuilder();
        sb.append(code).append(" - ").append(name);
        if (unit != null && !unit.isBlank()) {
            sb.append(" (").append(unit).append(")");
        }
        return sb.toString();
    }

    /**
     * Checks if this service has a unit defined.
     *
     * @return true if unit is not null or blank
     */
    public boolean hasUnit() {
        return unit != null && !unit.isBlank();
    }

    /**
     * Checks if this service has an image.
     *
     * @return true if imagePath is not empty
     */
    public boolean hasImage() {
        return imagePath != null && !imagePath.isBlank();
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Initializes defaults before persist.
     */
    @PrePersist
    protected void onCreate() {
        initializeDefaults();
        validateUnitPrice();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validateUnitPrice();
    }

    /**
     * Initializes default values.
     */
    private void initializeDefaults() {
        if (isActive == null) {
            isActive = true;
        }
        if (version == null) {
            version = 1;
        }
    }

    /**
     * Validates unit price is non-negative.
     */
    private void validateUnitPrice() {
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Don gia phai lon hon hoac bang 0");
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new WeddingService with the required fields.
     *
     * @param tenant    the tenant
     * @param code      the service code
     * @param name      the service name
     * @param unitPrice the unit price
     * @return new WeddingService instance
     */
    public static WeddingService of(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return WeddingService.builder()
                .tenant(tenant)
                .code(code)
                .name(name)
                .unitPrice(unitPrice)
                .build();
    }

    /**
     * Creates a new WeddingService with all common fields.
     *
     * @param tenant    the tenant
     * @param code      the service code
     * @param name      the service name
     * @param unitPrice the unit price
     * @param unit      the unit of measurement
     * @return new WeddingService instance
     */
    public static WeddingService of(Tenant tenant, String code, String name,
                                    BigDecimal unitPrice, String unit) {
        return WeddingService.builder()
                .tenant(tenant)
                .code(code)
                .name(name)
                .unitPrice(unitPrice)
                .unit(unit)
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WeddingService that)) return false;
        return id != null && id.equals(that.id);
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
        return "WeddingService{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                ", unitPrice=" + unitPrice +
                ", unit='" + unit + '\'' +
                ", isActive=" + isActive +
                ", version=" + version +
                '}';
    }
}
