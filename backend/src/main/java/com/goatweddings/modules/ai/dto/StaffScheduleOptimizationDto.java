package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Top-level response for the GoatAI staff schedule optimization feature.
 * Contains all shift slots (bookings) in the requested date range
 * with current staffing status and AI suggestions.
 */
@Data
@Builder
public class StaffScheduleOptimizationDto {

    private LocalDate startDate;
    private LocalDate endDate;

    /** Flat list of booking slots sorted by date ASC, shift ASC. */
    private List<ShiftSlotDto> slots;

    private int totalBookings;
    private int understaffedSlots;
    private int optimalSlots;
    private int overstaffedSlots;

    /** Vietnamese warning messages surfaced to the manager. */
    private List<String> warnings;
}
