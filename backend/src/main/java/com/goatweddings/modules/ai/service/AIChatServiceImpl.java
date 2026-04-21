package com.goatweddings.modules.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.AIChatRequest;
import com.goatweddings.modules.ai.dto.AIChatResponse;
import com.goatweddings.modules.ai.dto.AISuggestionCard;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.catalog.food.repository.FoodRepository;
import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.catalog.service.entity.WeddingService;
import com.goatweddings.modules.catalog.service.repository.WeddingServiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * GoatAI chat service implementation.
 *
 * <p>Builds a context-rich system prompt from live database data (halls, foods,
 * services, existing bookings) and forwards the conversation to the Groq
 * API (OpenAI-compatible). Parses the structured JSON response into {@link AIChatResponse}.</p>
 *
 * <p>The AI always responds as valid JSON:</p>
 * <pre>
 * {
 *   "message": "...",
 *   "cards": [
 *     { "type": "FOOD|HALL|SERVICE", "id": "...", "name": "...", ... }
 *   ]
 * }
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AIChatServiceImpl implements AIChatService {

    private final HallRepository hallRepository;
    private final FoodRepository foodRepository;
    private final WeddingServiceRepository weddingServiceRepository;
    private final BookingRepository bookingRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${groq.api.key:}")
    private String groqApiKey;

    @Value("${groq.model:llama-3.3-70b-versatile}")
    private String model;

    private static final String GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final int MAX_TOKENS = 2048;

    // ==================== Public API ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public AIChatResponse chat(AIChatRequest request) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        if (groqApiKey == null || groqApiKey.isBlank()) {
            log.warn("GoatAI: GROQ_API_KEY is not configured");
            return AIChatResponse.builder()
                    .message("GoatAI hiện chưa được cấu hình API key. Vui lòng liên hệ quản trị viên.")
                    .cards(List.of())
                    .build();
        }

        String systemPrompt = buildSystemPrompt(tenantId, request.getContext());
        String rawResponse = callGroqApi(systemPrompt, request.getMessages());
        return parseAIResponse(rawResponse);
    }

    // ==================== System Prompt Builder ====================

    private String buildSystemPrompt(UUID tenantId, AIChatRequest.BookingContext ctx) {
        List<Hall> halls = hallRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId);
        List<Food> foods = foodRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId);
        List<WeddingService> services = weddingServiceRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId);

        // Resolve booked halls for the given date+shift
        Set<UUID> bookedHallIds = resolveBookedHallIds(tenantId, ctx);

        StringBuilder sb = new StringBuilder();
        sb.append("""
                Bạn là GoatAI, trợ lý tư vấn đặt tiệc cưới thông minh của nhà hàng GoatWeddings.
                Nhiệm vụ của bạn là hỗ trợ nhân viên lễ tân tư vấn khách hàng: chọn sảnh, thực đơn, \
                dịch vụ, cảnh báo rủi ro và soạn hợp đồng.

                ## Quy tắc phản hồi
                - Luôn trả lời bằng TIẾNG VIỆT.
                - Luôn trả lời đúng định dạng JSON sau (KHÔNG thêm bất kỳ văn bản nào ngoài JSON):
                {
                  "message": "<câu trả lời markdown>",
                  "cards": []
                }
                - Khi gợi ý sảnh/món/dịch vụ, thêm các card vào mảng "cards".
                - Mỗi card có cấu trúc: { "type":"HALL|FOOD|SERVICE", "id":"<uuid>", \
                "name":"<tên>", "description":"<mô tả>", "price":<giá>, "imagePath":null|"<path>", \
                "rating":<số|null>, "reason":"<lý do gợi ý>", "actionLabel":"Chọn" }
                - Nếu không có gợi ý thì "cards": [].
                - Số lượng card tối đa: 5 card mỗi phản hồi.

                ## Ràng buộc cứng (Hard Constraints)
                - Không bao giờ gợi ý sảnh đã được đặt vào ngày/ca tương ứng.
                - Chỉ gợi ý sảnh có sức chứa bàn >= số bàn yêu cầu.
                - Không gợi ý món/dịch vụ có giá vượt ngân sách người dùng.

                """);

        // ── Halls ────────────────────────────────────────────────────────
        sb.append("## Danh sách sảnh tiệc hiện có\n");
        sb.append("| ID | Tên sảnh | Loại sảnh | Sức chứa tối đa (bàn) | Giá bàn tối thiểu | Đánh giá | Trạng thái |\n");
        sb.append("|----|---------|-----------|-----------------------|--------------------|---------|------------|\n");
        for (Hall h : halls) {
            boolean booked = bookedHallIds.contains(h.getId());
            String hallTypeName = h.getHallType() != null ? h.getHallType().getName() : "";
            String minPrice = h.getHallType() != null
                    ? String.format("%,.0f đ", h.getHallType().getMinTablePrice())
                    : "N/A";
            sb.append(String.format("| %s | %s | %s | %d | %s | %s | %s |\n",
                    h.getId(), h.getName(), hallTypeName,
                    h.getMaxTables(), minPrice,
                    h.getRating() != null ? h.getRating() : "N/A",
                    booked ? "**ĐÃ ĐẶT**" : "Còn trống"));
        }
        sb.append("\n");

        // ── Foods ────────────────────────────────────────────────────────
        sb.append("## Thực đơn hiện có\n");
        sb.append("| ID | Tên món | Danh mục | Đơn giá (đ) | Đánh giá |\n");
        sb.append("|----|---------|-----------|-----------|---------|\n");
        Map<String, String> categoryLabels = Map.of(
                "APPETIZER", "Khai vị",
                "MAIN_COURSE", "Món chính",
                "DESSERT", "Tráng miệng",
                "BEVERAGE", "Đồ uống"
        );
        for (Food f : foods) {
            sb.append(String.format("| %s | %s | %s | %,.0f | %s |\n",
                    f.getId(), f.getName(),
                    categoryLabels.getOrDefault(f.getCategory(), f.getCategory()),
                    f.getUnitPrice(),
                    f.getRating() != null ? f.getRating() : "N/A"));
        }
        sb.append("\n");

        // ── Services ─────────────────────────────────────────────────────
        sb.append("## Dịch vụ hiện có\n");
        sb.append("| ID | Tên dịch vụ | Đơn vị | Đơn giá (đ) | Mô tả | Đánh giá |\n");
        sb.append("|----|------------|--------|------------|-------|----------|\n");
        for (WeddingService s : services) {
            sb.append(String.format("| %s | %s | %s | %,.0f | %s | %s |\n",
                    s.getId(), s.getName(),
                    s.getUnit() != null ? s.getUnit() : "",
                    s.getUnitPrice(),
                    s.getDescription() != null ? s.getDescription().replace("\n", " ") : "",
                    s.getRating() != null ? s.getRating() : "N/A"));
        }
        sb.append("\n");

        // ── Booking context ──────────────────────────────────────────────
        sb.append("## Ngữ cảnh đặt tiệc hiện tại\n");
        if (ctx == null) {
            sb.append("Chưa có thông tin đặt tiệc.\n");
        } else {
            if (ctx.getGroomName() != null) sb.append("- Tên chú rể: ").append(ctx.getGroomName()).append("\n");
            if (ctx.getBrideName() != null) sb.append("- Tên cô dâu: ").append(ctx.getBrideName()).append("\n");
            if (ctx.getWeddingDate() != null) sb.append("- Ngày cưới: ").append(ctx.getWeddingDate()).append("\n");
            if (ctx.getShift() != null) sb.append("- Ca: ").append("MORNING".equals(ctx.getShift()) ? "Ca sáng" : "Ca tối").append("\n");
            if (ctx.getTableCount() != null) sb.append("- Số bàn: ").append(ctx.getTableCount()).append("\n");
            if (ctx.getBudget() != null) sb.append("- Ngân sách (tổng tiền tối đa): ").append(String.format("%,.0f đ", ctx.getBudget())).append("\n");

            if (ctx.getSelectedHallId() != null) {
                halls.stream()
                        .filter(h -> h.getId().toString().equals(ctx.getSelectedHallId()))
                        .findFirst()
                        .ifPresent(h -> sb.append("- Sảnh đã chọn: ").append(h.getName()).append("\n"));
            }

            if (ctx.getSelectedFoodIds() != null && !ctx.getSelectedFoodIds().isEmpty()) {
                sb.append("- Món đã chọn: ");
                String foodNames = foods.stream()
                        .filter(f -> ctx.getSelectedFoodIds().contains(f.getId().toString()))
                        .map(Food::getName)
                        .collect(Collectors.joining(", "));
                sb.append(foodNames).append("\n");
            }

            if (ctx.getSelectedServiceIds() != null && !ctx.getSelectedServiceIds().isEmpty()) {
                sb.append("- Dịch vụ đã chọn: ");
                String svcNames = services.stream()
                        .filter(s -> ctx.getSelectedServiceIds().contains(s.getId().toString()))
                        .map(WeddingService::getName)
                        .collect(Collectors.joining(", "));
                sb.append(svcNames).append("\n");
            }
        }

        return sb.toString();
    }

    private Set<UUID> resolveBookedHallIds(UUID tenantId, AIChatRequest.BookingContext ctx) {
        if (ctx == null || ctx.getWeddingDate() == null || ctx.getShift() == null) {
            return Set.of();
        }
        try {
            LocalDate date = LocalDate.parse(ctx.getWeddingDate());
            return bookingRepository.findByTenantIdAndWeddingDate(tenantId, date).stream()
                    .filter(b -> b.getShift() != null
                            && b.getShift().name().equals(ctx.getShift())
                            && b.getStatus() != Booking.BookingStatus.CANCELLED)
                    .map(Booking::getHallId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        } catch (DateTimeParseException e) {
            log.warn("GoatAI: invalid weddingDate '{}' in context", ctx.getWeddingDate());
            return Set.of();
        }
    }

    // ==================== Groq API Caller ====================

    private String callGroqApi(String systemPrompt, List<AIChatRequest.ChatMessage> messages) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + groqApiKey);

        // Groq is OpenAI-compatible: system message + user/assistant turns
        List<Map<String, String>> apiMessages = new ArrayList<>();
        apiMessages.add(Map.of("role", "system", "content", systemPrompt));
        messages.stream()
                .filter(m -> "user".equals(m.getRole()) || "assistant".equals(m.getRole()))
                .forEach(m -> apiMessages.add(Map.of("role", m.getRole(), "content", m.getContent())));

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", model);
        requestBody.put("messages", apiMessages);
        requestBody.put("max_tokens", MAX_TOKENS);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
        try {
            String response = restTemplate.postForObject(GROQ_CHAT_URL, entity, String.class);
            if (response == null) return fallbackJson("Không nhận được phản hồi từ AI.");
            JsonNode root = objectMapper.readTree(response);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isMissingNode()) {
                return content.asText();
            }
            return fallbackJson("Phản hồi AI không hợp lệ.");
        } catch (Exception e) {
            log.error("GoatAI: Groq API call failed: {}", e.getMessage());
            return fallbackJson("Đã xảy ra lỗi khi kết nối với AI. Vui lòng thử lại.");
        }
    }

    // ==================== Response Parser ====================

    private AIChatResponse parseAIResponse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return AIChatResponse.builder().message("Không có phản hồi từ AI.").cards(List.of()).build();
        }

        // Strip markdown code fences if present
        String cleaned = rawText.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            int lastFence = cleaned.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                cleaned = cleaned.substring(firstNewline + 1, lastFence).trim();
            }
        }

        // Find the JSON object boundaries
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }

        try {
            JsonNode root = objectMapper.readTree(cleaned);
            String message = root.path("message").asText("Không có nội dung.");
            List<AISuggestionCard> cards = new ArrayList<>();

            JsonNode cardsNode = root.path("cards");
            if (cardsNode.isArray()) {
                for (JsonNode cardNode : cardsNode) {
                    AISuggestionCard card = AISuggestionCard.builder()
                            .type(cardNode.path("type").asText(null))
                            .id(cardNode.path("id").asText(null))
                            .name(cardNode.path("name").asText(null))
                            .description(cardNode.path("description").asText(null))
                            .price(cardNode.has("price") && !cardNode.path("price").isNull()
                                    ? new java.math.BigDecimal(cardNode.path("price").asText())
                                    : null)
                            .imagePath(cardNode.path("imagePath").isNull() ? null : cardNode.path("imagePath").asText(null))
                            .rating(cardNode.has("rating") && !cardNode.path("rating").isNull()
                                    ? cardNode.path("rating").asDouble() : null)
                            .reason(cardNode.path("reason").asText(null))
                            .actionLabel(cardNode.path("actionLabel").asText("Chọn"))
                            .build();
                    if (card.getType() != null && card.getId() != null) {
                        cards.add(card);
                    }
                }
            }
            return AIChatResponse.builder().message(message).cards(cards).build();
        } catch (JsonProcessingException e) {
            log.warn("GoatAI: could not parse AI JSON response, returning raw text. Error: {}", e.getMessage());
            return AIChatResponse.builder().message(cleaned).cards(List.of()).build();
        }
    }

    private String fallbackJson(String message) {
        return "{\"message\":\"" + message.replace("\"", "'") + "\",\"cards\":[]}";
    }
}
