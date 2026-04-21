package com.goatweddings.modules.invoice.dto;

import com.goatweddings.modules.invoice.entity.Payment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO for Payment entity.
 * Used for returning payment information in API responses.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    /**
     * Payment ID.
     */
    private UUID id;

    /**
     * Invoice ID this payment belongs to.
     */
    private UUID invoiceId;

    /**
     * Payment amount.
     */
    private BigDecimal amount;

    /**
     * Payment method (CASH, TRANSFER, VNPAY).
     */
    private String paymentMethod;

    /**
     * Payment method display name in Vietnamese.
     */
    private String paymentMethodDisplayName;

    /**
     * Payment date and time.
     */
    private OffsetDateTime paymentDate;

    /**
     * Bank transaction or VNPay reference code.
     */
    private String referenceCode;

    /**
     * Additional notes.
     */
    private String notes;

    /**
     * ID of user who created this payment.
     */
    private UUID createdById;

    /**
     * Creates PaymentResponse from Payment entity.
     *
     * @param payment the payment entity
     * @return PaymentResponse
     */
    public static PaymentResponse fromEntity(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .invoiceId(payment.getInvoiceId())
                .amount(payment.getAmount())
                .paymentMethod(payment.getPaymentMethod().name())
                .paymentMethodDisplayName(payment.getPaymentMethodDisplayName())
                .paymentDate(payment.getPaymentDate())
                .referenceCode(payment.getReferenceCode())
                .notes(payment.getNotes())
                .createdById(payment.getCreatedById())
                .build();
    }
}
