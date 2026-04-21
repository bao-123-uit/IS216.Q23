package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

/**
 * A seasonal marketing strategy suggestion produced by GoatAI.
 */
@Data
@Builder
public class MarketingStrategyDto {

    /** Target month (1–12). */
    private int targetMonth;

    /** Vietnamese month name, e.g. "Tháng 1". */
    private String monthName;

    /** Short campaign title, e.g. "Khuyến mãi mùa thấp điểm". */
    private String campaignTitle;

    /** Season type: PEAK | OFF_PEAK | HOLIDAY. */
    private String seasonType;

    /** Avg booking count for this month (historical). */
    private double avgBookingCount;

    /**
     * Deviation from annual average (%):
     * positive = above average, negative = below average.
     */
    private double deviation;

    /** Detailed suggestion text (Vietnamese). */
    private String suggestion;

    /** Short label for the badge, e.g. "Cao điểm", "Thấp điểm". */
    private String badge;

    /** Badge color CSS class hint: green | red | amber | blue. */
    private String badgeColor;
}
