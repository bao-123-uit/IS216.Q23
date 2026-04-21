package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** AI dynamic price suggestion for a single active wedding service. */
@Data
@Builder
public class ServicePriceSuggestionDto {
    private String serviceId;
    private String serviceName;
    private String unit;
    private String imagePath;

    private BigDecimal currentPrice;
    private BigDecimal suggestedPrice;
    /** Signed percentage change, e.g. +10.0 or -5.0 */
    private double changePercent;
    /** UP | DOWN | STABLE */
    private String direction;
    private String reason;

    private double avgRating;
    private int bookingCount;

    /** Chronological price history for the mini line chart (oldest → current). */
    private List<PriceHistoryPointDto> priceHistory;
}
