package com.goatweddings.modules.booking.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.booking.dto.BookingRequest;
import com.goatweddings.modules.booking.dto.BookingResponse;
import com.goatweddings.modules.booking.dto.BookingSearchRequest;
import com.goatweddings.modules.booking.dto.StaffAssignedBookingResponse;
import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import com.goatweddings.modules.booking.entity.Booking.Shift;
import com.goatweddings.modules.booking.service.BookingServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST Controller for Booking management.
 * Implements BM2 (Đặt tiệc cưới) and BM3 (Tra cứu tiệc cưới) functionality.
 *
 * <p>Endpoints:</p>
 * <ul>
 *   <li>POST   /api/v1/bookings - Create new booking (BM2)</li>
 *   <li>GET    /api/v1/bookings - Search bookings (BM3)</li>
 *   <li>GET    /api/v1/bookings/{id} - Get booking by ID</li>
 *   <li>PUT    /api/v1/bookings/{id} - Update booking</li>
 *   <li>DELETE /api/v1/bookings/{id} - Cancel booking</li>
 *   <li>GET    /api/v1/bookings/availability - Check hall availability</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
@Tag(name = "Booking", description = "Wedding booking management APIs (BM2, BM3)")
public class BookingController {

    private final BookingServiceImpl bookingService;

    // ==================== POST /bookings (BM2) ====================

