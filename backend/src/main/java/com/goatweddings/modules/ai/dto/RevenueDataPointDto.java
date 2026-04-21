package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * A single data point in the revenue chart — either historical (bar) or forecast (dashed line).
 */
@Data
@Builder
public class RevenueDataPointDto {

    /** Display label, e.g. "T1/2024" (Tháng 1 năm 2024). */
    private String label;

    /** Numeric month (1–12). */
    private int month;

    /** Numeric year. */
    private int year;

    /** Revenue in VND. For forecast months this is the projected value. */
    private BigDecimal revenue;

    /** Number of confirmed/completed bookings in this period. */
    private int bookingCount;

    /**
     * True = this is a forecasted future month (dashed line on chart).
     * False = historical data (bar on chart).
     */
    private boolean isForecast;

    /** Month-over-month growth rate (%) compared to the previous data point. Null for first point. */
    private Double growthRate;
}
