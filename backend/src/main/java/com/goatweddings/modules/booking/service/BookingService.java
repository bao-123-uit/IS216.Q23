package com.goatweddings.modules.booking.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.booking.dto.BookingRequest;
import com.goatweddings.modules.booking.dto.BookingResponse;
import com.goatweddings.modules.booking.dto.BookingSearchRequest;
import com.goatweddings.modules.booking.dto.StaffAssignedBookingResponse;
import com.goatweddings.modules.booking.entity.Booking.Shift;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Service interface for Booking management
 */
public interface BookingService {

    /**
     * Create a new booking
     *
     * @param request booking creation request
     * @return created booking response
     */
    BookingResponse create(BookingRequest request);

    /**
     * Update an existing booking
     *
     * @param id      booking ID
     * @param request booking update request
     * @return updated booking response
     */
    BookingResponse update(Long id, BookingRequest request);

    /**
     * Find booking by ID
     *
     * @param id booking ID
     * @return booking response
     */
    BookingResponse findById(Long id);

    /**
     * BM3: Search bookings with filters
     *
     * @param searchRequest search criteria (groomName, brideName, weddingDate, hallId, status)
     * @param page          page number (0-based)
     * @param size          page size
     * @return paginated booking results
     */
    PagedResponse<BookingResponse> search(BookingSearchRequest searchRequest, int page, int size);

    /**
     * Confirm a booking (PENDING -> CONFIRMED)
     *
     * @param id booking ID to confirm
     * @return confirmed booking response
     */
    BookingResponse confirm(Long id);

    /**
     * Cancel a booking
     *
     * @param id booking ID to cancel
     * @return cancelled booking response
     */
    BookingResponse cancel(Long id);

    /**
     * Check hall availability for a specific date and shift
     *
     * @param hallId      hall ID
     * @param weddingDate date to check
     * @param shift       shift (MORNING/EVENING)
     * @return true if available, false otherwise
     */
    boolean checkAvailability(Long hallId, LocalDate weddingDate, String shift);

    /**
     * Get all bookings assigned to a staff member (for work calendar display).
     *
     * @param staffId the staff user UUID
     * @return list of minimal booking info
     */
    List<StaffAssignedBookingResponse> getByStaffId(UUID staffId);

    /**
     * Get all bookings that include a specific food item (for food calendar display).
     *
     * @param foodId the food item UUID
     * @return list of minimal booking info
     */
    List<StaffAssignedBookingResponse> getByFoodId(UUID foodId);

    /**
     * Get all bookings that include a specific service (for service calendar display).
     *
     * @param serviceId the wedding service UUID
     * @return list of minimal booking info
     */
    List<StaffAssignedBookingResponse> getByServiceId(UUID serviceId);

    /**
     * Get staff IDs already assigned as hall staff in other bookings on the same date+shift.
     * Used to show which staff are unavailable when adding hall staff to a booking.
     *
     * @param weddingDate      the wedding date to check
     * @param shift            the shift (MORNING/EVENING)
     * @param excludeBookingId booking ID to exclude from check (pass current booking ID when editing)
     * @return list of staff UUIDs busy in other bookings on that date+shift
     */
    List<UUID> getBusyHallStaffIds(LocalDate weddingDate, Shift shift, UUID excludeBookingId);

    /**
     * Get all bookings within a specific calendar month with full staff assignment details.
     * Used for the work schedule calendar (Lịch làm việc).
     *
     * @param year  the calendar year
     * @param month the calendar month (1-based: 1 = January … 12 = December)
     * @return list of full booking responses sorted by weddingDate then shift
     */
    List<BookingResponse> getBookingsByMonth(int year, int month);
}
