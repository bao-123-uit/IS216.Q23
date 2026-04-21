package com.goatweddings.modules.invoice.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.invoice.dto.PaymentRequest;
import com.goatweddings.modules.invoice.dto.PaymentResponse;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Service interface for Payment management.
 *
 * <p>Handles payment recording and invoice status updates.</p>
 *
 * <p>Business Logic:</p>
 * <ul>
 *   <li>Record payment for an invoice</li>
 *   <li>Update invoice status based on payment (UNPAID → PARTIAL → PAID)</li>
 *   <li>Support multiple payment methods (CASH, TRANSFER, VNPAY)</li>
 *   <li>Track payment history</li>
 * </ul>
 *
 * @see PaymentRequest
 * @see PaymentResponse
 */
public interface PaymentService {

    // ==================== Record Payment ====================

    /**
     * Records a new payment for an invoice.
     * Updates invoice status automatically:
     * - If remaining = 0: status → PAID
     * - If remaining > 0 and has payments: status → PARTIAL
     *
     * @param request payment request containing invoiceId, amount, method
     * @return created payment response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if invoice not found
     * @throws com.goatweddings.common.exception.BadRequestException if payment amount exceeds remaining
     */
    PaymentResponse recordPayment(PaymentRequest request);

    /**
     * Records a cash payment for an invoice.
     *
     * @param invoiceId the invoice ID
     * @param amount    payment amount
     * @param notes     optional notes
     * @return created payment response
     */
    PaymentResponse recordCashPayment(UUID invoiceId, BigDecimal amount, String notes);

    /**
     * Records a bank transfer payment for an invoice.
     *
     * @param invoiceId     the invoice ID
     * @param amount        payment amount
     * @param referenceCode bank transaction reference code
     * @param notes         optional notes
     * @return created payment response
     */
    PaymentResponse recordTransferPayment(UUID invoiceId, BigDecimal amount, String referenceCode, String notes);

    /**
     * Records a VNPay payment for an invoice.
     *
     * @param invoiceId     the invoice ID
     * @param amount        payment amount
     * @param referenceCode VNPay transaction reference code
     * @param notes         optional notes
     * @return created payment response
     */
    PaymentResponse recordVnpayPayment(UUID invoiceId, BigDecimal amount, String referenceCode, String notes);

    // ==================== Find Operations ====================

    /**
     * Finds a payment by ID.
     *
     * @param id the payment ID
     * @return payment response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    PaymentResponse findById(UUID id);

    /**
     * Finds all payments for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return list of payment responses ordered by date descending
     */
    List<PaymentResponse> findByInvoiceId(UUID invoiceId);

    /**
     * Finds all payments for the current tenant.
     *
     * @return list of all payment responses
     */
    List<PaymentResponse> findAll();

    /**
     * Finds payments within a date range.
     *
     * @param startDate start date (inclusive)
     * @param endDate   end date (inclusive)
     * @param page      page number (0-based)
     * @param size      page size
     * @return paginated payment responses
     */
    PagedResponse<PaymentResponse> findByDateRange(OffsetDateTime startDate, OffsetDateTime endDate, int page, int size);

    /**
     * Finds payments by payment method.
     *
     * @param paymentMethod the payment method (CASH, TRANSFER, VNPAY)
     * @param page          page number (0-based)
     * @param size          page size
     * @return paginated payment responses
     */
    PagedResponse<PaymentResponse> findByPaymentMethod(String paymentMethod, int page, int size);

    // ==================== Calculation Operations ====================

    /**
     * Gets the total amount paid for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return total paid amount
     */
    BigDecimal getTotalPaidAmount(UUID invoiceId);

    /**
     * Gets the remaining amount to be paid for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return remaining amount
     */
    BigDecimal getRemainingAmount(UUID invoiceId);

    /**
     * Checks if an invoice is fully paid.
     *
     * @param invoiceId the invoice ID
     * @return true if fully paid
     */
    boolean isInvoiceFullyPaid(UUID invoiceId);

    // ==================== Validation Operations ====================

    /**
     * Validates if a payment amount is acceptable.
     * Payment amount must be > 0 and <= remaining amount.
     *
     * @param invoiceId the invoice ID
     * @param amount    the payment amount to validate
     * @return true if valid
     */
    boolean isValidPaymentAmount(UUID invoiceId, BigDecimal amount);

    /**
     * Checks if a reference code already exists (for duplicate prevention).
     *
     * @param referenceCode the reference code to check
     * @return true if exists
     */
    boolean existsByReferenceCode(String referenceCode);

    // ==================== Cancel/Void Operations ====================

    /**
     * Cancels/voids a payment.
     * Recalculates invoice remaining amount and status.
     *
     * @param paymentId the payment ID to cancel
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if payment not found
     * @throws com.goatweddings.common.exception.BadRequestException if payment cannot be cancelled
     */
    void cancelPayment(UUID paymentId);

    // ==================== Statistics ====================

    /**
     * Gets payment count for an invoice.
     *
     * @param invoiceId the invoice ID
     * @return number of payments
     */
    long getPaymentCount(UUID invoiceId);

    /**
     * Gets total payments grouped by payment method for current tenant.
     *
     * @return list of Object[paymentMethod, totalAmount, count]
     */
    List<Object[]> getPaymentStatsByMethod();
}
