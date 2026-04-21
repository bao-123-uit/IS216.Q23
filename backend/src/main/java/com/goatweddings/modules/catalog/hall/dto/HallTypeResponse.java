package com.goatweddings.modules.catalog.hall.dto;

import com.goatweddings.modules.catalog.hall.entity.HallType;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO for HallType entity.
 * Contains all fields for API responses.
 *
 * @see HallType
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallTypeResponse {

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    // ==================== Tenant ====================

    /**
     * Tenant ID this hall type belongs to.
     */
    private UUID tenantId;

    // ==================== Hall Type Data ====================

    /**
     * Hall type code (A, B, C, D, E).
     */
    private String code;

    /**
     * Display name of the hall type.
     */
    private String name;

    /**
     * Minimum price per table for this hall type.
     */
    private BigDecimal minTablePrice;

    /**
     * Formatted price for display (e.g., "1,000,000 VND").
     */
    private String formattedPrice;

    // ==================== Status ====================

    /**
     * Whether this hall type is active.
     */
    private Boolean isActive;

    // ==================== Computed Fields ====================

    /**
     * Number of halls using this type.
     */
    private Integer hallCount;

    /**
     * Display string (e.g., "Loại A (A) - 1,000,000 VND").
     */
    private String displayString;

    // ==================== Metadata ====================

    /**
     * Version number for optimistic locking.
     */
    private Integer version;

    /**
     * Record creation timestamp.
     */
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     */
    private OffsetDateTime updatedAt;

    // ==================== Static Factory Methods ====================

    /**
     * Converts a HallType entity to HallTypeResponse DTO.
     *
     * @param entity the HallType entity
     * @return HallTypeResponse DTO
     */
    public static HallTypeResponse fromEntity(HallType entity) {
        if (entity == null) {
            return null;
        }

        return HallTypeResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .code(entity.getCode())
                .name(entity.getName())
                .minTablePrice(entity.getMinTablePrice())
                .formattedPrice(entity.getFormattedPrice())
                .isActive(entity.getIsActive())
                .hallCount(entity.getHallCount())
                .displayString(entity.getDisplayString())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Converts a HallType entity to a minimal HallTypeResponse DTO.
     * Used for list views or embedded responses.
     *
     * @param entity the HallType entity
     * @return HallTypeResponse DTO with minimal fields
     */
    public static HallTypeResponse fromEntityMinimal(HallType entity) {
        if (entity == null) {
            return null;
        }

        return HallTypeResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .minTablePrice(entity.getMinTablePrice())
                .isActive(entity.getIsActive())
                .build();
    }
}
