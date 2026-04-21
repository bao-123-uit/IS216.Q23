package com.goatweddings.modules.booking.entity;

import com.goatweddings.modules.catalog.service.entity.WeddingService;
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
 * BookingService entity representing services in a booking.
 * Maps to table: bkg_booking_services
 *
 * <p>This is a junction table between Booking and WeddingService with additional fields:</p>
 * <ul>
 *   <li>unitPrice - snapshot of service price at booking time</li>
 *   <li>quantity - number of units ordered</li>
 * </ul>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Unit price is captured at booking time (price snapshot)</li>
 *   <li>Quantity must be >= 1</li>
 *   <li>Total = unitPrice * quantity</li>
 *   <li>Same service cannot be added twice to same booking</li>
 * </ul>
 *
 * @see Booking
 * @see WeddingService
 * @see <a href="goatweddings_schema.sql">Database Schema - bkg_booking_services</a>
 */
@Entity
@Table(name = "bkg_booking_services",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_booking_services_booking_service",
                        columnNames = {"tenant_id", "booking_id", "service_id"})
        },
        indexes = {
                @Index(name = "idx_booking_services_tenant_booking", columnList = "tenant_id, booking_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingService {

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
     * The tenant this booking service belongs to.
     * Required for multi-tenant isolation.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_services_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Booking Relationship ====================

    /**
     * The booking this service belongs to.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_services_booking"))
    private Booking booking;

    /**
     * Direct access to booking ID without loading the Booking entity.
     */
    @Column(name = "booking_id", insertable = false, updatable = false)
    private UUID bookingId;

    // ==================== WeddingService Relationship ====================

    /**
     * The wedding service ordered.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_booking_services_service"))
    private WeddingService weddingService;

    /**
     * Direct access to service ID without loading the WeddingService entity.
     */
    @Column(name = "service_id", insertable = false, updatable = false)
    private UUID serviceId;

    // ==================== Staff Assignment ====================

    /**
     * List of UUIDs of staff members assigned to perform this service.
     * Maps to cat_services.qualified_staff_ids for skill matching.
     * Vietnamese: Danh sách nhân viên được phân công
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "assigned_staff_ids", columnDefinition = "uuid[]")
    private UUID[] assignedStaffIds;

    // ==================== Review & Rating ====================

    /**
     * Customer rating for this service (1–5).
     * NULL if the customer has not yet rated.
     * Database constraint: chk_booking_services_rating
     * Vietnamese: Đánh giá dịch vụ từ khách hàng
     */
    @Min(value = 1, message = "Đánh giá phải >= 1")
    @Max(value = 5, message = "Đánh giá phải <= 5")
    @Column(name = "service_rating")
    private Integer serviceRating;

    /**
     * Customer comment for this service.
     * Vietnamese: Nhận xét của khách hàng
     */
    @Column(name = "service_comment", columnDefinition = "TEXT")
    private String serviceComment;

    /**
     * Detailed per-staff ratings stored as JSONB.
     * Format: [{"staffId": "uuid", "rating": 4, "comment": "Tốt"}]
     * Vietnamese: Đánh giá chi tiết từng nhân viên
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "staff_ratings", columnDefinition = "jsonb")
    private String staffRatings;

    // ==================== Booking Service Data ====================

    /**
     * Unit price at booking time (price snapshot).
     * This captures the service price when the booking was created,
     * ensuring historical accuracy even if service prices change later.
     * Vietnamese: Đơn giá (tại thời điểm đặt)
     */
    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Quantity ordered (e.g., hours, persons, sets).
     * Vietnamese: Số lượng
     */
    @NotNull(message = "Số lượng không được để trống")
    @Min(value = 1, message = "Số lượng phải ít nhất là 1")
    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    /**
     * Additional notes for this service item.
     * Vietnamese: Ghi chú
     */
    @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
    @Column(name = "notes", length = 500)
    private String notes;

    // ==================== Audit Fields ====================

    // ==================== Business Methods ====================

    /**
     * Calculates total amount for this service item.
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
        if (unitPrice == null) {
            return "0 VND";
        }
        String unit = getServiceUnit();
        if (unit != null && !unit.isBlank()) {
            return String.format("%,.0f VND/%s", unitPrice, unit);
        }
        return String.format("%,.0f VND", unitPrice);
    }

    /**
     * Gets service name (if loaded).
     *
     * @return service name or null
     */
    public String getServiceName() {
        return weddingService != null ? weddingService.getName() : null;
    }

    /**
     * Gets service code (if loaded).
     *
     * @return service code or null
     */
    public String getServiceCode() {
        return weddingService != null ? weddingService.getCode() : null;
    }

    /**
     * Gets service unit (if loaded).
     *
     * @return service unit or null
     */
    public String getServiceUnit() {
        return weddingService != null ? weddingService.getUnit() : null;
    }

    /**
     * Gets display string.
     *
     * @return "service name x quantity unit = total" format
     */
    public String getDisplayString() {
        String name = getServiceName();
        String unit = getServiceUnit();
        String unitDisplay = (unit != null && !unit.isBlank()) ? " " + unit : "";
        return String.format("%s x %d%s = %s",
                name != null ? name : "?",
                quantity,
                unitDisplay,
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
     * Checks if price has changed from current service price.
     * Useful for notifying users about price changes.
     *
     * @return true if snapshot price differs from current service price
     */
    public boolean hasPriceChanged() {
        if (weddingService == null || weddingService.getUnitPrice() == null) {
            return false;
        }
        return unitPrice.compareTo(weddingService.getUnitPrice()) != 0;
    }

    /**
     * Gets price difference from current service price.
     *
     * @return difference (positive if service price increased)
     */
    public BigDecimal getPriceDifference() {
        if (weddingService == null || weddingService.getUnitPrice() == null) {
            return BigDecimal.ZERO;
        }
        return weddingService.getUnitPrice().subtract(unitPrice);
    }

    /**
     * Gets quantity with unit display.
     *
     * @return "quantity unit" (e.g., "3 giờ", "2 người")
     */
    public String getQuantityWithUnit() {
        String unit = getServiceUnit();
        if (unit != null && !unit.isBlank()) {
            return quantity + " " + unit;
        }
        return String.valueOf(quantity);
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
     * Validates booking service data.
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
     * Creates a new BookingService with price snapshot from current service price.
     *
     * @param tenant         the tenant
     * @param booking        the booking
     * @param weddingService the wedding service
     * @param quantity       the quantity
     * @return new BookingService instance with captured price
     */
    public static BookingService of(Tenant tenant, Booking booking,
                                     WeddingService weddingService, int quantity) {
        return BookingService.builder()
                .tenant(tenant)
                .booking(booking)
                .weddingService(weddingService)
                .unitPrice(weddingService.getUnitPrice()) // Capture current price
                .quantity(quantity)
                .build();
    }

    /**
     * Creates a new BookingService with custom unit price.
     *
     * @param tenant         the tenant
     * @param booking        the booking
     * @param weddingService the wedding service
     * @param unitPrice      the unit price (override)
     * @param quantity       the quantity
     * @return new BookingService instance
     */
    public static BookingService of(Tenant tenant, Booking booking,
                                     WeddingService weddingService,
                                     BigDecimal unitPrice, int quantity) {
        return BookingService.builder()
                .tenant(tenant)
                .booking(booking)
                .weddingService(weddingService)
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
        if (!(o instanceof BookingService that)) return false;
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
        return "BookingService{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", bookingId=" + bookingId +
                ", serviceId=" + serviceId +
                ", unitPrice=" + unitPrice +
                ", quantity=" + quantity +
                '}';
    }
}
