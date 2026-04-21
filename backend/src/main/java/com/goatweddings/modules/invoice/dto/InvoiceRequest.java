package com.goatweddings.modules.invoice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Request DTO for creating an invoice from a booking.
 * Used in BM4 (Hóa đơn thanh toán).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceRequest {

    /**
     * The booking ID to create invoice for.
     */
    @NotNull(message = "Booking ID is required")
    private UUID bookingId;

    /**
     * The payment date for the invoice.
     * Used for penalty calculation (QD4).
     */
    @NotNull(message = "Payment date is required")
    private LocalDate paymentDate;
}
