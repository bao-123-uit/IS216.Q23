package com.goatweddings.modules.catalog.food.entity;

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
import java.util.List;
import java.util.UUID;

/**
 * Food entity representing food items in the catalog.
 * Maps to table: cat_foods
 *
 * <p>Implements QD2 (Quy Định 2): Food catalog with up to 100 items per tenant.</p>
 *
 * <p>Food categories (QD2):</p>
 * <ul>
 *   <li>APPETIZER - Khai vị</li>
 *   <li>MAIN_COURSE - Món chính</li>
 *   <li>DESSERT - Tráng miệng</li>
 *   <li>BEVERAGE - Đồ uống</li>
 * </ul>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Multi-tenant isolation via tenant_id</li>
 *   <li>Unique code within tenant</li>
 *   <li>Category classification</li>
 *   <li>Soft delete support (deleted_at)</li>
 *   <li>Optimistic locking (version)</li>
 *   <li>Price history tracking via database trigger</li>
 * </ul>
 *
 * @see Tenant
 * @see FoodCategory
 * @see <a href="goatweddings_schema.sql">Database Schema - cat_foods</a>
 */
@Entity
@Table(name = "cat_foods",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_foods_tenant_code", columnNames = {"tenant_id", "code"})
        },
        indexes = {
                @Index(name = "idx_foods_tenant_active", columnList = "tenant_id, is_active"),
                @Index(name = "idx_foods_tenant_category", columnList = "tenant_id, category")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Food {

    // ==================== Food Categories (QD2) ====================

    /**
     * Category: Appetizer (Khai vị).
     */
    public static final String CATEGORY_APPETIZER = "APPETIZER";

    /**
     * Category: Main Course (Món chính).
     */
    public static final String CATEGORY_MAIN_COURSE = "MAIN_COURSE";

    /**
     * Category: Dessert (Tráng miệng).
     */
    public static final String CATEGORY_DESSERT = "DESSERT";

    /**
     * Category: Beverage (Đồ uống).
     */
    public static final String CATEGORY_BEVERAGE = "BEVERAGE";

    /**
     * List of valid food categories as defined in QD2.
     */
    public static final List<String> VALID_CATEGORIES = List.of(
            CATEGORY_APPETIZER,
            CATEGORY_MAIN_COURSE,
            CATEGORY_DESSERT,
            CATEGORY_BEVERAGE
    );

    /**
     * Maximum number of food items per tenant (QD2).
     */
    public static final int MAX_FOODS_PER_TENANT = 100;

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
     * The tenant this food belongs to.
     * Required - each food item is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_foods_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     * Useful for queries and tenant context.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Food Data (QD2) ====================

    /**
     * Food item code (QD2).
     * Unique within the tenant.
     * Vietnamese: Mã món ăn
     */
    @NotBlank(message = "Mã món ăn không được để trống")
    @Size(max = 50, message = "Mã món ăn không được vượt quá 50 ký tự")
    @Column(name = "code", nullable = false, length = 50)
    private String code;

    /**
     * Food item name (QD2).
     * Vietnamese: Tên món ăn
     */
    @NotBlank(message = "Tên món ăn không được để trống")
    @Size(max = 255, message = "Tên món ăn không được vượt quá 255 ký tự")
    @Column(name = "name", nullable = false, length = 255)
    private String name;

    /**
     * List of UUIDs of staff members qualified to prepare this food item.
     * Used to suggest eligible staff when creating a booking assignment.
     * See bkg_booking_foods.assigned_staff_ids for actual assignment.
     * Vietnamese: Danh sách nhân viên có chuyên môn phù hợp
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "qualified_staff_ids", columnDefinition = "uuid[]")
    private UUID[] qualifiedStaffIds;

    /**
     * Unit price of the food item (QD2).
     * Must be >= 0 (database constraint).
     * Vietnamese: Đơn giá
     */
    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Food category (QD2).
     * One of: APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE.
     * Vietnamese: Phân loại (Khai vị, Món chính, Tráng miệng, Đồ uống)
     */
    @Size(max = 100, message = "Phân loại không được vượt quá 100 ký tự")
    @Column(name = "category", length = 100)
    private String category;

    /**
     * Path to the food image.
     * Stored relative to the upload directory.
     * Vietnamese: Đường dẫn hình ảnh
     */
    @Size(max = 500, message = "Đường dẫn hình ảnh không được vượt quá 500 ký tự")
    @Column(name = "image_path", length = 500)
    private String imagePath;

    /**
     * Rating of the food item (0.00–5.00).
     * Database constraint: chk_foods_rating
     * Vietnamese: Đánh giá món ăn
     */
    @DecimalMin(value = "0.0", message = "Đánh giá phải >= 0")
    @DecimalMax(value = "5.0", message = "Đánh giá phải <= 5")
    @Column(name = "rating", precision = 3, scale = 2)
    private BigDecimal rating;

    /**
     * Border color for the food card display.
     * Stored as CSS color value (e.g., "#e5e7eb").
     * Vietnamese: Màu viền thẻ
     */
    @Size(max = 50, message = "Màu viền không được vượt quá 50 ký tự")
    @Column(name = "border_color", length = 50)
    private String borderColor;

    // ==================== Status ====================

    /**
     * Whether this food item is active.
     * Inactive items cannot be added to new bookings.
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
     * Checks if food item is active and not deleted.
     *
     * @return true if food can be added to bookings
     */
    public boolean isAvailable() {
        return Boolean.TRUE.equals(isActive) && deletedAt == null;
    }

    /**
     * Checks if food item is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this food item.
     * Sets deletedAt to current time and deactivates.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
        this.isActive = false;
    }

    /**
     * Restores a soft-deleted food item.
     * Clears deletedAt and activates.
     */
    public void restore() {
        this.deletedAt = null;
        this.isActive = true;
    }

    /**
     * Activates this food item.
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * Deactivates this food item without soft delete.
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * Updates the unit price.
     * Price history is automatically tracked by database trigger.
     *
     * @param newPrice the new unit price (must be >= 0)
     * @throws IllegalArgumentException if price is null or negative
     */
    public void updateUnitPrice(BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Đơn giá phải >= 0");
        }
        this.unitPrice = newPrice;
    }

    /**
     * Changes the category.
     *
     * @param newCategory the new category
     * @throws IllegalArgumentException if category is invalid
     */
    public void changeCategory(String newCategory) {
        if (newCategory != null && !VALID_CATEGORIES.contains(newCategory.toUpperCase())) {
            throw new IllegalArgumentException(
                    "Phân loại không hợp lệ: " + newCategory + ". Phải là một trong: " + VALID_CATEGORIES);
        }
        this.category = newCategory != null ? newCategory.toUpperCase() : null;
    }

    /**
     * Checks if the category is valid.
     *
     * @param category the category to validate
     * @return true if category is valid or null
     */
    public static boolean isValidCategory(String category) {
        return category == null || VALID_CATEGORIES.contains(category.toUpperCase());
    }

    /**
     * Gets the category display name in Vietnamese.
     *
     * @return Vietnamese category name
     */
    public String getCategoryDisplayName() {
        if (category == null) {
            return "Chưa phân loại";
        }
        return switch (category.toUpperCase()) {
            case CATEGORY_APPETIZER -> "Khai vị";
            case CATEGORY_MAIN_COURSE -> "Món chính";
            case CATEGORY_DESSERT -> "Tráng miệng";
            case CATEGORY_BEVERAGE -> "Đồ uống";
            default -> category;
        };
    }

    /**
     * Gets formatted display string.
     *
     * @return "code - name (category) - price" format
     */
    public String getDisplayString() {
        return String.format("%s - %s (%s) - %,.0f VND",
                code, name, getCategoryDisplayName(), unitPrice);
    }

    /**
     * Gets formatted price for display.
     *
     * @return price formatted with thousand separators
     */
    public String getFormattedPrice() {
        return String.format("%,.0f VND", unitPrice);
    }

    /**
     * Checks if this food has an image.
     *
     * @return true if imagePath is not empty
     */
    public boolean hasImage() {
        return imagePath != null && !imagePath.isBlank();
    }

    /**
     * Checks if this is an appetizer.
     *
     * @return true if category is APPETIZER
     */
    public boolean isAppetizer() {
        return CATEGORY_APPETIZER.equalsIgnoreCase(category);
    }

    /**
     * Checks if this is a main course.
     *
     * @return true if category is MAIN_COURSE
     */
    public boolean isMainCourse() {
        return CATEGORY_MAIN_COURSE.equalsIgnoreCase(category);
    }

    /**
     * Checks if this is a dessert.
     *
     * @return true if category is DESSERT
     */
    public boolean isDessert() {
        return CATEGORY_DESSERT.equalsIgnoreCase(category);
    }

    /**
     * Checks if this is a beverage.
     *
     * @return true if category is BEVERAGE
     */
    public boolean isBeverage() {
        return CATEGORY_BEVERAGE.equalsIgnoreCase(category);
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Normalizes data before persist.
     */
    @PrePersist
    protected void onCreate() {
        normalizeCode();
        normalizeCategory();
        initializeDefaults();
        validatePrice();
    }

    /**
     * Normalizes data before update.
     */
    @PreUpdate
    protected void onUpdate() {
        normalizeCode();
        normalizeCategory();
        validatePrice();
    }

    /**
     * Normalizes food code to uppercase and trims.
     */
    private void normalizeCode() {
        if (code != null) {
            code = code.toUpperCase().trim();
        }
    }

    /**
     * Normalizes category to uppercase.
     */
    private void normalizeCategory() {
        if (category != null) {
            category = category.toUpperCase().trim();
        }
    }

    /**
     * Validates that price is non-negative.
     */
    private void validatePrice() {
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Đơn giá phải >= 0");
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
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new Food with required fields.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @return new Food instance
     */
    public static Food of(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return Food.builder()
                .tenant(tenant)
                .code(code.toUpperCase())
                .name(name)
                .unitPrice(unitPrice)
                .build();
    }

    /**
     * Creates a new Food with category.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @param category  the category
     * @return new Food instance
     */
    public static Food of(Tenant tenant, String code, String name,
                          BigDecimal unitPrice, String category) {
        return Food.builder()
                .tenant(tenant)
                .code(code.toUpperCase())
                .name(name)
                .unitPrice(unitPrice)
                .category(category != null ? category.toUpperCase() : null)
                .build();
    }

    /**
     * Creates an appetizer food item.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @return new Food instance with APPETIZER category
     */
    public static Food appetizer(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return of(tenant, code, name, unitPrice, CATEGORY_APPETIZER);
    }

    /**
     * Creates a main course food item.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @return new Food instance with MAIN_COURSE category
     */
    public static Food mainCourse(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return of(tenant, code, name, unitPrice, CATEGORY_MAIN_COURSE);
    }

    /**
     * Creates a dessert food item.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @return new Food instance with DESSERT category
     */
    public static Food dessert(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return of(tenant, code, name, unitPrice, CATEGORY_DESSERT);
    }

    /**
     * Creates a beverage food item.
     *
     * @param tenant    the tenant
     * @param code      the food code
     * @param name      the food name
     * @param unitPrice the unit price
     * @return new Food instance with BEVERAGE category
     */
    public static Food beverage(Tenant tenant, String code, String name, BigDecimal unitPrice) {
        return of(tenant, code, name, unitPrice, CATEGORY_BEVERAGE);
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Food food)) return false;
        return id != null && id.equals(food.id);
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
        return "Food{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                ", unitPrice=" + unitPrice +
                ", category='" + category + '\'' +
                ", isActive=" + isActive +
                ", version=" + version +
                '}';
    }
}
