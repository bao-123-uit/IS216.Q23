package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class HallPerformanceDto {
    private UUID id;
    private String name;
    private String hallTypeName;
    private int maxTables;
    private Double rating;
    private List<MonthlyStatDto> monthlyStats;
    private double avgOccupancyRate;   // average over analyzed months
    private BigDecimal totalRevenue;
    private String trend;              // UP / DOWN / STABLE
    private String performanceLevel;   // GOOD / AVERAGE / POOR
    private List<String> insights;     // AI-generated observation sentences
    private List<String> suggestions;  // Actionable suggestions
}
