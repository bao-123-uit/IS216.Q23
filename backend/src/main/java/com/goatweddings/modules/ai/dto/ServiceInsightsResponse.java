package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * GoatAI Service Insights response covering:
 * <ol>
 *   <li>Customer sentiment analysis</li>
 *   <li>Dynamic price suggestions</li>
 * </ol>
 */
@Data
@Builder
public class ServiceInsightsResponse {

    // ── Sentiment ─────────────────────────────────────────────────────
    private int positiveCount;
    private int neutralCount;
    private int negativeCount;
    private double positivePercent;
    private double neutralPercent;
    private double negativePercent;
    private List<ReviewHighlightDto> positiveHighlights;
    private List<ReviewHighlightDto> negativeHighlights;

    // ── Price Suggestions ─────────────────────────────────────────────
    private List<ServicePriceSuggestionDto> priceSuggestions;

    // ── Meta ──────────────────────────────────────────────────────────
    private int analyzedServices;
    private int analyzedReviews;
    private String analysisDate;
    private int analyzedMonths;
}
