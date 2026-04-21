package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class SuggestedStaffDto {
    private UUID id;
    private String name;
    private String staffType;
    private Double rating;
}
