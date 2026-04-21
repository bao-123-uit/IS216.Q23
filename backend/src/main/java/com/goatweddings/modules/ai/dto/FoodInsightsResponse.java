package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Combined GoatAI Food Insights response covering:
 * <ol>
 *   <li>Customer sentiment analysis</li>
 *   <li>Dynamic price suggestions</li>
 *   <li>Menu trend analysis</li>
 * </ol>
 */
@Data
@Builder
public class FoodInsightsResponse {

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
    private List<FoodPriceSuggestionDto> priceSuggestions;

    // ── Trends ────────────────────────────────────────────────────────
    private List<FoodTrendItemDto> topFoods;
    /** category code → top-3 trending items in that category */
    private Map<String, List<FoodTrendItemDto>> byCategory;
    private String peakSeason;

    // ── Meta ──────────────────────────────────────────────────────────
    private int analyzedFoods;
    private int analyzedReviews;
    private String analysisDate;
    private int analyzedMonths;
}
