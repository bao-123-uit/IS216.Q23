package com.goatweddings.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response from the GoatAI chat endpoint.
 * Contains the AI's text reply plus optional suggestion cards.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AIChatResponse {

    /** The AI's conversational reply (may include markdown) */
    private String message;

    /**
     * Optional suggestion cards — HALL, FOOD, or SERVICE items.
     * May be null or empty when the AI reply needs no action cards.
     */
    private List<AISuggestionCard> cards;
}
