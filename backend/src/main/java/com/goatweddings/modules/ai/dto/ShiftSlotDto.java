package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single booking's staffing situation on a given date + shift.
 * Used in the GoatAI staff schedule optimization feature.
 */
@Data
@Builder
public class ShiftSlotDto {

    private LocalDate date;
    private String shift;            // MORNING | EVENING
    private String shiftDisplayName; // "Ca Sáng" | "Ca Tối"

    private UUID bookingId;
    private String bookingCode;
    private String coupleDisplayName; // "Groom & Bride"
    private String hallName;
    private int tableCount;
    private int reserveTables;
    private BigDecimal contractValue; // tableCount * tablePrice (used for soft constraints)

    // ── Hall (serving) staff ──────────────────────────────────────────────
    /** Staff IDs currently saved in booking.hallAssignedStaffIds. */
    private List<StaffAssignmentDto> currentHallStaff;
    /** AI-suggested staff to add/replace for this slot. */
    private List<StaffAssignmentDto> aiSuggestedHallStaff;
    /** Required hall staff count: max(2, ceil(tableCount / 3)). */
    private int requiredHallStaff;

    // ── Kitchen staff (from bkg_booking_foods) ────────────────────────────
    private List<StaffAssignmentDto> currentKitchenStaff;
    private List<StaffAssignmentDto> aiSuggestedKitchenStaff;
    private int requiredKitchenStaff;

    /** UNDERSTAFFED | OPTIMAL | OVERSTAFFED */
    private String slotStatus;

    /** All staff UUIDs available for this slot (for manual dropdown). */
    private List<UUID> availableHallStaffIds;
    private List<UUID> availableKitchenStaffIds;
}
