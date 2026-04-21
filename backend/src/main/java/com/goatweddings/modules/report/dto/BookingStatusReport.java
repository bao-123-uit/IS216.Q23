package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO for Booking Status report.
 * Shows booking distribution by status and shift for a given month.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingStatusReport {

    private int month;
    private int year;
    private String reportMonthDisplay;

    private int totalBookings;
    private int pendingCount;
    private int confirmedCount;
    private int completedCount;
    private int cancelledCount;
    private int morningCount;
    private int eveningCount;

    @Builder.Default
    private List<StatusRow> statusRows = new ArrayList<>();

    @Builder.Default
    private List<ShiftRow> shiftRows = new ArrayList<>();

    public static BookingStatusReport empty(int month, int year) {
        return BookingStatusReport.builder()
                .month(month)
                .year(year)
                .reportMonthDisplay(String.format("Tháng %d/%d", month, year))
                .statusRows(new ArrayList<>())
                .shiftRows(new ArrayList<>())
                .build();
    }

    /** Calculates percent for each status row. */
    public void calculatePercents() {
        if (totalBookings == 0) return;
        BigDecimal total = new BigDecimal(totalBookings);
        for (StatusRow row : statusRows) {
            BigDecimal pct = new BigDecimal(row.getCount())
                    .multiply(new BigDecimal("100"))
                    .divide(total, 1, RoundingMode.HALF_UP);
            row.setPercent(pct);
        }
        for (ShiftRow row : shiftRows) {
            BigDecimal pct = new BigDecimal(row.getCount())
                    .multiply(new BigDecimal("100"))
                    .divide(total, 1, RoundingMode.HALF_UP);
            row.setPercent(pct);
        }
    }

    // ── Nested DTOs ────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusRow {
        private String status;
        private String statusDisplay;
        private int count;
        @Builder.Default
        private BigDecimal percent = BigDecimal.ZERO;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShiftRow {
        private String shift;
        private String shiftDisplay;
        private int count;
        @Builder.Default
        private BigDecimal percent = BigDecimal.ZERO;
    }
}
