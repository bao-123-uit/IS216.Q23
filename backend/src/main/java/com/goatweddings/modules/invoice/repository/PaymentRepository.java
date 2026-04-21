package com.goatweddings.modules.invoice.repository;

import com.goatweddings.modules.invoice.entity.Payment;
import com.goatweddings.modules.invoice.entity.Payment.PaymentMethod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Payment entity.
 * Provides data access methods for payment transactions.
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_payments_tenant_invoice (tenant_id, invoice_id)</li>
 *   <li>idx_payments_tenant_date (tenant_id, payment_date)</li>
 * </ul>
 *
 * @see Payment
 */
@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    // ==================== Find by Invoice ====================

    /**
     * Finds all payments for an invoice.
     * Uses index: idx_payments_tenant_invoice
     *
     * @param invoiceId the invoice ID
     * @return list of payments for the invoice
     */
    List<Payment> findByInvoiceId(UUID invoiceId);

    /**
     * Finds all payments for an invoice ordered by payment date.
     *
     * @param invoiceId the invoice ID
     * @return list of payments ordered by date descending
     */
    List<Payment> findByInvoiceIdOrderByPaymentDateDesc(UUID invoiceId);

    /**
     * Finds all payments for an invoice with tenant security.
     *
     * @param tenantId  the tenant ID
     * @param invoiceId the invoice ID
     * @return list of payments
     */
    List<Payment> findByTenantIdAndInvoiceId(UUID tenantId, UUID invoiceId);

    /**
     * Checks if any payments exist for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return true if payments exist
     */
    boolean existsByInvoiceId(UUID invoiceId);

    /**
     * Counts payments for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return payment count
     */
    long countByInvoiceId(UUID invoiceId);

    // ==================== Find by Payment Method ====================

    /**
     * Finds all payments by payment method.
     *
     * @param tenantId      the tenant ID
     * @param paymentMethod the payment method
     * @return list of payments
     */
    List<Payment> findByTenantIdAndPaymentMethod(UUID tenantId, PaymentMethod paymentMethod);

    /**
     * Finds all payments by payment method with pagination.
     *
     * @param tenantId      the tenant ID
     * @param paymentMethod the payment method
     * @param pageable      pagination info
     * @return page of payments
     */
    Page<Payment> findByTenantIdAndPaymentMethod(UUID tenantId, PaymentMethod paymentMethod, Pageable pageable);

    // ==================== Find by Reference Code ====================

    /**
     * Finds payment by reference code (bank/VNPay transaction code).
     *
     * @param tenantId      the tenant ID
     * @param referenceCode the reference code
     * @return optional payment
     */
    Optional<Payment> findByTenantIdAndReferenceCode(UUID tenantId, String referenceCode);

    /**
     * Checks if reference code exists.
     *
     * @param tenantId      the tenant ID
     * @param referenceCode the reference code
     * @return true if exists
     */
    boolean existsByTenantIdAndReferenceCode(UUID tenantId, String referenceCode);

    // ==================== Find by Date ====================

    /**
     * Finds all payments within a date range.
     * Uses index: idx_payments_tenant_date
     *
     * @param tenantId  the tenant ID
     * @param startDate start date (inclusive)
     * @param endDate   end date (inclusive)
     * @return list of payments
     */
    List<Payment> findByTenantIdAndPaymentDateBetween(
            UUID tenantId, OffsetDateTime startDate, OffsetDateTime endDate);

    /**
     * Finds all payments within a date range with pagination.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date
     * @param endDate   end date
     * @param pageable  pagination info
     * @return page of payments
     */
    Page<Payment> findByTenantIdAndPaymentDateBetween(
            UUID tenantId, OffsetDateTime startDate, OffsetDateTime endDate, Pageable pageable);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds payment by ID and tenant (for security).
     *
     * @param id       the payment ID
     * @param tenantId the tenant ID
     * @return optional payment
     */
    Optional<Payment> findByIdAndTenantId(UUID id, UUID tenantId);

    // ==================== Find All with Tenant ====================

    /**
     * Finds all payments for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of payments
     */
    List<Payment> findByTenantId(UUID tenantId);

    /**
     * Finds all payments for a tenant ordered by payment date descending.
     *
     * @param tenantId the tenant ID
     * @return list of payments
     */
    List<Payment> findByTenantIdOrderByPaymentDateDesc(UUID tenantId);

    /**
     * Finds all payments for a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination info
     * @return page of payments
     */
    Page<Payment> findByTenantId(UUID tenantId, Pageable pageable);

    // ==================== Sum Queries ====================

    /**
     * Sums all payment amounts for an invoice.
     * Used to calculate total paid amount.
     *
     * @param invoiceId the invoice ID
     * @return total paid amount
     */
    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM Payment p
            WHERE p.invoiceId = :invoiceId
            """)
    BigDecimal sumAmountByInvoiceId(@Param("invoiceId") UUID invoiceId);

    /**
     * Sums all payment amounts for an invoice with tenant security.
     *
     * @param tenantId  the tenant ID
     * @param invoiceId the invoice ID
     * @return total paid amount
     */
    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM Payment p
            WHERE p.tenantId = :tenantId AND p.invoiceId = :invoiceId
            """)
    BigDecimal sumAmountByTenantIdAndInvoiceId(
            @Param("tenantId") UUID tenantId,
            @Param("invoiceId") UUID invoiceId);

    // ==================== Count Queries ====================

    /**
     * Counts all payments for a tenant.
     *
     * @param tenantId the tenant ID
     * @return total count
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts payments by payment method.
     *
     * @param tenantId      the tenant ID
     * @param paymentMethod the payment method
     * @return count
     */
    long countByTenantIdAndPaymentMethod(UUID tenantId, PaymentMethod paymentMethod);

    // ==================== Statistics ====================

    /**
     * Gets payment count by method for dashboard.
     *
     * @param tenantId the tenant ID
     * @return list of Object[paymentMethod, count]
     */
    @Query("""
            SELECT p.paymentMethod, COUNT(p)
            FROM Payment p
            WHERE p.tenantId = :tenantId
            GROUP BY p.paymentMethod
            """)
    List<Object[]> countByPaymentMethodGrouped(@Param("tenantId") UUID tenantId);

    /**
     * Gets total amount by payment method.
     *
     * @param tenantId the tenant ID
     * @return list of Object[paymentMethod, totalAmount]
     */
    @Query("""
            SELECT p.paymentMethod, SUM(p.amount)
            FROM Payment p
            WHERE p.tenantId = :tenantId
            GROUP BY p.paymentMethod
            """)
    List<Object[]> sumAmountByPaymentMethodGrouped(@Param("tenantId") UUID tenantId);

    /**
     * Gets total payments within a date range.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date
     * @param endDate   end date
     * @return total payment amount
     */
    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM Payment p
            WHERE p.tenantId = :tenantId
              AND p.paymentDate BETWEEN :startDate AND :endDate
            """)
    BigDecimal sumAmountByDateRange(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate);
}
