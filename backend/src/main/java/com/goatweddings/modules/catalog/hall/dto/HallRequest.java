package com.goatweddings.modules.catalog.hall.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.util.UUID;
import java.math.BigDecimal;

/**
 * Request DTO for creating or updating a Hall.
 * Used in POST/PUT endpoints for hall management (BM1).
 *
 * @see com.goatweddings.modules.catalog.hall.entity.Hall
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallRequest {

    /**
     * Hall name.
     * Must be unique within tenant.
     */
    @NotBlank(message = "Tên sảnh không được để trống")
    @Size(max = 100, message = "Tên sảnh không được vượt quá 100 ký tự")
    private String name;

    /**
     * Hall type ID (references cat_hall_types).
     * Determines minimum table price (QD1).
     */
    @NotNull(message = "Loại sảnh không được để trống")
    private UUID hallTypeId;

    /**
     * Maximum number of tables this hall can accommodate.
     * Must be between 1 and 500.
     */
    @NotNull(message = "Số bàn tối đa không được để trống")
    @Min(value = 1, message = "Số bàn tối đa phải từ 1 trở lên")
    @Max(value = 500, message = "Số bàn tối đa không được vượt quá 500")
    private Integer maxTables;

    /**
     * Description of the hall. Optional.
     */
    @Size(max = 2000, message = "Mô tả không được vượt quá 2000 ký tự")
    private String description;

    /**
     * Image URL or path for the hall. Optional.
     */
    @Size(max = 500, message = "Đường dẫn ảnh không được vượt quá 500 ký tự")
    private String imagePath;

    /**
     * Border color for the hall card display. Optional.
     */
    @Size(max = 50, message = "Màu viền không được vượt quá 50 ký tự")
    private String borderColor;

    /**
     * Whether this hall is active. Defaults to true on create.
     */
    private Boolean isActive;

    /**
     * UUIDs of staff members designated for this hall's service.
     */
    private UUID[] qualifiedStaffIds;

    /**
     * Average rating of this hall (0.00 – 5.00). Set by system/admin.
     */
    private BigDecimal rating;
}
