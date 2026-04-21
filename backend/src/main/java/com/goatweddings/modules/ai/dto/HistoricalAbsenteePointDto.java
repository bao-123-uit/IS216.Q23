package com.goatweddings.modules.ai.dto;

import lombok.Builder;
import lombok.Data;

/**
 * One data point in the guest absentee rate history chart.
 */
@Data
@Builder
public class HistoricalAbsenteePointDto {

    /** Display label, e.g. "T3/2025". */
    private String label;

    /** Ratio of reserve tables actually used vs reserved (0.0 – 1.0). */
    private double usageRate;

    /** Number of completed bookings used to compute this sample. */
    private int sampleSize;
}
