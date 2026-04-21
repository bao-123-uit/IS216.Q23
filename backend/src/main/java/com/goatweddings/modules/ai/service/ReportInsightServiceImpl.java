package com.goatweddings.modules.ai.service;

import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.catalog.food.repository.FoodRepository;
import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rule-based GoatAI report insights — revenue forecast via linear regression,
 * Vietnamese narrative summary, and seasonal marketing strategy suggestions.
 *
 * <p>Hard constraints:</p>
 * <ul>
 *   <li>Revenue data: only PAID invoices</li>
 *   <li>Booking counts: only CONFIRMED or COMPLETED bookings</li>
 * </ul>
 *
 * <p>Soft constraints:</p>
 * <ul>
 *   <li>Significant change threshold: 15% (highlighted in narrative)</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportInsightServiceImpl implements ReportInsightService {

    private final InvoiceRepository invoiceRepository;
    private final BookingRepository bookingRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final FoodRepository foodRepository;
    private final HallRepository hallRepository;

    /** Months of historical data to use for chart and regression. */
    private static final int HISTORY_MONTHS = 12;
    /** Months to forecast ahead. */
    private static final int FORECAST_MONTHS = 3;
    /** Growth rate considered "significant" for narrative emphasis. */
    private static final double SIGNIFICANT_CHANGE = 0.15;

    private static final String[] MONTH_NAMES = {
            "", "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
            "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
            "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12"
    };

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ReportInsightResponse getReportInsight(int month, int year) {
        if (month < 1 || month > 12) throw new BadRequestException("Tháng phải từ 1 đến 12");
        if (year < 2020 || year > 2100) throw new BadRequestException("Năm không hợp lệ");

        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        // ── Batch load all data ──────────────────────────────────────────────
        // History window: HISTORY_MONTHS back from end of report month
        YearMonth reportYM = YearMonth.of(year, month);
        YearMonth historyStart = reportYM.minusMonths(HISTORY_MONTHS - 1);

        LocalDate windowStart = historyStart.atDay(1);
        LocalDate windowEnd = reportYM.atEndOfMonth();

        // All PAID invoices within the window (by payment_date)
        List<Invoice> paidInvoices = invoiceRepository
                .findByTenantIdAndStatusIn(tenantId,
                        List.of(Invoice.InvoiceStatus.PAID))
                .stream()
                .filter(i -> i.getPaymentDate() != null
                        && !i.getPaymentDate().isBefore(windowStart)
                        && !i.getPaymentDate().isAfter(windowEnd))
                .collect(Collectors.toList());

        // For the marketing strategy we also need the full booking history (all years)
        // to detect peak/off-peak months — use all confirmed+completed bookings
        List<Booking> allBookings = bookingRepository
                .findByTenantIdAndStatusIn(tenantId,
                        List.of(Booking.BookingStatus.CONFIRMED, Booking.BookingStatus.COMPLETED));

        // Bookings within the chart window
        List<Booking> windowBookings = allBookings.stream()
                .filter(b -> b.getWeddingDate() != null
                        && !b.getWeddingDate().isBefore(windowStart)
                        && !b.getWeddingDate().isAfter(windowEnd))
                .collect(Collectors.toList());

        // Bookings for the report month (for occupancy)
        List<Booking> monthBookings = windowBookings.stream()
                .filter(b -> b.getWeddingDate().getMonthValue() == month
                        && b.getWeddingDate().getYear() == year)
                .collect(Collectors.toList());

        // Top foods: booking foods for validated bookings in the report month
        Set<UUID> monthBookingIds = monthBookings.stream()
                .map(Booking::getId).collect(Collectors.toSet());

        List<BookingFood> monthBfs = monthBookingIds.isEmpty()
                ? Collections.emptyList()
                : bookingFoodRepository.findByTenantIdAndBookingIdIn(
                        tenantId, new ArrayList<>(monthBookingIds));

        // Food metadata for name lookup
        Map<UUID, Food> foodMap = foodRepository.findByTenantId(tenantId)
                .stream().collect(Collectors.toMap(Food::getId, f -> f));

        long totalHalls = hallRepository.countByTenantIdAndIsActiveTrue(tenantId);

        // ── Group historical data by YearMonth ─────────────────────────────
        Map<YearMonth, BigDecimal> revenueByMonth = new LinkedHashMap<>();
        Map<YearMonth, Integer> bookingsByMonth = new LinkedHashMap<>();

        for (int i = 0; i < HISTORY_MONTHS; i++) {
            YearMonth ym = historyStart.plusMonths(i);
            revenueByMonth.put(ym, BigDecimal.ZERO);
            bookingsByMonth.put(ym, 0);
        }

        for (Invoice inv : paidInvoices) {
            YearMonth ym = YearMonth.from(inv.getPaymentDate());
            if (revenueByMonth.containsKey(ym)) {
                revenueByMonth.merge(ym, orZero(inv.getTotalAmount()), BigDecimal::add);
            }
        }

        for (Booking b : windowBookings) {
            YearMonth ym = YearMonth.from(b.getWeddingDate());
            if (bookingsByMonth.containsKey(ym)) {
                bookingsByMonth.merge(ym, 1, Integer::sum);
            }
        }

        // ── Revenue for target month & previous month ──────────────────────
        YearMonth prevYM = reportYM.minusMonths(1);
        BigDecimal targetRevenue = revenueByMonth.getOrDefault(reportYM, BigDecimal.ZERO);
        BigDecimal prevRevenue = revenueByMonth.getOrDefault(prevYM, BigDecimal.ZERO);

        Double growthRate = null;
        if (prevRevenue.compareTo(BigDecimal.ZERO) > 0) {
            growthRate = targetRevenue.subtract(prevRevenue)
                    .divide(prevRevenue, 4, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        // ── Hall occupancy ─────────────────────────────────────────────────
        // Possible slots = halls * 2 shifts * days in month
        double occupancy = 0;
        if (totalHalls > 0) {
            int daysInMonth = reportYM.lengthOfMonth();
            double possibleSlots = totalHalls * 2.0 * daysInMonth;
            occupancy = monthBookings.size() / possibleSlots;
        }

        // ── Top foods ─────────────────────────────────────────────────────
        Map<UUID, int[]> foodStats = new HashMap<>(); // [totalQty, orderCount]
        for (BookingFood bf : monthBfs) {
            if (bf.getFoodId() == null) continue;
            foodStats.computeIfAbsent(bf.getFoodId(), k -> new int[]{0, 0});
            foodStats.get(bf.getFoodId())[0] += bf.getQuantity() != null ? bf.getQuantity() : 0;
            foodStats.get(bf.getFoodId())[1]++;
        }
        List<ReportInsightResponse.TopFoodDto> topFoods = foodStats.entrySet().stream()
                .sorted((a, b2) -> Integer.compare(b2.getValue()[0], a.getValue()[0]))
                .limit(3)
                .map(e -> {
                    Food f = foodMap.get(e.getKey());
                    return ReportInsightResponse.TopFoodDto.builder()
                            .foodName(f != null ? f.getName() : "Không rõ")
                            .category(f != null && f.getCategory() != null ? f.getCategory() : "")
                            .totalQuantity(e.getValue()[0])
                            .orderCount(e.getValue()[1])
                            .build();
                })
                .collect(Collectors.toList());

        // ── Revenue chart: historical + forecast ───────────────────────────
        List<RevenueDataPointDto> chart = buildRevenueChart(
                revenueByMonth, bookingsByMonth, historyStart, reportYM);

        // ── Marketing strategies (12 months) ──────────────────────────────
        List<MarketingStrategyDto> strategies = buildMarketingStrategies(allBookings);

        // ── Narrative summary ─────────────────────────────────────────────
        String label = MONTH_NAMES[month] + "/" + year;
        String narrative = buildNarrative(
                label, targetRevenue, prevRevenue, growthRate,
                monthBookings.size(), (int) totalHalls, occupancy, topFoods);
        List<String> bullets = buildBullets(
                label, targetRevenue, prevRevenue, growthRate,
                monthBookings.size(), (int) totalHalls, occupancy, topFoods);

        boolean hasSignificantChange = growthRate != null
                && Math.abs(growthRate) >= SIGNIFICANT_CHANGE;

        return ReportInsightResponse.builder()
                .reportMonth(month)
                .reportYear(year)
                .reportLabel(label)
                .totalRevenue(targetRevenue)
                .previousMonthRevenue(prevRevenue)
                .revenueGrowthRate(growthRate != null ? growthRate * 100 : null)
                .totalBookings(monthBookings.size())
                .confirmedBookings(monthBookings.size())
                .hallOccupancyRate(occupancy * 100)
                .totalHalls((int) totalHalls)
                .topFoods(topFoods)
                .narrativeSummary(narrative)
                .summaryBullets(bullets)
                .hasSignificantChange(hasSignificantChange)
                .revenueChart(chart)
                .marketingStrategies(strategies)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Revenue chart builder with linear regression forecast
    // ─────────────────────────────────────────────────────────────────────────

    private List<RevenueDataPointDto> buildRevenueChart(
            Map<YearMonth, BigDecimal> revenueByMonth,
            Map<YearMonth, Integer> bookingsByMonth,
            YearMonth historyStart,
            YearMonth reportYM) {

        List<BigDecimal> historicalValues = new ArrayList<>(revenueByMonth.values());

        List<RevenueDataPointDto> chart = new ArrayList<>();
        BigDecimal prev = null;
        int idx = 0;

        for (Map.Entry<YearMonth, BigDecimal> entry : revenueByMonth.entrySet()) {
            YearMonth ym = entry.getKey();
            BigDecimal rev = entry.getValue();
            Double growth = null;
            if (prev != null && prev.compareTo(BigDecimal.ZERO) > 0) {
                growth = rev.subtract(prev)
                        .divide(prev, 4, RoundingMode.HALF_UP)
                        .doubleValue() * 100;
            }
            chart.add(RevenueDataPointDto.builder()
                    .label(MONTH_NAMES[ym.getMonthValue()] + "/" + ym.getYear())
                    .month(ym.getMonthValue())
                    .year(ym.getYear())
                    .revenue(rev)
                    .bookingCount(bookingsByMonth.getOrDefault(ym, 0))
                    .isForecast(false)
                    .growthRate(growth)
                    .build());
            prev = rev;
            idx++;
        }

        // Forecast next 3 months using linear regression on historical values
        for (int f = 1; f <= FORECAST_MONTHS; f++) {
            YearMonth ym = reportYM.plusMonths(f);
            BigDecimal forecast = linearRegressionForecast(historicalValues, idx - 1 + f);
            Double growth = null;
            if (prev != null && prev.compareTo(BigDecimal.ZERO) > 0) {
                growth = forecast.subtract(prev)
                        .divide(prev, 4, RoundingMode.HALF_UP)
                        .doubleValue() * 100;
            }
            chart.add(RevenueDataPointDto.builder()
                    .label(MONTH_NAMES[ym.getMonthValue()] + "/" + ym.getYear())
                    .month(ym.getMonthValue())
                    .year(ym.getYear())
                    .revenue(forecast)
                    .bookingCount(0)
                    .isForecast(true)
                    .growthRate(growth)
                    .build());
            prev = forecast;
        }

        return chart;
    }

    /**
     * Simple linear regression forecast.
     * Fits y = a + b*x on the historical values and predicts at position {@code targetX}.
     *
     * @param values    historical revenue values (index 0 = oldest)
     * @param targetX   the x-index to predict at (0-based from history start)
     * @return forecasted revenue (floored at 0)
     */
    private BigDecimal linearRegressionForecast(List<BigDecimal> values, int targetX) {
        int n = values.size();
        if (n == 0) return BigDecimal.ZERO;
        if (n == 1) return values.get(0).max(BigDecimal.ZERO);

        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            double x = i;
            double y = values.get(i).doubleValue();
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
        }
        double denom = n * sumX2 - sumX * sumX;
        if (Math.abs(denom) < 1e-10) {
            // Degenerate: all x are the same — return average
            return BigDecimal.valueOf(sumY / n).max(BigDecimal.ZERO);
        }
        double slope = (n * sumXY - sumX * sumY) / denom;
        double intercept = (sumY - slope * sumX) / n;
        double forecast = intercept + slope * targetX;
        return BigDecimal.valueOf(Math.max(0, forecast))
                .setScale(0, RoundingMode.HALF_UP);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Marketing strategy builder
    // ─────────────────────────────────────────────────────────────────────────

    private List<MarketingStrategyDto> buildMarketingStrategies(List<Booking> allBookings) {
        // Count bookings per month-of-year across all history
        double[] monthCount = new double[13]; // index 1..12
        double[] monthYearCount = new double[13]; // number of distinct years per month
        Map<Integer, Set<Integer>> yearsByMonth = new HashMap<>();
        for (int m = 1; m <= 12; m++) yearsByMonth.put(m, new HashSet<>());

        for (Booking b : allBookings) {
            if (b.getWeddingDate() == null) continue;
            int m = b.getWeddingDate().getMonthValue();
            int y = b.getWeddingDate().getYear();
            monthCount[m]++;
            yearsByMonth.get(m).add(y);
        }

        // Avg bookings per month per year
        double[] avgPerMonth = new double[13];
        for (int m = 1; m <= 12; m++) {
            int yrs = Math.max(1, yearsByMonth.get(m).size());
            avgPerMonth[m] = monthCount[m] / yrs;
        }

        // Annual average
        double annualAvg = Arrays.stream(avgPerMonth).skip(1).average().orElse(1.0);

        // Vietnamese holidays / wedding seasons
        Map<Integer, String[]> holidays = Map.ofEntries(
                Map.entry(1,  new String[]{"Tết Nguyên Đán", "HOLIDAY"}),
                Map.entry(2,  new String[]{"Mùa cưới đầu năm", "PEAK"}),
                Map.entry(3,  new String[]{"Lễ 8/3", "PEAK"}),
                Map.entry(4,  new String[]{"Lễ 30/4 & 1/5", "PEAK"}),
                Map.entry(5,  new String[]{"Tháng 5", "OFF_PEAK"}),
                Map.entry(6,  new String[]{"Hè", "OFF_PEAK"}),
                Map.entry(7,  new String[]{"Hè", "OFF_PEAK"}),
                Map.entry(8,  new String[]{"Tháng 8 âm lịch", "OFF_PEAK"}),
                Map.entry(9,  new String[]{"Mùa thu", "PEAK"}),
                Map.entry(10, new String[]{"Tháng 10 cưới nhiều", "PEAK"}),
                Map.entry(11, new String[]{"Cuối năm", "PEAK"}),
                Map.entry(12, new String[]{"Mùa cưới cuối năm & Noel", "PEAK"})
        );

        List<MarketingStrategyDto> strategies = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            double avg = avgPerMonth[m];
            double dev = annualAvg > 0 ? (avg - annualAvg) / annualAvg : 0;
            String[] holidayInfo = holidays.getOrDefault(m, new String[]{"", "OFF_PEAK"});
            boolean isPeak = dev >= 0.05 || "PEAK".equals(holidayInfo[1]);
            boolean isHoliday = "HOLIDAY".equals(holidayInfo[1]);

            String seasonType = isHoliday ? "HOLIDAY" : (isPeak ? "PEAK" : "OFF_PEAK");
            String badge = isHoliday ? "Lễ hội" : (isPeak ? "Cao điểm" : "Thấp điểm");
            String badgeColor = isHoliday ? "amber" : (isPeak ? "green" : "red");
            String campaign = buildCampaignTitle(m, seasonType, holidayInfo[0]);
            String suggestion = buildSuggestion(m, seasonType, holidayInfo[0], dev);

            strategies.add(MarketingStrategyDto.builder()
                    .targetMonth(m)
                    .monthName(MONTH_NAMES[m])
                    .campaignTitle(campaign)
                    .seasonType(seasonType)
                    .avgBookingCount(avg)
                    .deviation(dev * 100)
                    .suggestion(suggestion)
                    .badge(badge)
                    .badgeColor(badgeColor)
                    .build());
        }
        return strategies;
    }

    private String buildCampaignTitle(int month, String seasonType, String holiday) {
        return switch (seasonType) {
            case "HOLIDAY" -> "Gói đặc biệt " + holiday;
            case "PEAK" -> "Ưu đãi mùa cưới " + MONTH_NAMES[month];
            default -> "Khuyến mãi thấp điểm " + MONTH_NAMES[month];
        };
    }

    private String buildSuggestion(int month, String seasonType, String holiday, double dev) {
        String devStr = String.format("%.0f%%", Math.abs(dev * 100));
        return switch (seasonType) {
            case "HOLIDAY" -> String.format(
                    "Dịp %s là thời điểm đặt tiệc đặc biệt. Tung gói combo tiệc + dịch vụ trang trí "
                    + "hoa theo chủ đề Tết với mức ưu đãi 8-12%%. Đăng quảng cáo sớm ít nhất 6 tuần trước lễ.",
                    holiday);
            case "PEAK" -> String.format(
                    "%s là tháng cao điểm (cao hơn trung bình %s). Tập trung bán gói Premium với "
                    + "dịch vụ Décor cao cấp. Khuyến mãi early-bird: đặt trước 3 tháng giảm 5%%. "
                    + "Ưu tiên remarketing đến khách đã từng tham dự tiệc.",
                    MONTH_NAMES[month], devStr);
            default -> String.format(
                    "%s là tháng thấp điểm (thấp hơn trung bình %s). Đề xuất gói combo giảm 10-15%% "
                    + "kèm tặng miễn phí 1 dịch vụ âm thanh hoặc MC. Chạy chiến dịch social media "
                    + "với nội dung 'Cưới ngay — Giá cực tốt' để kích cầu tháng này.",
                    MONTH_NAMES[month], devStr);
        };
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Narrative summary builder
    // ─────────────────────────────────────────────────────────────────────────

    private String buildNarrative(
            String label, BigDecimal revenue, BigDecimal prevRevenue,
            Double growthRate, int bookings, int halls, double occupancy,
            List<ReportInsightResponse.TopFoodDto> topFoods) {

        StringBuilder sb = new StringBuilder();

        // Lead — revenue with significance check
        String revenueStr = formatVnd(revenue);
        if (growthRate != null && Math.abs(growthRate) >= SIGNIFICANT_CHANGE) {
            String dir = growthRate > 0 ? "TĂNG MẠNH" : "GIẢM MẠNH";
            String pct = String.format("%.1f%%", Math.abs(growthRate * 100));
            sb.append(String.format(
                    "⚠️ %s — Trong %s, doanh thu ghi nhận được là %s, %s %s so với tháng trước (%s). "
                    + "Biến động này vượt ngưỡng đáng chú ý 15%% cần được lãnh đạo chú trọng.\n\n",
                    dir, label, revenueStr, dir.toLowerCase(), pct, formatVnd(prevRevenue)));
        } else if (growthRate != null) {
            String dir = growthRate >= 0 ? "tăng" : "giảm";
            String pct = String.format("%.1f%%", Math.abs(growthRate * 100));
            sb.append(String.format(
                    "Trong %s, doanh thu đạt %s — %s %s so với tháng trước (%s).\n\n",
                    label, revenueStr, dir, pct, formatVnd(prevRevenue)));
        } else {
            sb.append(String.format(
                    "Trong %s, tổng doanh thu ghi nhận từ các hóa đơn đã thanh toán là %s.\n\n",
                    label, revenueStr));
        }

        // Occupancy
        String occ = String.format("%.1f%%", occupancy * 100);
        sb.append(String.format(
                "Về tỷ lệ lấp đầy sảnh: %d tiệc cưới diễn ra trên tổng số %d sảnh hoạt động, "
                + "đạt tỷ lệ lấp đầy khoảng %s. ",
                bookings, halls, occ));
        if (occupancy >= 0.7) {
            sb.append("Đây là mức lấp đầy tốt — có thể cân nhắc tăng giá bàn hoặc thu hẹp chương trình khuyến mãi.\n\n");
        } else if (occupancy >= 0.4) {
            sb.append("Tỷ lệ lấp đầy ở mức trung bình — nên duy trì các hoạt động marketing hiện tại.\n\n");
        } else {
            sb.append("Tỷ lệ lấp đầy còn thấp — cần đẩy mạnh các chương trình ưu đãi để thu hút khách đặt tiệc.\n\n");
        }

        // Top foods
        if (!topFoods.isEmpty()) {
            sb.append("Về thực đơn, top 3 món ăn được đặt nhiều nhất tháng này là: ");
            for (int i = 0; i < topFoods.size(); i++) {
                ReportInsightResponse.TopFoodDto f = topFoods.get(i);
                sb.append(String.format("%s (%d phần)", f.getFoodName(), f.getTotalQuantity()));
                if (i < topFoods.size() - 1) sb.append(", ");
            }
            sb.append(". Đây là những món nên ưu tiên đảm bảo chất lượng và kiểm soát chi phí nguyên liệu.\n");
        } else {
            sb.append("Chưa có dữ liệu thực đơn cho tháng này.\n");
        }

        return sb.toString();
    }

    private List<String> buildBullets(
            String label, BigDecimal revenue, BigDecimal prevRevenue,
            Double growthRate, int bookings, int halls, double occupancy,
            List<ReportInsightResponse.TopFoodDto> topFoods) {

        List<String> bullets = new ArrayList<>();

        // Revenue bullet
        if (growthRate != null && Math.abs(growthRate) >= SIGNIFICANT_CHANGE) {
            String dir = growthRate > 0 ? "tăng mạnh" : "giảm mạnh";
            bullets.add(String.format("💰 Doanh thu %s: %s — %s %.1f%% so với tháng trước",
                    label, formatVnd(revenue), dir, Math.abs(growthRate * 100)));
        } else if (growthRate != null) {
            String dir = growthRate >= 0 ? "tăng" : "giảm";
            bullets.add(String.format("💰 Doanh thu %s: %s (%s %.1f%% vs tháng trước)",
                    label, formatVnd(revenue), dir, Math.abs(growthRate * 100)));
        } else {
            bullets.add(String.format("💰 Doanh thu %s: %s", label, formatVnd(revenue)));
        }

        // Occupancy bullet
        bullets.add(String.format("🏛️ Tỷ lệ lấp đầy sảnh: %.1f%% (%d tiệc / %d sảnh)",
                occupancy * 100, bookings, halls));

        // Top foods bullets
        if (!topFoods.isEmpty()) {
            StringBuilder fb = new StringBuilder("🍽️ Món bán chạy: ");
            for (int i = 0; i < topFoods.size(); i++) {
                ReportInsightResponse.TopFoodDto f = topFoods.get(i);
                fb.append(f.getFoodName()).append(" (").append(f.getTotalQuantity()).append(" phần)");
                if (i < topFoods.size() - 1) fb.append(" · ");
            }
            bullets.add(fb.toString());
        }

        // Recommendation bullet based on occupancy
        if (occupancy < 0.4) {
            bullets.add("📣 Đề xuất: Tăng cường khuyến mãi, combo tiệc để kích cầu tháng sau");
        } else if (occupancy >= 0.7) {
            bullets.add("📈 Đề xuất: Xem xét tăng giá bàn hoặc giảm chiết khấu cho mùa này");
        } else {
            bullets.add("✅ Đề xuất: Duy trì chiến lược hiện tại, theo dõi biến động giá nguyên liệu");
        }

        return bullets;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private BigDecimal orZero(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 VND";
        long val = amount.longValue();
        if (val >= 1_000_000_000) {
            return String.format("%.2f tỷ VND", val / 1_000_000_000.0);
        } else if (val >= 1_000_000) {
            return String.format("%.0f triệu VND", val / 1_000_000.0);
        }
        return String.format("%,d VND", val);
    }
}
