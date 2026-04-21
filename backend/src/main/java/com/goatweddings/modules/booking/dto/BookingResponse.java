package com.goatweddings.modules.booking.dto;

import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import com.goatweddings.modules.booking.entity.Booking.Shift;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.entity.BookingService;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Response DTO for Booking entity.
 * Contains all fields for API responses (BM2, BM3).
 *
 * @see Booking
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    /**
     * Tenant ID.
     */
    private UUID tenantId;

    /**
     * Booking code (auto-generated).
     * Format: TC-YYYYMMDD-XXX
     */
    private String code;

    // ==================== Customer Info ====================

    /**
     * Groom's name.
     */
    private String groomName;

    /**
     * Bride's name.
     */
    private String brideName;

    /**
     * Contact phone number.
     */
    private String phone;

    /**
     * Couple display name (groomName & brideName).
     */
    private String coupleDisplayName;

    // ==================== Hall Info ====================

    /**
     * Hall ID.
     */
    private UUID hallId;

    /**
     * Hall name.
     */
    private String hallName;

    /**
     * Hall type ID.
     */
    private UUID hallTypeId;

    /**
     * Hall type name (e.g., "Loại A", "Loại B").
     */
    private String hallTypeName;

    /**
     * Hall type code (e.g., "A", "B").
     */
    private String hallTypeCode;

    /**
     * Hall max tables capacity.
     */
    private Integer hallMaxTables;

    // ==================== Wedding Details ====================

    /**
     * Wedding date.
     */
    private LocalDate weddingDate;

    /**
     * Wedding shift (MORNING/EVENING).
     */
    private Shift shift;

    /**
     * Shift display name in Vietnamese (Sáng/Tối).
     */
    private String shiftDisplayName;

    /**
     * Wedding date and shift display.
     */
    private String weddingDateTimeDisplay;

    /**
     * Number of tables.
     */
    private Integer tableCount;

    /**
     * Number of reserve tables.
     */
    private Integer reserveTables;

    /**
     * Total tables (tableCount + reserveTables).
     */
    private Integer totalTables;

    /**
     * Price per table.
     */
    private BigDecimal tablePrice;

    /**
     * Formatted table price.
     */
    private String formattedTablePrice;

    /**
     * Deposit amount.
     */
    private BigDecimal depositAmount;

    /**
     * Formatted deposit amount.
     */
    private String formattedDepositAmount;

    // ==================== Status ====================

    /**
     * Booking status.
     */
    private BookingStatus status;

    /**
     * Status display name in Vietnamese.
     */
    private String statusDisplayName;

    /**
     * Additional notes.
     */
    private String notes;

    /**
     * Hall assigned staff IDs.
     */
    private UUID[] hallAssignedStaffIds;

    // ==================== Calculated Amounts ====================

    /**
     * Table amount (tableCount * tablePrice).
     */
    private BigDecimal tableAmount;

    /**
     * Formatted table amount.
     */
    private String formattedTableAmount;

    /**
     * Total food amount.
     */
    private BigDecimal foodAmount;

    /**
     * Formatted food amount.
     */
    private String formattedFoodAmount;

    /**
     * Total service amount.
     */
    private BigDecimal serviceAmount;

    /**
     * Formatted service amount.
     */
    private String formattedServiceAmount;

    /**
     * Grand total (tables + foods + services).
     */
    private BigDecimal totalAmount;

    /**
     * Formatted grand total.
     */
    private String formattedTotalAmount;

    /**
     * Remaining amount (totalAmount - depositAmount).
     */
    private BigDecimal remainingAmount;

    /**
     * Formatted remaining amount.
     */
    private String formattedRemainingAmount;

    // ==================== Foods & Services ====================

    /**
     * List of food items.
     */
    private List<BookingFoodResponse> foods;

    /**
     * List of service items.
     */
    private List<BookingServiceResponse> services;

    /**
     * Food count.
     */
    private Integer foodCount;

    /**
     * Service count.
     */
    private Integer serviceCount;

    // ==================== Metadata ====================

    /**
     * Version for optimistic locking.
     */
    private Integer version;

    /**
     * Created by user ID.
     */
    private UUID createdById;

    /**
     * Creation timestamp.
     */
    private OffsetDateTime createdAt;

    /**
     * Last update timestamp.
     */
    private OffsetDateTime updatedAt;

    // ==================== Flags ====================

    /**
     * Whether booking is editable.
     */
    private Boolean isEditable;

    /**
     * Whether wedding is in the past.
     */
    private Boolean isPastWedding;

    /**
     * Whether wedding is today.
     */
    private Boolean isToday;

    // ==================== Nested DTOs ====================

    /**
     * Response DTO for food item in booking.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingFoodResponse {

        private UUID id;
        private UUID foodId;
        private String foodCode;
        private String foodName;
        private String foodCategory;
        private String foodCategoryDisplayName;
        private BigDecimal unitPrice;
        private String formattedUnitPrice;
        private Integer quantity;
        private BigDecimal totalAmount;
        private String formattedTotalAmount;
        private String notes;
        private Boolean hasPriceChanged;
        private String displayString;
        private UUID[] assignedStaffIds;

        /**
         * Creates from BookingFood entity.
         */
        public static BookingFoodResponse fromEntity(BookingFood entity) {
            if (entity == null) return null;

            BigDecimal total = entity.calculateTotal();

            return BookingFoodResponse.builder()
                    .id(entity.getId())
                    .foodId(entity.getFoodId())
                    .foodCode(entity.getFoodCode())
                    .foodName(entity.getFoodName())
                    .foodCategory(entity.getFoodCategory())
                    .foodCategoryDisplayName(entity.getFood() != null ? entity.getFood().getCategoryDisplayName() : null)
                    .unitPrice(entity.getUnitPrice())
                    .formattedUnitPrice(entity.getFormattedUnitPrice())
                    .quantity(entity.getQuantity())
                    .totalAmount(total)
                    .formattedTotalAmount(entity.getFormattedTotal())
                    .notes(entity.getNotes())
                    .hasPriceChanged(entity.hasPriceChanged())
                    .displayString(entity.getDisplayString())
                    .assignedStaffIds(entity.getAssignedStaffIds())
                    .build();
        }
    }

    /**
     * Response DTO for service item in booking.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingServiceResponse {

        private UUID id;
        private UUID serviceId;
        private String serviceCode;
        private String serviceName;
        private String serviceUnit;
        private BigDecimal unitPrice;
        private String formattedUnitPrice;
        private Integer quantity;
        private String quantityWithUnit;
        private BigDecimal totalAmount;
        private String formattedTotalAmount;
        private String notes;
        private Boolean hasPriceChanged;
        private String displayString;
        private UUID[] assignedStaffIds;

        /**
         * Creates from BookingService entity.
         */
        public static BookingServiceResponse fromEntity(BookingService entity) {
            if (entity == null) return null;

            BigDecimal total = entity.calculateTotal();

            return BookingServiceResponse.builder()
                    .id(entity.getId())
                    .serviceId(entity.getServiceId())
                    .serviceCode(entity.getServiceCode())
                    .serviceName(entity.getServiceName())
                    .serviceUnit(entity.getServiceUnit())
                    .unitPrice(entity.getUnitPrice())
                    .formattedUnitPrice(entity.getFormattedUnitPrice())
                    .quantity(entity.getQuantity())
                    .quantityWithUnit(entity.getQuantityWithUnit())
                    .totalAmount(total)
                    .formattedTotalAmount(entity.getFormattedTotal())
                    .notes(entity.getNotes())
                    .hasPriceChanged(entity.hasPriceChanged())
                    .displayString(entity.getDisplayString())
                    .assignedStaffIds(entity.getAssignedStaffIds())
                    .build();
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates from Booking entity (basic info only).
     *
     * @param entity the Booking entity
     * @return BookingResponse DTO
     */
    public static BookingResponse fromEntity(Booking entity) {
        if (entity == null) return null;

        BigDecimal tableAmt = entity.calculateTableAmount();

        return BookingResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .code(entity.getCode())
                // Customer info
                .groomName(entity.getGroomName())
                .brideName(entity.getBrideName())
                .phone(entity.getPhone())
                .coupleDisplayName(entity.getCoupleDisplayName())
                // Hall info
                .hallId(entity.getHallId())
                .hallName(entity.getHall() != null ? entity.getHall().getName() : null)
                .hallTypeId(entity.getHall() != null ? entity.getHall().getHallTypeId() : null)
                .hallTypeName(entity.getHall() != null ? entity.getHall().getHallTypeName() : null)
                .hallTypeCode(entity.getHall() != null ? entity.getHall().getHallTypeCode() : null)
                .hallMaxTables(entity.getHall() != null ? entity.getHall().getMaxTables() : null)
                // Wedding details
                .weddingDate(entity.getWeddingDate())
                .shift(entity.getShift())
                .shiftDisplayName(entity.getShiftDisplayName())
                .weddingDateTimeDisplay(entity.getWeddingDateTimeDisplay())
                .tableCount(entity.getTableCount())
                .reserveTables(entity.getReserveTables())
                .totalTables(entity.getTotalTables())
                .tablePrice(entity.getTablePrice())
                .formattedTablePrice(formatCurrency(entity.getTablePrice()))
                .depositAmount(entity.getDepositAmount())
                .formattedDepositAmount(formatCurrency(entity.getDepositAmount()))
                // Status
                .status(entity.getStatus())
                .statusDisplayName(entity.getStatusDisplayName())
                .notes(entity.getNotes())
                .hallAssignedStaffIds(entity.getHallAssignedStaffIds())
                // Calculated amounts (basic)
                .tableAmount(tableAmt)
                .formattedTableAmount(formatCurrency(tableAmt))
                // Metadata
                .version(entity.getVersion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                // Flags
                .isEditable(entity.isEditable())
                .isPastWedding(entity.isPastWedding())
                .isToday(entity.isToday())
                .build();
    }

    /**
     * Creates from Booking entity with foods and services.
     *
     * @param entity   the Booking entity
     * @param foods    list of BookingFood entities
     * @param services list of BookingService entities
     * @return BookingResponse DTO with full details
     */
    public static BookingResponse fromEntityWithDetails(
            Booking entity,
            List<BookingFood> foods,
            List<BookingService> services) {

        if (entity == null) return null;

        // Convert foods
        List<BookingFoodResponse> foodResponses = foods != null
                ? foods.stream().map(BookingFoodResponse::fromEntity).collect(Collectors.toList())
                : List.of();

        // Convert services
        List<BookingServiceResponse> serviceResponses = services != null
                ? services.stream().map(BookingServiceResponse::fromEntity).collect(Collectors.toList())
                : List.of();

        // Calculate amounts
        BigDecimal tableAmt = entity.calculateTableAmount();
        BigDecimal foodAmt = foods != null
                ? foods.stream()
                    .map(BookingFood::calculateTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;
        BigDecimal serviceAmt = services != null
                ? services.stream()
                    .map(BookingService::calculateTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;
        BigDecimal totalAmt = tableAmt.add(foodAmt).add(serviceAmt);
        BigDecimal remainingAmt = totalAmt.subtract(
                entity.getDepositAmount() != null ? entity.getDepositAmount() : BigDecimal.ZERO);

        return BookingResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .code(entity.getCode())
                // Customer info
                .groomName(entity.getGroomName())
                .brideName(entity.getBrideName())
                .phone(entity.getPhone())
                .coupleDisplayName(entity.getCoupleDisplayName())
                // Hall info
                .hallId(entity.getHallId())
                .hallName(entity.getHall() != null ? entity.getHall().getName() : null)
                .hallTypeId(entity.getHall() != null ? entity.getHall().getHallTypeId() : null)
                .hallTypeName(entity.getHall() != null ? entity.getHall().getHallTypeName() : null)
                .hallTypeCode(entity.getHall() != null ? entity.getHall().getHallTypeCode() : null)
                .hallMaxTables(entity.getHall() != null ? entity.getHall().getMaxTables() : null)
                // Wedding details
                .weddingDate(entity.getWeddingDate())
                .shift(entity.getShift())
                .shiftDisplayName(entity.getShiftDisplayName())
                .weddingDateTimeDisplay(entity.getWeddingDateTimeDisplay())
                .tableCount(entity.getTableCount())
                .reserveTables(entity.getReserveTables())
                .totalTables(entity.getTotalTables())
                .tablePrice(entity.getTablePrice())
                .formattedTablePrice(formatCurrency(entity.getTablePrice()))
                .depositAmount(entity.getDepositAmount())
                .formattedDepositAmount(formatCurrency(entity.getDepositAmount()))
                // Status
                .status(entity.getStatus())
                .statusDisplayName(entity.getStatusDisplayName())
                .notes(entity.getNotes())
                .hallAssignedStaffIds(entity.getHallAssignedStaffIds())
                // Calculated amounts
                .tableAmount(tableAmt)
                .formattedTableAmount(formatCurrency(tableAmt))
                .foodAmount(foodAmt)
                .formattedFoodAmount(formatCurrency(foodAmt))
                .serviceAmount(serviceAmt)
                .formattedServiceAmount(formatCurrency(serviceAmt))
                .totalAmount(totalAmt)
                .formattedTotalAmount(formatCurrency(totalAmt))
                .remainingAmount(remainingAmt)
                .formattedRemainingAmount(formatCurrency(remainingAmt))
                // Foods & Services
                .foods(foodResponses)
                .services(serviceResponses)
                .foodCount(foodResponses.size())
                .serviceCount(serviceResponses.size())
                // Metadata
                .version(entity.getVersion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                // Flags
                .isEditable(entity.isEditable())
                .isPastWedding(entity.isPastWedding())
                .isToday(entity.isToday())
                .build();
    }

    /**
     * Creates minimal response for list views.
     *
     * @param entity the Booking entity
     * @return BookingResponse DTO with minimal fields
     */
    public static BookingResponse fromEntityMinimal(Booking entity) {
        if (entity == null) return null;

        return BookingResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .groomName(entity.getGroomName())
                .brideName(entity.getBrideName())
                .coupleDisplayName(entity.getCoupleDisplayName())
                .phone(entity.getPhone())
                .hallId(entity.getHallId())
                .hallName(entity.getHall() != null ? entity.getHall().getName() : null)
                .weddingDate(entity.getWeddingDate())
                .shift(entity.getShift())
                .shiftDisplayName(entity.getShiftDisplayName())
                .tableCount(entity.getTableCount())
                .status(entity.getStatus())
                .statusDisplayName(entity.getStatusDisplayName())
                .build();
    }

    // ==================== Helper Methods ====================

    /**
     * Formats currency in VND.
     */
    private static String formatCurrency(BigDecimal amount) {
        if (amount == null) return "0 VND";
        return String.format("%,.0f VND", amount);
    }
}
