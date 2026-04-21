package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO for Financial tracking report.
 * Shows invoice totals, collection status, and payment method breakdown for a given month.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReport {

    private int month;
    private int year;
    private String reportMonthDisplay;

    // Invoice summary
    private int totalInvoiceCount;
    private int paidCount;
    private int partialCount;
    private int unpaidCount;

    // Amount summary
    private BigDecimal totalInvoiced;
    private BigDecimal totalCollected;
    private BigDecimal totalRemaining;
    private BigDecimal totalPenalty;

    // Collection rate (collected / invoiced * 100)
    private BigDecimal collectionRate;

    @Builder.Default
    private List<InvoiceStatusRow> invoiceStatusRows = new ArrayList<>();

    @Builder.Default
    private List<PaymentMethodRow> paymentMethodRows = new ArrayList<>();

    public static FinancialReport empty(int month, int year) {
        return FinancialReport.builder()
                .month(month)
                .year(year)
                .reportMonthDisplay(String.format("Tháng %d/%d", month, year))
                .totalInvoiced(BigDecimal.ZERO)
                .totalCollected(BigDecimal.ZERO)
                .totalRemaining(BigDecimal.ZERO)
                .totalPenalty(BigDecimal.ZERO)
                .collectionRate(BigDecimal.ZERO)
                .invoiceStatusRows(new ArrayList<>())
                .paymentMethodRows(new ArrayList<>())
                .build();
    }

    /** Calculates percent for each status row and payment method row. */
    public void calculatePercents() {
        // Invoice status percents (by count)
        if (totalInvoiceCount > 0) {
            BigDecimal total = new BigDecimal(totalInvoiceCount);
            for (InvoiceStatusRow row : invoiceStatusRows) {
                BigDecimal pct = new BigDecimal(row.getCount())
                        .multiply(new BigDecimal("100"))
                        .divide(total, 1, RoundingMode.HALF_UP);
                row.setCountPercent(pct);
            }
        }

        // Payment method percents (by amount)
        if (totalCollected != null && totalCollected.compareTo(BigDecimal.ZERO) > 0) {
            for (PaymentMethodRow row : paymentMethodRows) {
                if (row.getTotalAmount() != null) {
                    BigDecimal pct = row.getTotalAmount()
                            .multiply(new BigDecimal("100"))
                            .divide(totalCollected, 1, RoundingMode.HALF_UP);
                    row.setAmountPercent(pct);
                }
            }
        }

        // Collection rate
        if (totalInvoiced != null && totalInvoiced.compareTo(BigDecimal.ZERO) > 0
                && totalCollected != null) {
            collectionRate = totalCollected
                    .multiply(new BigDecimal("100"))
                    .divide(totalInvoiced, 1, RoundingMode.HALF_UP);
        }
    }

    // ── Nested DTOs ────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceStatusRow {
        private String status;
        private String statusDisplay;
        private int count;
        private BigDecimal totalAmount;
        private BigDecimal totalCollected;
        private BigDecimal totalRemaining;
        @Builder.Default
        private BigDecimal countPercent = BigDecimal.ZERO;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentMethodRow {
        private String method;
        private String methodDisplay;
        private int paymentCount;
        private BigDecimal totalAmount;
        @Builder.Default
        private BigDecimal amountPercent = BigDecimal.ZERO;
    }
}
