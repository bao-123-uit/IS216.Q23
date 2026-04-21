package com.goatweddings.modules.ai.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Request body for saving the AI-optimized staff schedule to the database.
 * Maps each booking UUID to the finalized list of staff UUIDs.
 */
@Data
public class ApplyScheduleRequest {

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;

    /**
     * bookingId → list of hall staff UUIDs to save in bkg_bookings.hall_assigned_staff_ids.
     */
    @NotNull
    private Map<UUID, List<UUID>> hallStaffAssignments;

    /**
     * bookingFoodId → list of kitchen staff UUIDs to save in bkg_booking_foods.assigned_staff_ids.
     * Optional — may be empty if no food-level assignment is made.
     */
    private Map<UUID, List<UUID>> kitchenStaffAssignments;
}
