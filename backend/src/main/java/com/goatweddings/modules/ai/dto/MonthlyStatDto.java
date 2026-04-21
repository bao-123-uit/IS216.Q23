package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class MonthlyStatDto {
    private String month;           // "2026-03"
    private int bookingCount;
    private BigDecimal revenue;
    private double occupancyRate;   // 0–100
}
