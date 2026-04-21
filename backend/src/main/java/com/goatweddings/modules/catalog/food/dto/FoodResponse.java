package com.goatweddings.modules.catalog.food.dto;

import com.goatweddings.modules.catalog.food.entity.Food;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO for Food entity.
 * Contains all fields for API responses (QD2).
 *
 * @see Food
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FoodResponse {

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    // ==================== Tenant ====================

    /**
     * Tenant ID this food belongs to.
     */
    private UUID tenantId;

    // ==================== Food Data ====================

    /**
     * Food item code.
     */
    private String code;

    /**
     * Food item name.
     */
    private String name;

    /**
     * Unit price of the food item.
     */
    private BigDecimal unitPrice;

    /**
     * Formatted price for display (e.g., "150,000 VND").
     */
    private String formattedPrice;

    /**
     * Food category (APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE).
     */
    private String category;

    /**
     * Category display name in Vietnamese.
     */
    private String categoryDisplayName;

    /**
     * Path to food image.
     */
    private String imagePath;

    /**
     * Border color for the food card display.
     */
    private String borderColor;

    /**
     * List of UUIDs of staff members qualified to prepare this food item.
     */
    private UUID[] qualifiedStaffIds;

    /**
     * Rating of the food item (0.00–5.00).
     */
    private BigDecimal rating;

    // ==================== Status ====================

    /**
     * Whether this food is active.
     */
    private Boolean isActive;

    // ==================== Computed Fields ====================

    /**
     * Display string (e.g., "MA001 - Gà luộc (Khai vị) - 150,000 VND").
     */
    private String displayString;

    /**
     * Whether food has an image.
     */
    private Boolean hasImage;

    // ==================== Metadata ====================

    /**
     * Version for optimistic locking.
     */
    private Integer version;

    /**
     * Creation timestamp.
     */
    private OffsetDateTime createdAt;

    /**
     * Last update timestamp.
     */
    private OffsetDateTime updatedAt;

    // ==================== Static Factory Methods ====================

    /**
     * Converts a Food entity to FoodResponse DTO.
     *
     * @param entity the Food entity
     * @return FoodResponse DTO
     */
    public static FoodResponse fromEntity(Food entity) {
        if (entity == null) {
            return null;
        }

        return FoodResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .code(entity.getCode())
                .name(entity.getName())
                .unitPrice(entity.getUnitPrice())
                .formattedPrice(entity.getFormattedPrice())
                .category(entity.getCategory())
                .categoryDisplayName(entity.getCategoryDisplayName())
                .imagePath(entity.getImagePath())
                .borderColor(entity.getBorderColor())
                .qualifiedStaffIds(entity.getQualifiedStaffIds())
                .rating(entity.getRating())
                .isActive(entity.getIsActive())
                .displayString(entity.getDisplayString())
                .hasImage(entity.hasImage())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Converts a Food entity to a minimal FoodResponse DTO.
     * Used for list views or dropdown options.
     *
     * @param entity the Food entity
     * @return FoodResponse DTO with minimal fields
     */
    public static FoodResponse fromEntityMinimal(Food entity) {
        if (entity == null) {
            return null;
        }

        return FoodResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .unitPrice(entity.getUnitPrice())
                .category(entity.getCategory())
                .categoryDisplayName(entity.getCategoryDisplayName())
                .isActive(entity.getIsActive())
                .build();
    }
}
