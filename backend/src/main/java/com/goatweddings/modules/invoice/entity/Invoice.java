package com.goatweddings.modules.invoice.entity;

import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Invoice entity representing payment invoices for wedding bookings.
 * Maps to table: inv_invoices
 *
 * <p>Implements BM4 (Biểu Mẫu 4): Invoice/Payment management.</p>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Each booking has exactly ONE invoice (UNIQUE constraint)</li>
 *   <li>Invoice code format: INV-YYYYMMDD-XXX</li>
 *   <li>Penalty calculation based on QD4 (late payment penalty)</li>
 *   <li>Status flow: UNPAID → PARTIAL → PAID</li>
 * </ul>
 *
 * <p>Amount Calculations:</p>
 * <ul>
 *   <li>totalTableAmount = tableCount * tablePrice (from booking)</li>
 *   <li>totalServiceAmount = sum of booking services</li>
 *   <li>totalFoodAmount = sum of booking foods</li>
 *   <li>totalAmount = totalTableAmount + totalServiceAmount + totalFoodAmount</li>
 *   <li>penaltyAmount = totalAmount * penaltyRate * penaltyDays (QD4)</li>
 *   <li>remainingAmount = totalAmount + penaltyAmount - depositAmount</li>
 * </ul>
 *
 * @see Booking
 * @see Tenant
 * @see InvoiceStatus
 * @see <a href="goatweddings_schema.sql">Database Schema - inv_invoices</a>
 */