    /**
     * Creates a new wedding booking (BM2 - Đặt tiệc cưới).
     *
     * <p>Business Rules:</p>
     * <ul>
     *   <li>Hall must be active</li>
     *   <li>Table price >= hall type minimum (QD1)</li>
     *   <li>Total tables <= hall max tables</li>
     *   <li>No duplicate: hall + date + shift (QD2)</li>
     * </ul>
     *
     * @param request the booking request
     * @return created booking response
     */
    @PostMapping
    @Operation(
            summary = "Create new booking (BM2)",
            description = "Creates a new wedding booking with foods and services. " +
                    "Validates hall availability, price rules (QD1), and prevents double booking (QD2)."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "Booking created successfully",
                    content = @Content(schema = @Schema(implementation = BookingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request or business rule violation"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @Valid @RequestBody BookingRequest request) {

        log.info("Creating booking for hall: {}, date: {}, shift: {}",
                request.getHallId(), request.getWeddingDate(), request.getShift());

        BookingResponse response = bookingService.create(request);

        log.info("Created booking: {}", response.getCode());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Đặt tiệc thành công", response));
    }

    // ==================== GET /bookings (BM3 Search) ====================

    /**
     * Searches bookings with filters (BM3 - Tra cứu tiệc cưới).
     *
     * <p>Search Criteria:</p>
     * <ul>
     *   <li>groomName - partial match, case-insensitive</li>
     *   <li>brideName - partial match, case-insensitive</li>
     *   <li>weddingDate - exact match</li>
     *   <li>hallId - exact match</li>
     *   <li>status - exact match</li>
     * </ul>
     *
     * @param groomName   filter by groom name (optional)
     * @param brideName   filter by bride name (optional)
     * @param weddingDate filter by wedding date (optional)
     * @param hallId      filter by hall ID (optional)
     * @param status      filter by status (optional)
     * @param page        page number (0-indexed, default 0)
     * @param size        page size (default 10)
     * @return paginated booking results
     */
    @GetMapping
    @Operation(
            summary = "Search bookings (BM3)",
            description = "Searches bookings with optional filters: groomName, brideName, weddingDate, hallId, status. " +
                    "Results are paginated and sorted by wedding date descending."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Search results returned successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<PagedResponse<BookingResponse>>> searchBookings(
            @Parameter(description = "Filter by groom name (partial match)")
            @RequestParam(required = false) String groomName,

            @Parameter(description = "Filter by bride name (partial match)")
            @RequestParam(required = false) String brideName,

            @Parameter(description = "Filter by wedding date (YYYY-MM-DD)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weddingDate,

            @Parameter(description = "Filter by hall ID")
            @RequestParam(required = false) UUID hallId,

            @Parameter(description = "Filter by booking status")
            @RequestParam(required = false) BookingStatus status,

            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size) {

        log.debug("Searching bookings: groomName={}, brideName={}, date={}, hallId={}, status={}, page={}, size={}",
                groomName, brideName, weddingDate, hallId, status, page, size);

        // Build search request from query parameters
        BookingSearchRequest searchRequest = BookingSearchRequest.builder()
                .groomName(groomName)
                .brideName(brideName)
                .weddingDate(weddingDate)
                .hallId(hallId)
                .status(status)
                .build();

        PagedResponse<BookingResponse> results = bookingService.search(searchRequest, page, size);

        log.debug("Found {} bookings", results.getTotalElements());

        return ResponseEntity.ok(ApiResponse.success("Tìm kiếm thành công", results));
    }

    // ==================== GET /bookings/{id} ====================

    /**
     * Gets a booking by ID.
     *
     * @param id the booking ID
     * @return booking details with foods and services
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get booking by ID",
            description = "Retrieves booking details including foods and services."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Booking found",
                    content = @Content(schema = @Schema(implementation = BookingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Booking not found"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<BookingResponse>> getBookingById(
            @Parameter(description = "Booking ID", required = true)
            @PathVariable UUID id) {

        log.debug("Getting booking: {}", id);

        BookingResponse response = bookingService.findById(id);

        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin đặt tiệc thành công", response));
    }

    // ==================== PUT /bookings/{id} ====================

    /**
     * Updates an existing booking.
     *
     * <p>Only PENDING and CONFIRMED bookings can be updated.</p>
     *
     * @param id      the booking ID
     * @param request the updated booking data
     * @return updated booking response
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Update booking",
            description = "Updates an existing booking. Only PENDING and CONFIRMED bookings can be modified."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Booking updated successfully",
                    content = @Content(schema = @Schema(implementation = BookingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request or booking cannot be modified"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Booking not found"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<BookingResponse>> updateBooking(
            @Parameter(description = "Booking ID", required = true)
            @PathVariable UUID id,

            @Valid @RequestBody BookingRequest request) {

        log.info("Updating booking: {}", id);

        BookingResponse response = bookingService.update(id, request);

        log.info("Updated booking: {}", response.getCode());

        return ResponseEntity.ok(ApiResponse.updated(response));
    }

    // ==================== DELETE /bookings/{id} ====================

    /**
     * Cancels a booking (soft delete).
     *
     * <p>Only PENDING and CONFIRMED bookings can be cancelled.</p>
     *
     * @param id the booking ID
     * @return cancelled booking response
     */
    @DeleteMapping("/{id}")
    @Operation(
            summary = "Cancel booking",
            description = "Cancels an existing booking. Only PENDING and CONFIRMED bookings can be cancelled."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Booking cancelled successfully",
                    content = @Content(schema = @Schema(implementation = BookingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Booking cannot be cancelled (already completed/cancelled)"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Booking not found"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<BookingResponse>> cancelBooking(
            @Parameter(description = "Booking ID", required = true)
            @PathVariable UUID id) {

        log.info("Cancelling booking: {}", id);

        BookingResponse response = bookingService.cancel(id);

        log.info("Cancelled booking: {}", response.getCode());

        return ResponseEntity.ok(ApiResponse.success("Hủy đặt tiệc thành công", response));
    }

    // ==================== PUT /bookings/{id}/confirm ====================

    /**
     * Confirms a booking (PENDING -> CONFIRMED).
     *
     * @param id the booking ID
     * @return confirmed booking response
     */
    @PutMapping("/{id}/confirm")
    @Operation(
            summary = "Confirm booking",
            description = "Confirms a PENDING booking. Only ADMIN and MANAGER can confirm bookings."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Booking confirmed successfully",
                    content = @Content(schema = @Schema(implementation = BookingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Booking cannot be confirmed (not in PENDING status)"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Booking not found"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<BookingResponse>> confirmBooking(
            @Parameter(description = "Booking ID", required = true)
            @PathVariable UUID id) {

        log.info("Confirming booking: {}", id);

        BookingResponse response = bookingService.confirm(id);

        log.info("Confirmed booking: {}", response.getCode());

        return ResponseEntity.ok(ApiResponse.success("Xác nhận đặt tiệc thành công", response));
    }

    // ==================== GET /bookings/by-staff/{staffId} ====================

    /**
     * Returns all bookings where the given staff member is assigned (via food or service items).
     * Used to display booking dots on the staff work calendar.
     *
     * @param staffId the staff user ID
     * @return list of minimal booking info for the calendar
     */
    @GetMapping("/by-staff/{staffId}")
    @Operation(
            summary = "Get bookings assigned to a staff member",
            description = "Returns bookings where the staff is assigned in food or service items."
    )
    public ResponseEntity<ApiResponse<List<StaffAssignedBookingResponse>>> getByStaff(
            @Parameter(description = "Staff user ID", required = true)
            @PathVariable UUID staffId) {

        log.debug("Getting bookings for staff: {}", staffId);

        List<StaffAssignedBookingResponse> result = bookingService.getByStaffId(staffId);

        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tiệc của nhân viên thành công", result));
    }

    // ==================== GET /bookings/by-food/{foodId} ====================

    /**
     * Returns all bookings that include the given food item (for the food detail calendar).
     *
     * @param foodId the food item ID
     * @return list of minimal booking info for the calendar
     */
    @GetMapping("/by-food/{foodId}")
    @Operation(
            summary = "Get bookings containing a specific food item",
            description = "Returns bookings where the food item is listed in booking_foods."
    )
    public ResponseEntity<ApiResponse<List<StaffAssignedBookingResponse>>> getByFood(
            @Parameter(description = "Food item ID", required = true)
            @PathVariable UUID foodId) {

        log.debug("Getting bookings for food: {}", foodId);

        List<StaffAssignedBookingResponse> result = bookingService.getByFoodId(foodId);

        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tiệc của món ăn thành công", result));
    }

    // ==================== GET /bookings/by-service/{serviceId} ====================

    /**
     * Returns all bookings that include the given wedding service (for the service detail calendar).
     *
     * @param serviceId the wedding service ID
     * @return list of minimal booking info for the calendar
     */
    @GetMapping("/by-service/{serviceId}")
    @Operation(
            summary = "Get bookings containing a specific service",
            description = "Returns bookings where the service is listed in booking_services."
    )
    public ResponseEntity<ApiResponse<List<StaffAssignedBookingResponse>>> getByService(
            @Parameter(description = "Wedding service ID", required = true)
            @PathVariable UUID serviceId) {

        log.debug("Getting bookings for service: {}", serviceId);

        List<StaffAssignedBookingResponse> result = bookingService.getByServiceId(serviceId);

        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tiệc của dịch vụ thành công", result));
    }

    // ==================== GET /bookings/busy-hall-staff ====================

    /**
     * Returns staff UUIDs already assigned as hall staff in other bookings on the given date+shift.
     * Used by the "Thêm nhân viên" picker in create/edit booking forms.
     *
     * @param weddingDate      the wedding date
     * @param shift            the shift (MORNING or EVENING)
     * @param excludeBookingId optional booking ID to exclude (pass current booking when editing)
     * @return list of busy staff UUIDs
     */
    @GetMapping("/busy-hall-staff")
    @Operation(
            summary = "Get busy hall staff for a date+shift",
            description = "Returns staff IDs already assigned to hall duty in other bookings on the same date and shift."
    )
    public ResponseEntity<ApiResponse<List<UUID>>> getBusyHallStaff(
            @Parameter(description = "Wedding date (YYYY-MM-DD)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weddingDate,

            @Parameter(description = "Shift (MORNING or EVENING)", required = true)
            @RequestParam Shift shift,

            @Parameter(description = "Booking ID to exclude from check (for edit mode)")
            @RequestParam(required = false) UUID excludeBookingId) {

        List<UUID> busyIds = bookingService.getBusyHallStaffIds(weddingDate, shift, excludeBookingId);
        return ResponseEntity.ok(ApiResponse.success("OK", busyIds));
    }

    // ==================== GET /bookings/by-month ====================

    /**
     * Returns all non-cancelled bookings for a given calendar month with full staff assignment details.
     * Used by the work-schedule calendar (Lịch làm việc).
     *
     * @param year  the calendar year (e.g. 2026)
     * @param month the calendar month, 1-based (1 = January … 12 = December)
     * @return list of full booking responses sorted by weddingDate then shift
     */
    @GetMapping("/by-month")
    @Operation(
            summary = "Get bookings for a calendar month",
            description = "Returns all non-cancelled bookings for the given year+month with food, " +
                    "service and staff assignment details. Used by the work-schedule calendar."
    )
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getBookingsByMonth(
            @Parameter(description = "Calendar year", required = true)
            @RequestParam int year,

            @Parameter(description = "Calendar month (1-based)", required = true)
            @RequestParam int month) {

        log.debug("Getting bookings for month: {}/{}", month, year);

        List<BookingResponse> result = bookingService.getBookingsByMonth(year, month);

        return ResponseEntity.ok(ApiResponse.success(
                "Lấy lịch tiệc tháng thành công", result));
    }

    // ==================== GET /bookings/availability ====================

    /**
     * Checks hall availability for a specific date and shift.
     *
     * @param hallId      the hall ID
     * @param weddingDate the date to check
     * @param shift       the shift (MORNING or EVENING)
     * @return availability status
     */
    @GetMapping("/availability")
    @Operation(
            summary = "Check hall availability",
            description = "Checks if a hall is available for booking on a specific date and shift."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Availability check completed"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid parameters"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized"
            )
    })
    public ResponseEntity<ApiResponse<AvailabilityResponse>> checkAvailability(
            @Parameter(description = "Hall ID", required = true)
            @RequestParam UUID hallId,

            @Parameter(description = "Wedding date (YYYY-MM-DD)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weddingDate,

            @Parameter(description = "Shift (MORNING or EVENING)", required = true)
            @RequestParam Shift shift) {

        log.debug("Checking availability: hallId={}, date={}, shift={}", hallId, weddingDate, shift);

        boolean isAvailable = bookingService.checkAvailability(hallId, weddingDate, shift);

        AvailabilityResponse response = new AvailabilityResponse(
                hallId,
                weddingDate,
                shift,
                isAvailable,
                isAvailable ? "Sảnh còn trống" : "Sảnh đã được đặt"
        );

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // ==================== Inner Classes ====================

    /**
     * Response DTO for availability check.
     */
    @Schema(description = "Hall availability response")
    public record AvailabilityResponse(
            @Schema(description = "Hall ID")
            UUID hallId,

            @Schema(description = "Wedding date")
            LocalDate weddingDate,

            @Schema(description = "Shift (MORNING/EVENING)")
            Shift shift,

            @Schema(description = "Whether the hall is available")
            boolean available,

            @Schema(description = "Availability message")
            String message
    ) {}
}
