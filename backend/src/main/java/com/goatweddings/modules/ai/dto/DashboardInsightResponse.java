package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DashboardInsightResponse {
    private List<HeatmapDayDto> heatmap;
    private List<InsightAlertDto> alerts;
    private int totalAlerts;
    private int highPriorityAlerts;
}
