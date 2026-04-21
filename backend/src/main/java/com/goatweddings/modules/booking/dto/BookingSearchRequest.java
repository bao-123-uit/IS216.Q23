package com.goatweddings.modules.booking.dto;

import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

/**
 * DTO for BM3: Booking Search Request
 * Used to search/filter bookings by various criteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingSearchRequest {

    /**
     * Filter by groom's name (partial match)
     */
    private String groomName;

    /**
     * Filter by bride's name (partial match)
     */
    private String brideName;

    /**
     * Filter by wedding date (exact match)
     */
    private LocalDate weddingDate;

    /**
     * Filter by hall ID
     */
    private UUID hallId;

    /**
     * Filter by booking status (PENDING, CONFIRMED, COMPLETED, CANCELLED)
     */
    private BookingStatus status;
}
