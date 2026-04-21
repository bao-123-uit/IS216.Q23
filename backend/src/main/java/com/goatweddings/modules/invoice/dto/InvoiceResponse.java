package com.goatweddings.modules.invoice.dto;

import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.invoice.entity.Invoice;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO for Invoice (BM4 - Hóa đơn thanh toán).
 * Contains all invoice fields, booking info, services list, and amounts.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponse {

    // ==================== Invoice Info ====================

    private UUID id;
    private String invoiceCode;
    private LocalDate paymentDate;
    private String status;
    private String statusDisplayName;

    // ==================== Booking Info (Groom & Bride) ====================

    private UUID bookingId;
    private String bookingCode;
    private String groomName;
    private String brideName;
    private String phone;
    private LocalDate weddingDate;
    private String shift;
    private String shiftDisplayName;

    // ==================== Hall Info ====================

    private UUID hallId;
    private String hallName;

    // ==================== Table Info ====================

    private Integer tableCount;
    private Integer reserveTables;
    private BigDecimal tablePrice;

    // ==================== Amount Fields (BM4) ====================

    private BigDecimal totalTableAmount;
    private BigDecimal totalServiceAmount;
    private BigDecimal totalFoodAmount;
    private BigDecimal totalAmount;
    private BigDecimal depositAmount;

    // ==================== Penalty Fields (QD4) ====================

    private Integer penaltyDays;
    private BigDecimal penaltyRate;
    private BigDecimal penaltyAmount;

    // ==================== Remaining Amount ====================

    private BigDecimal remainingAmount;

    // ==================== Services List ====================

    private List<ServiceItem> services;

    // ==================== Foods List ====================

    private List<FoodItem> foods;

    // ==================== Payments List ====================

    private List<PaymentResponse> payments;

    // ==================== Audit Fields ====================

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    // ==================== Nested DTOs ====================

    /**
     * Service item in invoice.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ServiceItem {
        private UUID id;
        private UUID serviceId;
        private String serviceName;
        private String serviceCode;
        private String unit;
        private BigDecimal unitPrice;
        private Integer quantity;
        private BigDecimal amount;
        private String notes;
    }

    /**
     * Food item in invoice.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FoodItem {
        private UUID id;
        private UUID foodId;
        private String foodName;
        private String foodCode;
        private String category;
        private BigDecimal unitPrice;
        private Integer quantity;
        private BigDecimal amount;
        private String notes;
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates InvoiceResponse from Invoice entity.
     *
     * @param invoice  the invoice entity
     * @param services list of booking services
     * @param foods    list of booking foods
     * @return InvoiceResponse
     */
    public static InvoiceResponse fromEntity(Invoice invoice,
                                              List<ServiceItem> services,
                                              List<FoodItem> foods,
                                              List<PaymentResponse> payments) {
        Booking booking = invoice.getBooking();

        InvoiceResponseBuilder builder = InvoiceResponse.builder()
                // Invoice info
                .id(invoice.getId())
                .invoiceCode(invoice.getInvoiceCode())
                .paymentDate(invoice.getPaymentDate())
                .status(invoice.getStatus().name())
                .statusDisplayName(invoice.getStatusDisplayName())
                // Amounts
                .totalTableAmount(invoice.getTotalTableAmount())
                .totalServiceAmount(invoice.getTotalServiceAmount())
                .totalFoodAmount(invoice.getTotalFoodAmount())
                .totalAmount(invoice.getTotalAmount())
                .depositAmount(invoice.getDepositAmount())
                // Penalty
                .penaltyDays(invoice.getPenaltyDays())
                .penaltyRate(invoice.getPenaltyRate())
                .penaltyAmount(invoice.getPenaltyAmount())
                // Remaining
                .remainingAmount(invoice.getRemainingAmount())
                // Lists
                .services(services)
                .foods(foods)
                .payments(payments != null ? payments : List.of())
                // Audit
                .createdAt(invoice.getCreatedAt())
                .updatedAt(invoice.getUpdatedAt());

        // Booking info
        if (booking != null) {
            builder
                    .bookingId(booking.getId())
                    .bookingCode(booking.getCode())
                    .groomName(booking.getGroomName())
                    .brideName(booking.getBrideName())
                    .phone(booking.getPhone())
                    .weddingDate(booking.getWeddingDate())
                    .shift(booking.getShift().name())
                    .shiftDisplayName(booking.getShiftDisplayName())
                    .tableCount(booking.getTableCount())
                    .reserveTables(booking.getReserveTables())
                    .tablePrice(booking.getTablePrice());

            // Hall info
            if (booking.getHall() != null) {
                builder
                        .hallId(booking.getHall().getId())
                        .hallName(booking.getHall().getName());
            }
        }

        return builder.build();
    }

    /**
     * Creates InvoiceResponse from Invoice entity (without services/foods lists).
     *
     * @param invoice the invoice entity
     * @return InvoiceResponse
     */
    public static InvoiceResponse fromEntity(Invoice invoice) {
        return fromEntity(invoice, null, null, null);
    }
}
