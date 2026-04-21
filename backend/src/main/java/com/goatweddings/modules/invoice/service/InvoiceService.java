package com.goatweddings.modules.invoice.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.invoice.dto.InvoiceRequest;
import com.goatweddings.modules.invoice.dto.InvoiceResponse;
import com.goatweddings.modules.invoice.dto.PayOSLinkResponse;
import com.goatweddings.modules.invoice.dto.PaymentRequest;
import com.goatweddings.modules.invoice.dto.PaymentResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Service interface for Invoice management (BM4).
 */
public interface InvoiceService {

    /**
     * Create invoice from a booking.
     *
     * @param request invoice creation request (bookingId, paymentDate)
     * @return created invoice response
     */
    InvoiceResponse createFromBooking(InvoiceRequest request);

    /**
     * Find invoice by ID.
     *
     * @param id invoice ID
     * @return invoice response
     */
    InvoiceResponse findById(UUID id);

    /**
     * Find invoice by booking ID.
     *
     * @param bookingId booking ID
     * @return invoice response
     */
    InvoiceResponse findByBookingId(UUID bookingId);

    /**
     * Search invoices with filters.
     *
     * @param status      invoice status (UNPAID, PARTIAL, PAID)
     * @param startDate   payment date from
     * @param endDate     payment date to
     * @param page        page number (0-based)
     * @param size        page size
     * @return paginated invoice results
     */
    PagedResponse<InvoiceResponse> search(String status, LocalDate startDate, LocalDate endDate, int page, int size);

    /**
     * Get all invoices for current tenant.
     *
     * @return list of invoice responses
     */
    List<InvoiceResponse> findAll();

    /**
     * Add payment to invoice.
     *
     * @param request payment request
     * @return payment response
     */
    PaymentResponse addPayment(PaymentRequest request);

    /**
     * Get all payments for an invoice.
     *
     * @param invoiceId invoice ID
     * @return list of payment responses
     */
    List<PaymentResponse> getPayments(UUID invoiceId);

    /**
     * Calculate penalty for late payment (QD4).
     *
     * @param invoiceId   invoice ID
     * @param paymentDate actual payment date
     * @return updated invoice response with penalty
     */
    InvoiceResponse calculatePenalty(UUID invoiceId, LocalDate paymentDate);

    /**
     * Mark invoice as fully paid.
     *
     * @param invoiceId invoice ID
     * @return updated invoice response
     */
    InvoiceResponse markAsPaid(UUID invoiceId);

    /**
     * Check if booking already has an invoice.
     *
     * @param bookingId booking ID
     * @return true if invoice exists
     */
    boolean existsByBookingId(UUID bookingId);

    /**
     * Creates a PayOS QR payment link for the invoice.
     * Calculates penalty based on today's date vs weddingDate and calls PayOS API.
     *
     * @param invoiceId invoice ID
     * @return PayOS link response with QR data and display info
     */
    PayOSLinkResponse createPayOSLink(UUID invoiceId);

    /**
     * Actively checks payment status on PayOS for a specific order code.
     * If PayOS reports the order as PAID and the invoice is not yet paid,
     * records the payment and updates the invoice status.
     *
     * <p>This is the primary payment detection path used by the frontend modal.
     * It works regardless of whether the PayOS webhook can reach the backend
     * (e.g., during local development on localhost).</p>
     *
     * @param invoiceId the invoice being paid
     * @param orderCode the PayOS order code returned when the QR was created
     * @return updated invoice response (status will be PAID if payment was confirmed)
     */
    InvoiceResponse checkPayOSPayment(UUID invoiceId, long orderCode);
}
