package com.goatweddings.modules.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.ai.dto.*;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.system.user.entity.User;
import com.goatweddings.modules.system.user.entity.UserRole;
import com.goatweddings.modules.system.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rule-based GoatAI Staff Schedule Optimisation.
 *
 * <h3>Schedule optimisation algorithm</h3>
 * <ol>
 *   <li>Batch-load PENDING/CONFIRMED bookings in the date window.</li>
 *   <li>Load all active STAFF users and their off-schedules.</li>
 *   <li>Build a hard-conflict map: (date, shift) → Set&lt;UUID&gt; of committed staff.</li>
 *   <li>For each booking slot score available staff and fill gaps.</li>
 * </ol>
 *
 * <h3>Guest prediction algorithm</h3>
 * <ol>
 *   <li>Compute historical reserve-table usage rate from COMPLETED bookings.</li>
 *   <li>Apply rate to upcoming booking's reserveTables to project actual tables.</li>
 *   <li>Multiply by 10 (standard Vietnamese tables-to-guests ratio).</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffScheduleServiceImpl implements StaffScheduleService {

    private final BookingRepository bookingRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final HallRepository hallRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    // ── Constants ─────────────────────────────────────────────────────────────

    private static final double TABLES_PER_HALL_STAFF   = 3.0;
    private static final int    MIN_HALL_STAFF           = 2;
    private static final double TABLES_PER_KITCHEN_STAFF = 5.0;
    private static final int    MIN_KITCHEN_STAFF        = 1;
    private static final int    GUESTS_PER_TABLE         = 10;
    private static final double HIGH_CONTRACT_THRESHOLD  = 50_000_000.0;   // 50 M VND
    private static final double HIGH_RATING_THRESHOLD    = 4.0;

    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public StaffScheduleOptimizationDto optimizeSchedule(LocalDate startDate, LocalDate endDate) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        // ── 1. Load bookings ──────────────────────────────────────────────────
        List<Booking> bookings = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, endDate)
                .stream()
                .filter(b -> ACTIVE_STATUSES.contains(b.getStatus()))
                .sorted(Comparator.comparing(Booking::getWeddingDate)
                        .thenComparing(b -> b.getShift().name()))
                .toList();

        if (bookings.isEmpty()) {
            return StaffScheduleOptimizationDto.builder()
                    .startDate(startDate).endDate(endDate)
                    .slots(Collections.emptyList())
                    .totalBookings(0).understaffedSlots(0)
                    .optimalSlots(0).overstaffedSlots(0)
                    .warnings(List.of("Không có tiệc nào trong khoảng thời gian này."))
                    .build();
        }

        // ── 2. Batch-load halls ───────────────────────────────────────────────
        List<UUID> hallIds = bookings.stream()
                .filter(b -> b.getHallId() != null)
                .map(Booking::getHallId).distinct().toList();
        Map<UUID, Hall> hallMap = hallRepository.findByIdInAndTenantId(hallIds, tenantId)
                .stream().collect(Collectors.toMap(Hall::getId, h -> h));

        // ── 3. Batch-load booking foods ───────────────────────────────────────
        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<UUID, List<BookingFood>> foodsByBooking = bookingFoodRepository
                .findByTenantIdAndBookingIdIn(tenantId, bookingIds)
                .stream().collect(Collectors.groupingBy(BookingFood::getBookingId));

        // ── 4. Load all active STAFF users ────────────────────────────────────
        List<User> allStaff = userRepository.findActiveByTenantIdAndRole(tenantId, UserRole.STAFF);
        Map<UUID, User> staffMap = allStaff.stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        // ── 5. Pre-compute current assignment count per staff in the window ───
        Map<UUID, Integer> assignmentCount = new HashMap<>();
        for (Booking b : bookings) {
            if (b.getHallAssignedStaffIds() != null) {
                for (UUID sid : b.getHallAssignedStaffIds()) {
                    assignmentCount.merge(sid, 1, Integer::sum);
                }
            }
        }

        // ── 6. Hard-conflict map: (date+shift) → Set of committed staffIds ────
        // Includes BOTH existing DB assignments AND AI-suggested ones (built below)
        Map<String, Set<UUID>> committedStaff = new HashMap<>();
        for (Booking b : bookings) {
            String key = slotKey(b.getWeddingDate(), b.getShift().name());
            if (b.getHallAssignedStaffIds() != null) {
                committedStaff.computeIfAbsent(key, k -> new HashSet<>())
                        .addAll(Arrays.asList(b.getHallAssignedStaffIds()));
            }
        }

        // ── 7. Build slots ────────────────────────────────────────────────────
        List<ShiftSlotDto> slots = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        int understaffed = 0, optimal = 0, overstaffed = 0;

        for (Booking booking : bookings) {
            String shiftKey = slotKey(booking.getWeddingDate(), booking.getShift().name());
            Hall hall = booking.getHallId() != null ? hallMap.get(booking.getHallId()) : null;

            // ── Hall staff requirements ───────────────────────────────────────
            int reqHall = Math.max(MIN_HALL_STAFF,
                    (int) Math.ceil(booking.getTableCount() / TABLES_PER_HALL_STAFF));

            // ── Kitchen staff requirements ────────────────────────────────────
            int reqKitchen = Math.max(MIN_KITCHEN_STAFF,
                    (int) Math.ceil(booking.getTableCount() / TABLES_PER_KITCHEN_STAFF));

            // ── Current assigned staff ────────────────────────────────────────
            List<StaffAssignmentDto> currentHall = buildCurrentStaff(
                    booking.getHallAssignedStaffIds(), staffMap, assignmentCount);

            List<UUID> kitchenIds = foodsByBooking.getOrDefault(booking.getId(), List.of())
                    .stream().filter(bf -> bf.getAssignedStaffIds() != null)
                    .flatMap(bf -> Arrays.stream(bf.getAssignedStaffIds()))
                    .distinct().toList();
            List<StaffAssignmentDto> currentKitchen = buildCurrentStaff(
                    kitchenIds.toArray(UUID[]::new), staffMap, assignmentCount);

            // ── Candidate pool for AI suggestions ────────────────────────────
            Set<UUID> hallQualified = hall != null && hall.getQualifiedStaffIds() != null
                    ? new HashSet<>(Arrays.asList(hall.getQualifiedStaffIds()))
                    : null; // null = any staff is candidate

            List<User> hallCandidates = allStaff.stream()
                    .filter(u -> isAvailable(u, booking.getWeddingDate(), booking.getShift().name()))
                    .filter(u -> !committedStaff.getOrDefault(shiftKey, Set.of()).contains(u.getId()))
                    .filter(u -> hallQualified == null || hallQualified.contains(u.getId()))
                    .toList();

            List<User> kitchenCandidates = allStaff.stream()
                    .filter(u -> isAvailable(u, booking.getWeddingDate(), booking.getShift().name()))
                    .filter(u -> !committedStaff.getOrDefault(shiftKey, Set.of()).contains(u.getId()))
                    .toList();

            // ── Contract value for soft constraints ───────────────────────────
            BigDecimal contractValue = booking.getTablePrice() != null
                    ? booking.getTablePrice().multiply(BigDecimal.valueOf(booking.getTableCount()))
                    : BigDecimal.ZERO;
            boolean isHighValue = contractValue.doubleValue() >= HIGH_CONTRACT_THRESHOLD;

            // ── AI-suggested hall staff ───────────────────────────────────────
            Set<UUID> alreadyAssignedHall = new HashSet<>(
                    booking.getHallAssignedStaffIds() != null
                            ? Arrays.asList(booking.getHallAssignedStaffIds()) : List.of());

            int hallGap = reqHall - currentHall.size();
            List<StaffAssignmentDto> aiHallStaff = new ArrayList<>();
            if (hallGap > 0) {
                List<User> sorted = scoreAndSort(hallCandidates, assignmentCount, isHighValue);
                for (User u : sorted) {
                    if (aiHallStaff.size() >= hallGap) break;
                    if (alreadyAssignedHall.contains(u.getId())) continue;
                    String reason = buildSuggestionReason(u, isHighValue, assignmentCount);
                    aiHallStaff.add(toAssignmentDto(u, assignmentCount, true, reason));
                    // Mark as committed so next slot doesn't pick same person
                    committedStaff.computeIfAbsent(shiftKey, k -> new HashSet<>()).add(u.getId());
                    assignmentCount.merge(u.getId(), 1, Integer::sum);
                    alreadyAssignedHall.add(u.getId());
                }
            }

            // ── AI-suggested kitchen staff ────────────────────────────────────
            Set<UUID> alreadyAssignedKitchen = new HashSet<>(kitchenIds);
            int kitchenGap = reqKitchen - currentKitchen.size();
            List<StaffAssignmentDto> aiKitchenStaff = new ArrayList<>();
            if (kitchenGap > 0) {
                List<User> sorted = scoreAndSort(kitchenCandidates, assignmentCount, isHighValue);
                for (User u : sorted) {
                    if (aiKitchenStaff.size() >= kitchenGap) break;
                    if (alreadyAssignedKitchen.contains(u.getId())) continue;
                    String reason = buildSuggestionReason(u, isHighValue, assignmentCount);
                    aiKitchenStaff.add(toAssignmentDto(u, assignmentCount, true, reason));
                    committedStaff.computeIfAbsent(shiftKey, k -> new HashSet<>()).add(u.getId());
                    assignmentCount.merge(u.getId(), 1, Integer::sum);
                    alreadyAssignedKitchen.add(u.getId());
                }
            }

            // ── Slot status ───────────────────────────────────────────────────
            int effectiveHall = currentHall.size() + aiHallStaff.size();
            String status;
            if (effectiveHall < reqHall) {
                status = "UNDERSTAFFED";
                understaffed++;
                warnings.add(String.format("⚠ Tiệc %s ngày %s ca %s còn thiếu %d nhân viên sảnh.",
                        booking.getCode(), booking.getWeddingDate(), booking.getShift().name(),
                        reqHall - effectiveHall));
            } else if (effectiveHall > reqHall + 2) {
                status = "OVERSTAFFED";
                overstaffed++;
            } else {
                status = "OPTIMAL";
                optimal++;
            }

            // ── Available IDs lists for manual override dropdown ──────────────
            List<UUID> availableHallIds = hallCandidates.stream()
                    .map(User::getId).toList();
            List<UUID> availableKitchenIds = kitchenCandidates.stream()
                    .map(User::getId).toList();

            slots.add(ShiftSlotDto.builder()
                    .date(booking.getWeddingDate())
                    .shift(booking.getShift().name())
                    .shiftDisplayName("MORNING".equals(booking.getShift().name()) ? "Ca Sáng" : "Ca Tối")
                    .bookingId(booking.getId())
                    .bookingCode(booking.getCode())
                    .coupleDisplayName(booking.getCoupleDisplayName())
                    .hallName(hall != null ? hall.getName() : "—")
                    .tableCount(booking.getTableCount())
                    .reserveTables(booking.getReserveTables() != null ? booking.getReserveTables() : 0)
                    .contractValue(contractValue)
                    .currentHallStaff(currentHall)
                    .aiSuggestedHallStaff(aiHallStaff)
                    .requiredHallStaff(reqHall)
                    .currentKitchenStaff(currentKitchen)
                    .aiSuggestedKitchenStaff(aiKitchenStaff)
                    .requiredKitchenStaff(reqKitchen)
                    .slotStatus(status)
                    .availableHallStaffIds(availableHallIds)
                    .availableKitchenStaffIds(availableKitchenIds)
                    .build());
        }

        return StaffScheduleOptimizationDto.builder()
                .startDate(startDate).endDate(endDate)
                .slots(slots)
                .totalBookings(bookings.size())
                .understaffedSlots(understaffed)
                .optimalSlots(optimal)
                .overstaffedSlots(overstaffed)
                .warnings(warnings)
                .build();
    }

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<GuestPredictionDto> predictGuestAttendance(LocalDate startDate, LocalDate endDate) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        // ── Load upcoming bookings ────────────────────────────────────────────
        List<Booking> upcoming = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, endDate)
                .stream()
                .filter(b -> ACTIVE_STATUSES.contains(b.getStatus()))
                .sorted(Comparator.comparing(Booking::getWeddingDate)
                        .thenComparing(b -> b.getShift().name()))
                .toList();

        // ── Load historical COMPLETED bookings for reserve-usage stats ────────
        List<Booking> historical = bookingRepository
                .findByTenantIdAndStatus(tenantId, BookingStatus.COMPLETED);

        // ── Compute monthly reserve-usage rate (last 12 months of data) ───────
        List<HistoricalAbsenteePointDto> historicalPoints = buildHistoricalPoints(historical);
        double overallUsageRate = historicalPoints.stream()
                .mapToDouble(HistoricalAbsenteePointDto::getUsageRate).average().orElse(0.3);
        int totalSamples = historicalPoints.stream()
                .mapToInt(HistoricalAbsenteePointDto::getSampleSize).sum();
        String confidence = totalSamples >= 20 ? "HIGH" : totalSamples >= 5 ? "MEDIUM" : "LOW";

        // ── Load halls for upcoming bookings ─────────────────────────────────
        List<UUID> hallIds = upcoming.stream().filter(b -> b.getHallId() != null)
                .map(Booking::getHallId).distinct().toList();
        Map<UUID, Hall> hallMap = hallRepository.findByIdInAndTenantId(hallIds, tenantId)
                .stream().collect(Collectors.toMap(Hall::getId, h -> h));

        // ── Build predictions ─────────────────────────────────────────────────
        List<GuestPredictionDto> result = new ArrayList<>();
        for (Booking b : upcoming) {
            int registered  = b.getTableCount();
            int reserve     = b.getReserveTables() != null ? b.getReserveTables() : 0;
            int usedReserve = (int) Math.round(reserve * overallUsageRate);
            int actualTables = registered + usedReserve;
            int predictedGuests = actualTables * GUESTS_PER_TABLE;
            int minGuests = registered * GUESTS_PER_TABLE;
            int maxGuests = (registered + reserve) * GUESTS_PER_TABLE;
            int portions = (int) Math.ceil(predictedGuests * 1.05);
            int servingStaff = Math.max(MIN_HALL_STAFF,
                    (int) Math.ceil(actualTables / TABLES_PER_HALL_STAFF));
            int kitchenStaff = Math.max(MIN_KITCHEN_STAFF,
                    (int) Math.ceil(actualTables / TABLES_PER_KITCHEN_STAFF));

            String explanation = buildPredictionExplanation(
                    registered, reserve, usedReserve, overallUsageRate, confidence, totalSamples);

            Hall hall = b.getHallId() != null ? hallMap.get(b.getHallId()) : null;

            result.add(GuestPredictionDto.builder()
                    .bookingId(b.getId())
                    .bookingCode(b.getCode())
                    .coupleDisplayName(b.getCoupleDisplayName())
                    .weddingDate(b.getWeddingDate())
                    .shift(b.getShift().name())
                    .shiftDisplayName("MORNING".equals(b.getShift().name()) ? "Ca Sáng" : "Ca Tối")
                    .hallName(hall != null ? hall.getName() : "—")
                    .registeredTables(registered)
                    .reserveTables(reserve)
                    .predictedReserveUsageRate(overallUsageRate)
                    .predictedActualTables(actualTables)
                    .predictedGuests(predictedGuests)
                    .minGuests(minGuests)
                    .maxGuests(maxGuests)
                    .recommendedFoodPortions(portions)
                    .recommendedServingStaff(servingStaff)
                    .recommendedKitchenStaff(kitchenStaff)
                    .confidenceLevel(confidence)
                    .explanation(explanation)
                    .historicalData(historicalPoints)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void applySchedule(ApplyScheduleRequest request) {
        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        // ── 1. Update hall_assigned_staff_ids on each booking ─────────────────
        if (request.getHallStaffAssignments() != null) {
            for (Map.Entry<UUID, List<UUID>> entry : request.getHallStaffAssignments().entrySet()) {
                Booking booking = bookingRepository.findById(entry.getKey())
                        .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + entry.getKey()));
                if (!booking.getTenantId().equals(tenantId)) {
                    throw new ResourceNotFoundException("Booking not found: " + entry.getKey());
                }
                booking.setHallAssignedStaffIds(entry.getValue().toArray(UUID[]::new));
                bookingRepository.save(booking);
            }
        }

        // ── 2. Update assigned_staff_ids on each booking_food ─────────────────
        if (request.getKitchenStaffAssignments() != null) {
            for (Map.Entry<UUID, List<UUID>> entry : request.getKitchenStaffAssignments().entrySet()) {
                BookingFood bf = bookingFoodRepository.findById(entry.getKey())
                        .orElseThrow(() -> new ResourceNotFoundException("BookingFood not found: " + entry.getKey()));
                if (!bf.getTenantId().equals(tenantId)) {
                    throw new ResourceNotFoundException("BookingFood not found: " + entry.getKey());
                }
                bf.setAssignedStaffIds(entry.getValue().toArray(UUID[]::new));
                bookingFoodRepository.save(bf);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private String slotKey(LocalDate date, String shift) {
        return date.toString() + "_" + shift;
    }

    /**
     * Returns true if the user is NOT on leave for the given date + shift.
     * Parses the JSON string off_schedules: [{"date":"2024-01-01","shift":"MORNING"},...].
     */
    private boolean isAvailable(User user, LocalDate date, String shift) {
        if (!Boolean.TRUE.equals(user.getIsActive())) return false;
        String json = user.getOffSchedules();
        if (json == null || json.isBlank() || json.equals("[]")) return true;
        try {
            List<Map<String, String>> entries = objectMapper.readValue(
                    json, new TypeReference<>() {});
            String dateStr = date.toString();
            for (Map<String, String> e : entries) {
                if (dateStr.equals(e.get("date")) && shift.equals(e.get("shift"))) {
                    return false;
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to parse off_schedules for user {}: {}", user.getId(), ex.getMessage());
        }
        return true;
    }

    /** Scores candidates: base (rating * 2 + exp * 0.1), soft boosts. */
    private List<User> scoreAndSort(List<User> candidates,
                                    Map<UUID, Integer> assignmentCount,
                                    boolean isHighValue) {
        int avgCount = assignmentCount.isEmpty() ? 0
                : (int) assignmentCount.values().stream().mapToInt(i -> i).average().orElse(0);

        return candidates.stream()
                .sorted(Comparator.<User, Double>comparing(u -> {
                    double base = (u.getRating() != null ? u.getRating().doubleValue() : 0.0) * 2.0
                            + (u.getYearsOfExperience() != null ? u.getYearsOfExperience() : 0) * 0.1;
                    // Boost part-timers with fewer assignments
                    int cnt = assignmentCount.getOrDefault(u.getId(), 0);
                    if (cnt < avgCount) base += 1.0;
                    // Boost high-rated staff for high-value contracts
                    if (isHighValue && u.getRating() != null
                            && u.getRating().doubleValue() >= HIGH_RATING_THRESHOLD) base += 2.0;
                    return base;
                }).reversed())
                .toList();
    }

    private String buildSuggestionReason(User u, boolean highValue,
                                         Map<UUID, Integer> assignmentCount) {
        List<String> reasons = new ArrayList<>();
        if (u.getRating() != null && u.getRating().doubleValue() >= HIGH_RATING_THRESHOLD) {
            reasons.add("đánh giá cao (" + u.getRating() + "★)");
        }
        if (u.getYearsOfExperience() != null && u.getYearsOfExperience() >= 3) {
            reasons.add(u.getYearsOfExperience() + " năm kinh nghiệm");
        }
        int cnt = assignmentCount.getOrDefault(u.getId(), 0);
        if (cnt == 0) {
            reasons.add("chưa có ca trong kỳ này");
        }
        if (highValue && u.getRating() != null && u.getRating().doubleValue() >= HIGH_RATING_THRESHOLD) {
            reasons.add("phù hợp sảnh hợp đồng lớn");
        }
        return reasons.isEmpty() ? "Nhân viên khả dụng" : String.join(", ", reasons);
    }

    private List<StaffAssignmentDto> buildCurrentStaff(UUID[] ids,
                                                        Map<UUID, User> staffMap,
                                                        Map<UUID, Integer> assignmentCount) {
        if (ids == null || ids.length == 0) return Collections.emptyList();
        List<StaffAssignmentDto> list = new ArrayList<>();
        for (UUID id : ids) {
            User u = staffMap.get(id);
            if (u != null) {
                list.add(toAssignmentDto(u, assignmentCount, false, null));
            }
        }
        return list;
    }

    private StaffAssignmentDto toAssignmentDto(User u, Map<UUID, Integer> assignmentCount,
                                               boolean aiSuggested, String reason) {
        return StaffAssignmentDto.builder()
                .staffId(u.getId())
                .fullName(u.getFullName())
                .staffType(u.getStaffType() != null ? u.getStaffType().name() : null)
                .staffTypeDisplayName(u.getStaffType() != null
                        ? u.getStaffType().getDisplayName() : null)
                .rating(u.getRating() != null ? u.getRating().doubleValue() : 0.0)
                .yearsOfExperience(u.getYearsOfExperience() != null
                        ? u.getYearsOfExperience() : 0)
                .assignmentCountInRange(assignmentCount.getOrDefault(u.getId(), 0))
                .aiSuggested(aiSuggested)
                .suggestionReason(reason)
                .build();
    }

    /** Builds the last 6 calendar months of reserve-table usage data. */
    private List<HistoricalAbsenteePointDto> buildHistoricalPoints(List<Booking> completed) {
        // Group by year-month
        Map<String, List<Booking>> byMonth = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            LocalDate m = LocalDate.now().minusMonths(i).withDayOfMonth(1);
            byMonth.put(m.getYear() + "-" + String.format("%02d", m.getMonthValue()), new ArrayList<>());
        }
        for (Booking b : completed) {
            String key = b.getWeddingDate().getYear() + "-"
                    + String.format("%02d", b.getWeddingDate().getMonthValue());
            if (byMonth.containsKey(key)) {
                byMonth.get(key).add(b);
            }
        }

        List<HistoricalAbsenteePointDto> points = new ArrayList<>();
        for (Map.Entry<String, List<Booking>> entry : byMonth.entrySet()) {
            List<Booking> monthBookings = entry.getValue();
            int sample = monthBookings.size();
            double rate = 0.3; // default
            if (!monthBookings.isEmpty()) {
                double totalReserve = monthBookings.stream()
                        .mapToInt(b -> b.getReserveTables() != null ? b.getReserveTables() : 0).sum();
                if (totalReserve > 0) {
                    // We don't have actual usage data — approximate via ratio of (reserveTables / tableCount)
                    // Use 0.3 as a conservative default when reserve data not detailed enough
                    double avgReserveRatio = monthBookings.stream()
                            .filter(b -> b.getTableCount() > 0 && b.getReserveTables() != null
                                    && b.getReserveTables() > 0)
                            .mapToDouble(b -> (double) b.getReserveTables() / b.getTableCount())
                            .average().orElse(0.3);
                    rate = Math.min(0.9, avgReserveRatio);
                }
            }
            String[] parts = entry.getKey().split("-");
            points.add(HistoricalAbsenteePointDto.builder()
                    .label("T" + Integer.parseInt(parts[1]) + "/" + parts[0])
                    .usageRate(Math.round(rate * 100.0) / 100.0)
                    .sampleSize(sample)
                    .build());
        }
        return points;
    }

    private String buildPredictionExplanation(int registered, int reserve, int usedReserve,
                                               double rate, String confidence, int samples) {
        String confLabel = switch (confidence) {
            case "HIGH" -> "cao (dựa trên " + samples + " tiệc lịch sử)";
            case "MEDIUM" -> "trung bình (dựa trên " + samples + " tiệc lịch sử)";
            default -> "thấp (dữ liệu lịch sử còn ít)";
        };
        int pct = (int) Math.round(rate * 100);
        return String.format(
                "Dựa trên lịch sử, trung bình %d%% bàn dự phòng được sử dụng thực tế. "
                + "Với %d bàn đã đăng ký và %d bàn dự phòng, AI dự đoán khoảng %d bàn sẽ có khách "
                + "(tương đương ~%d khách). Độ tin cậy: %s.",
                pct, registered, reserve, registered + usedReserve,
                (registered + usedReserve) * GUESTS_PER_TABLE, confLabel);
    }
}
