package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.AIChatRequest;
import com.goatweddings.modules.ai.dto.AIChatResponse;

/**
 * GoatAI chat service interface.
 * Processes booking-context-aware chat messages using the Anthropic Claude API.
 */
public interface AIChatService {

    /**
     * Send a chat message to GoatAI and receive an AI-generated reply with optional suggestion cards.
     *
     * @param request the chat request containing conversation history and booking context
     * @return the AI reply message plus optional entity suggestion cards
     */
    AIChatResponse chat(AIChatRequest request);
}
