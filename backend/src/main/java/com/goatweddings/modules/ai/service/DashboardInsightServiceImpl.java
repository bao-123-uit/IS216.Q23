package com.goatweddings.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dashboard insight service — rule-based peak-day detection and staffing alerts.
 *
 * <p>Analyses upcoming 30 days of bookings vs hall capacity and staff availability.
 * No AI API call is made — logic is deterministic but branded as "GoatAI Insights".</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardInsightServiceImpl implements DashboardInsightService {

    private final BookingRepository bookingRepository;
    private final HallRepository hallRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /** 1 service staff per N tables (default ratio) */
    private static final double TABLES_PER_STAFF = 3.0;

    /** Load threshold for YELLOW alert (%) */
    private static final double YELLOW_THRESHOLD = 50.0;

    /** Load threshold for RED alert (%) */
    private static final double RED_THRESHOLD = 80.0;

    // Fixed Vietnamese public holidays (MM-dd)
    private static final Map<String, String> FIXED_HOLIDAYS = Map.of(
            "01-01", "Tết Dương lịch",
            "04-30", "Ngày giải phóng miền Nam",
            "05-01", "Quốc tế Lao động",
            "09-02", "Quốc khánh"
    );

    // Lunar-calendar holidays per calendar year (Gregorian)
    private static final Map<String, String> YEAR_HOLIDAYS = Map.ofEntries(
            Map.entry("2026-01-28", "Mùng 1 Tết Bính Ngọ"),
            Map.entry("2026-01-29", "Mùng 2 Tết"),
            Map.entry("2026-01-30", "Mùng 3 Tết"),
            Map.entry("2026-01-31", "Mùng 4 Tết"),
            Map.entry("2026-02-01", "Mùng 5 Tết"),
            Map.entry("2026-04-09", "Giỗ Tổ Hùng Vương"),
            Map.entry("2025-01-29", "Mùng 1 Tết Ất Tỵ"),
            Map.entry("2025-01-30", "Mùng 2 Tết"),
            Map.entry("2025-01-31", "Mùng 3 Tết"),
            Map.entry("2025-02-01", "Mùng 4 Tết"),
            Map.entry("2025-02-02", "Mùng 5 Tết"),
            Map.entry("2025-04-07", "Giỗ Tổ Hùng Vương")
    );

    // ── Public API ────────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public DashboardInsightResponse getInsights() {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();
        LocalDate today = LocalDate.now();
        LocalDate end = today.plusDays(29);

        // 1. Upcoming bookings (CONFIRMED + PENDING)
        List<Booking> bookings = bookingRepository
                .findByTenantIdAndStatusIn(tenantId,
                        List.of(Booking.BookingStatus.CONFIRMED, Booking.BookingStatus.PENDING))
                .stream()
                .filter(b -> b.getWeddingDate() != null
                        && !b.getWeddingDate().isBefore(today)
                        && !b.getWeddingDate().isAfter(end))
                .collect(Collectors.toList());

        // 2. Total hall capacity (single aggregate query)
        Integer rawCapacity = hallRepository.getTotalTableCapacity(tenantId);
        int totalCapacity = rawCapacity != null ? rawCapacity : 0;

        // 3. Active staff users
        List<User> staffUsers = userRepository.findByTenantId(tenantId).stream()
                .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                .collect(Collectors.toList());

        // 4. Group bookings by date
        Map<LocalDate, List<Booking>> byDate = bookings.stream()
                .collect(Collectors.groupingBy(Booking::getWeddingDate));

        List<HeatmapDayDto> heatmap = new ArrayList<>();
        List<InsightAlertDto> alerts = new ArrayList<>();

        for (int i = 0; i < 30; i++) {
            LocalDate date = today.plusDays(i);
            List<Booking> dayBookings = byDate.getOrDefault(date, List.of());

            int morning = sumTables(dayBookings, Booking.Shift.MORNING);
            int evening = sumTables(dayBookings, Booking.Shift.EVENING);
            int total = morning + evening;
            double loadPct = totalCapacity > 0 ? (double) total / totalCapacity * 100.0 : 0;
            double loadRounded = Math.round(loadPct * 10.0) / 10.0;
            String level = loadPct >= RED_THRESHOLD ? "RED"
                    : loadPct >= YELLOW_THRESHOLD ? "YELLOW"
                    : "GREEN";

            String holidayName = resolveHoliday(date);
            heatmap.add(HeatmapDayDto.builder()
                    .date(date.toString())
                    .dayOfWeek(date.getDayOfWeek().name())
                    .morningTables(morning)
                    .eveningTables(evening)
                    .totalTables(total)
                    .totalCapacity(totalCapacity)
                    .loadPercent(loadRounded)
                    .level(level)
                    .bookingCount(dayBookings.size())
                    .weekend(isWeekend(date))
                    .holiday(holidayName != null)
                    .holidayName(holidayName)
                    .build());

            // Capacity alert
            if (total > 0 && loadPct >= YELLOW_THRESHOLD) {
                String sev = loadPct >= RED_THRESHOLD ? "HIGH" : "MEDIUM";
                alerts.add(InsightAlertDto.builder()
                        .id("cap-" + date)
                        .type("CAPACITY")
                        .severity(sev)
                        .date(date.toString())
                        .title((loadPct >= RED_THRESHOLD ? "🔴 Ngày cao điểm: " : "🟡 Ngày bận: ") + viDate(date))
                        .message(String.format("%d tiệc — tổng %d bàn (~%d%% công suất %d bàn).",
                                dayBookings.size(), total, Math.round(loadPct), totalCapacity))
                        .build());
            }

            // Staffing alerts per shift
            for (Booking.Shift shift : Booking.Shift.values()) {
                int shiftTables = shift == Booking.Shift.MORNING ? morning : evening;
                if (shiftTables == 0) continue;

                int required = (int) Math.ceil(shiftTables / TABLES_PER_STAFF);
                List<User> available = staffUsers.stream()
                        .filter(u -> !isOnLeave(u.getOffSchedules(), date, shift.name()))
                        .collect(Collectors.toList());

                if (available.size() < required) {
                    int shortage = required - available.size();
                    List<SuggestedStaffDto> suggestions = available.stream()
                            .sorted(Comparator.comparingDouble(
                                    (User u) -> u.getRating() != null ? u.getRating().doubleValue() : 0)
                                    .reversed())
                            .limit(5)
                            .map(u -> SuggestedStaffDto.builder()
                                    .id(u.getId())
                                    .name(u.getDisplayName())
                                    .staffType(u.getStaffType() != null ? u.getStaffType().name() : null)
                                    .rating(u.getRating() != null ? u.getRating().doubleValue() : null)
                                    .build())
                            .collect(Collectors.toList());

                    String shiftLabel = shift == Booking.Shift.MORNING ? "Ca sáng" : "Ca tối";
                    alerts.add(InsightAlertDto.builder()
                            .id("staff-" + date + "-" + shift)
                            .type("STAFFING")
                            .severity("HIGH")
                            .date(date.toString())
                            .shift(shift.name())
                            .title("⚠️ Thiếu nhân sự: " + viDate(date) + " (" + shiftLabel + ")")
                            .message(String.format("Cần %d NV phục vụ cho %d bàn, hiện chỉ có %d người khả dụng. Thiếu %d người.",
                                    required, shiftTables, available.size(), shortage))
                            .requiredStaff(required)
                            .availableStaff(available.size())
                            .suggestedStaff(suggestions)
                            .build());
                }
            }
        }

        // Sort: HIGH first, then by date
        alerts.sort(Comparator.comparing((InsightAlertDto a) -> "HIGH".equals(a.getSeverity()) ? 0 : 1)
                .thenComparing(InsightAlertDto::getDate));

        long highCount = alerts.stream().filter(a -> "HIGH".equals(a.getSeverity())).count();

        return DashboardInsightResponse.builder()
                .heatmap(heatmap)
                .alerts(alerts)
                .totalAlerts(alerts.size())
                .highPriorityAlerts((int) highCount)
                .build();
    }

    // ── Helpers ──────────────────────────────────────────────────────

    private int sumTables(List<Booking> bookings, Booking.Shift shift) {
        return bookings.stream()
                .filter(b -> shift.equals(b.getShift()))
                .mapToInt(b -> b.getTableCount() != null ? b.getTableCount() : 0)
                .sum();
    }

    private boolean isWeekend(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case SATURDAY, SUNDAY -> true;
            default -> false;
        };
    }

    private String resolveHoliday(LocalDate date) {
        String ymd = date.toString();
        if (YEAR_HOLIDAYS.containsKey(ymd)) return YEAR_HOLIDAYS.get(ymd);
        String md = String.format("%02d-%02d", date.getMonthValue(), date.getDayOfMonth());
        return FIXED_HOLIDAYS.get(md);
    }

    private boolean isOnLeave(String offSchedulesJson, LocalDate date, String shift) {
        if (offSchedulesJson == null || offSchedulesJson.isBlank()) return false;
        try {
            JsonNode node = objectMapper.readTree(offSchedulesJson);
            if (!node.isArray()) return false;
            for (JsonNode entry : node) {
                String d = entry.path("date").asText(null);
                if (!date.toString().equals(d)) continue;
                String s = entry.path("shift").asText(null);
                // null shift = whole day off
                if (s == null || s.isBlank() || s.equalsIgnoreCase(shift)) return true;
            }
        } catch (Exception ignored) {
            log.debug("Could not parse off_schedules JSON");
        }
        return false;
    }

    private String viDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
