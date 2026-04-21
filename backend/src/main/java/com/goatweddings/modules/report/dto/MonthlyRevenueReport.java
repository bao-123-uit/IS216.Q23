package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO for Monthly Revenue Report (BM5 - Báo cáo doanh thu tháng).
 *
 * <p>Contains revenue data grouped by payment date within a month,
 * including wedding count, daily revenue, and percentage of monthly total.</p>
 *
 * <p>Report Structure:</p>
 * <ul>
 *   <li>reportMonth - The month being reported (YYYY-MM)</li>
 *   <li>dailyReports - List of daily revenue entries</li>
 *   <li>monthlyTotal - Total revenue for the month</li>
 *   <li>totalWeddingCount - Total weddings in the month</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyRevenueReport {

    /**
     * The report month (YYYY-MM format).
     * Vietnamese: Tháng báo cáo
     */
    private YearMonth reportMonth;

    /**
     * Report month as string for display (e.g., "Tháng 02/2025").
     */
    private String reportMonthDisplay;

    /**
     * List of daily revenue entries.
     */
    @Builder.Default
    private List<DailyRevenue> dailyReports = new ArrayList<>();

    /**
     * Total revenue for the entire month.
     * Vietnamese: Tổng doanh thu tháng
     */
    private BigDecimal monthlyTotal;

    /**
     * Total number of weddings in the month.
     * Vietnamese: Tổng số tiệc cưới trong tháng
     */
    private Integer totalWeddingCount;

    /**
     * Average revenue per wedding.
     * Vietnamese: Doanh thu trung bình mỗi tiệc
     */
    private BigDecimal averageRevenuePerWedding;

    // ==================== Nested DTO: Daily Revenue ====================

    /**
     * Daily revenue entry within the monthly report.
     * Vietnamese: Doanh thu theo ngày
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyRevenue {

        /**
         * Sequential number in the report (STT).
         */
        private Integer stt;

        /**
         * Payment date.
         * Vietnamese: Ngày thanh toán
         */
        private LocalDate paymentDate;

        /**
         * Payment date as formatted string (dd/MM/yyyy).
         */
        private String paymentDateDisplay;

        /**
         * Number of weddings on this date.
         * Vietnamese: Số lượng tiệc cưới
         */
        private Integer weddingCount;

        /**
         * Total revenue for this date.
         * Vietnamese: Doanh thu ngày
         */
        private BigDecimal dailyRevenue;

        /**
         * Percentage of monthly total revenue.
         * Vietnamese: Tỷ lệ phần trăm so với tổng tháng
         */
        private BigDecimal revenuePercent;

        /**
         * Creates a DailyRevenue with calculated percentage.
         *
         * @param stt          sequential number
         * @param paymentDate  the payment date
         * @param weddingCount number of weddings
         * @param dailyRevenue revenue for the day
         * @param monthlyTotal total monthly revenue for percentage calculation
         * @return DailyRevenue instance
         */
        public static DailyRevenue of(int stt, LocalDate paymentDate, int weddingCount,
                                       BigDecimal dailyRevenue, BigDecimal monthlyTotal) {
            BigDecimal percent = BigDecimal.ZERO;
            if (monthlyTotal != null && monthlyTotal.compareTo(BigDecimal.ZERO) > 0) {
                percent = dailyRevenue
                        .multiply(new BigDecimal("100"))
                        .divide(monthlyTotal, 2, RoundingMode.HALF_UP);
            }

            return DailyRevenue.builder()
                    .stt(stt)
                    .paymentDate(paymentDate)
                    .paymentDateDisplay(formatDate(paymentDate))
                    .weddingCount(weddingCount)
                    .dailyRevenue(dailyRevenue)
                    .revenuePercent(percent)
                    .build();
        }

        private static String formatDate(LocalDate date) {
            if (date == null) return "";
            return String.format("%02d/%02d/%d",
                    date.getDayOfMonth(), date.getMonthValue(), date.getYear());
        }
    }

    // ==================== Factory Methods ====================

    /**
     * Creates an empty MonthlyRevenueReport for a given month.
     *
     * @param yearMonth the report month
     * @return empty report
     */
    public static MonthlyRevenueReport empty(YearMonth yearMonth) {
        return MonthlyRevenueReport.builder()
                .reportMonth(yearMonth)
                .reportMonthDisplay(formatMonth(yearMonth))
                .dailyReports(new ArrayList<>())
                .monthlyTotal(BigDecimal.ZERO)
                .totalWeddingCount(0)
                .averageRevenuePerWedding(BigDecimal.ZERO)
                .build();
    }

    /**
     * Creates a MonthlyRevenueReport with data.
     *
     * @param yearMonth         the report month
     * @param dailyReports      list of daily revenue entries
     * @param monthlyTotal      total monthly revenue
     * @param totalWeddingCount total weddings
     * @return MonthlyRevenueReport instance
     */
    public static MonthlyRevenueReport of(YearMonth yearMonth, List<DailyRevenue> dailyReports,
                                           BigDecimal monthlyTotal, int totalWeddingCount) {
        BigDecimal avgRevenue = BigDecimal.ZERO;
        if (totalWeddingCount > 0 && monthlyTotal != null) {
            avgRevenue = monthlyTotal.divide(
                    BigDecimal.valueOf(totalWeddingCount), 2, RoundingMode.HALF_UP);
        }

        return MonthlyRevenueReport.builder()
                .reportMonth(yearMonth)
                .reportMonthDisplay(formatMonth(yearMonth))
                .dailyReports(dailyReports != null ? dailyReports : new ArrayList<>())
                .monthlyTotal(monthlyTotal != null ? monthlyTotal : BigDecimal.ZERO)
                .totalWeddingCount(totalWeddingCount)
                .averageRevenuePerWedding(avgRevenue)
                .build();
    }

    // ==================== Business Methods ====================

    /**
     * Adds a daily revenue entry to the report.
     *
     * @param dailyRevenue the daily revenue entry
     */
    public void addDailyRevenue(DailyRevenue dailyRevenue) {
        if (this.dailyReports == null) {
            this.dailyReports = new ArrayList<>();
        }
        this.dailyReports.add(dailyRevenue);
    }

    /**
     * Calculates and updates the monthly totals from daily reports.
     */
    public void calculateTotals() {
        if (dailyReports == null || dailyReports.isEmpty()) {
            this.monthlyTotal = BigDecimal.ZERO;
            this.totalWeddingCount = 0;
            this.averageRevenuePerWedding = BigDecimal.ZERO;
            return;
        }

        // Calculate monthly total
        this.monthlyTotal = dailyReports.stream()
                .map(DailyRevenue::getDailyRevenue)
                .filter(r -> r != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Calculate total wedding count
        this.totalWeddingCount = dailyReports.stream()
                .mapToInt(d -> d.getWeddingCount() != null ? d.getWeddingCount() : 0)
                .sum();

        // Calculate average
        if (totalWeddingCount > 0) {
            this.averageRevenuePerWedding = monthlyTotal.divide(
                    BigDecimal.valueOf(totalWeddingCount), 2, RoundingMode.HALF_UP);
        } else {
            this.averageRevenuePerWedding = BigDecimal.ZERO;
        }

        // Recalculate percentages for each daily report
        for (DailyRevenue dr : dailyReports) {
            if (monthlyTotal.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal percent = dr.getDailyRevenue()
                        .multiply(new BigDecimal("100"))
                        .divide(monthlyTotal, 2, RoundingMode.HALF_UP);
                dr.setRevenuePercent(percent);
            } else {
                dr.setRevenuePercent(BigDecimal.ZERO);
            }
        }
    }

    /**
     * Gets the number of days with revenue in the month.
     *
     * @return count of days with revenue
     */
    public int getDaysWithRevenue() {
        if (dailyReports == null) return 0;
        return (int) dailyReports.stream()
                .filter(d -> d.getDailyRevenue() != null && d.getDailyRevenue().compareTo(BigDecimal.ZERO) > 0)
                .count();
    }

    /**
     * Gets formatted monthly total for display (with VND).
     *
     * @return formatted string
     */
    public String getMonthlyTotalDisplay() {
        if (monthlyTotal == null) return "0 VND";
        return String.format("%,.0f VND", monthlyTotal);
    }

    /**
     * Gets formatted average revenue for display.
     *
     * @return formatted string
     */
    public String getAverageRevenueDisplay() {
        if (averageRevenuePerWedding == null) return "0 VND";
        return String.format("%,.0f VND", averageRevenuePerWedding);
    }

    // ==================== Helper Methods ====================

    private static String formatMonth(YearMonth yearMonth) {
        if (yearMonth == null) return "";
        return String.format("Tháng %02d/%d", yearMonth.getMonthValue(), yearMonth.getYear());
    }
}
