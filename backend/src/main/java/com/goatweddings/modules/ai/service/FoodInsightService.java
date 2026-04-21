package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.FoodInsightsResponse;

import java.math.BigDecimal;
import java.util.UUID;

/** Service for GoatAI food analytics: sentiment, price suggestions, and trends. */
public interface FoodInsightService {

    /**
     * Analyses the last 3 months of booking-food data and returns sentiment,
     * dynamic price suggestions, and menu trend information.
     */
    FoodInsightsResponse getFoodInsights();

    /**
     * Applies an AI-suggested price to a food item and records the change
     * in the price-history table with reason "GoatAI đề xuất điều chỉnh giá".
     *
     * @param foodId   the food to update (must be active)
     * @param newPrice the new unit price (must be &gt; 0)
     */
    void applyPriceSuggestion(UUID foodId, BigDecimal newPrice);
}
