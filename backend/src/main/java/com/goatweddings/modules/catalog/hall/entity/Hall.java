package com.goatweddings.modules.catalog.hall.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Hall entity representing wedding halls.
 * Maps to table: cat_halls
 *
 * <p>Implements BM1 (Biểu Mẫu 1): Wedding hall management with hall types.</p>
 *
 * <p>Each hall belongs to a specific hall type (QD1) which determines
 * the minimum table price for weddings held in this hall.</p>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Multi-tenant isolation via tenant_id</li>
 *   <li>Hall type classification (QD1)</li>
 *   <li>Maximum table capacity (1-500)</li>
 *   <li>Soft delete support (deleted_at)</li>
 *   <li>Optimistic locking (version)</li>
 *   <li>Audit trail (created_by, created_at, updated_at)</li>
 * </ul>
 *
 * @see HallType
 * @see Tenant
 * @see <a href="goatweddings_schema.sql">Database Schema - cat_halls</a>
 */
@Entity
@Table(name = "cat_halls",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_halls_tenant_name", columnNames = {"tenant_id", "name"})
        },
        indexes = {
                @Index(name = "idx_halls_tenant_type", columnList = "tenant_id, hall_type_id"),
                @Index(name = "idx_halls_tenant_active", columnList = "tenant_id, is_active")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Hall {

    // ==================== Constants ====================

    /**
     * Minimum allowed tables per hall.
     */
    public static final int MIN_TABLES = 1;

    /**
     * Maximum allowed tables per hall (BM1 constraint).
     */
    public static final int MAX_TABLES = 500;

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
     * The tenant this hall belongs to.
     * Required - each hall is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_halls_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     * Useful for queries and tenant context.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Hall Type Relationship (QD1) ====================

    /**
     * The type of this hall (QD1).
     * Determines the minimum table price for weddings.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hall_type_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_halls_type"))
    private HallType hallType;

    /**
     * Direct access to hall type ID without loading the HallType entity.
     */
    @Column(name = "hall_type_id", insertable = false, updatable = false)
    private UUID hallTypeId;

    // ==================== Hall Data (BM1) ====================

    /**
     * Hall name (BM1).
     * Must be unique within the tenant.
     * Vietnamese: Tên sảnh
     */
    @NotBlank(message = "Tên sảnh không được để trống")
    @Size(max = 255, message = "Tên sảnh không được vượt quá 255 ký tự")
    @Column(name = "name", nullable = false, length = 255)
    private String name;

    /**
     * Maximum number of tables the hall can accommodate (BM1).
     * Must be between 1 and 500 (database constraint).
     * Vietnamese: Số bàn tối đa
     */
    @NotNull(message = "Số bàn tối đa không được để trống")
    @Min(value = 1, message = "Số bàn tối đa phải ít nhất là 1")
    @Max(value = 500, message = "Số bàn tối đa không được vượt quá 500")
    @Column(name = "max_tables", nullable = false)
    private Integer maxTables;

    /**
     * Description of the hall.
     * Vietnamese: Mô tả sảnh
     */
    @Size(max = 2000, message = "Mô tả không được vượt quá 2000 ký tự")
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * Path to the hall image.
     * Stored relative to the upload directory.
     * Vietnamese: Đường dẫn hình ảnh
     */
    @Size(max = 500, message = "Đường dẫn hình ảnh không được vượt quá 500 ký tự")
    @Column(name = "image_path", length = 500)
    private String imagePath;

    /**
     * Border color for the hall card display.
     * Stored as CSS color value (e.g., "#e5e7eb").
     * Vietnamese: Màu viền thẻ
     */
    @Size(max = 50, message = "Màu viền không được vượt quá 50 ký tự")
    @Column(name = "border_color", length = 50)
    private String borderColor;

    /**
     * UUIDs of staff members designated for this hall's service.
     * Used to suggest eligible staff when creating bookings.
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "qualified_staff_ids", columnDefinition = "uuid[]")
    private UUID[] qualifiedStaffIds;

    /**
     * Average rating of this hall (0.00 – 5.00).
     */
    @Column(name = "rating", precision = 3, scale = 2)
    private BigDecimal rating;

    // ==================== Status ====================

    /**
     * Whether this hall is active.
     * Inactive halls cannot be booked for new weddings.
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
     * User who created this hall.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by",
            foreignKey = @ForeignKey(name = "fk_halls_created_by"))
    private User createdBy;

    /**
     * Direct access to created by user ID.
     */
    @Column(name = "created_by", insertable = false, updatable = false)
    private UUID createdById;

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
     * Checks if hall is active and not deleted.
     *
     * @return true if hall can be booked
     */
    public boolean isAvailable() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if hall is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this hall.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted hall.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates this hall.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates this hall without soft delete.
     * Hall will still exist but cannot be booked.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Checks if the given number of tables can be accommodated.
     *
     * @param tableCount the number of tables to check
     * @return true if tableCount <= maxTables
     */
    public boolean canAccommodateTables(int tableCount) {
        return tableCount > 0 && tableCount <= maxTables;
    }

    /**
     * Updates the maximum tables capacity.
     *
     * @param newMaxTables the new maximum (1-500)
     * @throws IllegalArgumentException if newMaxTables is out of range
     */
    public void updateMaxTables(int newMaxTables) {
        if (newMaxTables < MIN_TABLES || newMaxTables > MAX_TABLES) {
            throw new IllegalArgumentException(
                    String.format("Số bàn tối đa phải từ %d đến %d", MIN_TABLES, MAX_TABLES));
        }
        this.maxTables = newMaxTables;
    }

    /**
     * Changes the hall type.
     *
     * @param newHallType the new hall type
     * @throws IllegalArgumentException if hallType is null or inactive
     */
    public void changeHallType(HallType newHallType) {
        if (newHallType == null) {
            throw new IllegalArgumentException("Loại sảnh không được để trống");
        }
        if (!newHallType.isActiveAndNotDeleted()) {
            throw new IllegalArgumentException("Loại sảnh không còn hoạt động");
        }
        this.hallType = newHallType;
    }

    /**
     * Gets the hall type code.
     *
     * @return the hall type code (A-E) or null if not loaded
     */
    public String getHallTypeCode() {
        return hallType != null ? hallType.getCode() : null;
    }

    /**
     * Gets the hall type name.
     *
     * @return the hall type name or null if not loaded
     */
    public String getHallTypeName() {
        return hallType != null ? hallType.getName() : null;
    }

    /**
     * Gets formatted display string.
     *
     * @return "name (hall type code) - max tables bàn" format
     */
    public String getDisplayString() {
        String typeCode = getHallTypeCode();
        return String.format("%s (%s) - %d bàn", name,
                typeCode != null ? typeCode : "?", maxTables);
    }

    /**
     * Checks if this hall has an image.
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
        validateMaxTables();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validateMaxTables();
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
     * Validates max tables is within allowed range.
     */
    private void validateMaxTables() {
        if (maxTables != null && (maxTables < MIN_TABLES || maxTables > MAX_TABLES)) {
            throw new IllegalStateException(
                    String.format("Số bàn tối đa phải từ %d đến %d", MIN_TABLES, MAX_TABLES));
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new Hall with the required fields.
     *
     * @param tenant    the tenant
     * @param hallType  the hall type
     * @param name      the hall name
     * @param maxTables the maximum tables
     * @return new Hall instance
     */
    public static Hall of(Tenant tenant, HallType hallType, String name, int maxTables) {
        return Hall.builder()
                .tenant(tenant)
                .hallType(hallType)
                .name(name)
                .maxTables(maxTables)
                .build();
    }

    /**
     * Creates a new Hall with all common fields.
     *
     * @param tenant      the tenant
     * @param hallType    the hall type
     * @param name        the hall name
     * @param maxTables   the maximum tables
     * @param description the description
     * @return new Hall instance
     */
    public static Hall of(Tenant tenant, HallType hallType, String name,
                          int maxTables, String description) {
        return Hall.builder()
                .tenant(tenant)
                .hallType(hallType)
                .name(name)
                .maxTables(maxTables)
                .description(description)
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Hall hall)) return false;
        return id != null && id.equals(hall.id);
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
        return "Hall{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", hallTypeId=" + hallTypeId +
                ", name='" + name + '\'' +
                ", maxTables=" + maxTables +
                ", isActive=" + isActive +
                ", version=" + version +
                '}';
    }
}
