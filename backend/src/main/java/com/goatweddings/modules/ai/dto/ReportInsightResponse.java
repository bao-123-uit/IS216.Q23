package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Full GoatAI smart report response — revenue forecast, text summary, and marketing strategies.
 */
@Data
@Builder
public class ReportInsightResponse {

    // ── Target period ─────────────────────────────────────────────────────
    private int reportMonth;
    private int reportYear;
    private String reportLabel; // e.g. "Tháng 3/2026"

    // ── Key metrics for the selected month ───────────────────────────────
    private BigDecimal totalRevenue;
    private BigDecimal previousMonthRevenue;
    private Double revenueGrowthRate;        // % vs previous month (null if no prior data)
    private int totalBookings;
    private int confirmedBookings;
    private double hallOccupancyRate;        // confirmed+completed / (total halls * 2 shifts)
    private int totalHalls;

    /** Top-3 most-ordered foods (name → total quantity). */
    private List<TopFoodDto> topFoods;

    // ── Narrative text summary (Vietnamese paragraphs) ───────────────────
    /** Full narrative text, suitable for desktop display. */
    private String narrativeSummary;

    /** Bullet-point version of the summary, suitable for mobile. */
    private List<String> summaryBullets;

    /** True if there was a significant change (>15%) in revenue. */
    private boolean hasSignificantChange;

    // ── Revenue chart data ────────────────────────────────────────────────
    /**
     * Historical months + 3 forecast months, ordered oldest → newest.
     * Historical items: isForecast=false (bars).
     * Forecast items:   isForecast=true  (dashed line).
     */
    private List<RevenueDataPointDto> revenueChart;

    // ── Marketing strategies ──────────────────────────────────────────────
    /** One strategy card per month of the year (12 items), ordered Jan–Dec. */
    private List<MarketingStrategyDto> marketingStrategies;

    // ── Inner DTO for top food ────────────────────────────────────────────
    @Data
    @Builder
    public static class TopFoodDto {
        private String foodName;
        private String category;
        private int totalQuantity;
        private int orderCount;
    }
}
