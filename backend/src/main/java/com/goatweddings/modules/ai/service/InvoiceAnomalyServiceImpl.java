package com.goatweddings.modules.ai.service;

import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.entity.BookingService;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.booking.repository.BookingServiceRepository;
import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.entity.Payment;
import com.goatweddings.modules.invoice.repository.InvoiceRepository;
import com.goatweddings.modules.invoice.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rule-based GoatAI invoice anomaly detection.
 *
 * <p>Detection logic (6 anomaly types):</p>
 * <ul>
 *   <li>TOTAL_SUM_MISMATCH  – totalAmount ≠ tableAmt + serviceAmt + foodAmt</li>
 *   <li>FOOD_AMOUNT_MISMATCH – totalFoodAmount ≠ Σ(bf.unitPrice * bf.quantity)</li>
 *   <li>SERVICE_AMOUNT_MISMATCH – totalServiceAmount ≠ Σ(bs.unitPrice * bs.quantity)</li>
 *   <li>DEPOSIT_MISMATCH – invoice.depositAmount ≠ booking.depositAmount</li>
 *   <li>OVERPAYMENT – Σpayments.amount > totalAmount + penaltyAmount − depositAmount</li>
 *   <li>PENALTY_ERROR – penaltyAmount ≠ totalAmount × penaltyRate × penaltyDays</li>
 * </ul>
 *
 * <p>All comparisons use a tolerance of 1.00 VND to avoid floating-point noise.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceAnomalyServiceImpl implements InvoiceAnomalyService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final BookingServiceRepository bookingServiceRepository;

    /** Tolerance in VND — differences ≤ this are ignored. */
    private static final BigDecimal TOLERANCE = new BigDecimal("1.00");

    /** HIGH severity threshold: 1 000 000 VND total deviation. */
    private static final BigDecimal HIGH_THRESHOLD = new BigDecimal("1000000");

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public InvoiceAnomalyReport getAnomalyReport() {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        // ── 1. Batch-load invoices ───────────────────────────────────────────
        List<Invoice> allInvoices = invoiceRepository.findByTenantId(tenantId);
        if (allInvoices.isEmpty()) {
            return InvoiceAnomalyReport.builder()
                    .anomalies(Collections.emptyList())
                    .totalScanned(0)
                    .anomalyCount(0)
                    .highCount(0)
                    .mediumCount(0)
                    .analysisDate(LocalDate.now().toString())
                    .build();
        }

        List<UUID> bookingIds = allInvoices.stream()
                .map(Invoice::getBookingId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        // ── 2. Batch-load bookings ───────────────────────────────────────────
        Map<UUID, Booking> bookingMap = bookingRepository.findAllById(bookingIds)
                .stream()
                .collect(Collectors.toMap(Booking::getId, b -> b));

        // ── 3. Batch-load booking foods ──────────────────────────────────────
        List<BookingFood> allBfs = bookingIds.isEmpty()
                ? Collections.emptyList()
                : bookingFoodRepository.findByTenantIdAndBookingIdIn(tenantId, bookingIds);
        Map<UUID, List<BookingFood>> bfsByBooking = allBfs.stream()
                .collect(Collectors.groupingBy(BookingFood::getBookingId));

        // ── 4. Batch-load booking services ───────────────────────────────────
        List<BookingService> allBss = bookingIds.isEmpty()
                ? Collections.emptyList()
                : bookingServiceRepository.findByTenantIdAndBookingIdIn(tenantId, bookingIds);
        Map<UUID, List<BookingService>> bssByBooking = allBss.stream()
                .collect(Collectors.groupingBy(BookingService::getBookingId));

        // ── 5. Batch-load payments ────────────────────────────────────────────
        List<Payment> allPayments = paymentRepository.findByTenantId(tenantId);
        Map<UUID, List<Payment>> paysByInvoice = allPayments.stream()
                .collect(Collectors.groupingBy(Payment::getInvoiceId));

        // ── 6. Analyse each invoice ───────────────────────────────────────────
        List<InvoiceAnomalyDto> anomalies = new ArrayList<>();

        for (Invoice inv : allInvoices) {
            UUID bookingId = inv.getBookingId();
            Booking booking = bookingMap.get(bookingId);
            if (booking == null) continue; // can't analyse without booking

            List<BookingFood> bfs = bfsByBooking.getOrDefault(bookingId, Collections.emptyList());
            List<BookingService> bss = bssByBooking.getOrDefault(bookingId, Collections.emptyList());
            List<Payment> payments = paysByInvoice.getOrDefault(inv.getId(), Collections.emptyList());

            List<InvoiceAnomalyFieldDto> fields = detectAnomalies(inv, booking, bfs, bss, payments);

            if (!fields.isEmpty()) {
                BigDecimal totalDev = fields.stream()
                        .map(f -> f.getDeviation().abs())
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                String severity = totalDev.compareTo(HIGH_THRESHOLD) >= 0 ? "HIGH" : "MEDIUM";

                anomalies.add(InvoiceAnomalyDto.builder()
                        .invoiceId(inv.getId())
                        .invoiceCode(inv.getInvoiceCode())
                        .bookingId(bookingId)
                        .groomName(booking.getGroomName())
                        .brideName(booking.getBrideName())
                        .weddingDate(booking.getWeddingDate() != null
                                ? booking.getWeddingDate().toString() : null)
                        .hallName(booking.getHall() != null ? booking.getHall().getName() : null)
                        .status(inv.getStatus().name())
                        .statusDisplayName(inv.getStatusDisplayName())
                        .fields(fields)
                        .totalDeviation(totalDev)
                        .severity(severity)
                        .canAutoSync(true) // all anomaly types are correctable
                        .build());
            }
        }

        // Sort by totalDeviation descending
        anomalies.sort(Comparator.comparing(InvoiceAnomalyDto::getTotalDeviation).reversed());

        long highCount = anomalies.stream().filter(a -> "HIGH".equals(a.getSeverity())).count();
        long mediumCount = anomalies.stream().filter(a -> "MEDIUM".equals(a.getSeverity())).count();

        return InvoiceAnomalyReport.builder()
                .anomalies(anomalies)
                .totalScanned(allInvoices.size())
                .anomalyCount(anomalies.size())
                .highCount((int) highCount)
                .mediumCount((int) mediumCount)
                .analysisDate(LocalDate.now().toString())
                .build();
    }

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void syncInvoice(UUID invoiceId) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        Invoice inv = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));

        UUID bookingId = inv.getBookingId();
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt tiệc"));

        // Recalculate totalFoodAmount from bkg_booking_foods
        BigDecimal correctFood = bookingFoodRepository
                .findByTenantIdAndBookingId(tenantId, bookingId)
                .stream()
                .map(bf -> bf.getUnitPrice() != null && bf.getQuantity() != null
                        ? bf.getUnitPrice().multiply(BigDecimal.valueOf(bf.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Recalculate totalServiceAmount from bkg_booking_services
        BigDecimal correctService = bookingServiceRepository
                .findByTenantIdAndBookingId(tenantId, bookingId)
                .stream()
                .map(bs -> bs.getUnitPrice() != null && bs.getQuantity() != null
                        ? bs.getUnitPrice().multiply(BigDecimal.valueOf(bs.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // totalTableAmount = tableCount * tablePrice (from booking)
        BigDecimal correctTable = BigDecimal.ZERO;
        if (booking.getTableCount() != null && booking.getTablePrice() != null) {
            correctTable = booking.getTablePrice()
                    .multiply(BigDecimal.valueOf(booking.getTableCount()));
        }

        BigDecimal correctTotal = correctTable.add(correctService).add(correctFood);

        // Deposit from booking
        BigDecimal correctDeposit = booking.getDepositAmount() != null
                ? booking.getDepositAmount() : BigDecimal.ZERO;

        // Penalty: totalAmount * penaltyRate * penaltyDays
        BigDecimal correctPenalty = BigDecimal.ZERO;
        if (inv.getPenaltyDays() != null && inv.getPenaltyDays() > 0
                && inv.getPenaltyRate() != null) {
            correctPenalty = correctTotal
                    .multiply(inv.getPenaltyRate())
                    .multiply(BigDecimal.valueOf(inv.getPenaltyDays()))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal correctRemaining = correctTotal.add(correctPenalty).subtract(correctDeposit);

        // Persist
        inv.setTotalFoodAmount(correctFood.setScale(2, RoundingMode.HALF_UP));
        inv.setTotalServiceAmount(correctService.setScale(2, RoundingMode.HALF_UP));
        inv.setTotalTableAmount(correctTable.setScale(2, RoundingMode.HALF_UP));
        inv.setTotalAmount(correctTotal.setScale(2, RoundingMode.HALF_UP));
        inv.setDepositAmount(correctDeposit.setScale(2, RoundingMode.HALF_UP));
        inv.setPenaltyAmount(correctPenalty);
        inv.setRemainingAmount(correctRemaining.setScale(2, RoundingMode.HALF_UP));

        invoiceRepository.save(inv);
        log.info("GoatAI synced invoice {} (tenant {})", inv.getInvoiceCode(), tenantId);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private List<InvoiceAnomalyFieldDto> detectAnomalies(
            Invoice inv,
            Booking booking,
            List<BookingFood> bfs,
            List<BookingService> bss,
            List<Payment> payments) {

        List<InvoiceAnomalyFieldDto> result = new ArrayList<>();

        // ── FOOD_AMOUNT_MISMATCH ─────────────────────────────────────────────
        BigDecimal expectedFood = bfs.stream()
                .map(bf -> bf.getUnitPrice() != null && bf.getQuantity() != null
                        ? bf.getUnitPrice().multiply(BigDecimal.valueOf(bf.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal storedFood = orZero(inv.getTotalFoodAmount());
        BigDecimal foodDev = expectedFood.subtract(storedFood);
        if (foodDev.abs().compareTo(TOLERANCE) > 0) {
            result.add(InvoiceAnomalyFieldDto.builder()
                    .fieldName("total_food_amount")
                    .fieldLabel("Tổng tiền món ăn")
                    .anomalyType("FOOD_AMOUNT_MISMATCH")
                    .storedValue(storedFood)
                    .expectedValue(expectedFood)
                    .deviation(foodDev)
                    .description("Tổng tiền món ăn không khớp với chi tiết các món trong hợp đồng")
                    .build());
        }

        // ── SERVICE_AMOUNT_MISMATCH ──────────────────────────────────────────
        BigDecimal expectedService = bss.stream()
                .map(bs -> bs.getUnitPrice() != null && bs.getQuantity() != null
                        ? bs.getUnitPrice().multiply(BigDecimal.valueOf(bs.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal storedService = orZero(inv.getTotalServiceAmount());
        BigDecimal serviceDev = expectedService.subtract(storedService);
        if (serviceDev.abs().compareTo(TOLERANCE) > 0) {
            result.add(InvoiceAnomalyFieldDto.builder()
                    .fieldName("total_service_amount")
                    .fieldLabel("Tổng tiền dịch vụ")
                    .anomalyType("SERVICE_AMOUNT_MISMATCH")
                    .storedValue(storedService)
                    .expectedValue(expectedService)
                    .deviation(serviceDev)
                    .description("Tổng tiền dịch vụ không khớp với chi tiết dịch vụ trong hợp đồng")
                    .build());
        }

        // ── TOTAL_SUM_MISMATCH ───────────────────────────────────────────────
        BigDecimal storedTable = orZero(inv.getTotalTableAmount());
        BigDecimal expectedTotal = storedTable.add(storedService).add(storedFood)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal storedTotal = orZero(inv.getTotalAmount());
        BigDecimal totalDev = expectedTotal.subtract(storedTotal);
        if (totalDev.abs().compareTo(TOLERANCE) > 0) {
            result.add(InvoiceAnomalyFieldDto.builder()
                    .fieldName("total_amount")
                    .fieldLabel("Tổng tiền hóa đơn")
                    .anomalyType("TOTAL_SUM_MISMATCH")
                    .storedValue(storedTotal)
                    .expectedValue(expectedTotal)
                    .deviation(totalDev)
                    .description("Tổng tiền hóa đơn không bằng tổng (tiền bàn + dịch vụ + món ăn)")
                    .build());
        }

        // ── DEPOSIT_MISMATCH ─────────────────────────────────────────────────
        BigDecimal expectedDeposit = orZero(booking.getDepositAmount());
        BigDecimal storedDeposit = orZero(inv.getDepositAmount());
        BigDecimal depositDev = expectedDeposit.subtract(storedDeposit);
        if (depositDev.abs().compareTo(TOLERANCE) > 0) {
            result.add(InvoiceAnomalyFieldDto.builder()
                    .fieldName("deposit_amount")
                    .fieldLabel("Tiền đặt cọc")
                    .anomalyType("DEPOSIT_MISMATCH")
                    .storedValue(storedDeposit)
                    .expectedValue(expectedDeposit)
                    .deviation(depositDev)
                    .description("Tiền đặt cọc trong hóa đơn không khớp với khoản cọc đã ghi nhận trong hợp đồng")
                    .build());
        }

        // ── PENALTY_ERROR ────────────────────────────────────────────────────
        BigDecimal storedPenalty = orZero(inv.getPenaltyAmount());
        if (inv.getPenaltyDays() != null && inv.getPenaltyDays() > 0
                && inv.getPenaltyRate() != null) {
            BigDecimal expectedPenalty = storedTotal
                    .multiply(inv.getPenaltyRate())
                    .multiply(BigDecimal.valueOf(inv.getPenaltyDays()))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal penaltyDev = expectedPenalty.subtract(storedPenalty);
            if (penaltyDev.abs().compareTo(TOLERANCE) > 0) {
                result.add(InvoiceAnomalyFieldDto.builder()
                        .fieldName("penalty_amount")
                        .fieldLabel("Tiền phạt trễ hạn")
                        .anomalyType("PENALTY_ERROR")
                        .storedValue(storedPenalty)
                        .expectedValue(expectedPenalty)
                        .deviation(penaltyDev)
                        .description(String.format(
                                "Tiền phạt sai: lẽ ra phải là %.0f × %.4f × %d ngày = %,.0f VND",
                                storedTotal.doubleValue(),
                                inv.getPenaltyRate().doubleValue(),
                                inv.getPenaltyDays(),
                                expectedPenalty.doubleValue()))
                        .build());
            }
        }

        // ── OVERPAYMENT ──────────────────────────────────────────────────────
        BigDecimal totalPaid = payments.stream()
                .map(p -> p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Amount customer still owes = totalAmount + penaltyAmount − depositAmount
        BigDecimal amountOwed = storedTotal
                .add(storedPenalty)
                .subtract(storedDeposit);

        BigDecimal overpayment = totalPaid.subtract(amountOwed);
        if (overpayment.compareTo(TOLERANCE) > 0) {
            result.add(InvoiceAnomalyFieldDto.builder()
                    .fieldName("payments_total")
                    .fieldLabel("Tổng thanh toán")
                    .anomalyType("OVERPAYMENT")
                    .storedValue(totalPaid)
                    .expectedValue(amountOwed)
                    .deviation(overpayment)
                    .description(String.format(
                            "Khách đã thanh toán %,.0f VND nhưng chỉ cần trả %,.0f VND — thu lố %,.0f VND",
                            totalPaid.doubleValue(),
                            amountOwed.doubleValue(),
                            overpayment.doubleValue()))
                    .build());
        }

        return result;
    }

    private BigDecimal orZero(BigDecimal v) {
        return v != null ? v.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
    }
}
