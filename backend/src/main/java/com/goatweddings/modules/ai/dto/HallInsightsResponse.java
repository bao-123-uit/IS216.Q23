package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class HallInsightsResponse {
    private List<HallPerformanceDto> halls;
    private int analyzedMonths;
    private String bestHallId;
    private String worstHallId;
    private String analysisDate;
    private BigDecimal totalRevenue;
    private double avgOccupancyRate;
}
