package com.goatweddings.modules.catalog.hall.dto;

import com.goatweddings.modules.catalog.hall.entity.Hall;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO for Hall entity.
 * Contains all fields for API responses (BM1).
 *
 * @see Hall
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallResponse {

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    // ==================== Tenant ====================

    /**
     * Tenant ID this hall belongs to.
     */
    private UUID tenantId;

    // ==================== Hall Type (QD1) ====================

    /**
     * Hall type ID.
     */
    private UUID hallTypeId;

    /**
     * Hall type name (e.g., "Loại A").
     */
    private String hallTypeName;

    /**
     * Hall type code (A, B, C, D, E).
     */
    private String hallTypeCode;

    // ==================== Hall Data ====================

    /**
     * Hall name.
     */
    private String name;

    /**
     * Maximum number of tables.
     */
    private Integer maxTables;

    /**
     * Hall description.
     */
    private String description;

    /**
     * Path to hall image.
     */
    private String imagePath;

    /**
     * Border color for the hall card display.
     */
    private String borderColor;

    // ==================== Staff & Rating ====================

    /**
     * UUIDs of staff members designated for this hall's service.
     */
    private UUID[] qualifiedStaffIds;

    /**
     * Average rating of this hall (0.00 – 5.00).
     */
    private BigDecimal rating;

    // ==================== Status ====================

    /**
     * Whether this hall is active.
     */
    private Boolean isActive;

    // ==================== Computed Fields ====================

    /**
     * Display string (e.g., "Sảnh A (A) - 100 bàn").
     */
    private String displayString;

    /**
     * Whether hall has an image.
     */
    private Boolean hasImage;

    // ==================== Metadata ====================

    /**
     * Version for optimistic locking.
     */
    private Integer version;

    /**
     * ID of user who created this hall.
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

    // ==================== Static Factory Methods ====================

    /**
     * Converts a Hall entity to HallResponse DTO.
     *
     * @param entity the Hall entity
     * @return HallResponse DTO
     */
    public static HallResponse fromEntity(Hall entity) {
        if (entity == null) {
            return null;
        }

        return HallResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .hallTypeId(entity.getHallTypeId())
                .hallTypeName(entity.getHallTypeName())
                .hallTypeCode(entity.getHallTypeCode())
                .name(entity.getName())
                .maxTables(entity.getMaxTables())
                .description(entity.getDescription())
                .imagePath(entity.getImagePath())
                .borderColor(entity.getBorderColor())
                .qualifiedStaffIds(entity.getQualifiedStaffIds())
                .rating(entity.getRating())
                .isActive(entity.getIsActive())
                .displayString(entity.getDisplayString())
                .hasImage(entity.hasImage())
                .version(entity.getVersion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /**
     * Converts a Hall entity to a minimal HallResponse DTO.
     * Used for list views or dropdown options.
     *
     * @param entity the Hall entity
     * @return HallResponse DTO with minimal fields
     */
    public static HallResponse fromEntityMinimal(Hall entity) {
        if (entity == null) {
            return null;
        }

        return HallResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .hallTypeId(entity.getHallTypeId())
                .hallTypeName(entity.getHallTypeName())
                .hallTypeCode(entity.getHallTypeCode())
                .maxTables(entity.getMaxTables())
                .isActive(entity.getIsActive())
                .build();
    }
}
