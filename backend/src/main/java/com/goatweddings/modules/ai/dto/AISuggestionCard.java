package com.goatweddings.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * A suggestion card returned by GoatAI.
 * Represents a single HALL, FOOD, or SERVICE recommendation
 * that the frontend renders as a clickable card with an auto-fill action.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AISuggestionCard {

    /** "HALL" | "FOOD" | "SERVICE" */
    private String type;

    /** UUID of the entity */
    private String id;

    private String name;

    /** Short description / highlight text */
    private String description;

    /** Unit price (VND) */
    private BigDecimal price;

    /** Relative image path, may be null */
    private String imagePath;

    /** Star rating 0-5, may be null */
    private Double rating;

    /** One-sentence explanation of why this item is recommended */
    private String reason;

    /** Button label, e.g. "Chọn" */
    private String actionLabel;
}
