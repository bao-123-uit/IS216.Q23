package com.goatweddings.modules.ai.service;

import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Analyses hall performance over the last N months using booking and invoice data.
 * Produces rule-based AI insights without calling an external AI API.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HallInsightServiceImpl implements HallInsightService {

    private final HallRepository hallRepository;
    private final BookingRepository bookingRepository;
    private final InvoiceRepository invoiceRepository;

    private static final int MONTHS = 3;
    private static final double POOR_OCCUPANCY = 40.0;
    private static final double GOOD_OCCUPANCY = 60.0;

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallInsightsResponse getHallInsights() {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();
        LocalDate today = LocalDate.now();

        // Build list of last MONTHS year-months (oldest first)
        List<YearMonth> monthList = new ArrayList<>();
        for (int i = MONTHS - 1; i >= 0; i--) {
            monthList.add(YearMonth.from(today).minusMonths(i));
        }
        LocalDate startDate = monthList.get(0).atDay(1);

        // ── 1. Fetch data ─────────────────────────────────────────────
        List<Hall> halls = hallRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId);

        List<Booking> bookings = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, today)
                .stream()
                .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getStatus() == Booking.BookingStatus.COMPLETED)
                .collect(Collectors.toList());

        // All invoices (join by bookingId)
        List<Invoice> allInvoices = invoiceRepository.findByTenantId(tenantId);
        Map<UUID, BigDecimal> revenueByBooking = allInvoices.stream()
                .filter(inv -> inv.getBookingId() != null && inv.getTotalAmount() != null)
                .collect(Collectors.toMap(
                        Invoice::getBookingId,
                        Invoice::getTotalAmount,
                        BigDecimal::add));

        // ── 2. Group bookings by hallId × month ───────────────────────
        // hallId → month → bookingCount
        Map<UUID, Map<YearMonth, Integer>> countByHallMonth = new HashMap<>();
        // hallId → month → revenue
        Map<UUID, Map<YearMonth, BigDecimal>> revByHallMonth = new HashMap<>();

        for (Booking b : bookings) {
            if (b.getHallId() == null || b.getWeddingDate() == null) continue;
            UUID hid = b.getHallId();
            YearMonth ym = YearMonth.from(b.getWeddingDate());

            countByHallMonth.computeIfAbsent(hid, k -> new HashMap<>())
                    .merge(ym, 1, Integer::sum);

            BigDecimal rev = revenueByBooking.getOrDefault(b.getId(), BigDecimal.ZERO);
            revByHallMonth.computeIfAbsent(hid, k -> new HashMap<>())
                    .merge(ym, rev, BigDecimal::add);
        }

        // ── 3. Build per-hall performance ─────────────────────────────
        List<HallPerformanceDto> hallPerfs = new ArrayList<>();

        for (Hall hall : halls) {
            UUID hid = hall.getId();
            Map<YearMonth, Integer> cMap = countByHallMonth.getOrDefault(hid, Map.of());
            Map<YearMonth, BigDecimal> rMap = revByHallMonth.getOrDefault(hid, Map.of());

            List<MonthlyStatDto> monthlyStats = new ArrayList<>();
            BigDecimal totalRev = BigDecimal.ZERO;
            double sumOccupancy = 0;

            for (YearMonth ym : monthList) {
                int count = cMap.getOrDefault(ym, 0);
                BigDecimal rev = rMap.getOrDefault(ym, BigDecimal.ZERO);
                int maxSlots = ym.lengthOfMonth() * 2; // 2 shifts per day
                double occ = maxSlots > 0 ? round1(count * 100.0 / maxSlots) : 0;

                monthlyStats.add(MonthlyStatDto.builder()
                        .month(ym.toString())
                        .bookingCount(count)
                        .revenue(rev)
                        .occupancyRate(occ)
                        .build());

                totalRev = totalRev.add(rev);
                sumOccupancy += occ;
            }

            double avgOcc = round1(sumOccupancy / MONTHS);
            String trend = calcTrend(monthList, cMap);
            String perfLevel = avgOcc >= GOOD_OCCUPANCY ? "GOOD"
                    : avgOcc >= POOR_OCCUPANCY ? "AVERAGE"
                    : "POOR";

            List<String> insights = new ArrayList<>();
            List<String> suggestions = new ArrayList<>();
            buildInsights(hall, monthlyStats, avgOcc, totalRev, trend, insights, suggestions);

            hallPerfs.add(HallPerformanceDto.builder()
                    .id(hid)
                    .name(hall.getName())
                    .hallTypeName(hall.getHallType() != null ? hall.getHallType().getName() : "")
                    .maxTables(hall.getMaxTables() != null ? hall.getMaxTables() : 0)
                    .rating(hall.getRating() != null ? hall.getRating().doubleValue() : null)
                    .monthlyStats(monthlyStats)
                    .avgOccupancyRate(avgOcc)
                    .totalRevenue(totalRev)
                    .trend(trend)
                    .performanceLevel(perfLevel)
                    .insights(insights)
                    .suggestions(suggestions)
                    .build());
        }

        // Sort by revenue descending
        hallPerfs.sort(Comparator.comparing(HallPerformanceDto::getTotalRevenue).reversed());

        String bestId = hallPerfs.isEmpty() ? null : hallPerfs.get(0).getId().toString();
        String worstId = hallPerfs.stream()
                .filter(h -> h.getTotalRevenue().compareTo(BigDecimal.ZERO) >= 0)
                .min(Comparator.comparing(HallPerformanceDto::getAvgOccupancyRate))
                .map(h -> h.getId().toString())
                .orElse(null);

        BigDecimal totalRevAll = hallPerfs.stream()
                .map(HallPerformanceDto::getTotalRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        double avgOccAll = round1(hallPerfs.stream()
                .mapToDouble(HallPerformanceDto::getAvgOccupancyRate)
                .average().orElse(0));

        return HallInsightsResponse.builder()
                .halls(hallPerfs)
                .analyzedMonths(MONTHS)
                .bestHallId(bestId)
                .worstHallId(worstId)
                .analysisDate(today.toString())
                .totalRevenue(totalRevAll)
                .avgOccupancyRate(avgOccAll)
                .build();
    }

    // ── Helpers ──────────────────────────────────────────────────────

    private String calcTrend(List<YearMonth> months, Map<YearMonth, Integer> cMap) {
        if (months.size() < 2) return "STABLE";
        int last = cMap.getOrDefault(months.get(months.size() - 1), 0);
        int prev = cMap.getOrDefault(months.get(months.size() - 2), 0);
        if (prev == 0 && last == 0) return "STABLE";
        if (prev == 0) return "UP";
        if (last > prev * 1.1) return "UP";
        if (last < prev * 0.9) return "DOWN";
        return "STABLE";
    }

    private void buildInsights(Hall hall, List<MonthlyStatDto> stats, double avgOcc,
                               BigDecimal totalRev, String trend,
                               List<String> insights, List<String> suggestions) {
        String n = hall.getName();

        // Revenue
        if (totalRev.compareTo(BigDecimal.ZERO) > 0) {
            insights.add(String.format("Sảnh %s đạt tổng doanh thu %,.0f đ trong %d tháng gần đây.",
                    n, totalRev, MONTHS));
        } else {
            insights.add(String.format("Sảnh %s chưa ghi nhận doanh thu trong %d tháng qua.", n, MONTHS));
        }

        // Occupancy
        if (avgOcc < POOR_OCCUPANCY) {
            insights.add(String.format(
                    "Sảnh %s đang trống nhiều — tỷ lệ lấp đầy chỉ %.0f%% (dưới ngưỡng hiệu quả 40%%).", n, avgOcc));
            suggestions.add("Giảm min_table_price hoặc tạo chương trình ưu đãi để thu hút đặt tiệc.");
        } else if (avgOcc >= 80) {
            insights.add(String.format(
                    "Sảnh %s hoạt động xuất sắc với %.0f%% lấp đầy — nhu cầu rất cao.", n, avgOcc));
            suggestions.add("Xem xét tăng giá bàn tối thiểu hoặc mở rộng sức chứa sảnh.");
        } else {
            insights.add(String.format("Sảnh %s có tỷ lệ lấp đầy trung bình %.0f%%.", n, avgOcc));
        }

        // Trend
        switch (trend) {
            case "DOWN" -> {
                insights.add(String.format("⚠️ Lượng đặt tiệc sảnh %s đang giảm so với tháng trước.", n));
                suggestions.add("Tăng cường marketing và đưa ra ưu đãi để cải thiện tỷ lệ đặt tiệc.");
            }
            case "UP" ->
                    insights.add(String.format("📈 Sảnh %s đang tăng trưởng — lượng đặt tiệc tháng gần nhất cao hơn tháng trước.", n));
        }

        // Rating
        if (hall.getRating() != null) {
            double r = hall.getRating().doubleValue();
            if (r < 3.5) {
                insights.add(String.format("Điểm đánh giá sảnh %s đang thấp (%.1f★). Cần cải thiện chất lượng phục vụ.", n, r));
                suggestions.add("Phân công nhân viên có years_of_experience cao vào sảnh " + n + " để nâng cao chất lượng.");
            } else if (r >= 4.5) {
                insights.add(String.format("Sảnh %s được khách hàng đánh giá rất cao (%.1f★).", n, r));
            }
        }

        if (suggestions.isEmpty()) {
            suggestions.add("Duy trì chất lượng dịch vụ và theo dõi chỉ số định kỳ.");
        }
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
