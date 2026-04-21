package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.ApplyScheduleRequest;
import com.goatweddings.modules.ai.dto.GuestPredictionDto;
import com.goatweddings.modules.ai.dto.StaffScheduleOptimizationDto;

import java.time.LocalDate;
import java.util.List;

/**
 * GoatAI Staff Schedule Optimization service.
 *
 * <p>Two main capabilities:</p>
 * <ol>
 *   <li>{@link #optimizeSchedule} — for a given date range, analyse all bookings,
 *       compare against available staff (respecting off-schedules and hard-conflict rules),
 *       and produce an AI draft with suggested assignments.</li>
 *   <li>{@link #predictGuestAttendance} — for each upcoming booking in the date range,
 *       estimate the real guest count by analysing historical reserve-table usage.</li>
 * </ol>
 */
public interface StaffScheduleService {

    /**
     * Returns an AI-optimised staffing draft for all PENDING/CONFIRMED bookings
     * in the requested window.
     */
    StaffScheduleOptimizationDto optimizeSchedule(LocalDate startDate, LocalDate endDate);

    /**
     * Returns guest-attendance predictions for every PENDING/CONFIRMED booking
     * in the requested window.
     */
    List<GuestPredictionDto> predictGuestAttendance(LocalDate startDate, LocalDate endDate);

    /**
     * Persists the manager-approved schedule by writing:
     * <ul>
     *   <li>{@code bkg_bookings.hall_assigned_staff_ids}</li>
     *   <li>{@code bkg_booking_foods.assigned_staff_ids}</li>
     * </ul>
     */
    void applySchedule(ApplyScheduleRequest request);
}
