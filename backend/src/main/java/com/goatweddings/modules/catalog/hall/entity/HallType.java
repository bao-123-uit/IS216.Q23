package com.goatweddings.modules.catalog.hall.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * HallType entity representing types of wedding halls.
 * Maps to table: cat_hall_types
 *
 * <p>Implements QD1 (Quy Định 1): Hall type classification with minimum table prices.</p>
 *
 * <p>Valid hall type codes (QD1):</p>
 * <ul>
 *   <li>A - Loại A (min price: 1,000,000 VND)</li>
 *   <li>B - Loại B (min price: 1,100,000 VND)</li>
 *   <li>C - Loại C (min price: 1,200,000 VND)</li>
 *   <li>D - Loại D (min price: 1,400,000 VND)</li>
 *   <li>E - Loại E (min price: 1,600,000 VND)</li>
 * </ul>
 *
 * <p>The minimum table price determines the base cost per table for weddings
 * held in halls of this type. This is used in invoice calculations.</p>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Multi-tenant isolation via tenant_id</li>
 *   <li>Soft delete support (deleted_at)</li>
 *   <li>Optimistic locking (version)</li>
 *   <li>Price history tracking via database trigger</li>
 * </ul>
 *
 * @see Hall
 * @see Tenant
 * @see <a href="goatweddings_schema.sql">Database Schema - cat_hall_types</a>
 */
