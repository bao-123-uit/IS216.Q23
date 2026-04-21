package com.goatweddings.modules.ai.service;

import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.catalog.food.repository.FoodRepository;
import com.goatweddings.modules.catalog.pricehistory.entity.PriceHistory;
import com.goatweddings.modules.catalog.pricehistory.repository.PriceHistoryRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rule-based GoatAI food analytics service.
 * No external AI API is required — all analysis is deterministic.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FoodInsightServiceImpl implements FoodInsightService {

    private final FoodRepository foodRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final BookingRepository bookingRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final TenantRepository tenantRepository;

    private static final int MONTHS = 3;

    // ── Sentiment keyword lists (Vietnamese) ──────────────────────────
    private static final List<String> POSITIVE_KW = List.of(
            "ngon", "tốt", "xuất sắc", "tuyệt", "hài lòng", "thơm",
            "chất lượng", "ưng ý", "thích", "yêu thích", "ngon lắm",
            "tươi", "ngọt", "đậm đà", "đặc biệt", "tuyệt vời", "thơm ngon",
            "phục vụ tốt", "rất ngon", "cực ngon");

    private static final List<String> NEGATIVE_KW = List.of(
            "tệ", "dở", "kém", "thất vọng", "chán", "không ngon",
            "nguội", "cứng", "nhạt", "lạt", "đắt", "không hài lòng",
            "bẩn", "chờ lâu", "ít", "khô", "xấu", "nhỏ", "tệ quá");

    // ── Price thresholds ──────────────────────────────────────────────
    private static final double HIGH_DEMAND_FACTOR = 1.2;
    private static final double LOW_DEMAND_FACTOR = 0.5;
    private static final double HIGH_RATING_THRESHOLD = 4.0;
    private static final double LOW_RATING_THRESHOLD = 3.0;

    // ── Main analysis ─────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodInsightsResponse getFoodInsights() {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();
        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusMonths(MONTHS);

        // ── 1. Fetch base data ────────────────────────────────────────
        List<Food> activeFoods = foodRepository.findByTenantIdAndIsActiveTrue(tenantId);
        List<Food> allFoods = foodRepository.findByTenantId(tenantId);
        Map<UUID, Food> foodMap = allFoods.stream()
                .collect(Collectors.toMap(Food::getId, f -> f));

        List<Booking> bookings = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, today)
                .stream()
                .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getStatus() == Booking.BookingStatus.COMPLETED)
                .collect(Collectors.toList());

        Set<UUID> validBookingIds = bookings.stream()
                .map(Booking::getId)
                .collect(Collectors.toSet());

        List<BookingFood> allBfs = validBookingIds.isEmpty()
                ? Collections.emptyList()
                : bookingFoodRepository.findByTenantIdAndBookingIdIn(
                        tenantId, new ArrayList<>(validBookingIds));

        // Price histories for FOOD entity type, newest first
        List<PriceHistory> allPriceHistories = priceHistoryRepository
                .findByTenantIdAndEntityTypeOrderByChangedAtDesc(tenantId, PriceHistory.ENTITY_TYPE_FOOD);
        Map<UUID, List<PriceHistory>> priceHistoryByFood = allPriceHistories.stream()
                .collect(Collectors.groupingBy(PriceHistory::getEntityId));

        // Group booking foods by foodId (reused in both price and trend sections)
        Map<UUID, List<BookingFood>> bfsByFood = allBfs.stream()
                .filter(bf -> bf.getFoodId() != null)
                .collect(Collectors.groupingBy(BookingFood::getFoodId));

        // ── 2. Sentiment analysis ─────────────────────────────────────
        List<ReviewHighlightDto> allReviews = new ArrayList<>();
        int posCount = 0, neuCount = 0, negCount = 0;

        for (BookingFood bf : allBfs) {
            boolean hasRating = bf.getRating() != null;
            boolean hasComment = bf.getComment() != null && !bf.getComment().isBlank();
            if (!hasRating && !hasComment) continue;

            String sentiment;
            if (hasRating) {
                if (bf.getRating() >= 4) sentiment = "POSITIVE";
                else if (bf.getRating() == 3) sentiment = "NEUTRAL";
                else sentiment = "NEGATIVE";
            } else {
                sentiment = classifyComment(bf.getComment());
            }

            switch (sentiment) {
                case "POSITIVE" -> posCount++;
                case "NEUTRAL"  -> neuCount++;
                case "NEGATIVE" -> negCount++;
            }

            if (hasComment) {
                Food food = foodMap.get(bf.getFoodId());
                allReviews.add(ReviewHighlightDto.builder()
                        .foodId(bf.getFoodId() != null ? bf.getFoodId().toString() : null)
                        .foodName(food != null ? food.getName() : "Không xác định")
                        .category(food != null ? food.getCategory() : null)
                        .rating(bf.getRating())
                        .comment(bf.getComment())
                        .sentiment(sentiment)
                        .build());
            }
        }

        int totalReviews = posCount + neuCount + negCount;
        double posP = totalReviews > 0 ? round1(posCount * 100.0 / totalReviews) : 0;
        double neuP = totalReviews > 0 ? round1(neuCount * 100.0 / totalReviews) : 0;
        double negP = totalReviews > 0 ? round1(100.0 - posP - neuP) : 0;

        List<ReviewHighlightDto> posHighlights = allReviews.stream()
                .filter(r -> "POSITIVE".equals(r.getSentiment())).limit(6).collect(Collectors.toList());
        List<ReviewHighlightDto> negHighlights = allReviews.stream()
                .filter(r -> "NEGATIVE".equals(r.getSentiment())).limit(6).collect(Collectors.toList());

        // ── 3. Price suggestions ──────────────────────────────────────
        // Median booking count across active foods
        List<Integer> counts = activeFoods.stream()
                .map(f -> bfsByFood.getOrDefault(f.getId(), Collections.emptyList()).size())
                .sorted()
                .collect(Collectors.toList());
        double medianCount = counts.isEmpty() ? 0
                : counts.size() % 2 == 0
                        ? (counts.get(counts.size() / 2 - 1) + counts.get(counts.size() / 2)) / 2.0
                        : counts.get(counts.size() / 2);

        List<FoodPriceSuggestionDto> suggestions = new ArrayList<>();
        for (Food food : activeFoods) {
            List<BookingFood> bfs = bfsByFood.getOrDefault(food.getId(), Collections.emptyList());
            int bookingCount = bfs.size();

            double avgRating = bfs.stream()
                    .filter(bf -> bf.getRating() != null)
                    .mapToDouble(BookingFood::getRating)
                    .average().orElse(0);

            // Build chronological price-history line-chart points
            List<PriceHistory> foodHistory = priceHistoryByFood
                    .getOrDefault(food.getId(), Collections.emptyList());
            List<PriceHistoryPointDto> histPoints = new ArrayList<>();
            List<PriceHistory> last4 = foodHistory.stream().limit(4).collect(Collectors.toList());
            Collections.reverse(last4); // oldest first
            for (PriceHistory ph : last4) {
                histPoints.add(PriceHistoryPointDto.builder()
                        .date(ph.getChangedAt().toLocalDate().toString())
                        .price(ph.getNewPrice())
                        .reason(ph.getReason() != null ? ph.getReason() : "Điều chỉnh giá")
                        .build());
            }
            histPoints.add(PriceHistoryPointDto.builder()
                    .date(today.toString())
                    .price(food.getUnitPrice())
                    .reason("Giá hiện tại")
                    .build());

            // Decide direction
            boolean highDemand = medianCount > 0 && bookingCount > medianCount * HIGH_DEMAND_FACTOR;
            boolean lowDemand  = bookingCount < medianCount * LOW_DEMAND_FACTOR;
            boolean highRating = avgRating >= HIGH_RATING_THRESHOLD;
            boolean lowRating  = avgRating > 0 && avgRating < LOW_RATING_THRESHOLD;

            double changePct = 0;
            String direction = "STABLE";
            String reason;

            if (highDemand && highRating) {
                changePct = 10.0; direction = "UP";
                reason = String.format(
                        "Món được đặt nhiều (×%d) và đánh giá rất cao (%.1f★) — có thể tăng giá để tối ưu doanh thu.",
                        bookingCount, avgRating);
            } else if (highDemand) {
                changePct = 5.0; direction = "UP";
                reason = String.format("Nhu cầu cao (×%d lần đặt) — đề xuất tăng nhẹ 5%%.", bookingCount);
            } else if (lowDemand && lowRating) {
                changePct = -8.0; direction = "DOWN";
                reason = String.format(
                        "Ít được đặt (×%d) và đánh giá chưa cao (%.1f★) — giảm giá để kích cầu.",
                        bookingCount, avgRating);
            } else if (lowDemand && highRating) {
                changePct = -5.0; direction = "DOWN";
                reason = String.format(
                        "Chất lượng tốt (%.1f★) nhưng ít khách chọn — có thể do giá cao, thử giảm 5%%.",
                        avgRating);
            } else if (lowDemand) {
                changePct = -5.0; direction = "DOWN";
                reason = String.format("Ít được đặt trong %d tháng qua (×%d lần) — xem xét điều chỉnh giá.", MONTHS, bookingCount);
            } else {
                reason = "Mức giá đang ở ngưỡng cân bằng tốt — không cần thay đổi.";
            }

            BigDecimal currentPrice = food.getUnitPrice();
            BigDecimal suggestedPrice = direction.equals("STABLE") ? currentPrice
                    : currentPrice.multiply(BigDecimal.valueOf(1.0 + changePct / 100.0))
                            .setScale(0, RoundingMode.HALF_UP);
            if (suggestedPrice.compareTo(BigDecimal.ZERO) <= 0) suggestedPrice = currentPrice;

            suggestions.add(FoodPriceSuggestionDto.builder()
                    .foodId(food.getId().toString())
                    .foodName(food.getName())
                    .category(food.getCategory())
                    .imagePath(food.getImagePath())
                    .currentPrice(currentPrice)
                    .suggestedPrice(suggestedPrice)
                    .changePercent(round1(changePct))
                    .direction(direction)
                    .reason(reason)
                    .avgRating(round1(avgRating))
                    .bookingCount(bookingCount)
                    .priceHistory(histPoints)
                    .build());
        }
        // Sort: non-stable first, then by |changePercent| desc
        suggestions.sort(Comparator
                .comparingInt((FoodPriceSuggestionDto s) -> s.getDirection().equals("STABLE") ? 1 : 0)
                .thenComparingDouble(s -> -Math.abs(s.getChangePercent())));

        // ── 4. Trend analysis ─────────────────────────────────────────
        Map<UUID, Integer> totalQty   = new HashMap<>();
        Map<UUID, Integer> orderCount = new HashMap<>();
        for (BookingFood bf : allBfs) {
            if (bf.getFoodId() == null) continue;
            totalQty.merge(bf.getFoodId(), bf.getQuantity(), Integer::sum);
            orderCount.merge(bf.getFoodId(), 1, Integer::sum);
        }

        List<FoodTrendItemDto> trendItems = new ArrayList<>();
        for (Food food : activeFoods) {
            UUID fid = food.getId();
            int qty = totalQty.getOrDefault(fid, 0);
            int orders = orderCount.getOrDefault(fid, 0);

            double avgR = bfsByFood.getOrDefault(fid, Collections.emptyList()).stream()
                    .filter(bf -> bf.getRating() != null)
                    .mapToDouble(BookingFood::getRating)
                    .average().orElse(0);

            double ratingBonus = avgR >= HIGH_RATING_THRESHOLD ? 1.2 : 1.0;
            double trendScore = qty * ratingBonus + orders * 0.5;

            trendItems.add(FoodTrendItemDto.builder()
                    .foodId(fid.toString())
                    .foodName(food.getName())
                    .category(food.getCategory())
                    .imagePath(food.getImagePath())
                    .rank(0)
                    .totalQuantity(qty)
                    .orderCount(orders)
                    .avgRating(round1(avgR))
                    .trendScore(round1(trendScore))
                    .build());
        }
        trendItems.sort(Comparator.comparingDouble(FoodTrendItemDto::getTrendScore).reversed());
        for (int i = 0; i < trendItems.size(); i++) trendItems.get(i).setRank(i + 1);

        List<FoodTrendItemDto> top10 = trendItems.stream().limit(10).collect(Collectors.toList());

        // Top 3 per category
        Map<String, List<FoodTrendItemDto>> byCategory = new LinkedHashMap<>();
        for (FoodTrendItemDto item : trendItems) {
            String cat = item.getCategory() != null ? item.getCategory() : "OTHER";
            byCategory.computeIfAbsent(cat, k -> new ArrayList<>());
            if (byCategory.get(cat).size() < 3) byCategory.get(cat).add(item);
        }

        // Peak season
        Map<Integer, Integer> monthCounts = new HashMap<>();
        for (Booking b : bookings) {
            if (b.getWeddingDate() != null) {
                monthCounts.merge(b.getWeddingDate().getMonthValue(), 1, Integer::sum);
            }
        }
        String peakSeason = determinePeakSeason(monthCounts);

        // ── 5. Build response ─────────────────────────────────────────
        return FoodInsightsResponse.builder()
                .positiveCount(posCount).neutralCount(neuCount).negativeCount(negCount)
                .positivePercent(posP).neutralPercent(neuP).negativePercent(negP)
                .positiveHighlights(posHighlights)
                .negativeHighlights(negHighlights)
                .priceSuggestions(suggestions)
                .topFoods(top10)
                .byCategory(byCategory)
                .peakSeason(peakSeason)
                .analyzedFoods(activeFoods.size())
                .analyzedReviews(totalReviews)
                .analysisDate(today.toString())
                .analyzedMonths(MONTHS)
                .build();
    }

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void applyPriceSuggestion(UUID foodId, BigDecimal newPrice) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        Food food = foodRepository.findByIdAndTenantIdAndIsActiveTrue(foodId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Food", "id", foodId));

        if (!Boolean.TRUE.equals(food.getIsActive())) {
            throw new BadRequestException("Không thể cập nhật giá cho món ăn đã ngừng hoạt động");
        }
        if (newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Giá mới phải lớn hơn 0");
        }

        BigDecimal oldPrice = food.getUnitPrice();
        food.setUnitPrice(newPrice);
        foodRepository.save(food);

        // Record price change in history
        Tenant tenantRef = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        PriceHistory history = PriceHistory.builder()
                .tenant(tenantRef)
                .entityType(PriceHistory.ENTITY_TYPE_FOOD)
                .entityId(foodId)
                .oldPrice(oldPrice)
                .newPrice(newPrice)
                .reason("GoatAI đề xuất điều chỉnh giá")
                .build();
        priceHistoryRepository.save(history);
        log.info("Applied AI price suggestion for food {}: {} → {}", foodId, oldPrice, newPrice);
    }

    // ── Helpers ───────────────────────────────────────────────────────

    private String classifyComment(String comment) {
        if (comment == null) return "NEUTRAL";
        String lower = comment.toLowerCase();
        long posScore = POSITIVE_KW.stream().filter(lower::contains).count();
        long negScore = NEGATIVE_KW.stream().filter(lower::contains).count();
        if (posScore > negScore) return "POSITIVE";
        if (negScore > posScore) return "NEGATIVE";
        return "NEUTRAL";
    }

    private String determinePeakSeason(Map<Integer, Integer> monthCounts) {
        if (monthCounts.isEmpty()) return "Chưa xác định";
        int peakMonth = monthCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(0);
        if (peakMonth >= 1 && peakMonth <= 3)  return "Quý 1 (Tháng 1–3) — Mùa Tết";
        if (peakMonth >= 4 && peakMonth <= 6)  return "Quý 2 (Tháng 4–6)";
        if (peakMonth >= 7 && peakMonth <= 9)  return "Quý 3 (Tháng 7–9)";
        return "Quý 4 (Tháng 10–12) — Mùa cưới chính";
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
