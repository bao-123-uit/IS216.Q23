package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.ServiceInsightsResponse;

import java.math.BigDecimal;
import java.util.UUID;

/** Service for GoatAI wedding-service analytics: sentiment and price suggestions. */
public interface ServiceInsightService {

    /**
     * Analyses the last 3 months of booking-service data and returns sentiment
     * and dynamic price suggestion information.
     */
    ServiceInsightsResponse getServiceInsights();

    /**
     * Applies an AI-suggested price to a wedding service and records the change
     * in the price-history table with reason "GoatAI đề xuất điều chỉnh giá".
     *
     * @param serviceId the service to update (must be active)
     * @param newPrice  the new unit price (must be &gt; 0)
     */
    void applyPriceSuggestion(UUID serviceId, BigDecimal newPrice);
}
