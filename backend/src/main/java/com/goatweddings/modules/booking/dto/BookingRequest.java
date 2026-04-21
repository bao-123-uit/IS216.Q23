package com.goatweddings.modules.booking.dto;

import com.goatweddings.modules.booking.entity.Booking.Shift;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating or updating a Booking.
 * Used in POST/PUT endpoints for booking management (BM2).
 *
 * @see com.goatweddings.modules.booking.entity.Booking
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingRequest {

    // ==================== Customer Info ====================

    /**
     * Groom's name.
     * Vietnamese: Tên chú rể
     */
    @NotBlank(message = "Tên chú rể không được để trống")
    @Size(max = 255, message = "Tên chú rể không được vượt quá 255 ký tự")
    private String groomName;

    /**
     * Bride's name.
     * Vietnamese: Tên cô dâu
     */
    @NotBlank(message = "Tên cô dâu không được để trống")
    @Size(max = 255, message = "Tên cô dâu không được vượt quá 255 ký tự")
    private String brideName;

    /**
     * Contact phone number.
     * Vietnamese: Số điện thoại
     */
    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    @Pattern(regexp = "^[0-9+\\-\\s()]+$", message = "Số điện thoại không hợp lệ")
    private String phone;

    // ==================== Wedding Details ====================

    /**
     * Hall ID for the wedding.
     * Vietnamese: Sảnh tiệc
     */
    @NotNull(message = "Sảnh tiệc không được để trống")
    private UUID hallId;

    /**
     * Wedding date.
     * Vietnamese: Ngày đãi tiệc
     */
    @NotNull(message = "Ngày đãi tiệc không được để trống")
    @FutureOrPresent(message = "Ngày đãi tiệc phải là ngày hiện tại hoặc tương lai")
    private LocalDate weddingDate;

    /**
     * Wedding shift (MORNING or EVENING).
     * Vietnamese: Ca tiệc
     */
    @NotNull(message = "Ca tiệc không được để trống")
    private Shift shift;

    /**
     * Number of tables for guests.
     * Vietnamese: Số lượng bàn
     */
    @NotNull(message = "Số lượng bàn không được để trống")
    @Min(value = 1, message = "Số lượng bàn phải ít nhất là 1")
    @Max(value = 500, message = "Số lượng bàn không được vượt quá 500")
    private Integer tableCount;

    /**
     * Number of reserve/backup tables.
     * Vietnamese: Số bàn dự trữ
     */
    @Min(value = 0, message = "Số bàn dự trữ không được âm")
    private Integer reserveTables;

    /**
     * Price per table.
     * Must meet minimum based on hall type (QD1).
     * Vietnamese: Đơn giá bàn
     */
    @NotNull(message = "Đơn giá bàn không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá bàn phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá bàn không hợp lệ")
    private BigDecimal tablePrice;

    /**
     * Deposit amount.
     * Vietnamese: Tiền đặt cọc
     */
    @DecimalMin(value = "0", message = "Tiền đặt cọc phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tiền đặt cọc không hợp lệ")
    private BigDecimal depositAmount;

    // ==================== Additional Notes ====================

    /**
     * Additional notes.
     * Vietnamese: Ghi chú
     */
    @Size(max = 2000, message = "Ghi chú không được vượt quá 2000 ký tự")
    private String notes;

    // ==================== Foods & Services ====================

    /**
     * List of food items for the booking.
     * Vietnamese: Danh sách món ăn
     */
    @Valid
    private List<BookingFoodItem> foods;

    /**
     * List of services for the booking.
     * Vietnamese: Danh sách dịch vụ
     */
    @Valid
    private List<BookingServiceItem> services;

    /**
     * Hall assigned staff IDs (subset of cat_halls.qualified_staff_ids).
     */
    private List<UUID> hallAssignedStaffIds;

    // ==================== Nested DTOs ====================

    /**
     * DTO for food item in booking.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingFoodItem {

        /**
         * Food ID.
         */
        @NotNull(message = "ID món ăn không được để trống")
        private UUID foodId;

        /**
         * Quantity ordered.
         */
        @NotNull(message = "Số lượng không được để trống")
        @Min(value = 1, message = "Số lượng phải ít nhất là 1")
        private Integer quantity;

        /**
         * Unit price override (optional).
         * If not provided, use current food price.
         */
        @DecimalMin(value = "0", message = "Đơn giá phải >= 0")
        @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
        private BigDecimal unitPrice;

        /**
         * Notes for this food item.
         */
        @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
        private String notes;

        /**
         * Staff IDs assigned to prepare this food item.
         */
        private List<UUID> assignedStaffIds;
    }

    /**
     * DTO for service item in booking.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingServiceItem {

        /**
         * Service ID.
         */
        @NotNull(message = "ID dịch vụ không được để trống")
        private UUID serviceId;

        /**
         * Quantity ordered (e.g., hours, persons).
         */
        @NotNull(message = "Số lượng không được để trống")
        @Min(value = 1, message = "Số lượng phải ít nhất là 1")
        private Integer quantity;

        /**
         * Unit price override (optional).
         * If not provided, use current service price.
         */
        @DecimalMin(value = "0", message = "Đơn giá phải >= 0")
        @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
        private BigDecimal unitPrice;

        /**
         * Notes for this service item.
         */
        @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
        private String notes;

        /**
         * Staff IDs assigned to perform this service.
         */
        private List<UUID> assignedStaffIds;
    }

    // ==================== Helper Methods ====================

    /**
     * Checks if this request has food items.
     *
     * @return true if foods list is not empty
     */
    public boolean hasFoods() {
        return foods != null && !foods.isEmpty();
    }

    /**
     * Checks if this request has service items.
     *
     * @return true if services list is not empty
     */
    public boolean hasServices() {
        return services != null && !services.isEmpty();
    }

    /**
     * Gets food count.
     *
     * @return number of food items
     */
    public int getFoodCount() {
        return foods != null ? foods.size() : 0;
    }

    /**
     * Gets service count.
     *
     * @return number of service items
     */
    public int getServiceCount() {
        return services != null ? services.size() : 0;
    }

    /**
     * Gets total tables (tableCount + reserveTables).
     *
     * @return total tables
     */
    public int getTotalTables() {
        return tableCount + (reserveTables != null ? reserveTables : 0);
    }

    /**
     * Gets deposit amount or zero if null.
     *
     * @return deposit amount
     */
    public BigDecimal getDepositAmountOrZero() {
        return depositAmount != null ? depositAmount : BigDecimal.ZERO;
    }

    /**
     * Gets reserve tables or zero if null.
     *
     * @return reserve tables
     */
    public int getReserveTablesOrZero() {
        return reserveTables != null ? reserveTables : 0;
    }
}
