package com.goatweddings.modules.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Menu & Service usage report.
 * Shows which foods and services were ordered in weddings for a given month.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MenuServiceReport {

    private int month;
    private int year;
    private String reportMonthDisplay;

    @Builder.Default
    private List<FoodRow> foods = new ArrayList<>();

    @Builder.Default
    private List<ServiceRow> services = new ArrayList<>();

    private BigDecimal totalFoodRevenue;
    private BigDecimal totalServiceRevenue;
    private int totalFoodOrderCount;
    private int totalServiceOrderCount;

    public static MenuServiceReport empty(int month, int year) {
        return MenuServiceReport.builder()
                .month(month)
                .year(year)
                .reportMonthDisplay(String.format("Tháng %d/%d", month, year))
                .foods(new ArrayList<>())
                .services(new ArrayList<>())
                .totalFoodRevenue(BigDecimal.ZERO)
                .totalServiceRevenue(BigDecimal.ZERO)
                .totalFoodOrderCount(0)
                .totalServiceOrderCount(0)
                .build();
    }

    /** Calculates revenuePercent for each food row. */
    public void calculateFoodPercents() {
        if (totalFoodRevenue == null || totalFoodRevenue.compareTo(BigDecimal.ZERO) == 0) return;
        for (FoodRow row : foods) {
            if (row.getTotalRevenue() != null) {
                BigDecimal pct = row.getTotalRevenue()
                        .multiply(new BigDecimal("100"))
                        .divide(totalFoodRevenue, 2, RoundingMode.HALF_UP);
                row.setRevenuePercent(pct);
            }
        }
    }

    /** Calculates revenuePercent for each service row. */
    public void calculateServicePercents() {
        if (totalServiceRevenue == null || totalServiceRevenue.compareTo(BigDecimal.ZERO) == 0) return;
        for (ServiceRow row : services) {
            if (row.getTotalRevenue() != null) {
                BigDecimal pct = row.getTotalRevenue()
                        .multiply(new BigDecimal("100"))
                        .divide(totalServiceRevenue, 2, RoundingMode.HALF_UP);
                row.setRevenuePercent(pct);
            }
        }
    }

    // ── Nested DTOs ────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FoodRow {
        private int stt;
        private UUID foodId;
        private String foodName;
        private String category;
        private BigDecimal unitPrice;
        private int orderCount;
        private int totalQuantity;
        private BigDecimal totalRevenue;
        @Builder.Default
        private BigDecimal revenuePercent = BigDecimal.ZERO;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ServiceRow {
        private int stt;
        private UUID serviceId;
        private String serviceName;
        private String unit;
        private BigDecimal unitPrice;
        private int orderCount;
        private int totalQuantity;
        private BigDecimal totalRevenue;
        @Builder.Default
        private BigDecimal revenuePercent = BigDecimal.ZERO;
    }
}
