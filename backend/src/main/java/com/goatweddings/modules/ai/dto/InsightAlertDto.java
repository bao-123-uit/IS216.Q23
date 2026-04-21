package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class InsightAlertDto {
    private String id;
    private String type;           // CAPACITY / STAFFING
    private String severity;       // HIGH / MEDIUM
    private String date;           // ISO date
    private String shift;          // MORNING / EVENING / null
    private String title;
    private String message;
    private Integer requiredStaff;
    private Integer availableStaff;
    private List<SuggestedStaffDto> suggestedStaff;
}
