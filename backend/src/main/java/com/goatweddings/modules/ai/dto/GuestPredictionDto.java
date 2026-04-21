package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Guest attendance prediction for a single upcoming booking.
 * Rule-based: analyses historical reserve_tables usage rates from COMPLETED bookings.
 */
@Data
@Builder
public class GuestPredictionDto {

    private UUID bookingId;
    private String bookingCode;
    private String coupleDisplayName;
    private LocalDate weddingDate;
    private String shift;
    private String shiftDisplayName;
    private String hallName;

    /** booking.tableCount — registered (paid) tables. */
    private int registeredTables;
    /** booking.reserveTables — tables set aside as buffer. */
    private int reserveTables;

    /** Historical average ratio of reserve tables actually used (0.0 – 1.0). */
    private double predictedReserveUsageRate;

    /** registeredTables + round(reserveTables * predictedReserveUsageRate). */
    private int predictedActualTables;

    /** predictedActualTables * 10 (standard Vietnamese wedding: 10 guests/table). */
    private int predictedGuests;
    private int minGuests;
    private int maxGuests;

    /** predictedGuests + 5% buffer (rounded up). */
    private int recommendedFoodPortions;

    /** ceil(predictedActualTables / 3.0). */
    private int recommendedServingStaff;
    /** ceil(predictedActualTables / 5.0), min 1. */
    private int recommendedKitchenStaff;

    /** HIGH (sample ≥ 20) | MEDIUM (sample ≥ 5) | LOW. */
    private String confidenceLevel;

    /** Vietnamese natural-language explanation. */
    private String explanation;

    /** Historical data points for the bar chart (latest 6 months). */
    private List<HistoricalAbsenteePointDto> historicalData;
}
