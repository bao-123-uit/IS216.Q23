package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

/**
 * A single customer review extracted as a highlight for the sentiment analysis tab.
 */
@Data
@Builder
public class ReviewHighlightDto {
    private String foodId;
    private String foodName;
    private String category;
    private Integer rating;
    private String comment;
    /** POSITIVE | NEUTRAL | NEGATIVE */
    private String sentiment;
}