@Entity
@Table(name = "inv_invoices",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_invoices_tenant_code",
                        columnNames = {"tenant_id", "invoice_code"}),
                @UniqueConstraint(name = "uq_invoices_tenant_booking",
                        columnNames = {"tenant_id", "booking_id"})
        },
        indexes = {
                @Index(name = "idx_invoices_tenant_date", columnList = "tenant_id, payment_date"),
                @Index(name = "idx_invoices_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_invoices_tenant_booking", columnList = "tenant_id, booking_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    // ==================== Status Enum ====================

    /**
     * Invoice payment status.
     * Maps to PostgreSQL invoice_status_enum.
     */
    public enum InvoiceStatus {
        /**
         * Unpaid - no payment received (Chưa thanh toán).
         */
        UNPAID,

        /**
         * Partial - partial payment received (Thanh toán một phần).
         */
        PARTIAL,

        /**
         * Paid - fully paid (Đã thanh toán).
         */
        PAID
    }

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
     * The tenant this invoice belongs to.
     * Required - each invoice is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_invoices_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Invoice Code ====================

    /**
     * Invoice code (auto-generated).
     * Format: INV-YYYYMMDD-XXX (e.g., INV-20250205-001)
     * Vietnamese: Mã hóa đơn
     */
    @NotBlank(message = "Mã hóa đơn không được để trống")
    @Size(max = 50, message = "Mã hóa đơn không được vượt quá 50 ký tự")
    @Column(name = "invoice_code", nullable = false, length = 50)
    private String invoiceCode;

    // ==================== Booking Relationship ====================

    /**
     * The booking this invoice is for.
     * One-to-one relationship with booking.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_invoices_booking"))
    private Booking booking;

    /**
     * Direct access to booking ID without loading the Booking entity.
     */
    @Column(name = "booking_id", insertable = false, updatable = false)
    private UUID bookingId;

    // ==================== Payment Date ====================

    /**
     * Payment date (BM4).
     * Vietnamese: Ngày thanh toán
     */
    @NotNull(message = "Ngày thanh toán không được để trống")
    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    // ==================== Amount Fields (BM4) ====================

    /**
     * Total amount for tables (tableCount * tablePrice).
     * Vietnamese: Tổng tiền bàn
     */
    @NotNull(message = "Tổng tiền bàn không được để trống")
    @DecimalMin(value = "0", message = "Tổng tiền bàn phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tổng tiền bàn không hợp lệ")
    @Column(name = "total_table_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalTableAmount;

    /**
     * Total amount for services.
     * Vietnamese: Tổng tiền dịch vụ
     */
    @NotNull(message = "Tổng tiền dịch vụ không được để trống")
    @DecimalMin(value = "0", message = "Tổng tiền dịch vụ phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tổng tiền dịch vụ không hợp lệ")
    @Column(name = "total_service_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalServiceAmount;

    /**
     * Total amount for foods.
     * Vietnamese: Tổng tiền món ăn
     */
    @Builder.Default
    @DecimalMin(value = "0", message = "Tổng tiền món ăn phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tổng tiền món ăn không hợp lệ")
    @Column(name = "total_food_amount", precision = 15, scale = 2)
    private BigDecimal totalFoodAmount = BigDecimal.ZERO;

    /**
     * Total amount (totalTableAmount + totalServiceAmount + totalFoodAmount).
     * Vietnamese: Tổng tiền
     */
    @NotNull(message = "Tổng tiền không được để trống")
    @DecimalMin(value = "0", message = "Tổng tiền phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tổng tiền không hợp lệ")
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    /**
     * Deposit amount from booking.
     * Vietnamese: Tiền đặt cọc
     */
    @Builder.Default
    @DecimalMin(value = "0", message = "Tiền đặt cọc phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tiền đặt cọc không hợp lệ")
    @Column(name = "deposit_amount", precision = 15, scale = 2)
    private BigDecimal depositAmount = BigDecimal.ZERO;

    // ==================== Penalty Fields (QD4) ====================

    /**
     * Number of days late for payment (QD4).
     * Vietnamese: Số ngày trễ thanh toán
     */
    @Builder.Default
    @Min(value = 0, message = "Số ngày trễ không được âm")
    @Column(name = "penalty_days")
    private Integer penaltyDays = 0;

    /**
     * Penalty rate per day (QD4).
     * Default: 1% = 0.01
     * Vietnamese: Tỷ lệ phạt
     */
    @Builder.Default
    @DecimalMin(value = "0", message = "Tỷ lệ phạt phải >= 0")
    @DecimalMax(value = "1", message = "Tỷ lệ phạt phải <= 1")
    @Digits(integer = 1, fraction = 4, message = "Tỷ lệ phạt không hợp lệ")
    @Column(name = "penalty_rate", precision = 5, scale = 4)
    private BigDecimal penaltyRate = new BigDecimal("0.01");

    /**
     * Penalty amount (totalAmount * penaltyRate * penaltyDays).
     * Vietnamese: Tiền phạt trễ hạn
     */
    @Builder.Default
    @DecimalMin(value = "0", message = "Tiền phạt phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tiền phạt không hợp lệ")
    @Column(name = "penalty_amount", precision = 15, scale = 2)
    private BigDecimal penaltyAmount = BigDecimal.ZERO;

    // ==================== Remaining Amount ====================

    /**
     * Remaining amount to be paid (totalAmount + penaltyAmount - depositAmount).
     * Vietnamese: Số tiền còn lại
     */
    @NotNull(message = "Số tiền còn lại không được để trống")
    @Digits(integer = 13, fraction = 2, message = "Số tiền còn lại không hợp lệ")
    @Column(name = "remaining_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal remainingAmount;

    // ==================== Status ====================

    /**
     * Invoice payment status (BM4).
     * Default: UNPAID
     * Vietnamese: Trạng thái thanh toán
     */
    @Builder.Default
    @NotNull(message = "Trạng thái không được để trống")
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, length = 20)
    private InvoiceStatus status = InvoiceStatus.UNPAID;

    // ==================== Optimistic Locking ====================

    /**
     * Version number for optimistic locking.
     */
    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    // ==================== Audit Fields ====================

    /**
     * User who created this invoice.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by",
            foreignKey = @ForeignKey(name = "fk_invoices_created_by"))
    private User createdBy;

    /**
     * Direct access to created by user ID.
     */
    @Column(name = "created_by", insertable = false, updatable = false)
    private UUID createdById;

    /**
     * Record creation timestamp.
     */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    // ==================== Business Methods ====================

    /**
     * Checks if invoice is unpaid.
     *
     * @return true if status is UNPAID
     */
    public boolean isUnpaid() {
        return status == InvoiceStatus.UNPAID;
    }

    /**
     * Checks if invoice is partially paid.
     *
     * @return true if status is PARTIAL
     */
    public boolean isPartiallyPaid() {
        return status == InvoiceStatus.PARTIAL;
    }

    /**
     * Checks if invoice is fully paid.
     *
     * @return true if status is PAID
     */
    public boolean isPaid() {
        return status == InvoiceStatus.PAID;
    }

    /**
     * Checks if invoice has penalty.
     *
     * @return true if penaltyDays > 0 or penaltyAmount > 0
     */
    public boolean hasPenalty() {
        return (penaltyDays != null && penaltyDays > 0) ||
               (penaltyAmount != null && penaltyAmount.compareTo(BigDecimal.ZERO) > 0);
    }

    /**
     * Calculates the penalty amount based on QD4.
     * Formula: totalAmount * penaltyRate * penaltyDays
     *
     * @return calculated penalty amount
     */
    public BigDecimal calculatePenaltyAmount() {
        if (penaltyDays == null || penaltyDays == 0 ||
            penaltyRate == null || totalAmount == null) {
            return BigDecimal.ZERO;
        }
        return totalAmount
                .multiply(penaltyRate)
                .multiply(BigDecimal.valueOf(penaltyDays));
    }

    /**
     * Calculates the remaining amount.
     * Formula: totalAmount + penaltyAmount - depositAmount
     *
     * @return calculated remaining amount
     */
    public BigDecimal calculateRemainingAmount() {
        BigDecimal total = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        BigDecimal penalty = penaltyAmount != null ? penaltyAmount : BigDecimal.ZERO;
        BigDecimal deposit = depositAmount != null ? depositAmount : BigDecimal.ZERO;
        return total.add(penalty).subtract(deposit);
    }

    /**
     * Calculates the total amount from components.
     * Formula: totalTableAmount + totalServiceAmount + totalFoodAmount
     *
     * @return calculated total amount
     */
    public BigDecimal calculateTotalAmount() {
        BigDecimal tableAmt = totalTableAmount != null ? totalTableAmount : BigDecimal.ZERO;
        BigDecimal serviceAmt = totalServiceAmount != null ? totalServiceAmount : BigDecimal.ZERO;
        BigDecimal foodAmt = totalFoodAmount != null ? totalFoodAmount : BigDecimal.ZERO;
        return tableAmt.add(serviceAmt).add(foodAmt);
    }

    /**
     * Marks invoice as partially paid.
     *
     * @throws IllegalStateException if already PAID
     */
    public void markPartiallyPaid() {
        if (status == InvoiceStatus.PAID) {
            throw new IllegalStateException("Hóa đơn đã thanh toán hoàn tất");
        }
        this.status = InvoiceStatus.PARTIAL;
    }

    /**
     * Marks invoice as fully paid.
     */
    public void markPaid() {
        this.status = InvoiceStatus.PAID;
        this.remainingAmount = BigDecimal.ZERO;
    }

    /**
     * Gets status display name in Vietnamese.
     *
     * @return Vietnamese status name
     */
    public String getStatusDisplayName() {
        return switch (status) {
            case UNPAID -> "Chưa thanh toán";
            case PARTIAL -> "Thanh toán một phần";
            case PAID -> "Đã thanh toán";
        };
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Initializes defaults before persist.
     */
    @PrePersist
    protected void onCreate() {
        initializeDefaults();
        validateInvoice();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validateInvoice();
    }

    /**
     * Initializes default values.
     */
    private void initializeDefaults() {
        if (status == null) {
            status = InvoiceStatus.UNPAID;
        }
        if (totalFoodAmount == null) {
            totalFoodAmount = BigDecimal.ZERO;
        }
        if (depositAmount == null) {
            depositAmount = BigDecimal.ZERO;
        }
        if (penaltyDays == null) {
            penaltyDays = 0;
        }
        if (penaltyRate == null) {
            penaltyRate = new BigDecimal("0.01");
        }
        if (penaltyAmount == null) {
            penaltyAmount = BigDecimal.ZERO;
        }
        if (version == null) {
            version = 1;
        }
    }

    /**
     * Validates invoice data.
     */
    private void validateInvoice() {
        if (totalTableAmount != null && totalTableAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tổng tiền bàn phải >= 0");
        }
        if (totalServiceAmount != null && totalServiceAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tổng tiền dịch vụ phải >= 0");
        }
        if (totalFoodAmount != null && totalFoodAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tổng tiền món ăn phải >= 0");
        }
        if (totalAmount != null && totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tổng tiền phải >= 0");
        }
        if (depositAmount != null && depositAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tiền đặt cọc phải >= 0");
        }
        if (penaltyAmount != null && penaltyAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tiền phạt phải >= 0");
        }
        if (penaltyDays != null && penaltyDays < 0) {
            throw new IllegalStateException("Số ngày trễ không được âm");
        }
        if (penaltyRate != null &&
            (penaltyRate.compareTo(BigDecimal.ZERO) < 0 || penaltyRate.compareTo(BigDecimal.ONE) > 0)) {
            throw new IllegalStateException("Tỷ lệ phạt phải từ 0 đến 1");
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new Invoice with required fields.
     *
     * @param tenant             the tenant
     * @param booking            the booking
     * @param invoiceCode        invoice code
     * @param paymentDate        payment date
     * @param totalTableAmount   total table amount
     * @param totalServiceAmount total service amount
     * @param totalFoodAmount    total food amount
     * @param depositAmount      deposit amount
     * @return new Invoice instance
     */
    public static Invoice of(Tenant tenant, Booking booking, String invoiceCode,
                             LocalDate paymentDate, BigDecimal totalTableAmount,
                             BigDecimal totalServiceAmount, BigDecimal totalFoodAmount,
                             BigDecimal depositAmount) {
        Invoice invoice = Invoice.builder()
                .tenant(tenant)
                .booking(booking)
                .invoiceCode(invoiceCode)
                .paymentDate(paymentDate)
                .totalTableAmount(totalTableAmount)
                .totalServiceAmount(totalServiceAmount)
                .totalFoodAmount(totalFoodAmount)
                .depositAmount(depositAmount)
                .build();

        // Calculate totals
        invoice.setTotalAmount(invoice.calculateTotalAmount());
        invoice.setPenaltyAmount(invoice.calculatePenaltyAmount());
        invoice.setRemainingAmount(invoice.calculateRemainingAmount());

        return invoice;
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Invoice invoice)) return false;
        return id != null && id.equals(invoice.id);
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
        return "Invoice{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", invoiceCode='" + invoiceCode + '\'' +
                ", bookingId=" + bookingId +
                ", paymentDate=" + paymentDate +
                ", totalAmount=" + totalAmount +
                ", remainingAmount=" + remainingAmount +
                ", status=" + status +
                ", version=" + version +
                '}';
    }
}
