package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

/** A food item ranked by demand trend score. */
@Data
@Builder
public class FoodTrendItemDto {
    private String foodId;
    private String foodName;
    private String category;
    private String imagePath;

    private int rank;
    private int totalQuantity;
    private int orderCount;
    private double avgRating;
    private double trendScore;
}
