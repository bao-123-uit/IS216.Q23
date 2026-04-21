package com.goatweddings.modules.ai.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request payload for the GoatAI chat endpoint.
 * Contains conversation history plus the current booking context.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AIChatRequest {

    /**
     * Conversation history (excluding the current turn's system prompt).
     * Each entry has role="user" or role="assistant" and the message content.
     */
    @NotEmpty
    @Size(max = 40)
    private List<ChatMessage> messages;

    /**
     * Current booking form state used to build the AI context.
     * May be null if no booking is being edited.
     */
    private BookingContext context;

    // ── Inner types ──────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessage {
        /** "user" or "assistant" */
        private String role;
        private String content;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingContext {
        private String weddingDate;      // "2026-05-15"
        private String shift;            // "MORNING" | "EVENING"
        private Integer tableCount;
        private BigDecimal budget;
        private String groomName;
        private String brideName;
        private String selectedHallId;
        private List<String> selectedFoodIds;
        private List<String> selectedServiceIds;
    }
}
