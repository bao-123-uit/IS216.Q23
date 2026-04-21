package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * DTO representing a single row in the BM5 Monthly Revenue Report.
 *
 * <p>Each row contains revenue data for a specific payment date,
 * including wedding count, revenue amount, and percentage of monthly total.</p>
 *
 * <p>Vietnamese: Một dòng trong báo cáo doanh thu tháng (BM5)</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyRevenueRow {

    /**
     * Sequential number in the report (STT).
     * Vietnamese: Số thứ tự
     */
    private Integer stt;

    /**
     * Payment date for this row.
     * Vietnamese: Ngày thanh toán
     */
    private LocalDate date;

    /**
     * Payment date formatted for display (dd/MM/yyyy).
     * Vietnamese: Ngày thanh toán (hiển thị)
     */
    private String dateDisplay;

    /**
     * Number of weddings paid on this date.
     * Vietnamese: Số lượng tiệc cưới
     */
    private Integer weddingCount;

    /**
     * Total revenue collected on this date.
     * Vietnamese: Doanh thu ngày
     */
    private BigDecimal revenue;

    /**
     * Percentage of this day's revenue compared to monthly total.
     * Vietnamese: Tỷ lệ phần trăm so với tổng tháng
     */
    private BigDecimal percentage;

    // ==================== Factory Methods ====================

    /**
     * Creates a DailyRevenueRow with calculated percentage.
     *
     * @param stt          sequential number
     * @param date         the payment date
     * @param weddingCount number of weddings
     * @param revenue      revenue for the day
     * @param monthlyTotal total monthly revenue for percentage calculation
     * @return DailyRevenueRow instance
     */
    public static DailyRevenueRow of(int stt, LocalDate date, int weddingCount,
                                      BigDecimal revenue, BigDecimal monthlyTotal) {
        BigDecimal percent = calculatePercentage(revenue, monthlyTotal);

        return DailyRevenueRow.builder()
                .stt(stt)
                .date(date)
                .dateDisplay(formatDate(date))
                .weddingCount(weddingCount)
                .revenue(revenue)
                .percentage(percent)
                .build();
    }

    /**
     * Creates a DailyRevenueRow without percentage (set to null).
     * Percentage can be calculated later using recalculatePercentage().
     *
     * @param stt          sequential number
     * @param date         the payment date
     * @param weddingCount number of weddings
     * @param revenue      revenue for the day
     * @return DailyRevenueRow instance
     */
    public static DailyRevenueRow of(int stt, LocalDate date, int weddingCount,
                                      BigDecimal revenue) {
        return DailyRevenueRow.builder()
                .stt(stt)
                .date(date)
                .dateDisplay(formatDate(date))
                .weddingCount(weddingCount)
                .revenue(revenue)
                .percentage(BigDecimal.ZERO)
                .build();
    }

    /**
     * Creates an empty row for a date with no revenue.
     *
     * @param stt  sequential number
     * @param date the date
     * @return DailyRevenueRow with zero values
     */
    public static DailyRevenueRow empty(int stt, LocalDate date) {
        return DailyRevenueRow.builder()
                .stt(stt)
                .date(date)
                .dateDisplay(formatDate(date))
                .weddingCount(0)
                .revenue(BigDecimal.ZERO)
                .percentage(BigDecimal.ZERO)
                .build();
    }

    // ==================== Business Methods ====================

    /**
     * Recalculates the percentage based on a new monthly total.
     *
     * @param monthlyTotal the total monthly revenue
     */
    public void recalculatePercentage(BigDecimal monthlyTotal) {
        this.percentage = calculatePercentage(this.revenue, monthlyTotal);
    }

    /**
     * Checks if this row has any revenue.
     *
     * @return true if revenue > 0
     */
    public boolean hasRevenue() {
        return revenue != null && revenue.compareTo(BigDecimal.ZERO) > 0;
    }

    /**
     * Checks if this row has any weddings.
     *
     * @return true if weddingCount > 0
     */
    public boolean hasWeddings() {
        return weddingCount != null && weddingCount > 0;
    }

    /**
     * Gets formatted revenue for display (with VND).
     *
     * @return formatted string like "1,000,000 VND"
     */
    public String getRevenueDisplay() {
        if (revenue == null) return "0 VND";
        return String.format("%,.0f VND", revenue);
    }

    /**
     * Gets formatted percentage for display (with % symbol).
     *
     * @return formatted string like "15.50%"
     */
    public String getPercentageDisplay() {
        if (percentage == null) return "0.00%";
        return String.format("%.2f%%", percentage);
    }

    // ==================== Helper Methods ====================

    /**
     * Calculates percentage of daily revenue vs monthly total.
     *
     * @param dailyRevenue daily revenue amount
     * @param monthlyTotal monthly total revenue
     * @return percentage (0-100 scale) with 2 decimal places
     */
    private static BigDecimal calculatePercentage(BigDecimal dailyRevenue, BigDecimal monthlyTotal) {
        if (dailyRevenue == null || monthlyTotal == null ||
                monthlyTotal.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        return dailyRevenue
                .multiply(new BigDecimal("100"))
                .divide(monthlyTotal, 2, RoundingMode.HALF_UP);
    }

    /**
     * Formats a LocalDate to dd/MM/yyyy string.
     *
     * @param date the date to format
     * @return formatted date string
     */
    private static String formatDate(LocalDate date) {
        if (date == null) return "";
        return String.format("%02d/%02d/%d",
                date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }
}
