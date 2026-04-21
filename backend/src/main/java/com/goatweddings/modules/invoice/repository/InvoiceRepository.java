package com.goatweddings.modules.invoice.repository;

import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.entity.Invoice.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Invoice entity.
 * Provides data access methods for invoice management (BM4).
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_invoices_tenant_date (tenant_id, payment_date)</li>
 *   <li>idx_invoices_tenant_status (tenant_id, status)</li>
 *   <li>idx_invoices_tenant_booking (tenant_id, booking_id)</li>
 * </ul>
 *
 * @see Invoice
 */
@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    // ==================== Find by Booking ====================

    /**
     * Finds invoice by tenant and booking ID.
     * Uses index: idx_invoices_tenant_booking
     * Note: Each booking has exactly ONE invoice (unique constraint).
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return optional invoice
     */
    Optional<Invoice> findByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Checks if an invoice exists for the given booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return true if invoice exists for booking
     */
    boolean existsByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    // ==================== Find by Status ====================

    /**
     * Finds all invoices by status.
     * Uses index: idx_invoices_tenant_status
     *
     * @param tenantId the tenant ID
     * @param status   the invoice status
     * @return list of invoices
     */
    List<Invoice> findByTenantIdAndStatus(UUID tenantId, InvoiceStatus status);

    /**
     * Finds all invoices by status ordered by payment date.
     *
     * @param tenantId the tenant ID
     * @param status   the invoice status
     * @return list of invoices ordered by payment date descending
     */
    List<Invoice> findByTenantIdAndStatusOrderByPaymentDateDesc(UUID tenantId, InvoiceStatus status);

    /**
     * Finds all invoices by status with pagination.
     *
     * @param tenantId the tenant ID
     * @param status   the invoice status
     * @param pageable pagination info
     * @return page of invoices
     */
    Page<Invoice> findByTenantIdAndStatus(UUID tenantId, InvoiceStatus status, Pageable pageable);

    /**
     * Finds all invoices by multiple statuses.
     *
     * @param tenantId the tenant ID
     * @param statuses list of statuses
     * @return list of invoices
     */
    List<Invoice> findByTenantIdAndStatusIn(UUID tenantId, List<InvoiceStatus> statuses);

    // ==================== Find by Invoice Code ====================

    /**
     * Finds invoice by code.
     * UNIQUE constraint: (tenant_id, invoice_code)
     *
     * @param tenantId    the tenant ID
     * @param invoiceCode the invoice code
     * @return optional invoice
     */
    Optional<Invoice> findByTenantIdAndInvoiceCode(UUID tenantId, String invoiceCode);

    /**
     * Checks if invoice code exists.
     *
     * @param tenantId    the tenant ID
     * @param invoiceCode the invoice code
     * @return true if code exists
     */
    boolean existsByTenantIdAndInvoiceCode(UUID tenantId, String invoiceCode);

    // ==================== Find by Payment Date ====================

    /**
     * Finds all invoices for a specific payment date.
     * Uses index: idx_invoices_tenant_date
     *
     * @param tenantId    the tenant ID
     * @param paymentDate the payment date
     * @return list of invoices
     */
    List<Invoice> findByTenantIdAndPaymentDate(UUID tenantId, LocalDate paymentDate);

    /**
     * Finds all invoices within a date range.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date (inclusive)
     * @param endDate   end date (inclusive)
     * @return list of invoices
     */
    List<Invoice> findByTenantIdAndPaymentDateBetween(
            UUID tenantId, LocalDate startDate, LocalDate endDate);

    /**
     * Finds all invoices within a date range with pagination.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date
     * @param endDate   end date
     * @param pageable  pagination info
     * @return page of invoices
     */
    Page<Invoice> findByTenantIdAndPaymentDateBetween(
            UUID tenantId, LocalDate startDate, LocalDate endDate, Pageable pageable);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds invoice by ID and tenant (for security).
     *
     * @param id       the invoice ID
     * @param tenantId the tenant ID
     * @return optional invoice
     */
    Optional<Invoice> findByIdAndTenantId(UUID id, UUID tenantId);

    // ==================== Find All with Tenant ====================

    /**
     * Finds all invoices for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of invoices
     */
    List<Invoice> findByTenantId(UUID tenantId);

    /**
     * Finds all invoices for a tenant ordered by payment date descending.
     *
     * @param tenantId the tenant ID
     * @return list of invoices
     */
    List<Invoice> findByTenantIdOrderByPaymentDateDesc(UUID tenantId);

    /**
     * Finds all invoices for a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination info
     * @return page of invoices
     */
    Page<Invoice> findByTenantId(UUID tenantId, Pageable pageable);

    // ==================== Count Queries ====================

    /**
     * Counts all invoices for a tenant.
     *
     * @param tenantId the tenant ID
     * @return total count
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts invoices by status.
     *
     * @param tenantId the tenant ID
     * @param status   the invoice status
     * @return count
     */
    long countByTenantIdAndStatus(UUID tenantId, InvoiceStatus status);

    /**
     * Counts invoices for a date.
     *
     * @param tenantId    the tenant ID
     * @param paymentDate the payment date
     * @return count
     */
    long countByTenantIdAndPaymentDate(UUID tenantId, LocalDate paymentDate);

    // ==================== Advanced Search ====================

    /**
     * Search invoices by invoice code (partial match).
     *
     * @param tenantId    the tenant ID
     * @param invoiceCode the invoice code search term
     * @return list of matching invoices
     */
    List<Invoice> findByTenantIdAndInvoiceCodeContainingIgnoreCase(UUID tenantId, String invoiceCode);

    /**
     * Search without status filter.
     * Uses COALESCE instead of (:param IS NULL OR ...) to avoid PostgreSQL
     * type inference failure on untyped null parameters in prepared statements.
     */
    @Query(value = """
            SELECT i FROM Invoice i
            JOIN i.booking b
            WHERE i.tenantId = :tenantId
              AND b.weddingDate >= COALESCE(:startDate, b.weddingDate)
              AND b.weddingDate <= COALESCE(:endDate, b.weddingDate)
            """,
           countQuery = """
            SELECT COUNT(i) FROM Invoice i
            JOIN i.booking b
            WHERE i.tenantId = :tenantId
              AND b.weddingDate >= COALESCE(:startDate, b.weddingDate)
              AND b.weddingDate <= COALESCE(:endDate, b.weddingDate)
            """)
    Page<Invoice> searchByDateRange(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

    /**
     * Search with status filter — status must never be null.
     * Uses COALESCE for date params to avoid PostgreSQL type inference failure.
     */
    @Query(value = """
            SELECT i FROM Invoice i
            JOIN i.booking b
            WHERE i.tenantId = :tenantId
              AND i.status = :invoiceStatus
              AND b.weddingDate >= COALESCE(:startDate, b.weddingDate)
              AND b.weddingDate <= COALESCE(:endDate, b.weddingDate)
            """,
           countQuery = """
            SELECT COUNT(i) FROM Invoice i
            JOIN i.booking b
            WHERE i.tenantId = :tenantId
              AND i.status = :invoiceStatus
              AND b.weddingDate >= COALESCE(:startDate, b.weddingDate)
              AND b.weddingDate <= COALESCE(:endDate, b.weddingDate)
            """)
    Page<Invoice> searchByDateRangeAndStatus(
            @Param("tenantId") UUID tenantId,
            @Param("invoiceStatus") InvoiceStatus invoiceStatus,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

    // ==================== Statistics ====================

    /**
     * Gets invoice count by status for dashboard.
     *
     * @param tenantId the tenant ID
     * @return list of Object[status, count]
     */
    @Query("""
            SELECT i.status, COUNT(i)
            FROM Invoice i
            WHERE i.tenantId = :tenantId
            GROUP BY i.status
            """)
    List<Object[]> countByStatusGrouped(@Param("tenantId") UUID tenantId);

    /**
     * Gets total revenue by month for reports (BM5).
     *
     * @param tenantId the tenant ID
     * @param year     the year
     * @return list of Object[month, totalAmount]
     */
    @Query("""
            SELECT MONTH(i.paymentDate), SUM(i.totalAmount)
            FROM Invoice i
            WHERE i.tenantId = :tenantId
              AND YEAR(i.paymentDate) = :year
              AND i.status = 'PAID'
            GROUP BY MONTH(i.paymentDate)
            ORDER BY MONTH(i.paymentDate)
            """)
    List<Object[]> sumRevenueByMonthInYear(
            @Param("tenantId") UUID tenantId,
            @Param("year") int year);

    /**
     * Gets total revenue within a date range.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date
     * @param endDate   end date
     * @return total revenue (sum of totalAmount for PAID invoices)
     */
    @Query("""
            SELECT COALESCE(SUM(i.totalAmount), 0)
            FROM Invoice i
            WHERE i.tenantId = :tenantId
              AND i.paymentDate BETWEEN :startDate AND :endDate
              AND i.status = 'PAID'
            """)
    java.math.BigDecimal sumRevenueByDateRange(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    /**
     * Gets unpaid/outstanding amount.
     *
     * @param tenantId the tenant ID
     * @return total remaining amount for unpaid/partial invoices
     */
    @Query("""
            SELECT COALESCE(SUM(i.remainingAmount), 0)
            FROM Invoice i
            WHERE i.tenantId = :tenantId
              AND i.status IN ('UNPAID', 'PARTIAL')
            """)
    java.math.BigDecimal sumOutstandingAmount(@Param("tenantId") UUID tenantId);
}
