package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Represents all detected anomalies for a single invoice.
 */
@Data
@Builder
public class InvoiceAnomalyDto {

    private UUID invoiceId;
    private String invoiceCode;
    private UUID bookingId;

    /** Groom & bride display names. */
    private String groomName;
    private String brideName;

    /** Wedding date (ISO string "YYYY-MM-DD"). */
    private String weddingDate;

    private String hallName;

    /** Invoice status: UNPAID | PARTIAL | PAID. */
    private String status;
    private String statusDisplayName;

    /** Field-level anomalies detected. */
    private List<InvoiceAnomalyFieldDto> fields;

    /** Sum of absolute deviations across all fields (for sorting). */
    private BigDecimal totalDeviation;

    /** HIGH (>= 1 000 000 VND) | MEDIUM (< 1 000 000 VND). */
    private String severity;

    /** True when all anomalies can be fixed by re-computing from source data. */
    private boolean canAutoSync;
}
