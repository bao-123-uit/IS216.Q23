package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/** One data-point on the price-history line chart for a food item. */
@Data
@Builder
public class PriceHistoryPointDto {
    private String date;       // "YYYY-MM-DD"
    private BigDecimal price;
    private String reason;
}
