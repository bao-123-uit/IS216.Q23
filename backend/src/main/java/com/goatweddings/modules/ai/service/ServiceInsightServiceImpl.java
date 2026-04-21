package com.goatweddings.modules.ai.service;

import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.BookingService;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.booking.repository.BookingServiceRepository;
import com.goatweddings.modules.catalog.pricehistory.entity.PriceHistory;
import com.goatweddings.modules.catalog.pricehistory.repository.PriceHistoryRepository;
import com.goatweddings.modules.catalog.service.entity.WeddingService;
import com.goatweddings.modules.catalog.service.repository.WeddingServiceRepository;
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
 * Rule-based GoatAI service analytics.
 * Analyses booking-service data to produce sentiment and price suggestions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceInsightServiceImpl implements ServiceInsightService {

    private final WeddingServiceRepository weddingServiceRepository;
    private final BookingServiceRepository bookingServiceRepository;
    private final BookingRepository bookingRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final TenantRepository tenantRepository;

    private static final int MONTHS = 3;

    // ── Sentiment keyword lists (Vietnamese) ──────────────────────────
    private static final List<String> POSITIVE_KW = List.of(
            "tốt", "xuất sắc", "tuyệt", "hài lòng", "chuyên nghiệp",
            "nhiệt tình", "chu đáo", "ưng ý", "thích", "tuyệt vời",
            "nhanh nhẹn", "đúng giờ", "đẹp", "hoàn hảo", "chất lượng",
            "phục vụ tốt", "rất tốt", "cực tốt", "ấn tượng");

    private static final List<String> NEGATIVE_KW = List.of(
            "tệ", "kém", "thất vọng", "chán", "chậm", "trễ",
            "không chuyên", "cẩu thả", "thiếu nhiệt tình", "lộn xộn",
            "không đúng giờ", "không hài lòng", "bất cẩn", "lơ là",
            "thô lỗ", "xấu", "kém chất lượng");

    private static final double HIGH_DEMAND_FACTOR = 1.2;
    private static final double LOW_DEMAND_FACTOR = 0.5;
    private static final double HIGH_RATING_THRESHOLD = 4.0;
    private static final double LOW_RATING_THRESHOLD = 3.0;

    // ── Main analysis ─────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ServiceInsightsResponse getServiceInsights() {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();
        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusMonths(MONTHS);

        // ── 1. Fetch base data ────────────────────────────────────────
        List<WeddingService> activeServices =
                weddingServiceRepository.findByTenantIdAndIsActiveTrue(tenantId);
        List<WeddingService> allServices =
                weddingServiceRepository.findByTenantId(tenantId);
        Map<UUID, WeddingService> serviceMap = allServices.stream()
                .collect(Collectors.toMap(WeddingService::getId, s -> s));

        List<Booking> bookings = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, today)
                .stream()
                .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getStatus() == Booking.BookingStatus.COMPLETED)
                .collect(Collectors.toList());

        Set<UUID> validBookingIds = bookings.stream()
                .map(Booking::getId)
                .collect(Collectors.toSet());

        List<BookingService> allBs = validBookingIds.isEmpty()
                ? Collections.emptyList()
                : bookingServiceRepository.findByTenantIdAndBookingIdIn(
                        tenantId, new ArrayList<>(validBookingIds));

        // Price histories for SERVICE entity type, newest first
        List<PriceHistory> allPriceHistories = priceHistoryRepository
                .findByTenantIdAndEntityTypeOrderByChangedAtDesc(
                        tenantId, PriceHistory.ENTITY_TYPE_SERVICE);
        Map<UUID, List<PriceHistory>> priceHistoryByService = allPriceHistories.stream()
                .collect(Collectors.groupingBy(PriceHistory::getEntityId));

        // Group booking-services by serviceId (reused in price section)
        Map<UUID, List<BookingService>> bsByService = allBs.stream()
                .filter(bs -> bs.getServiceId() != null)
                .collect(Collectors.groupingBy(BookingService::getServiceId));

        // ── 2. Sentiment analysis ─────────────────────────────────────
        List<ReviewHighlightDto> allReviews = new ArrayList<>();
        int posCount = 0, neuCount = 0, negCount = 0;

        for (BookingService bs : allBs) {
            boolean hasRating = bs.getServiceRating() != null;
            boolean hasComment = bs.getServiceComment() != null
                    && !bs.getServiceComment().isBlank();
            if (!hasRating && !hasComment) continue;

            String sentiment;
            if (hasRating) {
                if (bs.getServiceRating() >= 4) sentiment = "POSITIVE";
                else if (bs.getServiceRating() == 3) sentiment = "NEUTRAL";
                else sentiment = "NEGATIVE";
            } else {
                sentiment = classifyComment(bs.getServiceComment());
            }

            switch (sentiment) {
                case "POSITIVE" -> posCount++;
                case "NEUTRAL"  -> neuCount++;
                case "NEGATIVE" -> negCount++;
            }

            if (hasComment) {
                WeddingService svc = serviceMap.get(bs.getServiceId());
                allReviews.add(ReviewHighlightDto.builder()
                        .foodId(bs.getServiceId() != null ? bs.getServiceId().toString() : null)
                        .foodName(svc != null ? svc.getName() : "Không xác định")
                        .category(svc != null ? svc.getUnit() : null)
                        .rating(bs.getServiceRating())
                        .comment(bs.getServiceComment())
                        .sentiment(sentiment)
                        .build());
            }
        }

        int totalReviews = posCount + neuCount + negCount;
        double posP = totalReviews > 0 ? round1(posCount * 100.0 / totalReviews) : 0;
        double neuP = totalReviews > 0 ? round1(neuCount * 100.0 / totalReviews) : 0;
        double negP = totalReviews > 0 ? round1(100.0 - posP - neuP) : 0;

        List<ReviewHighlightDto> posHighlights = allReviews.stream()
                .filter(r -> "POSITIVE".equals(r.getSentiment())).limit(6)
                .collect(Collectors.toList());
        List<ReviewHighlightDto> negHighlights = allReviews.stream()
                .filter(r -> "NEGATIVE".equals(r.getSentiment())).limit(6)
                .collect(Collectors.toList());

        // ── 3. Price suggestions ──────────────────────────────────────
        List<Integer> counts = activeServices.stream()
                .map(s -> bsByService.getOrDefault(s.getId(), Collections.emptyList()).size())
                .sorted().collect(Collectors.toList());
        double medianCount = counts.isEmpty() ? 0
                : counts.size() % 2 == 0
                        ? (counts.get(counts.size() / 2 - 1) + counts.get(counts.size() / 2)) / 2.0
                        : counts.get(counts.size() / 2);

        List<ServicePriceSuggestionDto> suggestions = new ArrayList<>();
        for (WeddingService svc : activeServices) {
            List<BookingService> bsList =
                    bsByService.getOrDefault(svc.getId(), Collections.emptyList());
            int bookingCount = bsList.size();

            double avgRating = bsList.stream()
                    .filter(bs -> bs.getServiceRating() != null)
                    .mapToDouble(BookingService::getServiceRating)
                    .average().orElse(0);

            // Chronological price-history points
            List<PriceHistory> svcHistory = priceHistoryByService
                    .getOrDefault(svc.getId(), Collections.emptyList());
            List<PriceHistoryPointDto> histPoints = new ArrayList<>();
            List<PriceHistory> last4 = svcHistory.stream().limit(4).collect(Collectors.toList());
            Collections.reverse(last4);
            for (PriceHistory ph : last4) {
                histPoints.add(PriceHistoryPointDto.builder()
                        .date(ph.getChangedAt().toLocalDate().toString())
                        .price(ph.getNewPrice())
                        .reason(ph.getReason() != null ? ph.getReason() : "Điều chỉnh giá")
                        .build());
            }
            histPoints.add(PriceHistoryPointDto.builder()
                    .date(today.toString())
                    .price(svc.getUnitPrice())
                    .reason("Giá hiện tại")
                    .build());

            // Direction logic (same formula as FoodInsightServiceImpl)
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
                        "Dịch vụ được đặt nhiều (×%d) và đánh giá rất cao (%.1f★) — có thể tăng giá để tối ưu doanh thu.",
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
                        "Chất lượng tốt (%.1f★) nhưng ít được chọn — có thể do giá cao, thử giảm 5%%.",
                        avgRating);
            } else if (lowDemand) {
                changePct = -5.0; direction = "DOWN";
                reason = String.format(
                        "Ít được đặt trong %d tháng qua (×%d lần) — xem xét điều chỉnh giá.",
                        MONTHS, bookingCount);
            } else {
                reason = "Mức giá đang ở ngưỡng cân bằng tốt — không cần thay đổi.";
            }

            BigDecimal currentPrice = svc.getUnitPrice();
            BigDecimal suggestedPrice = direction.equals("STABLE") ? currentPrice
                    : currentPrice.multiply(BigDecimal.valueOf(1.0 + changePct / 100.0))
                            .setScale(0, RoundingMode.HALF_UP);
            if (suggestedPrice.compareTo(BigDecimal.ZERO) <= 0) suggestedPrice = currentPrice;

            suggestions.add(ServicePriceSuggestionDto.builder()
                    .serviceId(svc.getId().toString())
                    .serviceName(svc.getName())
                    .unit(svc.getUnit())
                    .imagePath(svc.getImagePath())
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
        suggestions.sort(Comparator
                .comparingInt((ServicePriceSuggestionDto s) -> s.getDirection().equals("STABLE") ? 1 : 0)
                .thenComparingDouble(s -> -Math.abs(s.getChangePercent())));

        // ── 4. Build response ─────────────────────────────────────────
        return ServiceInsightsResponse.builder()
                .positiveCount(posCount).neutralCount(neuCount).negativeCount(negCount)
                .positivePercent(posP).neutralPercent(neuP).negativePercent(negP)
                .positiveHighlights(posHighlights)
                .negativeHighlights(negHighlights)
                .priceSuggestions(suggestions)
                .analyzedServices(activeServices.size())
                .analyzedReviews(totalReviews)
                .analysisDate(today.toString())
                .analyzedMonths(MONTHS)
                .build();
    }

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void applyPriceSuggestion(UUID serviceId, BigDecimal newPrice) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        WeddingService svc = weddingServiceRepository
                .findByIdAndTenantIdAndIsActiveTrue(serviceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("WeddingService", "id", serviceId));

        if (!Boolean.TRUE.equals(svc.getIsActive())) {
            throw new BadRequestException("Không thể cập nhật giá cho dịch vụ đã ngừng hoạt động");
        }
        if (newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Giá mới phải lớn hơn 0");
        }

        BigDecimal oldPrice = svc.getUnitPrice();
        svc.setUnitPrice(newPrice);
        weddingServiceRepository.save(svc);

        Tenant tenantRef = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        PriceHistory history = PriceHistory.builder()
                .tenant(tenantRef)
                .entityType(PriceHistory.ENTITY_TYPE_SERVICE)
                .entityId(serviceId)
                .oldPrice(oldPrice)
                .newPrice(newPrice)
                .reason("GoatAI đề xuất điều chỉnh giá")
                .build();
        priceHistoryRepository.save(history);
        log.info("Applied AI price suggestion for service {}: {} → {}", serviceId, oldPrice, newPrice);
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

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
