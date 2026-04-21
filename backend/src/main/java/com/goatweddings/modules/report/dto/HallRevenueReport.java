package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Hall Revenue Report (Báo cáo phân tích sảnh tiệc).
 *
 * <p>Contains revenue and wedding count data grouped by hall for a given month.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallRevenueReport {

    private int month;
    private int year;
    private String reportMonthDisplay;

    @Builder.Default
    private List<HallRevenueRow> halls = new ArrayList<>();

    /** Total revenue across all halls for the month. */
    private BigDecimal monthlyTotal;

    /** Total weddings across all halls for the month. */
    private int totalWeddingCount;

    // ── Nested DTO ────────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HallRevenueRow {

        /** Sequential number (STT). */
        private int stt;

        private UUID hallId;
        private String hallName;

        /** Maximum table capacity of the hall. */
        private int maxTables;

        /** Number of completed/confirmed weddings this month. */
        private int totalWeddings;

        /** Average number of tables per wedding. */
        private int avgTableCount;

        /** Total revenue from invoices at this hall this month. */
        private BigDecimal totalRevenue;

        /** Average revenue per wedding at this hall. */
        private BigDecimal avgRevenuePerWedding;

        /** This hall's share of the monthly total (%). */
        private BigDecimal revenuePercent;
    }

    // ── Factory ───────────────────────────────────────────────────────────────

    public static HallRevenueReport empty(int month, int year) {
        return HallRevenueReport.builder()
                .month(month)
                .year(year)
                .reportMonthDisplay(formatMonth(month, year))
                .halls(new ArrayList<>())
                .monthlyTotal(BigDecimal.ZERO)
                .totalWeddingCount(0)
                .build();
    }

    // ── Business ──────────────────────────────────────────────────────────────

    /** Calculates revenue percentage for each hall row after all rows are added. */
    public void calculatePercents() {
        if (halls == null || halls.isEmpty()) return;

        this.monthlyTotal = halls.stream()
                .map(HallRevenueRow::getTotalRevenue)
                .filter(r -> r != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        this.totalWeddingCount = halls.stream()
                .mapToInt(HallRevenueRow::getTotalWeddings)
                .sum();

        for (HallRevenueRow row : halls) {
            if (monthlyTotal.compareTo(BigDecimal.ZERO) > 0 && row.getTotalRevenue() != null) {
                row.setRevenuePercent(
                        row.getTotalRevenue()
                                .multiply(new BigDecimal("100"))
                                .divide(monthlyTotal, 2, RoundingMode.HALF_UP));
            } else {
                row.setRevenuePercent(BigDecimal.ZERO);
            }
        }
    }

    private static String formatMonth(int month, int year) {
        return String.format("Tháng %02d/%d", month, year);
    }
}
