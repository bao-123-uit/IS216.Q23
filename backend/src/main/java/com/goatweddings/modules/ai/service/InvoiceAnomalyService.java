package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.InvoiceAnomalyReport;

import java.util.UUID;

/**
 * GoatAI invoice anomaly detection service.
 */
public interface InvoiceAnomalyService {

    /**
     * Scans all invoices for the current tenant and returns anomaly report.
     */
    InvoiceAnomalyReport getAnomalyReport();

    /**
     * Re-computes all amount fields of the given invoice from source data
     * (booking + booking_foods + booking_services) and persists the corrected values.
     *
     * @param invoiceId the invoice to sync
     */
    void syncInvoice(UUID invoiceId);
}
