package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Represents a single field-level anomaly in an invoice.
 */
@Data
@Builder
public class InvoiceAnomalyFieldDto {

    /** The DB / display name of the field (e.g. "total_food_amount"). */
    private String fieldName;

    /** The human-readable label (Vietnamese). */
    private String fieldLabel;

    /** The anomaly type key. */
    private String anomalyType; // TOTAL_SUM_MISMATCH | FOOD_AMOUNT_MISMATCH | SERVICE_AMOUNT_MISMATCH | DEPOSIT_MISMATCH | OVERPAYMENT | PENALTY_ERROR

    /** Value currently stored in the invoice. */
    private BigDecimal storedValue;

    /** Value computed from source data (correct value). */
    private BigDecimal expectedValue;

    /** Absolute difference (expectedValue – storedValue). */
    private BigDecimal deviation;

    /** Vietnamese description shown in the UI. */
    private String description;
}
