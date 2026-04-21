package com.goatweddings.modules.catalog.service.dto;

import com.goatweddings.modules.catalog.service.entity.WeddingService;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO for WeddingService entity.
 * Contains all fields for API responses (QD2).
 *
 * <p>Maximum 20 services per tenant (QD2).</p>
 *
 * @see WeddingService
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeddingServiceResponse {

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    // ==================== Tenant ====================

    /**
     * Tenant ID this service belongs to.
     */
    private UUID tenantId;

    // ==================== Service Data ====================

    /**
     * Service code.
     * Example: "SVC001", "PHOTO01", "MC001"
     */
    private String code;

    /**
     * Service name.
     * Example: "Chụp ảnh cưới", "Ban nhạc sống", "Trang trí hoa"
     */
    private String name;

    /**
     * Unit price of the service.
     */
    private BigDecimal unitPrice;

    /**
     * Formatted price for display (e.g., "500,000 VND/giờ").
     */
    private String formattedPrice;

    /**
     * Unit of measurement for the service.
     * Examples: "giờ" (hour), "người" (person), "bộ" (set), "lần" (time)
     */
    private String unit;

    /**
     * Description of the service.
     */
    private String description;

    /**
     * Path or URL to the service image.
     */
    private String imagePath;

    /**
     * CSS color value for the image border frame.
     */
    private String borderColor;

    /**
     * List of UUIDs of staff members qualified to perform this service.
     */
    private UUID[] qualifiedStaffIds;

    /**
     * Rating of the service (0.00–5.00).
     */
    private java.math.BigDecimal rating;

    // ==================== Status ====================

    /**
     * Whether this service is active.
     */
    private Boolean isActive;

    // ==================== Computed Fields ====================

    /**
     * Display string (e.g., "SVC001 - Chụp ảnh cưới (giờ)").
     */
    private String displayString;

    /**
     * Whether service has a unit defined.
     */
    private Boolean hasUnit;

    /**
     * Whether service is available for booking (active and not deleted).
     */
    private Boolean isAvailable;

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
     * Converts a WeddingService entity to WeddingServiceResponse DTO.
     *
     * @param entity the WeddingService entity
     * @return WeddingServiceResponse DTO
     */
    public static WeddingServiceResponse fromEntity(WeddingService entity) {
        if (entity == null) {
            return null;
        }

        return WeddingServiceResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .code(entity.getCode())
                .name(entity.getName())
                .unitPrice(entity.getUnitPrice())
                .formattedPrice(entity.getFormattedPrice())
                .unit(entity.getUnit())
                .description(entity.getDescription())
                .imagePath(entity.getImagePath())
                .borderColor(entity.getBorderColor())
                .qualifiedStaffIds(entity.getQualifiedStaffIds())
                .rating(entity.getRating())
                .isActive(entity.getIsActive())
                .displayString(entity.getDisplayString())
                .hasUnit(entity.hasUnit())
                .isAvailable(entity.isAvailable())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Converts a WeddingService entity to a minimal WeddingServiceResponse DTO.
     * Used for list views or dropdown options.
     *
     * @param entity the WeddingService entity
     * @return WeddingServiceResponse DTO with minimal fields
     */
    public static WeddingServiceResponse fromEntityMinimal(WeddingService entity) {
        if (entity == null) {
            return null;
        }

        return WeddingServiceResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .unitPrice(entity.getUnitPrice())
                .unit(entity.getUnit())
                .isActive(entity.getIsActive())
                .build();
    }

    /**
     * Converts a WeddingService entity to a summary WeddingServiceResponse DTO.
     * Used for booking details or invoice line items.
     *
     * @param entity the WeddingService entity
     * @return WeddingServiceResponse DTO with summary fields
     */
    public static WeddingServiceResponse fromEntitySummary(WeddingService entity) {
        if (entity == null) {
            return null;
        }

        return WeddingServiceResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .unitPrice(entity.getUnitPrice())
                .formattedPrice(entity.getFormattedPrice())
                .unit(entity.getUnit())
                .displayString(entity.getDisplayString())
                .isActive(entity.getIsActive())
                .build();
    }
}
