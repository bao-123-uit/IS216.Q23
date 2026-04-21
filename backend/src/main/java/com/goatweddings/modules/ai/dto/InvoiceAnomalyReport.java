package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Top-level response returned by the invoice anomaly scan endpoint.
 */
@Data
@Builder
public class InvoiceAnomalyReport {

    /** Invoices with at least one anomaly, sorted by totalDeviation descending. */
    private List<InvoiceAnomalyDto> anomalies;

    /** Total invoices scanned. */
    private int totalScanned;

    /** Number of invoices with anomalies. */
    private int anomalyCount;

    /** Number of HIGH-severity anomaly invoices. */
    private int highCount;

    /** Number of MEDIUM-severity anomaly invoices. */
    private int mediumCount;

    /** ISO date string when the analysis was run. */
    private String analysisDate;
}
