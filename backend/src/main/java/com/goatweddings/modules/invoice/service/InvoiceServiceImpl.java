package com.goatweddings.modules.invoice.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.entity.BookingService;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.booking.repository.BookingServiceRepository;
import com.goatweddings.modules.invoice.dto.InvoiceRequest;
import com.goatweddings.modules.invoice.dto.InvoiceResponse;
import com.goatweddings.modules.invoice.dto.PayOSLinkResponse;
import com.goatweddings.modules.invoice.dto.PaymentRequest;
import com.goatweddings.modules.invoice.dto.PaymentResponse;
import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.entity.Invoice.InvoiceStatus;
import com.goatweddings.modules.invoice.entity.Payment;
import com.goatweddings.modules.invoice.entity.Payment.PaymentMethod;
import com.goatweddings.modules.invoice.repository.InvoiceRepository;
import com.goatweddings.modules.invoice.repository.PaymentRepository;
import com.goatweddings.modules.system.setting.service.SettingService;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of InvoiceService for BM4 (Hóa đơn thanh toán).
 *
 * <p>Business Logic:</p>
 * <ol>
 *   <li>Load booking with foods and services</li>
 *   <li>Calculate totalTableAmount = tableCount * tablePrice</li>
 *   <li>Calculate totalServiceAmount from booking services</li>
 *   <li>Calculate totalFoodAmount from booking foods</li>
 *   <li>totalAmount = sum of all three</li>
 *   <li>QD4: Calculate late payment penalty if enabled</li>
 *   <li>remainingAmount = totalAmount + penaltyAmount - depositAmount</li>
 *   <li>Generate invoice code (INV-YYYYMMDD-XXX)</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class InvoiceServiceImpl implements InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final BookingServiceRepository bookingServiceRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final TenantRepository tenantRepository;
    private final SettingService settingService;
    private final PayOSService payOSService;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final BigDecimal DEFAULT_PENALTY_RATE = new BigDecimal("0.01"); // 1% per day

    // ==================== Create Invoice ====================

    /**
     * Creates invoice from booking.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public InvoiceResponse createFromBooking(InvoiceRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.info("Creating invoice from booking {} for tenant {}", request.getBookingId(), tenantId);

        // 1. Get booking with validation
        UUID bookingId = request.getBookingId();
        Booking booking = bookingRepository.findByIdAndTenantId(bookingId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", bookingId));

        // Check if invoice already exists for this booking
        if (invoiceRepository.existsByTenantIdAndBookingId(tenantId, bookingId)) {
            throw new BadRequestException("Hóa đơn đã tồn tại cho đặt tiệc này", "INVOICE_EXISTS");
        }

        // Get tenant
        Tenant tenant = getTenant(tenantId);

        // 2. Calculate totalTableAmount = tableCount * tablePrice
        BigDecimal totalTableAmount = booking.getTablePrice()
                .multiply(BigDecimal.valueOf(booking.getTableCount()));

        // 3. Calculate totalServiceAmount from booking services
        List<BookingService> bookingServices = bookingServiceRepository
                .findByTenantIdAndBookingId(tenantId, bookingId);
        BigDecimal totalServiceAmount = calculateTotalServiceAmount(tenantId, bookingId, bookingServices);

        // 4. Calculate totalFoodAmount from booking foods
        List<BookingFood> bookingFoods = bookingFoodRepository
                .findByTenantIdAndBookingId(tenantId, bookingId);
        BigDecimal totalFoodAmount = calculateTotalFoodAmount(tenantId, bookingId, bookingFoods);

        // 5. totalAmount = sum of all three
        BigDecimal totalAmount = totalTableAmount.add(totalServiceAmount).add(totalFoodAmount);

        // 6. QD4: Calculate late payment penalty
        LocalDate paymentDate = request.getPaymentDate();
        LocalDate weddingDate = booking.getWeddingDate();
        BigDecimal depositAmount = booking.getDepositAmount() != null ? booking.getDepositAmount() : BigDecimal.ZERO;

        int penaltyDays = 0;
        BigDecimal penaltyRate = DEFAULT_PENALTY_RATE;
        BigDecimal penaltyAmount = BigDecimal.ZERO;

        // Check if penalty is enabled
        boolean penaltyEnabled = settingService.isPenaltyEnabled();
        if (penaltyEnabled && paymentDate.isAfter(weddingDate)) {
            penaltyDays = (int) ChronoUnit.DAYS.between(weddingDate, paymentDate);
            penaltyRate = settingService.getPenaltyRate();
            if (penaltyRate == null) {
                penaltyRate = DEFAULT_PENALTY_RATE;
            }
            // penaltyAmount = totalAmount * penaltyRate * penaltyDays
            penaltyAmount = totalAmount
                    .multiply(penaltyRate)
                    .multiply(BigDecimal.valueOf(penaltyDays))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        // 7. remainingAmount = totalAmount + penaltyAmount - depositAmount
        BigDecimal remainingAmount = totalAmount.add(penaltyAmount).subtract(depositAmount);

        // 8. Generate invoice code (INV-YYYYMMDD-XXX)
        String invoiceCode = generateInvoiceCode(tenantId, paymentDate);

        // Build and save invoice
        Invoice invoice = Invoice.builder()
                .tenant(tenant)
                .booking(booking)
                .invoiceCode(invoiceCode)
                .paymentDate(paymentDate)
                .totalTableAmount(totalTableAmount)
                .totalServiceAmount(totalServiceAmount)
                .totalFoodAmount(totalFoodAmount)
                .totalAmount(totalAmount)
                .depositAmount(depositAmount)
                .penaltyDays(penaltyDays)
                .penaltyRate(penaltyRate)
                .penaltyAmount(penaltyAmount)
                .remainingAmount(remainingAmount)
                .status(InvoiceStatus.UNPAID)
                .build();

        invoice = invoiceRepository.save(invoice);
        log.info("Created invoice {} for booking {}", invoiceCode, booking.getCode());

        // Build response with services, foods and empty payments (new invoice has no payments yet)
        return buildInvoiceResponse(invoice, bookingServices, bookingFoods, List.of());
    }

    // ==================== Find Operations ====================

    /**
     * Finds invoice by ID.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public InvoiceResponse findById(UUID id) {
        UUID tenantId = getCurrentTenantId();
        Invoice invoice = invoiceRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));
        return buildInvoiceResponseWithDetails(invoice);
    }

    /**
     * Finds invoice by booking ID.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public InvoiceResponse findByBookingId(UUID bookingId) {
        UUID tenantId = getCurrentTenantId();
        Invoice invoice = invoiceRepository.findByTenantIdAndBookingId(tenantId, bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "bookingId", bookingId));
        return buildInvoiceResponseWithDetails(invoice);
    }

    /**
     * Searches invoices by status and date range.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<InvoiceResponse> search(String status, LocalDate startDate, LocalDate endDate, int page, int size) {
        UUID tenantId = getCurrentTenantId();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "paymentDate"));

        InvoiceStatus invoiceStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                invoiceStatus = InvoiceStatus.valueOf(status.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Trạng thái không hợp lệ: " + status);
            }
        }

        Page<Invoice> invoicePage;
        if (invoiceStatus == null) {
            invoicePage = invoiceRepository.searchByDateRange(tenantId, startDate, endDate, pageable);
        } else {
            invoicePage = invoiceRepository.searchByDateRangeAndStatus(tenantId, invoiceStatus, startDate, endDate, pageable);
        }

        return PagedResponse.of(invoicePage, this::buildInvoiceResponseWithDetails);
    }

    /**
     * Finds all invoices.
     * ACCESS: ADMIN, MANAGER - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<InvoiceResponse> findAll() {
        UUID tenantId = getCurrentTenantId();
        List<Invoice> invoices = invoiceRepository.findByTenantIdOrderByPaymentDateDesc(tenantId);
        return invoices.stream()
                .map(this::buildInvoiceResponseWithDetails)
                .collect(Collectors.toList());
    }

    // ==================== Payment Operations ====================

    /**
     * Adds payment to invoice.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PaymentResponse addPayment(PaymentRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.info("Adding payment to invoice {} for tenant {}", request.getInvoiceId(), tenantId);

        // Get invoice
        Invoice invoice = invoiceRepository.findByIdAndTenantId(request.getInvoiceId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", request.getInvoiceId()));

        // Validate invoice is not already paid
        if (invoice.isPaid()) {
            throw new BadRequestException("Hóa đơn đã thanh toán hoàn tất", "INVOICE_ALREADY_PAID");
        }

        // Validate payment amount
        BigDecimal paymentAmount = request.getAmount();
        if (paymentAmount.compareTo(invoice.getRemainingAmount()) > 0) {
            throw BadRequestException.paymentExceedsRemaining(
                    paymentAmount.doubleValue(),
                    invoice.getRemainingAmount().doubleValue());
        }

        // Get tenant
        Tenant tenant = getTenant(tenantId);

        // Parse payment method
        PaymentMethod paymentMethod;
        try {
            paymentMethod = PaymentMethod.valueOf(request.getPaymentMethod().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Phương thức thanh toán không hợp lệ: " + request.getPaymentMethod());
        }

        // Create payment
        Payment payment = Payment.builder()
                .tenant(tenant)
                .invoice(invoice)
                .amount(paymentAmount)
                .paymentMethod(paymentMethod)
                .referenceCode(request.getReferenceCode())
                .notes(request.getNotes())
                .build();

        payment = paymentRepository.save(payment);

        // Update invoice remaining amount and status
        BigDecimal newRemaining = invoice.getRemainingAmount().subtract(paymentAmount);
        invoice.setRemainingAmount(newRemaining);

        if (newRemaining.compareTo(BigDecimal.ZERO) <= 0) {
            invoice.markPaid();
        } else {
            invoice.markPartiallyPaid();
        }

        invoiceRepository.save(invoice);
        log.info("Payment {} added to invoice {}, remaining: {}", payment.getId(), invoice.getInvoiceCode(), newRemaining);

        return buildPaymentResponse(payment);
    }

    /**
     * Gets payments for invoice.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<PaymentResponse> getPayments(UUID invoiceId) {
        UUID tenantId = getCurrentTenantId();

        // Verify invoice exists and belongs to tenant
        if (!invoiceRepository.findByIdAndTenantId(invoiceId, tenantId).isPresent()) {
            throw new ResourceNotFoundException("Invoice", "id", invoiceId);
        }

        List<Payment> payments = paymentRepository.findByTenantIdAndInvoiceId(tenantId, invoiceId);
        return payments.stream()
                .map(this::buildPaymentResponse)
                .collect(Collectors.toList());
    }

    // ==================== Penalty Calculation ====================

    /**
     * Calculates penalty for invoice.
     * ACCESS: ADMIN, MANAGER - invoice management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public InvoiceResponse calculatePenalty(UUID invoiceId, LocalDate paymentDate) {
        UUID tenantId = getCurrentTenantId();
        log.info("Calculating penalty for invoice {} with payment date {}", invoiceId, paymentDate);

        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        // Get wedding date from booking
        Booking booking = invoice.getBooking();
        LocalDate weddingDate = booking.getWeddingDate();

        // Check if penalty is enabled (QD4)
        boolean penaltyEnabled = settingService.isPenaltyEnabled();
        if (!penaltyEnabled) {
            log.info("Penalty is disabled for tenant {}", tenantId);
            return buildInvoiceResponseWithDetails(invoice);
        }

        // Calculate penalty only if payment is after wedding date
        if (paymentDate.isAfter(weddingDate)) {
            int penaltyDays = (int) ChronoUnit.DAYS.between(weddingDate, paymentDate);
            BigDecimal penaltyRate = settingService.getPenaltyRate();
            if (penaltyRate == null) {
                penaltyRate = DEFAULT_PENALTY_RATE;
            }

            // penaltyAmount = totalAmount * penaltyRate * penaltyDays
            BigDecimal penaltyAmount = invoice.getTotalAmount()
                    .multiply(penaltyRate)
                    .multiply(BigDecimal.valueOf(penaltyDays))
                    .setScale(2, RoundingMode.HALF_UP);

            invoice.setPenaltyDays(penaltyDays);
            invoice.setPenaltyRate(penaltyRate);
            invoice.setPenaltyAmount(penaltyAmount);

            // Recalculate remaining amount
            BigDecimal remainingAmount = invoice.getTotalAmount()
                    .add(penaltyAmount)
                    .subtract(invoice.getDepositAmount());

            // Subtract already paid amounts
            BigDecimal totalPaid = paymentRepository.sumAmountByTenantIdAndInvoiceId(tenantId, invoiceId);
            if (totalPaid != null) {
                remainingAmount = remainingAmount.subtract(totalPaid);
            }

            invoice.setRemainingAmount(remainingAmount);
            invoice.setPaymentDate(paymentDate);

            invoice = invoiceRepository.save(invoice);
            log.info("Penalty calculated for invoice {}: {} days, amount {}",
                    invoice.getInvoiceCode(), penaltyDays, penaltyAmount);
        }

        return buildInvoiceResponseWithDetails(invoice);
    }

    // ==================== Status Operations ====================

    /**
     * Marks invoice as paid.
     * ACCESS: ADMIN, MANAGER - invoice management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public InvoiceResponse markAsPaid(UUID invoiceId) {
        UUID tenantId = getCurrentTenantId();
        log.info("Marking invoice {} as paid", invoiceId);

        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        invoice.markPaid();
        invoice = invoiceRepository.save(invoice);

        log.info("Invoice {} marked as paid", invoice.getInvoiceCode());
        return buildInvoiceResponseWithDetails(invoice);
    }

    /**
     * Checks if invoice exists for booking.
     * ACCESS: ADMIN, MANAGER, STAFF - invoice management.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByBookingId(UUID bookingId) {
        UUID tenantId = getCurrentTenantId();
        return invoiceRepository.existsByTenantIdAndBookingId(tenantId, bookingId);
    }

    // ==================== PayOS Integration ====================

    /**
     * Creates a PayOS QR payment link for the invoice.
     * Calculates current penalty and calls PayOS API.
     * ACCESS: ADMIN, MANAGER, STAFF.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public com.goatweddings.modules.invoice.dto.PayOSLinkResponse createPayOSLink(UUID invoiceId) {
        UUID tenantId = getCurrentTenantId();

        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        if (invoice.isPaid()) {
            throw new BadRequestException("Hóa đơn đã thanh toán hoàn tất", "INVOICE_ALREADY_PAID");
        }

        Booking booking = invoice.getBooking();
        BigDecimal penaltyRate = settingService.getPenaltyRate();
        if (penaltyRate == null) penaltyRate = DEFAULT_PENALTY_RATE;

        return payOSService.createPaymentLink(
                invoice,
                booking.getCode(),
                booking.getGroomName(),
                booking.getBrideName(),
                booking.getWeddingDate(),
                penaltyRate,
                tenantId);
    }

    // ==================== PayOS Payment Check ====================

    /**
     * Checks PayOS payment status and records payment if confirmed.
     * ACCESS: ADMIN, MANAGER, STAFF.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public InvoiceResponse checkPayOSPayment(UUID invoiceId, long orderCode) {
        UUID tenantId = getCurrentTenantId();

        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        if (!invoice.isPaid()) {
            // Delegate to PayOSService which calls PayOS API and records payment
            payOSService.checkAndProcessPayment(orderCode, invoiceId, tenantId);
            // Reload invoice to pick up any changes made by checkAndProcessPayment
            invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
        }

        return buildInvoiceResponseWithDetails(invoice);
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets current tenant ID from TenantContext.
     * Multi-tenant isolation: Ensures all operations are scoped to the authenticated user's tenant.
     *
     * @return the current tenant UUID
     * @throws IllegalStateException if tenant context is not set
     */
    private UUID getCurrentTenantId() {
        return TenantContext.requireCurrentTenantUUID();
    }

    /**
     * Gets tenant entity by ID.
     */
    private Tenant getTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy tenant"));
    }

    /**
     * Calculates total service amount from booking services.
     */
    private BigDecimal calculateTotalServiceAmount(UUID tenantId, UUID bookingId, List<BookingService> services) {
        if (services == null || services.isEmpty()) {
            BigDecimal calculated = bookingServiceRepository.calculateTotalServiceAmount(tenantId, bookingId);
            return calculated != null ? calculated : BigDecimal.ZERO;
        }
        return services.stream()
                .map(BookingService::calculateTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calculates total food amount from booking foods.
     */
    private BigDecimal calculateTotalFoodAmount(UUID tenantId, UUID bookingId, List<BookingFood> foods) {
        if (foods == null || foods.isEmpty()) {
            BigDecimal calculated = bookingFoodRepository.calculateTotalFoodAmount(tenantId, bookingId);
            return calculated != null ? calculated : BigDecimal.ZERO;
        }
        return foods.stream()
                .map(BookingFood::calculateTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Generates invoice code in format: INV-YYYYMMDD-XXX
     */
    private String generateInvoiceCode(UUID tenantId, LocalDate paymentDate) {
        String dateStr = paymentDate.format(DATE_FORMATTER);
        String prefix = "INV-" + dateStr + "-";

        // Find existing invoices for this date to determine sequence
        long count = invoiceRepository.countByTenantIdAndPaymentDate(tenantId, paymentDate);
        String sequence = String.format("%03d", count + 1);

        String code = prefix + sequence;

        // Ensure uniqueness
        while (invoiceRepository.existsByTenantIdAndInvoiceCode(tenantId, code)) {
            count++;
            sequence = String.format("%03d", count + 1);
            code = prefix + sequence;
        }

        return code;
    }

    /**
     * Builds InvoiceResponse with services, foods, and payments lists.
     */
    private InvoiceResponse buildInvoiceResponse(Invoice invoice,
                                                  List<BookingService> bookingServices,
                                                  List<BookingFood> bookingFoods,
                                                  List<PaymentResponse> payments) {
        List<InvoiceResponse.ServiceItem> services = bookingServices.stream()
                .map(this::toServiceItem)
                .collect(Collectors.toList());

        List<InvoiceResponse.FoodItem> foods = bookingFoods.stream()
                .map(this::toFoodItem)
                .collect(Collectors.toList());

        return InvoiceResponse.fromEntity(invoice, services, foods, payments);
    }

    /**
     * Builds InvoiceResponse with details loaded from database.
     */
    private InvoiceResponse buildInvoiceResponseWithDetails(Invoice invoice) {
        UUID tenantId = invoice.getTenantId();
        UUID bookingId = invoice.getBookingId();

        List<BookingService> bookingServices = bookingServiceRepository
                .findByTenantIdAndBookingIdWithService(tenantId, bookingId);
        List<BookingFood> bookingFoods = bookingFoodRepository
                .findByTenantIdAndBookingIdWithFood(tenantId, bookingId);

        List<Payment> rawPayments = paymentRepository.findByTenantIdAndInvoiceId(tenantId, invoice.getId());
        List<PaymentResponse> payments = rawPayments.stream()
                .map(this::buildPaymentResponse)
                .collect(Collectors.toList());

        return buildInvoiceResponse(invoice, bookingServices, bookingFoods, payments);
    }

    /**
     * Converts BookingService to ServiceItem DTO.
     */
    private InvoiceResponse.ServiceItem toServiceItem(BookingService bs) {
        return InvoiceResponse.ServiceItem.builder()
                .id(bs.getId())
                .serviceId(bs.getServiceId())
                .serviceName(bs.getServiceName())
                .serviceCode(bs.getServiceCode())
                .unit(bs.getServiceUnit())
                .unitPrice(bs.getUnitPrice())
                .quantity(bs.getQuantity())
                .amount(bs.calculateTotal())
                .notes(bs.getNotes())
                .build();
    }

    /**
     * Converts BookingFood to FoodItem DTO.
     */
    private InvoiceResponse.FoodItem toFoodItem(BookingFood bf) {
        return InvoiceResponse.FoodItem.builder()
                .id(bf.getId())
                .foodId(bf.getFoodId())
                .foodName(bf.getFoodName())
                .foodCode(bf.getFoodCode())
                .category(bf.getFoodCategory())
                .unitPrice(bf.getUnitPrice())
                .quantity(bf.getQuantity())
                .amount(bf.calculateTotal())
                .notes(bf.getNotes())
                .build();
    }

    /**
     * Builds PaymentResponse from Payment entity.
     */
    private PaymentResponse buildPaymentResponse(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .invoiceId(payment.getInvoiceId())
                .amount(payment.getAmount())
                .paymentMethod(payment.getPaymentMethod().name())
                .paymentMethodDisplayName(payment.getPaymentMethodDisplayName())
                .paymentDate(payment.getPaymentDate())
                .referenceCode(payment.getReferenceCode())
                .notes(payment.getNotes())
                .build();
    }
}
