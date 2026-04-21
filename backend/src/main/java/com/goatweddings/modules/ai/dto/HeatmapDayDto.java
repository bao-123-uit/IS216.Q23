package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class HeatmapDayDto {
    private String date;           // ISO "2026-03-30"
    private String dayOfWeek;      // MONDAY…SUNDAY
    private int morningTables;
    private int eveningTables;
    private int totalTables;
    private int totalCapacity;
    private double loadPercent;
    private String level;          // GREEN / YELLOW / RED
    private int bookingCount;
    private boolean weekend;
    private boolean holiday;
    private String holidayName;
}