@Entity
@Table(name = "cat_hall_types",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_hall_types_tenant_code", columnNames = {"tenant_id", "code"})
        },
        indexes = {
                @Index(name = "idx_hall_types_tenant_active", columnList = "tenant_id, is_active")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallType {

    // ==================== Hall Type Codes (QD1) ====================

    /**
     * Hall type code A (QD1).
     */
    public static final String CODE_A = "A";

    /**
     * Hall type code B (QD1).
     */
    public static final String CODE_B = "B";

    /**
     * Hall type code C (QD1).
     */
    public static final String CODE_C = "C";

    /**
     * Hall type code D (QD1).
     */
    public static final String CODE_D = "D";

    /**
     * Hall type code E (QD1).
     */
    public static final String CODE_E = "E";

    /**
     * List of valid hall type codes as defined in QD1.
     */
    public static final List<String> VALID_CODES = List.of(CODE_A, CODE_B, CODE_C, CODE_D, CODE_E);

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
     * The tenant this hall type belongs to.
     * Required - each hall type is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_hall_types_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     * Useful for queries and tenant context.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Hall Type Data (QD1) ====================

    /**
     * Hall type code (QD1).
     * Must be one of: A, B, C, D, E.
     * Unique within the tenant.
     * Vietnamese: Mã loại sảnh
     */
    @NotBlank(message = "Mã loại sảnh không được để trống")
    @Size(max = 10, message = "Mã loại sảnh không được vượt quá 10 ký tự")
    @Pattern(regexp = "^[A-E]$", message = "Mã loại sảnh phải là A, B, C, D hoặc E")
    @Column(name = "code", nullable = false, length = 10)
    private String code;

    /**
     * Display name of the hall type.
     * Vietnamese: Tên loại sảnh (e.g., "Loại A", "Loại B")
     */
    @NotBlank(message = "Tên loại sảnh không được để trống")
    @Size(max = 100, message = "Tên loại sảnh không được vượt quá 100 ký tự")
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /**
     * Minimum price per table for this hall type (QD1).
     * This is the base cost per table used in invoice calculations.
     * Must be greater than 0.
     * Vietnamese: Đơn giá bàn tối thiểu
     *
     * <p>Default values per code (QD1):</p>
     * <ul>
     *   <li>A: 1,000,000 VND</li>
     *   <li>B: 1,100,000 VND</li>
     *   <li>C: 1,200,000 VND</li>
     *   <li>D: 1,400,000 VND</li>
     *   <li>E: 1,600,000 VND</li>
     * </ul>
     */
    @NotNull(message = "Đơn giá bàn tối thiểu không được để trống")
    @DecimalMin(value = "0.01", message = "Đơn giá bàn tối thiểu phải lớn hơn 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá bàn tối thiểu không hợp lệ")
    @Column(name = "min_table_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal minTablePrice;

    // ==================== Status ====================

    /**
     * Whether this hall type is active.
     * Inactive hall types cannot be assigned to new halls.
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

    // ==================== Relationships ====================

    /**
     * Halls belonging to this hall type.
     * Lazy loaded to avoid N+1 queries.
     */
    @OneToMany(mappedBy = "hallType", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Hall> halls = new ArrayList<>();

    // ==================== Business Methods ====================

    /**
     * Checks if hall type is active and not deleted.
     *
     * @return true if hall type can be used
     */
    public boolean isActiveAndNotDeleted() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if hall type is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this hall type.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted hall type.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates this hall type.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates this hall type without soft delete.
     * Halls with this type will still exist but new halls cannot use it.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Updates the minimum table price (QD1).
     * Price history is automatically tracked by database trigger.
     *
     * @param newPrice the new minimum price (must be > 0)
     * @throws IllegalArgumentException if price is null or <= 0
     */
    public void updateMinTablePrice(BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Đơn giá bàn tối thiểu phải lớn hơn 0");
        }
        this.minTablePrice = newPrice;
    }

    /**
     * Checks if the code is valid according to QD1.
     *
     * @param code the code to validate
     * @return true if code is A, B, C, D, or E
     */
    public static boolean isValidCode(String code) {
        return code != null && VALID_CODES.contains(code.toUpperCase());
    }

    /**
     * Gets formatted display string.
     *
     * @return "name (code) - min price" format
     */
    public String getDisplayString() {
        return String.format("%s (%s) - %,.0f VND", name, code, minTablePrice);
    }

    /**
     * Gets formatted price for display.
     *
     * @return price formatted with thousand separators
     */
    public String getFormattedPrice() {
        return String.format("%,.0f VND", minTablePrice);
    }

    /**
     * Gets the number of halls using this type.
     *
     * @return count of halls
     */
    public int getHallCount() {
        return halls != null ? halls.size() : 0;
    }

    /**
     * Checks if this hall type has any halls assigned.
     *
     * @return true if there are halls using this type
     */
    public boolean hasHalls() {
        return halls != null && !halls.isEmpty();
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Normalizes code to uppercase before persist.
     */
    @PrePersist
    protected void onCreate() {
        normalizeCode();
        validateCode();
        initializeDefaults();
    }

    /**
     * Normalizes code to uppercase before update.
     */
    @PreUpdate
    protected void onUpdate() {
        normalizeCode();
        validateCode();
    }

    /**
     * Normalizes hall type code to uppercase.
     */
    private void normalizeCode() {
        if (code != null) {
            code = code.toUpperCase().trim();
        }
    }

    /**
     * Validates that code is one of the valid QD1 codes.
     */
    private void validateCode() {
        if (code != null && !VALID_CODES.contains(code)) {
            throw new IllegalStateException(
                    "Mã loại sảnh không hợp lệ: " + code + ". Phải là một trong: " + VALID_CODES);
        }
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
        if (name == null && code != null) {
            name = "Loại " + code;
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new HallType with the given code and price.
     *
     * @param tenant        the tenant
     * @param code          the hall type code (A-E)
     * @param minTablePrice the minimum price per table
     * @return new HallType instance
     */
    public static HallType of(Tenant tenant, String code, BigDecimal minTablePrice) {
        return HallType.builder()
                .tenant(tenant)
                .code(code.toUpperCase())
                .name("Loại " + code.toUpperCase())
                .minTablePrice(minTablePrice)
                .build();
    }

    /**
     * Creates a new HallType with the given code, name, and price.
     *
     * @param tenant        the tenant
     * @param code          the hall type code (A-E)
     * @param name          the display name
     * @param minTablePrice the minimum price per table
     * @return new HallType instance
     */
    public static HallType of(Tenant tenant, String code, String name, BigDecimal minTablePrice) {
        return HallType.builder()
                .tenant(tenant)
                .code(code.toUpperCase())
                .name(name)
                .minTablePrice(minTablePrice)
                .build();
    }

    /**
     * Creates default hall types for a tenant (QD1).
     *
     * @param tenant the tenant
     * @return list of 5 hall types (A-E) with default prices
     */
    public static List<HallType> createDefaultTypes(Tenant tenant) {
        return List.of(
                of(tenant, CODE_A, new BigDecimal("1000000")),
                of(tenant, CODE_B, new BigDecimal("1100000")),
                of(tenant, CODE_C, new BigDecimal("1200000")),
                of(tenant, CODE_D, new BigDecimal("1400000")),
                of(tenant, CODE_E, new BigDecimal("1600000"))
        );
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HallType hallType)) return false;
        return id != null && id.equals(hallType.id);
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
        return "HallType{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                ", minTablePrice=" + minTablePrice +
                ", isActive=" + isActive +
                ", version=" + version +
                '}';
    }
}
