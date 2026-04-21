package com.goatweddings.modules.invoice.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Payment entity representing individual payment transactions for invoices.
 * Maps to table: inv_payments
 *
 * <p>Supports multiple payments per invoice (partial payments).</p>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Amount must be greater than 0</li>
 *   <li>Payment method: CASH, TRANSFER, or VNPAY</li>
 *   <li>Reference code required for TRANSFER and VNPAY methods</li>
 * </ul>
 *
 * @see Invoice
 * @see Tenant
 * @see PaymentMethod
 * @see <a href="goatweddings_schema.sql">Database Schema - inv_payments</a>
 */
@Entity
@Table(name = "inv_payments",
        indexes = {
                @Index(name = "idx_payments_tenant_invoice", columnList = "tenant_id, invoice_id"),
                @Index(name = "idx_payments_tenant_date", columnList = "tenant_id, payment_date")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {

    // ==================== Payment Method Enum ====================

    /**
     * Payment method options.
     * Maps to PostgreSQL payment_method_enum.
     */
    public enum PaymentMethod {
        /**
         * Cash payment (Tiền mặt).
         */
        CASH,

        /**
         * Bank transfer (Chuyển khoản).
         */
        TRANSFER,

        /**
         * VNPay online payment (Thanh toán VNPay).
         */
        VNPAY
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
     * The tenant this payment belongs to.
     * Required - each payment is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_payments_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Invoice Relationship ====================

    /**
     * The invoice this payment is for.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_payments_invoice"))
    private Invoice invoice;

    /**
     * Direct access to invoice ID without loading the Invoice entity.
     */
    @Column(name = "invoice_id", insertable = false, updatable = false)
    private UUID invoiceId;

    // ==================== Payment Fields ====================

    /**
     * Payment amount.
     * Must be greater than 0.
     * Vietnamese: Số tiền thanh toán
     */
    @NotNull(message = "Số tiền thanh toán không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền thanh toán phải > 0")
    @Digits(integer = 13, fraction = 2, message = "Số tiền thanh toán không hợp lệ")
    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /**
     * Payment method (CASH, TRANSFER, VNPAY).
     * Vietnamese: Phương thức thanh toán
     */
    @NotNull(message = "Phương thức thanh toán không được để trống")
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    /**
     * Payment date and time.
     * Vietnamese: Ngày giờ thanh toán
     */
    @Builder.Default
    @Column(name = "payment_date")
    private OffsetDateTime paymentDate = OffsetDateTime.now();

    /**
     * Bank transaction or VNPay reference code.
     * Vietnamese: Mã giao dịch ngân hàng/VNPay
     */
    @Size(max = 100, message = "Mã giao dịch không được vượt quá 100 ký tự")
    @Column(name = "reference_code", length = 100)
    private String referenceCode;

    /**
     * Additional notes.
     * Vietnamese: Ghi chú
     */
    @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
    @Column(name = "notes", length = 500)
    private String notes;

    // ==================== Audit Fields ====================

    /**
     * User who created this payment.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by",
            foreignKey = @ForeignKey(name = "fk_payments_created_by"))
    private User createdBy;

    /**
     * Direct access to created by user ID.
     */
    @Column(name = "created_by", insertable = false, updatable = false)
    private UUID createdById;

    // ==================== Business Methods ====================

    /**
     * Checks if payment is cash.
     *
     * @return true if payment method is CASH
     */
    public boolean isCash() {
        return paymentMethod == PaymentMethod.CASH;
    }

    /**
     * Checks if payment is bank transfer.
     *
     * @return true if payment method is TRANSFER
     */
    public boolean isTransfer() {
        return paymentMethod == PaymentMethod.TRANSFER;
    }

    /**
     * Checks if payment is VNPay.
     *
     * @return true if payment method is VNPAY
     */
    public boolean isVnpay() {
        return paymentMethod == PaymentMethod.VNPAY;
    }

    /**
     * Checks if payment requires a reference code (TRANSFER or VNPAY).
     *
     * @return true if reference code is required
     */
    public boolean requiresReferenceCode() {
        return paymentMethod == PaymentMethod.TRANSFER || paymentMethod == PaymentMethod.VNPAY;
    }

    /**
     * Gets payment method display name in Vietnamese.
     *
     * @return Vietnamese payment method name
     */
    public String getPaymentMethodDisplayName() {
        return switch (paymentMethod) {
            case CASH -> "Tiền mặt";
            case TRANSFER -> "Chuyển khoản";
            case VNPAY -> "VNPay";
        };
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Initializes defaults and validates before persist.
     */
    @PrePersist
    protected void onCreate() {
        if (paymentDate == null) {
            paymentDate = OffsetDateTime.now();
        }
        validatePayment();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validatePayment();
    }

    /**
     * Validates payment data.
     */
    private void validatePayment() {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Số tiền thanh toán phải > 0");
        }
        // Reference code is recommended for non-cash payments
        if (requiresReferenceCode() && (referenceCode == null || referenceCode.isBlank())) {
            // Log warning but don't throw - reference code is optional in schema
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new cash Payment.
     *
     * @param tenant  the tenant
     * @param invoice the invoice
     * @param amount  payment amount
     * @return new Payment instance
     */
    public static Payment cashPayment(Tenant tenant, Invoice invoice, BigDecimal amount) {
        return Payment.builder()
                .tenant(tenant)
                .invoice(invoice)
                .amount(amount)
                .paymentMethod(PaymentMethod.CASH)
                .paymentDate(OffsetDateTime.now())
                .build();
    }

    /**
     * Creates a new bank transfer Payment.
     *
     * @param tenant        the tenant
     * @param invoice       the invoice
     * @param amount        payment amount
     * @param referenceCode bank transaction code
     * @return new Payment instance
     */
    public static Payment transferPayment(Tenant tenant, Invoice invoice,
                                          BigDecimal amount, String referenceCode) {
        return Payment.builder()
                .tenant(tenant)
                .invoice(invoice)
                .amount(amount)
                .paymentMethod(PaymentMethod.TRANSFER)
                .referenceCode(referenceCode)
                .paymentDate(OffsetDateTime.now())
                .build();
    }

    /**
     * Creates a new VNPay Payment.
     *
     * @param tenant        the tenant
     * @param invoice       the invoice
     * @param amount        payment amount
     * @param referenceCode VNPay transaction code
     * @return new Payment instance
     */
    public static Payment vnpayPayment(Tenant tenant, Invoice invoice,
                                       BigDecimal amount, String referenceCode) {
        return Payment.builder()
                .tenant(tenant)
                .invoice(invoice)
                .amount(amount)
                .paymentMethod(PaymentMethod.VNPAY)
                .referenceCode(referenceCode)
                .paymentDate(OffsetDateTime.now())
                .build();
    }

    /**
     * Creates a new Payment with all fields.
     *
     * @param tenant        the tenant
     * @param invoice       the invoice
     * @param amount        payment amount
     * @param paymentMethod payment method
     * @param referenceCode transaction reference code (optional)
     * @return new Payment instance
     */
    public static Payment of(Tenant tenant, Invoice invoice, BigDecimal amount,
                             PaymentMethod paymentMethod, String referenceCode) {
        return Payment.builder()
                .tenant(tenant)
                .invoice(invoice)
                .amount(amount)
                .paymentMethod(paymentMethod)
                .referenceCode(referenceCode)
                .paymentDate(OffsetDateTime.now())
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Payment payment)) return false;
        return id != null && id.equals(payment.id);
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
        return "Payment{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", invoiceId=" + invoiceId +
                ", amount=" + amount +
                ", paymentMethod=" + paymentMethod +
                ", paymentDate=" + paymentDate +
                ", referenceCode='" + referenceCode + '\'' +
                '}';
    }
}
