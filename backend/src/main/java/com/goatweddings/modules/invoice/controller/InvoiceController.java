package com.goatweddings.modules.invoice.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.invoice.dto.InvoiceRequest;
import com.goatweddings.modules.invoice.dto.InvoiceResponse;
import com.goatweddings.modules.invoice.dto.PayOSLinkResponse;
import com.goatweddings.modules.invoice.dto.PaymentRequest;
import com.goatweddings.modules.invoice.dto.PaymentResponse;
import com.goatweddings.modules.invoice.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST Controller for Invoice management (BM4 - Hóa đơn thanh toán).
 *
 * <p>Endpoints:</p>
 * <ul>
 *   <li>POST /api/v1/invoices - Create invoice from booking</li>
 *   <li>GET /api/v1/invoices/{id} - Get invoice by ID</li>
 *   <li>GET /api/v1/invoices - Search invoices with filters</li>
 *   <li>POST /api/v1/invoices/{id}/payments - Add payment to invoice</li>
 *   <li>GET /api/v1/invoices/{id}/payments - Get payments for invoice</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Invoice", description = "Invoice management APIs (BM4)")
public class InvoiceController {

    private final InvoiceService invoiceService;

    // ==================== POST /invoices ====================

    /**
     * Creates a new invoice from a booking (BM4).
     *
     * @param request invoice creation request
     * @return created invoice response
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Create invoice from booking",
            description = "Creates a new invoice for a booking with calculated amounts and penalty (QD4)")
    public ResponseEntity<ApiResponse<InvoiceResponse>> createInvoice(
            @Valid @RequestBody InvoiceRequest request) {

        log.info("Creating invoice for booking: {}", request.getBookingId());

        InvoiceResponse response = invoiceService.createFromBooking(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo hóa đơn thành công", response));
    }

    // ==================== GET /invoices/{id} ====================

    /**
     * Gets an invoice by ID.
     *
     * @param id invoice ID
     * @return invoice response with details
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Get invoice by ID",
            description = "Retrieves invoice details including booking info, services, and foods")
    public ResponseEntity<ApiResponse<InvoiceResponse>> getInvoiceById(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id) {

        log.debug("Getting invoice by ID: {}", id);

        InvoiceResponse response = invoiceService.findById(id);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== GET /invoices ====================

    /**
     * Searches invoices with optional filters.
     *
     * @param status    optional status filter (UNPAID, PARTIAL, PAID)
     * @param startDate optional start date filter
     * @param endDate   optional end date filter
     * @param page      page number (0-based)
     * @param size      page size
     * @return paginated invoice results
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Search invoices",
            description = "Searches invoices with optional status and date filters")
    public ResponseEntity<ApiResponse<PagedResponse<InvoiceResponse>>> searchInvoices(
            @Parameter(description = "Invoice status: UNPAID, PARTIAL, PAID")
            @RequestParam(required = false) String status,

            @Parameter(description = "Start date (yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,

            @Parameter(description = "End date (yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,

            @Parameter(description = "Page number (0-based)")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size) {

        log.debug("Searching invoices - status: {}, startDate: {}, endDate: {}, page: {}, size: {}",
                status, startDate, endDate, page, size);

        PagedResponse<InvoiceResponse> response = invoiceService.search(status, startDate, endDate, page, size);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Gets all invoices without pagination.
     *
     * @return list of all invoices
     */
    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get all invoices",
            description = "Retrieves all invoices for the current tenant")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getAllInvoices() {

        log.debug("Getting all invoices");

        List<InvoiceResponse> response = invoiceService.findAll();

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== GET /invoices/booking/{bookingId} ====================

    /**
     * Gets invoice by booking ID.
     *
     * @param bookingId booking ID
     * @return invoice response
     */
    @GetMapping("/booking/{bookingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Get invoice by booking ID",
            description = "Retrieves invoice for a specific booking")
    public ResponseEntity<ApiResponse<InvoiceResponse>> getInvoiceByBookingId(
            @Parameter(description = "Booking ID")
            @PathVariable UUID bookingId) {

        log.debug("Getting invoice for booking: {}", bookingId);

        InvoiceResponse response = invoiceService.findByBookingId(bookingId);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== POST /invoices/{id}/payments ====================

    /**
     * Adds a payment to an invoice.
     *
     * @param id      invoice ID
     * @param request payment request
     * @return created payment response
     */
    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Add payment to invoice",
            description = "Records a payment for an invoice. Updates invoice status automatically.")
    public ResponseEntity<ApiResponse<PaymentResponse>> addPayment(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id,

            @Valid @RequestBody PaymentRequest request) {

        log.info("Adding payment to invoice: {}", id);

        // Ensure the invoice ID in path matches request
        request.setInvoiceId(id);

        PaymentResponse response = invoiceService.addPayment(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Ghi nhận thanh toán thành công", response));
    }

    // ==================== GET /invoices/{id}/payments ====================

    /**
     * Gets all payments for an invoice.
     *
     * @param id invoice ID
     * @return list of payment responses
     */
    @GetMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Get payments for invoice",
            description = "Retrieves all payments recorded for an invoice")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getPayments(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id) {

        log.debug("Getting payments for invoice: {}", id);

        List<PaymentResponse> response = invoiceService.getPayments(id);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== POST /invoices/{id}/calculate-penalty ====================

    /**
     * Calculates penalty for late payment (QD4).
     *
     * @param id          invoice ID
     * @param paymentDate actual payment date
     * @return updated invoice with penalty
     */
    @PostMapping("/{id}/calculate-penalty")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Calculate late payment penalty",
            description = "Calculates penalty based on payment date vs wedding date (QD4)")
    public ResponseEntity<ApiResponse<InvoiceResponse>> calculatePenalty(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id,

            @Parameter(description = "Payment date (yyyy-MM-dd)")
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paymentDate) {

        log.info("Calculating penalty for invoice: {} with payment date: {}", id, paymentDate);

        InvoiceResponse response = invoiceService.calculatePenalty(id, paymentDate);

        return ResponseEntity.ok(ApiResponse.success("Tính tiền phạt thành công", response));
    }

    // ==================== PUT /invoices/{id}/mark-paid ====================

    /**
     * Marks an invoice as fully paid.
     *
     * @param id invoice ID
     * @return updated invoice
     */
    @PutMapping("/{id}/mark-paid")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Mark invoice as paid",
            description = "Manually marks an invoice as fully paid")
    public ResponseEntity<ApiResponse<InvoiceResponse>> markAsPaid(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id) {

        log.info("Marking invoice as paid: {}", id);

        InvoiceResponse response = invoiceService.markAsPaid(id);

        return ResponseEntity.ok(ApiResponse.success("Đánh dấu đã thanh toán thành công", response));
    }

    // ==================== POST /invoices/{id}/payos-link ====================

    /**
     * Creates a PayOS QR payment link for an invoice.
     * Calculates current penalty and returns QR data for the frontend modal.
     *
     * @param id invoice ID
     * @return PayOS link response with QR data and display info
     */
    @PostMapping("/{id}/payos-link")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Create PayOS QR payment link",
            description = "Generates a PayOS QR code for bank transfer payment. Amount is 1000 VND (test mode).")
    public ResponseEntity<ApiResponse<PayOSLinkResponse>> createPayOSLink(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id) {

        log.info("Creating PayOS link for invoice: {}", id);

        PayOSLinkResponse response = invoiceService.createPayOSLink(id);

        return ResponseEntity.ok(ApiResponse.success("Tạo mã QR thanh toán thành công", response));
    }

    // ==================== POST /invoices/{id}/payos-check ====================

    /**
     * Actively checks PayOS payment status for a given order code.
     * Called by the frontend polling loop — queries PayOS API directly and
     * records the payment if confirmed. Works on localhost where PayOS cannot
     * reach the webhook endpoint.
     *
     * @param id        invoice ID
     * @param orderCode the PayOS order code returned when the QR was created
     * @return updated invoice (status will be PAID if payment was confirmed)
     */
    @PostMapping("/{id}/payos-check")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Check PayOS payment status",
            description = "Polls PayOS API for payment confirmation and records payment if successful.")
    public ResponseEntity<ApiResponse<InvoiceResponse>> checkPayOSPayment(
            @Parameter(description = "Invoice ID")
            @PathVariable UUID id,

            @Parameter(description = "PayOS order code from the QR creation response")
            @RequestParam long orderCode) {

        log.info("Checking PayOS payment for invoice: {}, orderCode: {}", id, orderCode);

        InvoiceResponse response = invoiceService.checkPayOSPayment(id, orderCode);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== GET /invoices/exists/booking/{bookingId} ====================

    /**
     * Checks if an invoice exists for a booking.
     *
     * @param bookingId booking ID
     * @return true if invoice exists
     */
    @GetMapping("/exists/booking/{bookingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @Operation(summary = "Check if invoice exists for booking",
            description = "Returns true if an invoice already exists for the given booking")
    public ResponseEntity<ApiResponse<Boolean>> existsByBookingId(
            @Parameter(description = "Booking ID")
            @PathVariable UUID bookingId) {

        log.debug("Checking if invoice exists for booking: {}", bookingId);

        boolean exists = invoiceService.existsByBookingId(bookingId);

        return ResponseEntity.ok(ApiResponse.success(exists));
    }
}
