package com.goatweddings.modules.booking.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Minimal booking response for the staff work calendar.
 * Contains only fields needed to display booking dots on the calendar.
 */
@Data
@Builder
public class StaffAssignedBookingResponse {

    /** Booking UUID as string */
    private String id;

    /** Booking code, e.g. TC-20260506-001 */
    private String code;

    private String groomName;
    private String brideName;

    /** Combined display: "GroomName & BrideName" */
    private String coupleDisplayName;

    /** Wedding date in YYYY-MM-DD format */
    private String weddingDate;

    /** MORNING or EVENING */
    private String shift;
}
