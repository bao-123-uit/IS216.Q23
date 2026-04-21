package com.goatweddings.modules.booking.entity;

import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * BookingFood entity representing food items in a booking.
 * Maps to table: bkg_booking_foods
 *
 * <p>This is a junction table between Booking and Food with additional fields:</p>
 * <ul>
 *   <li>unitPrice - snapshot of food price at booking time</li>
 *   <li>quantity - number of servings ordered</li>
 * </ul>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Unit price is captured at booking time (price snapshot)</li>
 *   <li>Quantity must be >= 1</li>
 *   <li>Total = unitPrice * quantity</li>
 *   <li>Same food cannot be added twice to same booking</li>
 * </ul>
 *
 * @see Booking
 * @see Food
 * @see <a href="goatweddings_schema.sql">Database Schema - bkg_booking_foods</a>
 */
@Entity
@Table(name = "bkg_booking_foods",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_booking_foods_booking_food",
                        columnNames = {"tenant_id", "booking_id", "food_id"})
        },
        indexes = {
                @Index(name = "idx_booking_foods_tenant_booking", columnList = "tenant_id, booking_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingFood {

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
     * The tenant this booking food belongs to.
     * Required for multi-tenant isolation.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_foods_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Booking Relationship ====================

    /**
     * The booking this food belongs to.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_foods_booking"))
    private Booking booking;

    /**
     * Direct access to booking ID without loading the Booking entity.
     */
    @Column(name = "booking_id", insertable = false, updatable = false)
    private UUID bookingId;

    // ==================== Food Relationship ====================

    /**
     * The food item ordered.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_foods_food"))
    private Food food;

    /**
     * Direct access to food ID without loading the Food entity.
     */
    @Column(name = "food_id", insertable = false, updatable = false)
    private UUID foodId;

    // ==================== Staff Assignment ====================

    /**
     * List of UUIDs of staff members assigned to prepare this food item.
     * Maps to cat_foods.qualified_staff_ids for skill matching.
     * Vietnamese: Danh sách nhân viên được phân công thực hiện món ăn
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "assigned_staff_ids", columnDefinition = "uuid[]")
    private UUID[] assignedStaffIds;

    // ==================== Review & Rating ====================

    /**
     * Customer rating for this food item (1–5).
     * NULL if the customer has not yet rated.
     * Database constraint: chk_booking_foods_rating
     * Vietnamese: Đánh giá chất lượng món ăn từ khách hàng
     */
    @Min(value = 1, message = "Đánh giá phải >= 1")
    @Max(value = 5, message = "Đánh giá phải <= 5")
    @Column(name = "rating")
    private Integer rating;

    /**
     * Customer comment for this food item.
     * Vietnamese: Nhận xét của khách hàng về món ăn
     */
    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    // ==================== Booking Food Data ====================

    /**
     * Unit price at booking time (price snapshot).
     * This captures the food price when the booking was created,
     * ensuring historical accuracy even if food prices change later.
     * Vietnamese: Đơn giá (tại thời điểm đặt)
     */
    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Quantity ordered.
     * Vietnamese: Số lượng
     */
    @NotNull(message = "Số lượng không được để trống")
    @Min(value = 1, message = "Số lượng phải ít nhất là 1")
    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    /**
     * Additional notes for this food item.
     * Vietnamese: Ghi chú
     */
    @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
    @Column(name = "notes", length = 500)
    private String notes;

    // ==================== Business Methods ====================

    /**
     * Calculates total amount for this food item.
     * Total = unitPrice * quantity
     *
     * @return total amount
     */
    public BigDecimal calculateTotal() {
        if (unitPrice == null || quantity == null) {
            return BigDecimal.ZERO;
        }
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    /**
     * Gets formatted total for display.
     *
     * @return formatted total with VND
     */
    public String getFormattedTotal() {
        return String.format("%,.0f VND", calculateTotal());
    }

    /**
     * Gets formatted unit price for display.
     *
     * @return formatted unit price with VND
     */
    public String getFormattedUnitPrice() {
        return String.format("%,.0f VND", unitPrice);
    }

    /**
     * Gets food name (if loaded).
     *
     * @return food name or null
     */
    public String getFoodName() {
        return food != null ? food.getName() : null;
    }

    /**
     * Gets food code (if loaded).
     *
     * @return food code or null
     */
    public String getFoodCode() {
        return food != null ? food.getCode() : null;
    }

    /**
     * Gets food category (if loaded).
     *
     * @return food category or null
     */
    public String getFoodCategory() {
        return food != null ? food.getCategory() : null;
    }

    /**
     * Gets display string.
     *
     * @return "food name x quantity = total" format
     */
    public String getDisplayString() {
        String name = getFoodName();
        return String.format("%s x %d = %s",
                name != null ? name : "?",
                quantity,
                getFormattedTotal());
    }

    /**
     * Updates quantity.
     *
     * @param newQuantity the new quantity (must be >= 1)
     * @throws IllegalArgumentException if quantity < 1
     */
    public void updateQuantity(int newQuantity) {
        if (newQuantity < 1) {
            throw new IllegalArgumentException("Số lượng phải ít nhất là 1");
        }
        this.quantity = newQuantity;
    }

    /**
     * Checks if price has changed from current food price.
     * Useful for notifying users about price changes.
     *
     * @return true if snapshot price differs from current food price
     */
    public boolean hasPriceChanged() {
        if (food == null || food.getUnitPrice() == null) {
            return false;
        }
        return unitPrice.compareTo(food.getUnitPrice()) != 0;
    }

    /**
     * Gets price difference from current food price.
     *
     * @return difference (positive if food price increased)
     */
    public BigDecimal getPriceDifference() {
        if (food == null || food.getUnitPrice() == null) {
            return BigDecimal.ZERO;
        }
        return food.getUnitPrice().subtract(unitPrice);
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Validates before persist.
     */
    @PrePersist
    protected void onCreate() {
        validateData();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validateData();
    }

    /**
     * Validates booking food data.
     */
    private void validateData() {
        if (quantity != null && quantity < 1) {
            throw new IllegalStateException("Số lượng phải ít nhất là 1");
        }
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Đơn giá phải >= 0");
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new BookingFood with price snapshot from current food price.
     *
     * @param tenant   the tenant
     * @param booking  the booking
     * @param food     the food item
     * @param quantity the quantity
     * @return new BookingFood instance with captured price
     */
    public static BookingFood of(Tenant tenant, Booking booking, Food food, int quantity) {
        return BookingFood.builder()
                .tenant(tenant)
                .booking(booking)
                .food(food)
                .unitPrice(food.getUnitPrice()) // Capture current price
                .quantity(quantity)
                .build();
    }

    /**
     * Creates a new BookingFood with custom unit price.
     *
     * @param tenant    the tenant
     * @param booking   the booking
     * @param food      the food item
     * @param unitPrice the unit price (override)
     * @param quantity  the quantity
     * @return new BookingFood instance
     */
    public static BookingFood of(Tenant tenant, Booking booking, Food food,
                                  BigDecimal unitPrice, int quantity) {
        return BookingFood.builder()
                .tenant(tenant)
                .booking(booking)
                .food(food)
                .unitPrice(unitPrice)
                .quantity(quantity)
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BookingFood that)) return false;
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
        return "BookingFood{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", bookingId=" + bookingId +
                ", foodId=" + foodId +
                ", unitPrice=" + unitPrice +
                ", quantity=" + quantity +
                '}';
    }
}
